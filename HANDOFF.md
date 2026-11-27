# SARTHI 2.0 · Start here

Updated November 28, 2026 · All milestone dates use India Standard Time.

## Current checkpoint

| Field | Current value |
|---|---|
| Work completed | Owner approved M0 and M1. M2 Brain, Console Try-it, recorded replay and session protocol are implemented. |
| Active milestone | **M2 · AWAITING REVIEW.** |
| Tested implementation | `3396b9e`. Evidence and reproducer in the [M2 report](docs/evidence/m2/REPORT.md). |
| Private remote | `origin` → `https://github.com/anmoltiwari0712/Sarthi2.0.git`. GitHub verified `PRIVATE`; `main` tracks `origin/main`. |
| Last verification | Eighteen service/contract tests, paired socket smoke, environment check, route check, local-model and keyless development runs, and browser review passed as described in the report. |
| Review preview | [Brain Console](http://localhost:8080) remains open with Clock, Local AI and a timer suggestion. Try tapping the highlighted control, or tap Stopwatch and replan. |
| Key evidence | 28/30 with local AI enabled, 24/30 keyless. All 28 non-policy AI requests returned validated model decisions. Two unrelated goals produced misleading suggestions. |
| Scope | The browser operates on reviewed Android captures. The M1 Android debug trial works independently. Android's live Brain connection is M3. |
| Next action | Wait for owner review. On approval start M3 with the consented Android session and local socket connection, then verify a complete real screen → instruction → human tap → fresh screen loop. |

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
