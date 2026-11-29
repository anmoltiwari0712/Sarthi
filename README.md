<div align="center">

<img src="assets/sarthi_logo.png" alt="SARTHI Logo" width="76" />

# SARTHI

**A voice-first accessibility guide for older adults and first-time smartphone users.**

Instead of tapping or taking over the screen, SARTHI listens in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, highlights one control at a time with a glowing green ring, speaks calm instructions, and recovers gracefully when you tap the wrong app, submenu, or button.

<br>

**[Product Demo (YouTube)](https://www.youtube.com/watch?v=V32LU13kSes)** · **[Judge Guide](Readme/README_JUDGE.md)** · **[Pitch Deck (PDF)](Readme/SARTHI_Pitch_Deck.pdf)** · **[Quick Start](#quick-start)** · **[Quick Navigation](#quick-navigation)** · **[Features](#part-a--features)** · **[Bonus Android App](#part-b--bonus-android-prototype)** · **[Docs](#documentation)**

</div>

---

<br>

## Quick Navigation

| Looking for... | Go to |
| :--- | :--- |
| **Product Demo Video (YouTube)** | [**Watch SARTHI Product Demo**](https://www.youtube.com/watch?v=V32LU13kSes) |
| **Step-by-step Judge Evaluation (Part A Web App + screenshots)** | [**Judge Guide (`Readme/README_JUDGE.md`)**](Readme/README_JUDGE.md) |
| **Pitch Deck (Problem, Demo, Architecture, Roadmap)** | [**SARTHI Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf) |
| **Quick Launch (`docker compose up`)** | [**Part A — Quick Start**](#quick-start) |
| **Do I need any API keys?** | **No.** Docker runs `whisper.cpp` ASR + Edge-TTS / female Piper ONNX locally with zero keys. |
| **Optional Native Android App (`in.sarthi.guide`)** | [**Part B — Bonus Android Prototype**](#part-b--bonus-android-prototype) |
| **Technical Deep Dive (VAD, `speech.py`, `VoiceSimilarityMatrix`)** | [**Developer Guide**](Readme/README_DEVELOPER.md) |
| **File-by-File Map of the Codebase** | [**Codebase Summary**](Readme/CODEBASE_SUMMARY.md) |
| **System Architecture, Diagrams, SRS & Operations** | [**Architecture**](Readme/02_ARCHITECTURE_AND_DESIGN.md) · [**Diagrams**](Readme/03_SDLC_DIAGRAMS.md) · [**SRS**](Readme/01_REQUIREMENTS_SRS.md) · [**Operations**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) |
| **Round 3 Plan (General Tasks via Local Ollama)** | [**Round 3 Implementation Plan**](Readme/round3_implementation.md) |
| **Milestone History & Test Evidence** | [**Handoff**](HANDOFF.md) · [**Progress**](docs/PROGRESS.md) · [**Decisions**](docs/DECISIONS.md) · [**Evidence**](docs/evidence/) |
| **AI Agent / LLM Repo Index** | [**`llms.txt`**](llms.txt) |

<br>

---

## Quick Start

**Part A (Primary Hackathon Submission)** runs completely inside Docker and serves the interactive always-on voice SARTHI Web App at **[http://localhost:8080/](http://localhost:8080/)**.

```sh
docker compose up -d --build
```

Verify health:

```sh
curl -fsS http://127.0.0.1:8080/healthz
# Expected: {"status":"ok"}
```

Open **[http://localhost:8080/](http://localhost:8080/)** in Chrome, Edge, or Safari, click **Try Out Voice Guide**, allow microphone access once, and speak naturally (for example, *"I want to increase the font size"* or *"मुझे अपनी font size बढ़ाना है"*).

> **First build note:** Initial `docker compose up -d --build` takes ~3–4 minutes to compile `whisper.cpp`, bundle `console/`, and download Whisper + female Piper ONNX voices. Subsequent starts take 2–3 seconds.

<br>

![Interactive SARTHI Web App at localhost:8080](Readme/images/judge/04_web_app_ready.jpg)

<br>

---

## Part A — Features

| Capability | Details |
| :--- | :--- |
| **Always-On Hands-Free Voice** ([`console/src/voice.ts`](console/src/voice.ts)) | Acquires one continuous browser mic stream (`AlwaysOnMic`), pauses automatically while SARTHI speaks TTS, resumes right after playback ends, resamples cleanly to `16 kHz` mono PCM16, and adapts silence cutoffs (`1050 ms` goals / `650 ms` confirmations). No tap-to-speak button. |
| **Interactive Phone UI & Recovery** ([`console/src/SarthiPhoneApp.tsx`](console/src/SarthiPhoneApp.tsx)) | Full **English**, **Hindi (हिन्दी)**, and **Tamil (தமிழ்)** walkthrough across Home → App Drawer → Settings → Display & touch → Display size and text → Comfort Check. Every app icon (`8`) and Settings row (`6` + `4`) is clickable so wrong taps trigger real recovery (`← Back`). |
| **Cross-Script Phonetic Rescue** ([`console/src/voiceSimilarityMatrix.ts`](console/src/voiceSimilarityMatrix.ts)) | Rescues real Whisper mis-hearings across Latin & Devanagari scripts (e.g., `"बज़े अपनी फाँई साईज बड़ाना है"` → font size increase, `"येज़"` → `yes`), with conflict guards against `"smaller"`, `"volume"`, and `"brightness"`. |
| **Local Speech Engine** ([`server/sarthi/speech.py`](server/sarthi/speech.py)) | FastAPI container on `:8080` running persistent `whisper-server` daemons (`ggml-tiny.bin` on `:18081` for English; `ggml-small-q5_1.bin` on `:18082` with `audio_ctx >= 512` for Hindi/Tamil) and Edge-TTS + female Piper ONNX fallback (`en-IN`, `hi-IN-priyamvada`, `ta-IN`). |

<br>

---

## Part B — Bonus Android Prototype

<details>
<summary><strong>Optional Native Android App (<code>in.sarthi.guide</code>) — Not Required for Hackathon Grading</strong></summary>

<br>

In addition to the primary Docker web app above, we also built a native **Kotlin + Jetpack Compose** Android prototype (`android/`) that overlays SARTHI's green ring and guidance card over real Android OS **Settings** using `AccessibilityService`.

- **Launch Permissions & 6-Step Voice Onboarding** (`MainActivity.kt`, `PermissionsGate.kt`, `OnboardingScreen.kt`, `OnboardingVoice.kt`)
- **Live OS Guidance & Overlay** (`LiveGuide.kt`, `TrialOverlay.kt`, `TrialScreen.kt`, `SessionMicrophone.kt`) measuring real `Settings.System.FONT_SCALE` increases (`1.00× → 1.15×+`)
- **On-Device Phonetic NLU & Speech Queue** (`BrainVoice.kt`, `SpeechTurnQueue.kt`, `VoiceSimilarityMatrix.kt`, `FontSizeGuide.kt`, `VoiceAnswer.kt`)

```sh
adb devices
adb reverse tcp:8080 tcp:8080
(cd android && ./gradlew :app:installDebug)
adb shell am start -n in.sarthi.guide/.MainActivity
```

For full source build, pre-built APK (`android/app/build/outputs/apk/debug/app-debug.apk`), emulator setup, and screenshots, see [**Judge Guide — Part B**](Readme/README_JUDGE.md#part-b--bonus-prototype-native-android-app-optional--not-required).

</details>

<br>

---

## Verification

```sh
python3 scripts/check_env_example.py
python3 scripts/check_no_routes.py
bash scripts/smoke_compose.sh
(cd console && npm run build)
(cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug)
```

<br>

---

## Documentation

| Document | Purpose |
| :--- | :--- |
| [**Product Demo (YouTube)**](https://www.youtube.com/watch?v=V32LU13kSes) | End-to-end walkthrough video demonstrating SARTHI in action |
| [**`Readme/README_JUDGE.md`**](Readme/README_JUDGE.md) | Step-by-step Judge Guide (Part A Web App primary + collapsible optional Part B Android App) |
| [**`Readme/SARTHI_Pitch_Deck.pdf`**](Readme/SARTHI_Pitch_Deck.pdf) | SARTHI Pitch Deck |
| [**`Readme/README_DEVELOPER.md`**](Readme/README_DEVELOPER.md) | Technical walkthrough of Always-On VAD, Whisper/TTS pipelines, `VoiceSimilarityMatrix`, and Android |
| [**`Readme/CODEBASE_SUMMARY.md`**](Readme/CODEBASE_SUMMARY.md) | File-by-file module map across `console/`, `server/`, and `android/` |
| [**`Readme/01_REQUIREMENTS_SRS.md`**](Readme/01_REQUIREMENTS_SRS.md) | Functional & non-functional requirements specification |
| [**`Readme/02_ARCHITECTURE_AND_DESIGN.md`**](Readme/02_ARCHITECTURE_AND_DESIGN.md) | System HLD & LLD architecture |
| [**`Readme/03_SDLC_DIAGRAMS.md`**](Readme/03_SDLC_DIAGRAMS.md) | Sequence & workflow Mermaid diagrams |
| [**`Readme/05_DEPLOYMENT_AND_OPERATIONS.md`**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) | Multi-stage Docker build pipeline & operations runbook |
| [**`Readme/round3_implementation.md`**](Readme/round3_implementation.md) | Round 3 general-task local Ollama expansion plan |
| [**`llms.txt`**](llms.txt) | Structured repository index for AI coding assistants |
| [**`HANDOFF.md`**](HANDOFF.md) | Current checkpoint summary |
| [**`docs/`**](docs/PROGRESS.md) | Historical milestone tracker (`PROGRESS.md`), decisions (`DECISIONS.md`), original brief (`ORIGINAL_BRIEF.md`), and test evidence (`docs/evidence/`) |
