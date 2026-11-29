# SARTHI 2.0 · Project Handoff

Updated November 29, 2026 · All milestone dates use India Standard Time.

---

## Current State

| Field | Current value |
| :--- | :--- |
| **Repository** | `anmoltiwari0712/Sarthi2.0` (`main` branch) |
| **Part A — Web App *(Primary)*** | Always-on voice interactive SARTHI Web App (`console/`) served at `http://localhost:8080/` by Docker Compose (`whisper-server` + Edge-TTS / female Piper ONNX + `voiceSimilarityMatrix.ts`). |
| **Part B — Android App *(Optional Bonus)*** | Native Kotlin/Compose Accessibility prototype (`android/`, `in.sarthi.guide`) with 6-step voice onboarding, **Try Out Voice Guide**, `LiveGuide`, `TrialOverlay`, `VoiceSimilarityMatrix`, and real `FONT_SCALE` verification. |
| **Product Demo** | [**YouTube Video**](https://www.youtube.com/watch?v=V32LU13kSes) — End-to-end SARTHI product demo. |
| **Judge Guide** | [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md) — Clear Part A primary guide + collapsible optional Part B Android guide. |
| **Pitch Deck** | [`Readme/SARTHI_Pitch_Deck.pdf`](Readme/SARTHI_Pitch_Deck.pdf) |
| **Technical Docs** | [`Readme/README_DEVELOPER.md`](Readme/README_DEVELOPER.md), [`Readme/CODEBASE_SUMMARY.md`](Readme/CODEBASE_SUMMARY.md), [`Readme/02_ARCHITECTURE_AND_DESIGN.md`](Readme/02_ARCHITECTURE_AND_DESIGN.md). |
| **Milestone History** | [`docs/PROGRESS.md`](docs/PROGRESS.md) and [`docs/evidence/`](docs/evidence/). |

<br>

---

## Part A — Launch Web App (Primary Hackathon Flow)

```sh
docker compose up -d --build
```

Open **[http://localhost:8080/](http://localhost:8080/)**, tap **Try Out Voice Guide**, allow browser microphone access once, and speak *"I want to increase the font size"* or *"मुझे अपनी font size बढ़ाना है"*.

<br>

---

## Part B — Launch Native Android App *(Optional Bonus)*

<details>
<summary><strong>Click to expand Optional Android Launch Commands</strong></summary>

<br>

```sh
adb reverse tcp:8080 tcp:8080
(cd android && ./gradlew :app:installDebug)
adb shell am start -n in.sarthi.guide/.MainActivity
```

</details>

<br>

---

## Read More

- [`README.md`](README.md) — Project overview, FAQ, and full documentation index.
- [`Readme/README_JUDGE.md`](Readme/README_JUDGE.md) — Complete Judge Evaluation Guide.
- [`Readme/README_DEVELOPER.md`](Readme/README_DEVELOPER.md) — Technical deep dive for Web App, Brain, and Android.
- [`llms.txt`](llms.txt) — Structured repository index for AI coding agents.
