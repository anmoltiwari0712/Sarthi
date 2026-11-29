# SARTHI 2.0 · Project Handoff

Updated November 29, 2026 · All milestone dates use India Standard Time.

## Current State

| Field | Current value |
| :--- | :--- |
| **Repository** | `anmoltiwari0712/Sarthi2.0` (`main` branch) |
| **Part A — Web App** | Always-on voice-first interactive SARTHI Web App (`console/`) served at `http://localhost:8080/` by Docker Compose (`whisper-server` + Edge-TTS / female Piper ONNX + `voiceSimilarityMatrix.ts`). |
| **Part B — Android App** | Native Kotlin/Compose Accessibility app (`android/`, `in.sarthi.guide`) with 6-step voice onboarding, **Try Out Voice Guide**, `LiveGuide`, `TrialOverlay`, `VoiceSimilarityMatrix`, and real `FONT_SCALE` verification. |
| **Judge Guide** | [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md) — **Part A (Web App)** & **Part B (Android Source + Pre-Built APK)** with screenshots and troubleshooting. |
| **Pitch Deck** | [`Readme/SARTHI_Pitch_Deck.pdf`](Readme/SARTHI_Pitch_Deck.pdf) |
| **Technical Docs** | [`Readme/README_DEVELOPER.md`](Readme/README_DEVELOPER.md), [`Readme/CODEBASE_SUMMARY.md`](Readme/CODEBASE_SUMMARY.md), [`Readme/02_ARCHITECTURE_AND_DESIGN.md`](Readme/02_ARCHITECTURE_AND_DESIGN.md). |
| **Milestone History** | [`docs/PROGRESS.md`](docs/PROGRESS.md) and [`docs/evidence/`](docs/evidence/). |

## Quick Launch

### Part A — Web App (Docker, Zero Setup)
```sh
docker compose up -d --build
```
Open **[http://localhost:8080/](http://localhost:8080/)**, tap **Try Out Voice Guide**, allow microphone access, and speak *"I want to increase the font size"* or *"मुझे अपनी font size बढ़ाना है"*.

### Part B — Native Android App (Optional)
```sh
adb reverse tcp:8080 tcp:8080
(cd android && ./gradlew :app:installDebug)
adb shell am start -n in.sarthi.guide/.MainActivity
```

## Read More

- [`README.md`](README.md) — Project overview, FAQ, and full documentation index.
- [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md) — Complete Judge Guide (Part A Web App & Part B Android App).
- [`Readme/README_DEVELOPER.md`](Readme/README_DEVELOPER.md) — Deep dive into ASR/TTS, VAD, `VoiceSimilarityMatrix`, and Accessibility loop.
- [`llms.txt`](llms.txt) — Structured repository index for AI coding agents.
