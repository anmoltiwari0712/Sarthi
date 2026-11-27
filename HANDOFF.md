# SARTHI 2.0 · Start here

Updated November 28, 2026 · All milestone dates use India Standard Time.

## Current checkpoint

| Field | Current value |
|---|---|
| Work completed | M0 implemented from scratch. The Compose Brain serves a React Console, runtime status and shared example. A Kotlin Android app opens the localized home and displays the same example target. |
| Active milestone | **M0 · AWAITING REVIEW.** |
| Last working app / commit | `32d72fd` on local `main`. The following documentation checkpoint records the review. |
| Last verification | Clean local clone without keys started on macOS using a Linux ARM64 container. Four Python tests and two Android unit tests passed. SDK 36 APK built and launched. Android lint reported zero errors and eight warnings. Secret scan of the implementation commit found no leaks. Hosted CI and Linux x86-64 remain unverified. |
| Running preview | [Console](http://localhost:8080) and visible Android 16 emulator `emulator-5582`, activity `in.sarthi.guide/.MainActivity`. [Android screenshot](docs/evidence/m0/android-home.png). |
| Owner review | Review the two home screens, step through the Console sample, and try the Android language menu and example. Limit this checkpoint to the foundation. No external model, microphone or accessibility service is active. |
| Next action | Wait for the owner's M0 feedback. Apply any requested M0 changes. Once approved, mark M0 APPROVED and begin M1 with a consented, redacted screen-capture spike. |

**Relaunch.** From the repo root, run `docker compose up -d --build --wait` and open the Console link above. With the SDK configured and visible emulator running, rebuild with `(cd android && ./gradlew :app:assembleDebug)`, then `adb -s emulator-5582 install -r android/app/build/outputs/apk/debug/app-debug.apk` and `adb -s emulator-5582 shell am start -n in.sarthi.guide/.MainActivity`. Substitute the current emulator serial after a restart.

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
