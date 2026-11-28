# SARTHI 2.0 · Start here

Updated November 28, 2026 · All milestone dates use India Standard Time.

## Current checkpoint

For the implemented component layout, HTTP calls, socket messages, Ollama placement, and current limits, start with the [system design and call reference](docs/ARCHITECTURE.md).

Read the [SARTHI product guide](docs/SARTHI-product-guide.docx) for how the font guide, local AI planner and speech services fit together, the flows demonstrated to date, and the proposed path to unfamiliar tasks.

| Field | Current value |
|---|---|
| Work completed | M0–M4 approved to proceed. Owner requested the next milestone after reviewing M4. |
| Active milestone | **M5 · AWAITING REVIEW.** |
| Tested implementation | M5 includes hands-free replies and a compact microphone circle in the increase-font-size workflow. See the [demo recording and recovery checks](docs/evidence/m5/FONT_SIZE.md) and [language checks](docs/evidence/m5/REPORT.md). |
| Private remote | origin is the private GitHub repository anmoltiwari0712/Sarthi2.0. |
| Verification | Both APK variants, lint, Android unit tests, 23 Brain tests, paired socket and voice smoke passed. Console tested at 360px. |
| Review preview | API 36 emulator-5582, review font scale restored to 1.15, host microphone enabled. The local Console at http://localhost:8080 shows paired sessions under Brain online. Local AI is configured. |
| Known limits | Hindi and Tamil free-form transcription still changes words. Physical-phone coverage, native listening review and human follow-up confirmation remain open. The font-size demo has device-side rules and a measured completion check. General planner completion still varies. |
| Next action | Owner tries “I want to increase the font size” from Set up live guidance on the emulator, waits for the comfort question and answers “no” then, after another increase, “yes”. Collect human feedback on turn timing. M6 held-out evaluation begins after the review decision. |

**Browser font-size walkthrough.** Open the Console and select **Try now**. The scripted Settings screens, recovery and comfort check live in `console/src/FontSizeDemo.tsx`. Navigation works with buttons. Audio uses the existing speech endpoints. **Test the Brain** still opens the captured-screen planner and replay. Rebuild with `docker compose up --build -d --wait` to serve the updated Console on another machine.

**Relaunch Android.** Start the local Brain as below. Run `adb -s emulator-5582 reverse tcp:8080 tcp:8080` and `adb -s emulator-5582 shell am start -n in.sarthi.guide/.MainActivity`. Choose **Set up live guidance → Speak a goal**, finish recording and check the transcript. Choose **Start in Settings**, listen, tap the highlighted control, then say **Repeat** while the circle is light green. Tap the circle for the caption and controls. The [README](README.md#use-live-android-guidance) covers microphone permissions and first-time setup.

**Relaunch M2.** From the repo root on this Colima Mac, run `SARTHI_OLLAMA_URL=http://host.lima.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up --build -d --wait` with the local Ollama service running. Open the Console and choose **Local AI**. For the default keyless experience, run plain `docker compose up --build -d --wait`. The [README](README.md) covers other Docker setups and the M1 Android trial.

## Read in this order

1. [Architecture](docs/ARCHITECTURE.md) explains what runs on Android, what the Brain decides, and how the Console uses the same engine.
2. [Milestones and submission checks](docs/BUILD_PLAN.md) gives tasks, dependencies, deadline cuts and what the owner should try at each launch.
3. [Progress tracker](docs/PROGRESS.md) records the status and evidence for each milestone.
   The [judge walkthrough](docs/JUDGE_WALKTHROUGH.md) explains the submission contents, default keyless Docker run, optional live AI setup and separate APK.
4. [Original brief](docs/ORIGINAL_BRIEF.md) preserves the full specification. Its 24-day calendar and proposed benchmark sizes are the full design targets. Use the November 28–30 schedule in the build plan for this release.

## Decisions to carry forward

- Build in this directory from scratch. The Android user speaks a goal and performs every action. The Brain selects one grounded next step and checks what happened afterward.
- Text size is a known development and filming scenario. The Android client selects a bounded font-size capability for matching goals. It verifies Android's actual font scale. Exclude it from unseen-task evaluation. Keep demo scripts, app packages, expected labels and task sequences out of the planner. Reserve unseen tasks until the prompt is frozen.
- A physical phone will be available later. Stage on the emulator and qualify the same APK on the phone. Record device, input method, provider mode and language with every result.
- Use the pasted brief for planning. The authenticated problem wording, exact cutoff, judging rubric, and acceptance of the Console as the Compose main screen are unverified. The public organizer schedule lists November 29 for submission. Confirm the cutoff in the dashboard before relying on any November 30 buffer. [Organizer schedule](https://hackos.scaler.com/wispr/). Provider access and spend are unconfirmed.
- Public event rules list entrants as 18+. Building the prototype can proceed. Obtain direct organizer confirmation of eligibility before any under-18 entrant enters or submits. [Organizer FAQ](https://hackos.scaler.com/wispr/)

## How to resume after an interruption

Open this file and the active row in the tracker. Once Git exists, run `git status --short --branch` and `git log -1 --oneline`. Inspect unfinished changes before editing. Reproduce the last recorded check. If the status is **AWAITING REVIEW**, relaunch the recorded build if needed and wait for the owner's decision. If it is **IN PROGRESS**, continue with the smallest unfinished task.

Update the checkpoint **when starting work, after each runnable slice, after a failed check, and before stopping**. Write the exact command, working directory, app URL or Android launch target, commit or uncommitted paths, actual result, and one next action. Record blockers with their reproduction steps. Store redacted evidence paths only. Keep credentials, raw screen content and private recordings out of the handoff.

At every milestone end, run the milestone checks, commit all in-scope implementation and evidence, push `main` to the private `origin`, and verify the local branch matches `origin/main`. Then launch the changed surface and leave it open, record exactly what the owner can try and how to relaunch it, set the tracker to **AWAITING REVIEW**, and stop. Save the owner's decision in the tracker before starting another milestone. A passed build, a pushed commit and an approved review are separate facts.
