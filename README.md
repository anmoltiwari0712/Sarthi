# SARTHI

**SARTHI** is a voice-first Android accessibility guide built for older adults and first-time smartphone users. Instead of tapping or automating actions behind the scenes, SARTHI speaks one calm instruction at a time in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, draws a glowing ring around the exact control to tap next, and recovers gracefully when the user taps the wrong app, submenu, or button.

> **Evaluating the prototype?** Start with the step-by-step [**Judge Quick-Start Guide**](Readme/README_JUDGE.md) (fresh-laptop setup, Option 1: Build from Source, Option 2: Pre-Built APK, and screenshots) or view the [**Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf).

---

## Quick Navigation & FAQ

| Looking for... | Go to |
| :--- | :--- |
| **How do I run SARTHI from scratch (or with the pre-built APK)?** | [**Judge Quick-Start Guide**](Readme/README_JUDGE.md) |
| **Where is the Pitch Deck?** | [**SARTHI Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf) |
| **Is there an interactive web app at `localhost:8080`?** | **Yes** — opening `http://localhost:8080/` launches the **Interactive SARTHI Web App** ([`console/`](console/)) with primary voice input powered by the live Docker Brain (Whisper STT + Edge-TTS/Piper + `VoiceSimilarityMatrix` + Font Size walkthrough), plus live pairing for the **Android app** (`in.sarthi.guide`). |
| **Do I need any API keys?** | **No.** `docker compose up -d --build` runs Whisper ASR + Edge-TTS/Piper locally with zero keys. *(Optional host Ollama can be enabled via `SARTHI_OLLAMA_MODEL`.)* |
| **How do VAD, `whisper-server`, Edge-TTS/Piper, and `VoiceSimilarityMatrix` work?** | [**Developer Onboarding & Technical Guide**](Readme/README_DEVELOPER.md) |
| **Where is each file in Android, Server, and Console?** | [**Codebase Summary**](Readme/CODEBASE_SUMMARY.md) |
| **Where are the system architecture, SRS, and SDLC diagrams?** | [**Architecture & Design**](Readme/02_ARCHITECTURE_AND_DESIGN.md) · [**SDLC Diagrams**](Readme/03_SDLC_DIAGRAMS.md) · [**Requirements (SRS)**](Readme/01_REQUIREMENTS_SRS.md) |
| **How is the Docker image built & configured?** | [**Deployment & Operations Runbook**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) |
| **What is planned for Round 3 (general tasks via local Ollama)?** | [**Round 3 Implementation Plan**](Readme/round3_implementation.md) |
| **Where are milestone progress, decisions, and test evidence?** | [**Project Handoff**](HANDOFF.md) · [**Milestone Tracker**](docs/PROGRESS.md) · [**Decisions**](docs/DECISIONS.md) · [**Evidence**](docs/evidence/) |
| **Using an AI assistant / LLM to scan this repo?** | [**`llms.txt`**](llms.txt) |

---

## How SARTHI Works

| Component | Location | Role |
| :--- | :--- | :--- |
| **Android App** (`in.sarthi.guide`) | [`android/`](android/) | Voice UI, 6-step voice onboarding, permissions gate, Android Accessibility service (`LiveGuide`), glowing ring overlay (`TrialOverlay`), offline-capable `VoiceSimilarityMatrix`, and deterministic `FontSizeGuide`. |
| **Local Brain Server** | [`server/`](server/) | Dockerized FastAPI backend on `127.0.0.1:8080` running persistent `whisper-server` daemons (`ggml-tiny.bin` for English, `ggml-small-q5_1.bin` for Hindi/Tamil), Edge-TTS neural voices with offline Piper ONNX fallback, and WebSocket planner/verifier (`/v1/session`). |
| **SARTHI Web App & Console** | [`console/`](console/) | Voice-first interactive SARTHI Phone Walkthrough (Font Size flow, wrong-turn recovery, `VoiceSimilarityMatrix`, English/Hindi/Tamil) + Android pairing status, served at `http://localhost:8080/`. |

---

## Quick Start

### 1. Start the Local Brain (Docker)

From the repository root with Docker Engine and Docker Compose installed (no API keys required):

```sh
docker compose up -d --build
```

Verify the Brain is healthy:

```sh
curl -fsS http://127.0.0.1:8080/healthz
# Expected: {"status":"ok"}
```

