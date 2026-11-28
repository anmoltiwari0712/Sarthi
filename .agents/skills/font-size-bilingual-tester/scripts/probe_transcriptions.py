#!/usr/bin/env python3
"""Synthesize English and Hindi font-size phrases through Brain TTS and probe Whisper ASR.

By default this uses the running Sarthi Brain endpoints:
  1. POST /v1/voice/speak       -> 24 kHz mono WAV
  2. Resample in pure stdlib    -> 16 kHz mono signed 16-bit PCM
  3. POST /v1/voice/transcribe  -> raw Whisper transcript

Pass --multi-voice-container <container_name> (e.g. sarthi-guide-brain-1) to also
synthesize via alternate Edge-TTS speakers inside the Brain container when edge-tts
and ffmpeg/miniaudio are present.
"""

from __future__ import annotations

import argparse
import io
import json
import pathlib
import struct
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
import wave


DEFAULT_CORPUS = pathlib.Path(__file__).resolve().parent.parent / "references" / "test_corpus.json"


def resample_wav_to_16k_pcm16(wav_bytes: bytes, pad_ms: int = 250) -> bytes:
    """Convert mono/stereo PCM16 WAV bytes of any sample rate to 16 kHz mono raw PCM16."""
    with wave.open(io.BytesIO(wav_bytes), "rb") as wf:
        channels = wf.getnchannels()
        sampwidth = wf.getsampwidth()
        src_rate = wf.getframerate()
        raw = wf.readframes(wf.getnframes())

    if sampwidth != 2:
        raise ValueError(f"Expected 16-bit PCM WAV, got sample width {sampwidth}")

    total_samples = len(raw) // 2
    samples = struct.unpack(f"<{total_samples}h", raw)

    if channels > 1:
        mono = [
            sum(samples[i : i + channels]) // channels
            for i in range(0, len(samples), channels)
        ]
    else:
        mono = list(samples)

    if not mono:
        return b""

    if src_rate != 16000:
        out_len = max(1, int(round(len(mono) * 16000 / src_rate)))
        resampled: list[int] = []
        last_idx = len(mono) - 1
        for i in range(out_len):
            pos = i * src_rate / 16000.0
            idx = int(pos)
            frac = pos - idx
            if idx >= last_idx:
                val = mono[last_idx]
            else:
                val = int(round(mono[idx] * (1.0 - frac) + mono[idx + 1] * frac))
            resampled.append(max(-32768, min(32767, val)))
    else:
        resampled = mono

    pad_samples = max(0, int(16000 * pad_ms / 1000))
    resampled.extend([0] * pad_samples)
    return struct.pack(f"<{len(resampled)}h", *resampled)


def http_json(url: str, payload: dict | None = None, timeout: int = 30) -> tuple[int, bytes]:
    data = None if payload is None else json.dumps(payload).encode("utf-8")
    headers = {"Content-Type": "application/json"} if payload is not None else {}
    req = urllib.request.Request(url, data=data, headers=headers)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.status, resp.read()


def synthesize_via_brain(brain_url: str, text: str, language: str, slow: bool) -> bytes:
    _, wav_bytes = http_json(
        f"{brain_url.rstrip('/')}/v1/voice/speak",
        {"text": text, "language": language, "slow": slow},
        timeout=45,
    )
    return wav_bytes


