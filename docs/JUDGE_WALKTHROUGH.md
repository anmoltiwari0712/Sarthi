# SARTHI — Judge Walkthrough

> **Canonical Judge Guide:** For the complete step-by-step setup on a fresh laptop (including **Option 1: Build from Source** and **Option 2: Pre-Built APK**, troubleshooting, and screenshots), see [**`SDLC/README_JUDGE.md`**](../SDLC/README_JUDGE.md).

---

## Architecture & Connection Overview

**SARTHI** runs two main components together on your machine:

1. **Local Brain (Docker on `127.0.0.1:8080`):** Runs FastAPI, persistent `whisper-server` daemons (`ggml-tiny.bin` for English, `ggml-small-q5_1.bin` for Hindi/Tamil), Edge-TTS neural voices with offline Piper ONNX fallback, and the Brain Status Console at `http://localhost:8080/`.
2. **Android App (`in.sarthi.guide`):** Connects to the Brain over `adb reverse tcp:8080 tcp:8080`. It runs 6-step voice onboarding, the **Try Out Voice Guide** entry point, the `LiveGuide` Accessibility Service, `TrialOverlay` glowing ring, `VoiceSimilarityMatrix` phonetic rescue, and `FontSizeGuide`.

![Implemented connections between the Android app, Docker Brain, and optional Ollama](sarthi-connections.png)

*(Optional)* If `SARTHI_OLLAMA_MODEL` is set and Ollama is running on the host, the Brain consults Ollama for general screen planning while keeping the **Font Size** walkthrough deterministic and fast.

---

## Quick Verification Flow

1. Start Docker Brain: `docker compose up -d --build`
2. Verify `http://127.0.0.1:8080/healthz` returns `{"status":"ok"}` and `http://localhost:8080/` displays **"Sarthi Brain is ready."**
3. Connect an emulator (`API 36`) or USB-debugging phone and run `adb reverse tcp:8080 tcp:8080`.
4. Install and launch `in.sarthi.guide` (via `./gradlew :app:installDebug` or the pre-built APK in `android/app/build/outputs/apk/debug/app-debug.apk`).
5. Complete permissions & voice onboarding, tap **Try Out Voice Guide**, and say *"I want to increase the font size"* or *"मुझे अपनी font size बढ़ाना है"*.

For full details, troubleshooting, and screenshots, open [**`SDLC/README_JUDGE.md`**](../SDLC/README_JUDGE.md).
