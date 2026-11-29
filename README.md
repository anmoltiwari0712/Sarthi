# SARTHI

**SARTHI** is a voice-first accessibility guide built for older adults and first-time smartphone users.

Instead of tapping or automating actions behind the scenes, SARTHI speaks one calm instruction at a time in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, draws a glowing ring around the exact control to tap next, and recovers gracefully when the user taps a wrong app, submenu, or button.

> **Start Evaluating:** Open [**`Readme/README_JUDGE.md`**](Readme/README_JUDGE.md) for the step-by-step Judge Guide (with screenshots), or view the [**Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf).

---

<br>

## Quick Navigation & FAQ

| Looking for... | Go to |
| :--- | :--- |
| **How do I test SARTHI right away (`docker compose up`)?** | [**Judge Guide — Part A: Interactive Web App (`:8080`)**](Readme/README_JUDGE.md#part-a--primary-evaluation-always-on-voice-web-app) |
| **How do I run the optional Native Android App?** | [**Judge Guide — Part B: Android App (Optional)**](Readme/README_JUDGE.md#part-b--bonus-prototype-native-android-app-optional--not-required) |
| **Where is the Pitch Deck?** | [**SARTHI Pitch Deck (PDF)**](Readme/SARTHI_Pitch_Deck.pdf) |
| **Do I need any API keys?** | **No.** `docker compose up -d --build` runs `whisper.cpp` ASR + Edge-TTS / female Piper ONNX voices locally with zero keys. |
| **How do Always-On VAD, `whisper-server`, Edge-TTS/Piper, and `VoiceSimilarityMatrix` work?** | [**Developer Onboarding & Technical Guide**](Readme/README_DEVELOPER.md) |
| **Where is every file in the codebase?** | [**Codebase Summary**](Readme/CODEBASE_SUMMARY.md) |
| **Where are Architecture, SRS, SDLC Diagrams, and Docker Operations?** | [**Architecture**](Readme/02_ARCHITECTURE_AND_DESIGN.md) · [**Diagrams**](Readme/03_SDLC_DIAGRAMS.md) · [**SRS**](Readme/01_REQUIREMENTS_SRS.md) · [**Operations**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) |
| **What is planned next (Round 3 Ollama expansion)?** | [**Round 3 Implementation Plan**](Readme/round3_implementation.md) |
| **Where are milestone history & test evidence?** | [**Project Handoff**](HANDOFF.md) · [**Progress**](docs/PROGRESS.md) · [**Decisions**](docs/DECISIONS.md) · [**Evidence**](docs/evidence/) |
| **Using an AI assistant / LLM to scan this repo?** | [**`llms.txt`**](llms.txt) |

---

<br>

## Part A — Primary Hackathon App: Always-On Voice Web App (`:8080`)

SARTHI ships as a single self-contained Docker Compose stack serving the interactive SARTHI Web App at **[http://localhost:8080/](http://localhost:8080/)**.

### Quick Start

```sh
docker compose up -d --build
```

Verify health and open **[http://localhost:8080/](http://localhost:8080/)**:

```sh
curl -fsS http://127.0.0.1:8080/healthz
# Expected: {"status":"ok"}
```

> **First build:** Takes ~3–4 minutes to compile `whisper.cpp`, bundle `console/`, and download Whisper + female Piper ONNX voices. Subsequent starts take 2–3 seconds.

<br>

### What Part A Includes

- **Always-On Hands-Free Microphone ([`console/src/voice.ts`](console/src/voice.ts)):** Acquires one continuous browser mic stream, pauses automatically while SARTHI speaks TTS, resumes right after audio ends, resamples to `16 kHz` mono PCM16, and uses screen-aware silence cutoffs (`1050 ms` for goals, `650 ms` for confirmations). No tap-to-speak button required.
- **Interactive Phone Walkthrough & Wrong-Turn Recovery ([`console/src/SarthiPhoneApp.tsx`](console/src/SarthiPhoneApp.tsx)):** Full **English**, **Hindi (हिन्दी)**, and **Tamil (தமிழ்)** guidance across Home → App Drawer → Settings → Display & touch → Display size and text → Comfort Confirmation. Every app icon (`8`) and Settings row (`6` + `4`) is clickable so wrong taps trigger real recovery.
- **Cross-Script Phonetic Rescue ([`console/src/voiceSimilarityMatrix.ts`](console/src/voiceSimilarityMatrix.ts)):** Rescues real Whisper quirks across Latin & Devanagari scripts (e.g., `"बज़े अपनी फाँई साईज बड़ाना है"` → font size increase, `"येज़"` → `yes`).
- **Local Speech Backend ([`server/`](server/)):** FastAPI container on `:8080` running persistent `whisper-server` daemons (`ggml-tiny.bin` on `:18081` for English; `ggml-small-q5_1.bin` on `:18082` for Hindi/Tamil with `audio_ctx >= 512`) and Edge-TTS + female Piper ONNX fallbacks (`en-IN`, `hi-IN-priyamvada`, `ta-IN`).

<br>

---

## Part B — Bonus Prototype: Native Android App *(Optional · Not Required)*

<details>
<summary><strong>Click to expand Native Android App Overview & Launch Commands (<code>in.sarthi.guide</code>)</strong></summary>

<br>

We also built a native **Kotlin + Jetpack Compose** Android prototype (`android/`) that overlays SARTHI's green ring and guidance card over real Android OS **Settings** using `AccessibilityService`.

- **Permissions & 6-Step Voice Onboarding (`MainActivity.kt`, `PermissionsGate.kt`, `OnboardingScreen.kt`, `OnboardingVoice.kt`):** Covers Microphone & Accessibility grants, then collects Language, Name, and Age hands-free.
- **Live OS Guidance (`LiveGuide.kt`, `TrialOverlay.kt`, `TrialScreen.kt`, `SessionMicrophone.kt`):** Reads the redacted Android Accessibility tree, draws pulsing `TYPE_ACCESSIBILITY_OVERLAY` bounds, handles wrong-app/wrong-submenu/`−` recovery, and measures actual `Settings.System.FONT_SCALE` increases (`1.00× → 1.15×+`).
- **Audio & Phonetic NLU (`BrainVoice.kt`, `SpeechTurnQueue.kt`, `VoiceSimilarityMatrix.kt`, `FontSizeGuide.kt`, `VoiceAnswer.kt`):** Connects to the same Docker Brain via `adb reverse tcp:8080 tcp:8080`.

```sh
adb devices
adb reverse tcp:8080 tcp:8080
(cd android && ./gradlew :app:installDebug)
adb shell am start -n in.sarthi.guide/.MainActivity
```

*(For pre-built APK installation without compiling, see [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md#option-b2--install-the-pre-built-apk-no-android-studio-build-needed).)*

</details>

<br>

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
- [**README_JUDGE.md**](Readme/README_JUDGE.md) — Step-by-step Judge Guide (Part A Web App primary + collapsible optional Part B Android App).
- [**README_DEVELOPER.md**](Readme/README_DEVELOPER.md) — Technical walkthrough of Part A (Web App + Brain) & optional Part B (Android).
- [**CODEBASE_SUMMARY.md**](Readme/CODEBASE_SUMMARY.md) — File-by-file module map.
- [**01_REQUIREMENTS_SRS.md**](Readme/01_REQUIREMENTS_SRS.md) — Software Requirements Specification.
- [**02_ARCHITECTURE_AND_DESIGN.md**](Readme/02_ARCHITECTURE_AND_DESIGN.md) — HLD & LLD architecture.
- [**03_SDLC_DIAGRAMS.md**](Readme/03_SDLC_DIAGRAMS.md) — System & voice flow diagrams.
- [**05_DEPLOYMENT_AND_OPERATIONS.md**](Readme/05_DEPLOYMENT_AND_OPERATIONS.md) — Docker pipeline and operations runbook.
- [**round3_implementation.md**](Readme/round3_implementation.md) — Round 3 general-task Ollama plan.

### Root & `docs/` — History & Agent Index
- [**`llms.txt`**](llms.txt) — LLM/agent-friendly repository index.
- [**HANDOFF.md**](HANDOFF.md) — Current checkpoint summary.
- [**docs/PROGRESS.md**](docs/PROGRESS.md) & [**docs/evidence/**](docs/evidence/) — Milestone tracker and test evidence.
- [**docs/ARCHITECTURE.md**](docs/ARCHITECTURE.md), [**docs/BUILD_PLAN.md**](docs/BUILD_PLAN.md), [**docs/DECISIONS.md**](docs/DECISIONS.md), [**docs/ORIGINAL_BRIEF.md**](docs/ORIGINAL_BRIEF.md) — Historical project records.