def synthesize_via_container_edge_tts(container: str, text: str, voice: str) -> bytes:
    """Use edge-tts + miniaudio inside sarthi-guide-brain-1 to decode alternate voices to 16k PCM16."""
    py = (
        "import asyncio, io, miniaudio, edge_tts, sys; "
        "text, voice = sys.argv[1], sys.argv[2]; "
        "async def run():\n"
        "  buf = bytearray()\n"
        "  async for chunk in edge_tts.Communicate(text, voice).stream():\n"
        "    if chunk['type'] == 'audio': buf.extend(chunk['data'])\n"
        "  dec = miniaudio.decode(bytes(buf), output_format=miniaudio.SampleFormat.SIGNED16, nchannels=1, sample_rate=16000)\n"
        "  sys.stdout.buffer.write(dec.samples.tobytes())\n"
        "asyncio.run(run())"
    )
    proc = subprocess.run(
        ["docker", "exec", container, "python3", "-c", py, text, voice],
        capture_output=True,
        check=True,
        timeout=45,
    )
    return proc.stdout + (b"\x00" * (16000 * 2 // 4))


def transcribe_pcm16(brain_url: str, pcm16: bytes, language: str) -> str:
    qs = urllib.parse.urlencode({"language": language})
    req = urllib.request.Request(
        f"{brain_url.rstrip('/')}/v1/voice/transcribe?{qs}",
        data=pcm16,
        headers={"Content-Type": "application/octet-stream"},
    )
    with urllib.request.urlopen(req, timeout=45) as resp:
        body = json.loads(resp.read().decode("utf-8"))
    return body.get("text", "").strip()


def expand_entries(corpus: dict, only_section: str | None) -> list[dict]:
    items: list[dict] = []
    mapping = {
        "en_goal_positive": "en-IN",
        "hi_goal_positive": "hi-IN",
        "en_comfort_yes": "en-IN",
        "hi_comfort_yes": "hi-IN",
        "en_comfort_no": "en-IN",
        "hi_comfort_no": "hi-IN",
    }
    for section, default_lang in mapping.items():
        if only_section and section != only_section:
            continue
        for phrase in corpus.get(section, []):
            items.append({"section": section, "text": phrase, "lang": default_lang})

    for section in ("voice_commands", "negative_conflict"):
        if only_section and section != only_section:
            continue
        for entry in corpus.get(section, []):
            items.append(
                {
                    "section": section,
                    "text": entry["text"],
                    "lang": entry["lang"],
                    "expected": entry.get("expected"),
                }
            )
    return items


def main() -> int:
    parser = argparse.ArgumentParser(description="Probe Sarthi Brain TTS -> Whisper ASR roundtrip")
    parser.add_argument("--brain-url", default="http://127.0.0.1:8080")
    parser.add_argument("--corpus", type=pathlib.Path, default=DEFAULT_CORPUS)
    parser.add_argument("--section", default=None, help="Run only one corpus section")
    parser.add_argument("--include-slow", action="store_true", help="Also probe slow TTS pace")
    parser.add_argument(
        "--multi-voice-container",
        default="",
        help="Optional Docker container name (e.g. sarthi-guide-brain-1) to probe alternate Edge-TTS voices",
    )
    parser.add_argument("--out", type=pathlib.Path, default=None, help="Write JSON results to file")
    args = parser.parse_args()

    try:
        status, health_raw = http_json(f"{args.brain_url.rstrip('/')}/healthz", timeout=5)
        if status != 200:
            print(f"Brain healthz returned HTTP {status}", file=sys.stderr)
            return 2
        health = json.loads(health_raw.decode("utf-8"))
        print(f"Brain OK: {health.get('status')} | models={health.get('whisper')}", file=sys.stderr)
    except Exception as exc:
        print(f"Brain unreachable at {args.brain_url}: {exc}", file=sys.stderr)
        return 2

    corpus = json.loads(args.corpus.read_text(encoding="utf-8"))
    entries = expand_entries(corpus, args.section)
    results: list[dict] = []

    alt_voices = {
        "en-IN": ["en-IN-PrabhatNeural"],
        "hi-IN": ["hi-IN-MadhurNeural"],
    }

    for item in entries:
        variants: list[tuple[str, bytes]] = []
        wav = synthesize_via_brain(args.brain_url, item["text"], item["lang"], slow=False)
        variants.append(("default", resample_wav_to_16k_pcm16(wav)))

        if args.include_slow:
            wav_slow = synthesize_via_brain(args.brain_url, item["text"], item["lang"], slow=True)
            variants.append(("slow", resample_wav_to_16k_pcm16(wav_slow)))

        if args.multi_voice_container:
            for voice in alt_voices.get(item["lang"], []):
                try:
                    pcm = synthesize_via_container_edge_tts(
                        args.multi_voice_container, item["text"], voice
                    )
                    variants.append((voice, pcm))
                except Exception as exc:
                    print(f"[warn] alt voice {voice} failed for {item['text']!r}: {exc}", file=sys.stderr)

        for variant_name, pcm16 in variants:
            transcript = transcribe_pcm16(args.brain_url, pcm16, item["lang"])
            row = {
                "section": item["section"],
                "lang": item["lang"],
                "variant": variant_name,
                "input": item["text"],
                "transcript": transcript,
            }
            if "expected" in item and item["expected"] is not None:
                row["expected"] = item["expected"]
            results.append(row)
            print(f"[{item['section']}][{item['lang']}][{variant_name}] {item['text']!r} -> {transcript!r}")

    if args.out:
        args.out.write_text(json.dumps(results, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"Wrote {len(results)} probe rows to {args.out}", file=sys.stderr)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
