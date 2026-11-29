# SARTHI

**SARTHI** is a voice-first accessibility guide built for older adults and first-time smartphone users. Instead of tapping or automating actions behind the scenes, SARTHI speaks one calm instruction at a time in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, draws a glowing ring around the exact control to tap next, and recovers gracefully when the user taps the wrong app, submenu, or button.

> **Evaluating SARTHI?** Start with the [**Judge Guide (`Readme/README_JUDGE.md`)**](Readme/README_JUDGE.md) — **Part A** runs the interactive always-on voice Web App immediately via Docker at `http://localhost:8080/`, and **Part B** covers the optional native Android app (from source or pre-built APK). You can also view the [**Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf).

---

## Quick Navigation & FAQ

| Looking for... | Go to |
| :--- | :--- |
| **How do I test the interactive Web App right away (`docker compose up`)?** | [**Judge Guide — Part A: Web App (`:8080`)**](Readme/README_JUDGE.md#part-a--primary-evaluation-always-on-voice-web-app) |
| **How do I run the native Android app (Optional Bonus Prototype)?** | [**Judge Guide — Part B: Android App (Optional)**](Readme/README_JUDGE.md#part-b--bonus-prototype-native-android-app-optional--not-required) |
| **Where is the Pitch Deck?** | [**SARTHI Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf) |
| **Do I need any API keys?** | **No.** `docker compose up -d --build` runs `whisper.cpp` ASR + Edge-TTS / Piper ONNX locally with zero keys. *(Optional host Ollama can be enabled via `SARTHI_OLLAMA_MODEL`.)* |
| **How do Always-On VAD, `whisper-server`, Edge-TTS/Piper, and `VoiceSimilarityMatrix` work?** | [**Developer Onboarding & Technical Guide**](Readme/README_DEVELOPER.md) |
| **Where is each file in the Web App, Brain Server, and Android App?** | [**Codebase Summary**](Readme/CODEBASE_SUMMARY.md) |
| **Where are the HLD/LLD architecture, SRS, and SDLC diagrams?** | [**Architecture & Design**](Readme/02_ARCHITECTURE_AND_DESIGN.md) · [**SDLC Diagrams**](Readme/03_SDLC_DIAGRAMS.md) · [**Requirements (SRS)**](Readme/01_REQUIREMENTS_SRS.md) |
| **How is the Docker image built & configured?** | [**Deployment & Operations Runbook**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) |
| **What is planned for Round 3 (general tasks via local Ollama)?** | [**Round 3 Implementation Plan**](Readme/round3_implementation.md) |
| **Where are milestone progress, decisions, and test evidence?** | [**Project Handoff**](HANDOFF.md) · [**Milestone Tracker**](docs/PROGRESS.md) · [**Decisions**](docs/DECISIONS.md) · [**Evidence**](docs/evidence/) |
| **Using an AI assistant / LLM to scan this repo?** | [**`llms.txt`**](llms.txt) |

---

## System Overview: Two Ways to Experience SARTHI

### Part A — Interactive Voice-First Web App (`console/` + `server/`, Port `8080`)
- Served directly at **[http://localhost:8080/](http://localhost:8080/)** by `docker compose up -d --build`.
- **Always-On Hands-Free Voice (`console/src/voice.ts`):** Acquires a continuous browser microphone stream (`AlwaysOnMic`), pauses automatically while SARTHI speaks TTS, resumes after playback, detects utterances via adaptive VAD, resamples to `16 kHz` mono PCM16, and transcribes via Whisper in Docker.
- **Faithful Android Phone Experience (`console/src/SarthiPhoneApp.tsx`):** Mirrors SARTHI's `#FAF8F2` / `#233E2C` / `#D3ED95` UI, **Try Out Voice Guide**, glowing green ring, and full interactive screens (**App Drawer**, **Settings**, **Display & touch**, **Display size and text**, **Comfort Confirmation**) where **every icon and row is clickable** to demonstrate real wrong-turn recovery.
- **Cross-Script Phonetic Rescue (`console/src/voiceSimilarityMatrix.ts`):** TypeScript port of Android's `VoiceSimilarityMatrix` resolving Whisper quirks in English, Hindi, Hinglish, Devanagari-English (e.g., `"येज़"` → `yes`, `"बज़े अपनी फाँई साईज बड़ाना है"` → `font size increase`), and Tamil.

### Part B — Native Android App (`android/`, Package `in.sarthi.guide`)
- **Launch Permissions & 6-Step Voice Onboarding (`MainActivity.kt`, `PermissionsGate.kt`, `OnboardingScreen.kt`, `OnboardingVoice.kt`):** Covers Microphone & Android Accessibility permissions, then collects Language, Name, and Age hands-free by voice.
- **OS-Wide Accessibility Live Guidance (`LiveGuide.kt`, `TrialOverlay.kt`, `TrialScreen.kt`, `SessionMicrophone.kt`):** Runs across real Android apps and system **Settings**, reads the live accessibility tree with sensitive-field redaction, renders a pulsing green `TYPE_ACCESSIBILITY_OVERLAY` ring + auto-flipping guidance card, and tracks actual Android `Settings.System.FONT_SCALE` changes (`1.00× → 1.15×+`).
- **Voice Processing & Recovery (`BrainVoice.kt`, `SpeechTurnQueue.kt`, `VoiceSimilarityMatrix.kt`, `FontSizeGuide.kt`, `VoiceAnswer.kt`):** Serialized TTS/mic turns, `16 kHz` PCM16 capture with quiet-click filtering, acoustic weighted edit-distance matrix, wrong-app / wrong-submenu recovery, and `-` smaller warnings.

---

## Quick Start

### Part A — Run the Web App & Local Brain (Docker, Required)

From the repository root with Docker running (no `.env` or API keys needed):

```sh
docker compose up -d --build
```

Verify health and open **[http://localhost:8080/](http://localhost:8080/)** in your browser:

```sh
curl -fsS http://127.0.0.1:8080/healthz
# Expected: {"status":"ok"}
```

> **Note:** The first build takes **3–4 minutes** to compile `whisper.cpp`, bundle `console/`, and download Whisper (`ggml-tiny.bin`, `ggml-small-q5_1.bin`) and female neural Piper ONNX voices (`en-IN`, `hi-IN-priyamvada`, `ta-IN`). Subsequent starts take seconds.

*(Optional)* Enable local LLM planning with host Ollama:
```sh
SARTHI_OLLAMA_URL=http://host.docker.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up -d --build
```
*(Use `http://host.lima.internal:11434` on macOS Colima.)*

### Part B — Connect & Run the Native Android App (Optional)

Requires **JDK 17+**, **Android SDK Platform 36**, **Build Tools 35.0.0** (`ANDROID_HOME`), and an **Android Emulator (API 36)** or USB-debugging phone:

```sh
adb devices
adb reverse tcp:8080 tcp:8080

cd android
./gradlew :app:installDebug
adb shell am start -n in.sarthi.guide/.MainActivity
```

*(For pre-built APK installation without building from source, see [**Judge Guide — Part B, Option 2**](Readme/README_JUDGE.md#option-b2--docker--pre-built-apk-fastest--no-android-studio-or-gradle-build-needed).)*

---

## Verification Checks

```sh
python3 scripts/check_env_example.py
python3 scripts/check_no_routes.py
bash scripts/smoke_compose.sh
(cd console && npm run build)
(cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug)
```

---

## All Documentation

### `Readme/` — Core, Pitch & Judge Docs
- [**SARTHI_Pitch_Deck.pdf**](Readme/SARTHI_Pitch_Deck.pdf) — Pitch deck (problem, demo, architecture, market, roadmap).
- [**README_JUDGE.md**](Readme/README_JUDGE.md) — Step-by-step Judge Guide covering **Part A (Web App)** and **Part B (Android App — Source & Pre-Built APK)** with screenshots and troubleshooting.
- [**README_DEVELOPER.md**](Readme/README_DEVELOPER.md) — Deep technical walkthrough of Part A (Web App) and Part B (Android + Brain ASR/TTS).
- [**CODEBASE_SUMMARY.md**](Readme/CODEBASE_SUMMARY.md) — File-by-file module map.
- [**01_REQUIREMENTS_SRS.md**](Readme/01_REQUIREMENTS_SRS.md) — Software Requirements Specification.
- [**02_ARCHITECTURE_AND_DESIGN.md**](Readme/02_ARCHITECTURE_AND_DESIGN.md) — System HLD/LLD architecture for Web App, Brain, and Android.
- [**03_SDLC_DIAGRAMS.md**](Readme/03_SDLC_DIAGRAMS.md) — Sequence and component diagrams.
- [**05_DEPLOYMENT_AND_OPERATIONS.md**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) — Docker pipeline and operations runbook.
- [**round3_implementation.md**](Readme/round3_implementation.md) — Round 3 general-task Ollama plan.

### Root & `docs/` — History & Agent Index
- [**`llms.txt`**](llms.txt) — LLM/agent-friendly repository index.
- [**HANDOFF.md**](HANDOFF.md) — Current checkpoint summary and quick launch.
- [**docs/PROGRESS.md**](docs/PROGRESS.md) & [**docs/evidence/**](docs/evidence/) — Milestone tracker and test evidence.
- [**docs/ARCHITECTURE.md**](docs/ARCHITECTURE.md), [**docs/BUILD_PLAN.md**](docs/BUILD_PLAN.md), [**docs/DECISIONS.md**](docs/DECISIONS.md), [**docs/ORIGINAL_BRIEF.md**](docs/ORIGINAL_BRIEF.md) — Project history and original brief.
