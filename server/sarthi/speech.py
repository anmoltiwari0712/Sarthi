"""Local voice transport. Audio and transcripts are never logged or persisted."""
import asyncio
import array
from collections import OrderedDict
import io
import json
import logging
import os
from functools import lru_cache
import shutil
from threading import Lock
import subprocess
import tempfile
from urllib.error import URLError
from urllib.request import Request as UrlRequest, urlopen
import uuid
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
AUDIO_CACHE_LIMIT = 256
_audio_cache: OrderedDict[tuple[str, str, bool, str], bytes] = OrderedDict()

_WHISPER_PORTS = {
    "whisper.bin": 18081,
    "whisper-small.bin": 18082,
}
_whisper_procs: dict[str, subprocess.Popen] = {}
_whisper_lock = Lock()


def _ensure_whisper_server(model_name: str) -> int | None:
    port = _WHISPER_PORTS.get(model_name)
    model_path = f"/opt/sarthi/{model_name}"
    if port is None or not Path(model_path).is_file() or not shutil.which("whisper-server"):
        return None
    with _whisper_lock:
        proc = _whisper_procs.get(model_name)
        if proc is not None and proc.poll() is None:
            return port
        _whisper_procs[model_name] = subprocess.Popen(
            [
                "whisper-server",
                "--host", "127.0.0.1",
                "--port", str(port),
                "-m", model_path,
                "-t", str(min(4, os.cpu_count() or 2)),
                "-bo", "1",
                "-bs", "1",
                "-nf",
                "-nt",
            ],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
        return port


def _infer_via_server(wav_bytes: bytes, model_name: str, lang_short: str, audio_ctx: int) -> str | None:
    port = _ensure_whisper_server(model_name)
    if port is None:
        return None
    boundary = f"----sarthi{uuid.uuid4().hex}"
    fields = {
        "language": lang_short,
        "audio_ctx": str(audio_ctx),
        "response_format": "json",
        "best_of": "1",
        "beam_size": "1",
    }
    body = bytearray()
    for name, value in fields.items():
        body.extend(f"--{boundary}\r\nContent-Disposition: form-data; name=\"{name}\"\r\n\r\n{value}\r\n".encode())
    body.extend(
        f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"input.wav\"\r\n"
        f"Content-Type: audio/wav\r\n\r\n".encode()
    )
    body.extend(wav_bytes)
    body.extend(f"\r\n--{boundary}--\r\n".encode())
    req = UrlRequest(
        f"http://127.0.0.1:{port}/inference",
        data=bytes(body),
        headers={"Content-Type": f"multipart/form-data; boundary={boundary}"},
    )
    try:
        with urlopen(req, timeout=20) as resp:
            payload = json.loads(resp.read().decode())
        return payload.get("text", "").strip()
    except (OSError, URLError, ValueError):
        return None


class Utterance(BaseModel):
    text: str = Field(min_length=1, max_length=650)
    language: Language = "en-IN"
    slow: bool = False


def recognize(pcm, language):
    samples = array.array("h", pcm)
    if max(map(abs, samples), default=0) < 100:
        raise HTTPException(422, "No speech detected")
    model = "whisper.bin" if language == "en-IN" else "whisper-small.bin"
    duration_s = len(pcm) / 32000.0
    # Multilingual whisper-small breaks below ~384 audio_ctx (outputs "[ṭā]" / blank); keep >= 512.
    min_ctx = 256 if model == "whisper.bin" else 512
    audio_ctx = min(1500, max(min_ctx, int((duration_s + 2.0) * 50)))

    with io.BytesIO() as wav_buf:
        with wave.open(wav_buf, "wb") as writer:
            writer.setparams((1, 2, 16000, 0, "NONE", ""))
            writer.writeframes(pcm)
        wav_bytes = wav_buf.getvalue()

    text = _infer_via_server(wav_bytes, model, language[:2], audio_ctx)
    if (not text or (text.startswith(("[", "(")) and text.endswith(("]", ")")))) and audio_ctx < 1024:
        # Retry once with wider audio_ctx in case a loud Hindi/Tamil phrase needed more context
        retry_text = _infer_via_server(wav_bytes, model, language[:2], 1024)
        if retry_text:
            text = retry_text
    if text is None:
        with tempfile.TemporaryDirectory() as folder:
            audio = Path(folder) / "input.wav"
            audio.write_bytes(wav_bytes)
            call(["whisper-cli", "-m", f"/opt/sarthi/{model}", "-l", language[:2], "-t", "2",
                  "-bo", "1", "-bs", "1", "-ac", str(audio_ctx), "-nf",
                  "-f", str(audio), "-nt", "-otxt", "-of", str(audio)])
            text = Path(str(audio) + ".txt").read_text().strip()

    if not text or (text.startswith(("[", "(")) and text.endswith(("]", ")"))):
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
    used_neural = False
    if mode == "auto":
        for attempt in range(2):
            try:
                wav_bytes = await asyncio.wait_for(
                    synthesize_neural(utterance.text, utterance.language, utterance.slow),
                    timeout=6.0,
                )
                used_neural = True
                break
            except Exception as exc:  # noqa: BLE001 — fall back silently to local Piper when offline
                if attempt == 1:
                    logger.warning("Neural TTS unavailable (%s); falling back to local Piper.", type(exc).__name__)

    if wav_bytes is None:
        wav_bytes = await run_in_threadpool(synthesize_piper, utterance.text, utterance.language, utterance.slow)

    # Cache neural responses in auto mode, or Piper responses when explicitly in piper mode.
    # Avoid caching transient offline fallbacks so Edge-TTS recovers cleanly on the next turn.
    if used_neural or mode == "piper":
        _audio_cache[cache_key] = wav_bytes
        if len(_audio_cache) > AUDIO_CACHE_LIMIT:
            _audio_cache.popitem(last=False)
    return Response(wav_bytes, media_type="audio/wav", headers={"Cache-Control": "no-store"})


async def prewarm_voice():
    """Keep Whisper models warm in RAM and pre-cache initial Hindi/English speech."""
    await run_in_threadpool(_ensure_whisper_server, "whisper.bin")
    await run_in_threadpool(_ensure_whisper_server, "whisper-small.bin")
    warm_utterances: list[tuple[str, Language]] = [
        ("Namaste! I’m Sarthi, your personal phone guide. What language feels most comfortable for you to talk in — English, Hindi, or Tamil?", "en-IN"),
        ("बहुत बढ़िया! अब से मैं आपसे हिन्दी में ही बात करूँगा।", "hi-IN"),
        ("बहुत अच्छा! अब बताइए, आज मैं किसकी मदद करने वाला हूँ? आप अपना नाम बता सकते हैं, या जिनके लिए यह फ़ोन सेट कर रहे हैं उनका नाम।", "hi-IN"),
        ("माफ़ कीजिए, मैं ठीक से सुन नहीं पाया — क्या आप फिर से बोलेंगे?", "hi-IN"),
        ("बताइए, आज मैं आपके फ़ोन में किस काम में मदद करूँ? जैसे आप कह सकते हैं — मुझे फ़ॉन्ट का आकार बढ़ाना है।", "hi-IN"),
        ("अक्षर बड़े करने के लिए ‘फ़ॉन्ट आकार’ के पास चमकते हुए प्लस बटन पर टैप करें।", "hi-IN"),
        ("नीचे स्क्रॉल करके Display ढूँढें, या गोले को छूकर ‘टेक्स्ट सेटिंग्स’ चुनें — आप बोलकर भी ‘टेक्स्ट सेटिंग्स’ कह सकते हैं।", "hi-IN"),
        ("देखिए, अक्षर अब बड़े हो गए हैं! क्या यह आकार पढ़ने में आरामदायक है? पूरा करने के लिए ‘हाँ’ कहें, या और बड़ा करने के लिए ‘नहीं’ कहें।", "hi-IN"),
    ]
    for text, lang in warm_utterances:
        try:
            await speak(Utterance(text=text, language=lang, slow=False))
        except Exception:  # noqa: BLE001 — pre-warming is best-effort
            pass
