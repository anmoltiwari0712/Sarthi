"""Smoke-test the local voice APIs with generated audio only."""
import array
import io
import json
import os
import wave
from urllib.error import HTTPError
from urllib.request import Request, urlopen

BASE = "http://127.0.0.1:" + os.environ.get("SARTHI_PORT", "8080") + "/v1/voice/"


def post(path, data, content_type):
    request = Request(BASE + path, data=data, headers={"Content-Type": content_type})
    with urlopen(request, timeout=55) as response:
        return response.read()


def expect_error(data, status):
    try:
        post("transcribe", data, "application/octet-stream")
    except HTTPError as error:
        assert error.code == status, error.code
    else:
        raise AssertionError("Invalid recording accepted")


for lang, phrase in [("en-IN", "Open display settings"), ("hi-IN", "डिस्प्ले पर टैप करें"),
                     ("ta-IN", "திரையைத் தொடவும்")]:
    audio = post("speak", json.dumps({"text": phrase, "language": lang}).encode(), "application/json")
    with wave.open(io.BytesIO(audio)) as stream:
        assert stream.getnchannels() == 1 and stream.getsampwidth() == 2
        rate = stream.getframerate()
        samples = array.array("h", stream.readframes(stream.getnframes()))
        assert len(samples) > rate // 3 and max(map(abs, samples)) > 100
        if lang == "en-IN":
            pcm = array.array("h", (samples[i * rate // 16000] for i in range(len(samples) * 16000 // rate)))
            words = json.loads(post("transcribe", pcm.tobytes(), "application/octet-stream"))["text"].lower()
            assert "settings" in words, words

expect_error(bytes(16000), 422)
expect_error(bytes(640002), 413)
print("Local voice smoke passed for English recognition, three synthesized languages, silence and duration limits.")
