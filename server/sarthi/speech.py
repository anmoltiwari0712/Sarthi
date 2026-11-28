"""Local voice transport. Audio and transcripts are never logged or persisted."""
import asyncio
import array
import io
from functools import lru_cache
from threading import Lock
import subprocess
import tempfile
import wave
from pathlib import Path

from fastapi import APIRouter, HTTPException, Request, Response
from fastapi.concurrency import run_in_threadpool
from pydantic import BaseModel, Field
from .contracts import Language

router = APIRouter(prefix="/v1/voice")
MAX_BYTES = 16000 * 2 * 20
workers = asyncio.Semaphore(2)


class Utterance(BaseModel):
    text: str = Field(min_length=1, max_length=650)
    language: Language = "en-IN"
    slow: bool = False


def recognize(pcm, language):
    samples = array.array("h", pcm)
    if max(map(abs, samples), default=0) < 100:
        raise HTTPException(422, "No speech detected")
    with tempfile.TemporaryDirectory() as folder:
        audio = Path(folder) / "input.wav"
        with wave.open(str(audio), "wb") as writer:
            writer.setparams((1, 2, 16000, 0, "NONE", ""))
            writer.writeframes(pcm)
        model = "whisper.bin" if language == "en-IN" else "whisper-small.bin"
        call(["whisper-cli", "-m", f"/opt/sarthi/{model}", "-l", language[:2], "-t", "2",
              "-f", str(audio), "-nt", "-otxt", "-of", str(audio)])
        text = Path(str(audio) + ".txt").read_text().strip()
        if not text or text.startswith(("[", "(")) and text.endswith(("]", ")")):
            raise HTTPException(422, "No speech detected")
        return {"text": text[:500]}


def call(command, data=None):
    try:
        return subprocess.run(command, input=data, capture_output=True, timeout=45, check=True).stdout
    except (OSError, subprocess.SubprocessError) as exc:
        raise HTTPException(503, "Local speech engine unavailable") from exc


@router.post("/transcribe")
async def transcribe(request: Request, language: Language = "en-IN"):
    if request.headers.get("content-type", "").split(";")[0] != "application/octet-stream":
        raise HTTPException(415, "Expected mono 16 kHz PCM16")
    pcm = bytearray()
    async for chunk in request.stream():
        if len(pcm) + len(chunk) > MAX_BYTES:
            raise HTTPException(413, "Recording exceeds 20 seconds")
        pcm.extend(chunk)
    if len(pcm) < 3200 or len(pcm) % 2:
        raise HTTPException(422, "Recording too short or incomplete")
    async with workers:
        result = await run_in_threadpool(recognize, pcm, language)
    return result


synthesis_lock = Lock()


@lru_cache(maxsize=3)
def load_voice(language: Language):
    from piper import PiperVoice

    return PiperVoice.load(f"/opt/sarthi/voices/{language}.onnx")


@router.post("/speak")
def speak(utterance: Utterance):
    from piper import SynthesisConfig

    # Piper shares a phonemizer. Serialize access and reuse each loaded ONNX model.
    with synthesis_lock, io.BytesIO() as audio:
        voice = load_voice(utterance.language)
        pace = SynthesisConfig(length_scale=1.22 if utterance.slow else 1.0)
        with wave.open(audio, "wb") as writer:
            voice.synthesize_wav(utterance.text, writer, syn_config=pace)
        return Response(audio.getvalue(), media_type="audio/wav", headers={"Cache-Control": "no-store"})