Open [http://localhost:8080/](http://localhost:8080/) in your browser to see **"Sarthi Brain is ready."**

> **Note:** The first `docker compose up -d --build` compiles `whisper.cpp` and downloads the Whisper and Piper speech models (~3–4 minutes). Subsequent starts take seconds.

*(Optional)* To enable local LLM planning for general screens with an existing host Ollama installation:

```sh
SARTHI_OLLAMA_URL=http://host.docker.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up -d --build
```
*(On Colima on macOS, use `http://host.lima.internal:11434`.)*

### 2. Connect & Launch the Android App

Requires **JDK 17+**, **Android SDK Platform 36**, **Build Tools 35.0.0** (`ANDROID_HOME`), and an **Android Emulator (API 36)** or USB-debugging phone:

```sh
# 1. Verify device visibility and forward port 8080 to the Docker Brain
adb devices
adb reverse tcp:8080 tcp:8080

# 2. Build and install the debug APK (or use the pre-built APK — see Readme/README_JUDGE.md)
cd android
./gradlew :app:installDebug

# 3. Launch SARTHI
adb shell am start -n in.sarthi.guide/.MainActivity
```

If using an Android Emulator, enable host microphone input in **Extended Controls (`...`) → Microphone → Virtual microphone uses host audio input**.

---

## End-to-End Prototype Flow

1. **Permissions Pop-Up:** Approve **Microphone access** and **Live guidance service** (Android Accessibility) when prompted.
2. **6-Step Voice Onboarding:** Choose your language by voice (**"English"**, **"Hindi"**, or **"Tamil"**), then speak or skip your name and age.
3. **Try Out Voice Guide:** On the Home screen, tap **"Try Out Voice Guide"**. SARTHI minimizes to the Android Home screen and opens a floating prompt.
4. **Speak Your Goal:**
   - **English:** *"I want to increase the font size"*
   - **Hindi / Hinglish:** *"मुझे अपनी font size बढ़ाना है"* (or *"अक्षर बड़े करने हैं"*)
5. **Follow Live Guidance & Recovery:** Follow the glowing green ring through **App Drawer → Settings → Display → Display size and text → `+` (Font size)**. If you tap the wrong app, wrong submenu, or `-` (Make smaller), SARTHI catches it and guides you back. Once font size increases, confirm with **"yes"** / **"हाँ"** or ask for **"no"** / **"keep guiding"** to make it larger.

---

## Verification Checks

Run the repository checks from the project root:

```sh
python3 scripts/check_env_example.py
python3 scripts/check_no_routes.py
bash scripts/smoke_compose.sh
(cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug)
```

---

## All Documentation

### `Readme/` — Core & Judge Docs
- [**SARTHI_Pitch_Deck.pdf**](Readme/SARTHI_Pitch_Deck.pdf) — Pitch deck (problem, demo, architecture, market, roadmap).
- [**README_JUDGE.md**](Readme/README_JUDGE.md) — Step-by-step judge setup (Source & Pre-Built APK), screenshots, and troubleshooting.
- [**README_DEVELOPER.md**](Readme/README_DEVELOPER.md) — Deep technical walkthrough (ASR/TTS, VAD, `VoiceSimilarityMatrix`, Accessibility loop).
- [**CODEBASE_SUMMARY.md**](Readme/CODEBASE_SUMMARY.md) — File-by-file module map.
- [**01_REQUIREMENTS_SRS.md**](Readme/01_REQUIREMENTS_SRS.md) — Software Requirements Specification.
- [**02_ARCHITECTURE_AND_DESIGN.md**](Readme/02_ARCHITECTURE_AND_DESIGN.md) — System architecture and design.
- [**03_SDLC_DIAGRAMS.md**](Readme/03_SDLC_DIAGRAMS.md) — Sequence and component diagrams.
- [**05_DEPLOYMENT_AND_OPERATIONS.md**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) — Docker pipeline and operations runbook.
- [**round3_implementation.md**](Readme/round3_implementation.md) — Round 3 general-task Ollama plan.

### Root & `docs/` — History & Agent Index
- [**`llms.txt`**](llms.txt) — LLM/agent-friendly repository index.
- [**HANDOFF.md**](HANDOFF.md) — Current checkpoint summary and quick launch.
- [**docs/PROGRESS.md**](docs/PROGRESS.md) & [**docs/evidence/**](docs/evidence/) — Milestone tracker and test evidence.
- [**docs/ARCHITECTURE.md**](docs/ARCHITECTURE.md), [**docs/BUILD_PLAN.md**](docs/BUILD_PLAN.md), [**docs/DECISIONS.md**](docs/DECISIONS.md), [**docs/ORIGINAL_BRIEF.md**](docs/ORIGINAL_BRIEF.md) — Project history and original brief.
