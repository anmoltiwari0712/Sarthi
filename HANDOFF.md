# SARTHI 2.0 · Project Handoff

Updated November 29, 2026 · All milestone dates use India Standard Time.

## Current State

| Field | Current value |
| :--- | :--- |
| **Repository** | `anmoltiwari0712/Sarthi2.0` (`main` branch) |
| **Working Prototype** | Voice-first Android accessibility guide in **English**, **Hindi**, and **Tamil**, paired with the Dockerized Brain (`127.0.0.1:8080`). |
| **Judge Guide** | [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md) — fresh-laptop setup (Source & Pre-Built APK), screenshots, and troubleshooting. |
| **Pitch Deck** | [`Readme/SARTHI_Pitch_Deck.pdf`](Readme/SARTHI_Pitch_Deck.pdf) — Product & technical pitch deck. |
| **Technical Docs** | [`Readme/README_DEVELOPER.md`](Readme/README_DEVELOPER.md), [`Readme/CODEBASE_SUMMARY.md`](Readme/CODEBASE_SUMMARY.md), [`Readme/02_ARCHITECTURE_AND_DESIGN.md`](Readme/02_ARCHITECTURE_AND_DESIGN.md). |
| **Milestone History** | [`docs/PROGRESS.md`](docs/PROGRESS.md) and [`docs/evidence/`](docs/evidence/). |

## Quick Launch

1. **Start the Brain:**
   ```sh
   docker compose up -d --build
   ```
   Verify `http://localhost:8080/` shows **"Sarthi Brain is ready."**

2. **Bridge & Install Android:**
   ```sh
   adb reverse tcp:8080 tcp:8080
   (cd android && ./gradlew :app:installDebug)
   adb shell am start -n in.sarthi.guide/.MainActivity
   ```

3. **Try the Prototype:**
   - Grant **Microphone** and **Live guidance** (Accessibility) permissions.
   - Complete the 6-step voice onboarding (say **English**, **Hindi**, or **Tamil**).
   - Tap **Try Out Voice Guide** on the Home screen and say *"I want to increase the font size"* or *"मुझे अपनी font size बढ़ाना है"*.

## Read More

- [`README.md`](README.md) — Project overview and quick start.
- [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md) — Step-by-step judge evaluation guide with screenshots.
- [`Readme/SARTHI_Pitch_Deck.pdf`](Readme/SARTHI_Pitch_Deck.pdf) — SARTHI pitch deck.
- [`Readme/README_DEVELOPER.md`](Readme/README_DEVELOPER.md) — Deep dive into ASR/TTS, VAD, `VoiceSimilarityMatrix`, and Accessibility loop.
- [`docs/ORIGINAL_BRIEF.md`](docs/ORIGINAL_BRIEF.md) — Original hackathon specification.
