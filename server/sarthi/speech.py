"""Local voice transport. Audio and transcripts are never logged or persisted."""
import asyncio
import array
from collections import OrderedDict
import io
import logging
import os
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

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/v1/voice")
MAX_BYTES = 16000 * 2 * 20
workers = asyncio.Semaphore(2)

NEURAL_VOICES: dict[Language, str] = {
    "en-IN": "en-IN-NeerjaExpressiveNeural",
    "hi-IN": "hi-IN-SwaraNeural",
    "ta-IN": "ta-IN-PallaviNeural",
}
AUDIO_CACHE_LIMIT = 64
_audio_cache: OrderedDict[tuple[str, str, bool, str], bytes] = OrderedDict()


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
        duration_s = len(pcm) / 32000.0
        audio_ctx = min(1500, max(300, int((duration_s + 3.0) * 50)))
        call(["whisper-cli", "-m", f"/opt/sarthi/{model}", "-l", language[:2], "-t", "2",
              "-bo", "1", "-bs", "1", "-ac", str(audio_ctx), "-nf",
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


def synthesize_piper(text: str, language: Language, slow: bool) -> bytes:
    from piper import SynthesisConfig

    # Piper shares a phonemizer. Serialize access and reuse each loaded ONNX model.
    with synthesis_lock, io.BytesIO() as audio:
        voice = load_voice(language)
        pace = SynthesisConfig(length_scale=1.22 if slow else 1.0)
        with wave.open(audio, "wb") as writer:
            voice.synthesize_wav(text, writer, syn_config=pace)
        return audio.getvalue()


async def synthesize_neural(text: str, language: Language, slow: bool) -> bytes:
    import edge_tts
    import miniaudio

    voice = NEURAL_VOICES[language]
    rate = "-22%" if slow else "-5%"
    communicate = edge_tts.Communicate(text=text, voice=voice, rate=rate)
    mp3 = bytearray()
    async for chunk in communicate.stream():
        if chunk["type"] == "audio":
            mp3.extend(chunk["data"])
    if not mp3:
        raise ValueError("Neural TTS returned no audio")
    decoded = await run_in_threadpool(
        miniaudio.decode,
        bytes(mp3),
        output_format=miniaudio.SampleFormat.SIGNED16,
        nchannels=1,
        sample_rate=24000,
    )
    with io.BytesIO() as out:
        with wave.open(out, "wb") as writer:
            writer.setnchannels(1)
            writer.setsampwidth(2)
            writer.setframerate(24000)
            writer.writeframes(decoded.samples.tobytes())
        return out.getvalue()


@router.post("/speak")
async def speak(utterance: Utterance):
    mode = os.environ.get("SARTHI_TTS_MODE", "auto").strip().lower()
    if mode not in {"auto", "piper"}:
        mode = "auto"

    cache_key = (utterance.text, utterance.language, utterance.slow, mode)
    cached = _audio_cache.get(cache_key)
    if cached is not None:
        _audio_cache.move_to_end(cache_key)
        return Response(cached, media_type="audio/wav", headers={"Cache-Control": "no-store"})

    wav_bytes: bytes | None = None
    if mode == "auto":
        try:
            wav_bytes = await asyncio.wait_for(
                synthesize_neural(utterance.text, utterance.language, utterance.slow),
                timeout=6.0,
            )
        except Exception as exc:  # noqa: BLE001 — fall back silently to local Piper when offline
            logger.warning("Neural TTS unavailable (%s); falling back to local Piper.", type(exc).__name__)

    if wav_bytes is None:
        wav_bytes = await run_in_threadpool(synthesize_piper, utterance.text, utterance.language, utterance.slow)

    _audio_cache[cache_key] = wav_bytes
    if len(_audio_cache) > AUDIO_CACHE_LIMIT:
        _audio_cache.popitem(last=False)
    return Response(wav_bytes, media_type="audio/wav", headers={"Cache-Control": "no-store"})
