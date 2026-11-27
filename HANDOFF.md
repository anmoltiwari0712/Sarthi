# SARTHI 2.0 · Start here

Updated November 28, 2026 · All milestone dates use India Standard Time.

## Current checkpoint

| Field | Current value |
|---|---|
| Work completed | M0–M3 approved for the earlier walkthrough. M4 recovery and the reopened M3 voice fix are installed. |
| Active milestone | **M4 · AWAITING REVIEW.** Owner verified laptop microphone input and clear playback of the first English instruction. M5 has not started. |
| Tested implementation | Neural voice implementation `01697d6` and the [voice verification record](docs/evidence/m4/VOICE.md). Earlier M4 recovery baseline was `505bd28`. |
| Private remote | `origin` is the private GitHub repository `anmoltiwari0712/Sarthi2.0`. |
| Verification | Generated speech went through the Android microphone, produced a real Ollama step, played through the emulator speaker and played a follow-up after a tap. The browser also transcribed and played a response. Owner confirmed real laptop mic input and transcription on the updated build. Both Android builds, lint, Android unit tests, 23 Brain tests, socket smoke and three-language neural speech smoke passed. |
| Review preview | API 36 emulator `emulator-5582`, live guide launched for owner review. Host mic forwarding is enabled. Brain and Console run on localhost:8080. |
| Known limits | The owner confirmed the built-in laptop mic works. Owner heard the first English instruction clearly through the whole sentence. A Hindi synthesized sentence produced an inaccurate mixed-script transcript in the [Hindi spot check](docs/evidence/m4/VOICE.md#hindi-input-spot-check). Hindi recognition, Hindi/Tamil listening quality and physical-phone coverage remain open. Planner relevance still varies. |
| Next action | Continue M4 review with a spoken choice or a wrong turn, then try Repeat and Slower. Compare with the [actual choice audio](docs/evidence/m4/spoken-choice.wav). Record their feedback here before starting M5. |

**Relaunch Android.** Start the local Brain as below. Run `adb -s emulator-5582 reverse tcp:8080 tcp:8080` and `adb -s emulator-5582 shell am start -n in.sarthi.guide/.MainActivity`. Choose **Set up live guidance → Speak a goal**, finish recording and check the transcript. Choose **Start in Settings**, listen, tap the highlighted control, then try **Repeat**. The [README](README.md#use-live-android-guidance) covers microphone permissions and first-time setup.

**Relaunch M2.** From the repo root on this Colima Mac, run `SARTHI_OLLAMA_URL=http://host.lima.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up --build -d --wait` with the local Ollama service running. Open the Console and choose **Local AI**. For the default keyless experience, run plain `docker compose up --build -d --wait`. The [README](README.md) covers other Docker setups and the M1 Android trial.

## Read in this order

1. [Architecture](docs/ARCHITECTURE.md) explains what runs on Android, what the Brain decides, and how the Console uses the same engine.
2. [Milestones and submission checks](docs/BUILD_PLAN.md) gives tasks, dependencies, deadline cuts and what the owner should try at each launch.
3. [Progress tracker](docs/PROGRESS.md) records the status and evidence for each milestone.
   The [judge walkthrough](docs/JUDGE_WALKTHROUGH.md) explains the submission contents, default keyless Docker run, optional live AI setup and separate APK.
4. [Original brief](docs/ORIGINAL_BRIEF.md) preserves the full specification. Its 24-day calendar and proposed benchmark sizes are the full design targets. Use the November 28–30 schedule in the build plan for this release.

## Decisions to carry forward

- Build in this directory from scratch. The Android user speaks a goal and performs every action. The Brain selects one grounded next step and checks what happened afterward.
- Text size is a development and filming scenario. Keep demo scripts, app packages, expected labels and task sequences out of the planner. Reserve unseen tasks until the prompt is frozen.
- A physical phone will be available later. Stage on the emulator and qualify the same APK on the phone. Record device, input method, provider mode and language with every result.
- Use the pasted brief for planning. The authenticated problem wording, exact cutoff, judging rubric, and acceptance of the Console as the Compose main screen are unverified. Working deadline is November 30. Aim for a complete candidate on November 29. Provider access and spend are unconfirmed.
- Public event rules list entrants as 18+. Building the prototype can proceed. Obtain direct organizer confirmation of eligibility before any under-18 entrant enters or submits. [Organizer FAQ](https://hackos.scaler.com/wispr/)

## How to resume after an interruption

Open this file and the active row in the tracker. Once Git exists, run `git status --short --branch` and `git log -1 --oneline`. Inspect unfinished changes before editing. Reproduce the last recorded check. If the status is **AWAITING REVIEW**, relaunch the recorded build if needed and wait for the owner's decision. If it is **IN PROGRESS**, continue with the smallest unfinished task.

Update the checkpoint **when starting work, after each runnable slice, after a failed check, and before stopping**. Write the exact command, working directory, app URL or Android launch target, commit or uncommitted paths, actual result, and one next action. Record blockers with their reproduction steps. Store redacted evidence paths only. Keep credentials, raw screen content and private recordings out of the handoff.

At every milestone end, run the milestone checks, commit all in-scope implementation and evidence, push `main` to the private `origin`, and verify the local branch matches `origin/main`. Then launch the changed surface and leave it open, record exactly what the owner can try and how to relaunch it, set the tracker to **AWAITING REVIEW**, and stop. Save the owner's decision in the tracker before starting another milestone. A passed build, a pushed commit and an approved review are separate facts.
