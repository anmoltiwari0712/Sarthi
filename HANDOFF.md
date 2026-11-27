# SARTHI 2.0 · Start here

Updated November 28, 2026 · All milestone dates use India Standard Time.

## Current checkpoint

| Field | Current value |
|---|---|
| Work completed | M0 approved. M1 emulator trial, two real redacted screen fixtures, speech checks and local planner comparison are implemented. |
| Active milestone | **M1 · AWAITING REVIEW.** |
| Tested implementation | `86ac423`. The subsequent docs commit records the review state. |
| Last verification | Debug and release APKs built. Four Android unit tests, four Brain tests and schema validation for both exported screens passed. Android lint reported zero errors and seven warnings. |
| Review preview | Visible Android 16 emulator `emulator-5582` with the trial over Settings. The panel expires in five minutes or closes on Stop or leaving the chosen app. The [Console](http://localhost:8080) still shows the M0 sample. |
| Key evidence | [M1 report](docs/evidence/m1/REPORT.md). The overlay passed test touches in Settings and Clock and cleared a scrolled-away target. Mic access succeeded. No installed offline recognition match for the three tested languages. English TTS completed on the Google Play image. The local planner chose the expected control on 2/6 development prompts despite 6/6 valid IDs. |
| Scope and limits | The trial is debug-only, local and explicitly started. The Android trial target cycles via Next. The local model was tested separately on exported fixtures. No connected live guidance or physical-phone acceptance is claimed. |
| Next action | Wait for the owner’s M1 review. After approval, start M2 by implementing the shared planner/validator/verifier and versioned service entry points. Keep the default keyless. Treat the tested local model as an optional development provider. |

**Resume the visible trial.** On the emulator open SARTHI → Try a real screen → I agree → Start in Settings (or Clock). Enable the specifically named Sarthi device trial service if required. Mic permission is optional. The panel offers Next, Mic, Hear, Save and Stop. If Android resumes a previous Settings subpage outside the supported package, use Back to reach Settings home and restart the trial. The README includes build instructions. Use `adb -s emulator-5582 shell am start -n in.sarthi.guide/.MainActivity` if the app is not visible. The temporary Google Play emulator used only for speech testing was closed.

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

At every milestone end, launch the changed surface and leave it open, record exactly what the owner can try and how to relaunch it, set the tracker to **AWAITING REVIEW**, and stop. Save the owner's decision in the tracker before starting another milestone. A passed build and an approved review are separate facts.
