# SARTHI milestone tracker

Last updated November 28, 2026 IST. M1 approved. M2 approved. M3 approved. M4 approved to proceed. M5 awaiting review. See the [current handoff](../HANDOFF.md) for the next action and the [build plan](BUILD_PLAN.md) for individual tasks.

| ID | Milestone | Status | Evidence, preview and owner decision |
|---|---|---|---|
| M0 | Foundations and first UI | APPROVED | Implementation `32d72fd`. Owner approved November 28. |
| M1 | Device and provider spikes | APPROVED | Implementation `86ac423`. [Measurements and evidence](evidence/m1/REPORT.md). Owner approved. |
| M2 | Brain core, protocol and Console Try-it | APPROVED | Implementation `3396b9e`. [Development evaluation and review steps](evidence/m2/REPORT.md). |
| M3 | Android closed loop | APPROVED | Typed Android walkthrough approved. Voice loop repaired and verified with generated speech on November 28. Owner confirmed real microphone input and a clear first English instruction on build `01697d6`. [Emulator footage, trace and remaining device checks](evidence/m3/REPORT.md). |
| M4 | Recovery, choices and limits | APPROVED | Implementation `505bd28`. [Report and recovery replay](evidence/m4/REPORT.md). |
| M5 | Languages and product UI | AWAITING REVIEW | [M5 report and screenshots](evidence/m5/REPORT.md). [Font-size repair and demo](evidence/m5/FONT_SIZE.md). |
| M6 | Held-out evaluation and freeze | TODO | — |
| M7 | Submission package and rehearsal | TODO | — |

Use TODO, IN PROGRESS, BLOCKED, AWAITING REVIEW or APPROVED. Check tasks in the build plan as evidence is produced. Before stopping, add a dated entry below and update the root handoff. A new agent should be able to rerun the check without chat history.

## Review record

For each entry, record milestone and timestamp, commit or uncommitted paths, command and device/provider configuration, expected and observed result, evidence path, running preview and relaunch instructions, remaining issues, owner decision, and the exact next action. A failed or partial gate stays open.

### M0 · November 28, 2026, 00:39 IST

- **Implementation:** `32d72fd`. [README and relaunch commands](../README.md), [architecture decisions](DECISIONS.md), [Android home screenshot](evidence/m0/android-home.png).
- **Web:** The fresh clone's `bash scripts/smoke_compose.sh` passed without a key or environment file on macOS with Linux ARM64 Docker. Health, provider status, static page, fixture and four Python tests passed. Browser review exercised Show the guidance, See the result and Restart preview. Main review URL is [localhost:8080](http://localhost:8080).
- **Android:** JDK 17, API 36 emulator, debug APK. `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed. Two unit tests passed. Lint found zero errors and eight warnings. Verified installation and foreground launch on a visible emulator. Physical phone and spoken guidance remain future gates.
- **Other checks:** Environment coverage check passed. The build-tool dependency was updated after the initial npm audit finding. Final build audit reported zero findings. Gitleaks scanned the implementation commit and reported no leaks. A hosted CI run has not been performed.
- **Decision:** Awaiting owner review. Both surfaces present a synthetic protocol example. Next work starts only after owner feedback. Review instructions are in the [handoff](../HANDOFF.md).

### M1 · November 28, 2026 IST

- **Owner decision:** M0 approved. M1 is open for review. M2 has not started.
- **Preview:** API 36 visible emulator, debug app `in.sarthi.guide`. Open Try a real screen and start in Settings or Clock. The review panel times out after five minutes.
- **Measured:** Two external app fixtures, real underlying emulator click events and stale ring removal. Local microphone sampling succeeded. Stock English speech completed on the Google Play test image. The planner selected the expected control on two of six development cases. [Full report and reproducer](evidence/m1/REPORT.md).
- **Checks:** Debug/release builds, four Android tests, four Brain tests, environment coverage and schema checks for both fixtures passed. Lint completed with seven warnings and zero errors. Physical device, human speech quality ratings and a hosted CI run remain open.
- **Next action:** Collect the owner's feedback before selecting M2 provider defaults. The proposed provider decision is in the report.

### M2 · November 28, 2026 IST

- **Owner decision pending.** M1 approved before M2 began. M3 starts after this review.
- **Review build** `3396b9e`, local Docker and host Ollama. [Open the Console](http://localhost:8080). See the [M2 report](evidence/m2/REPORT.md) for exact prompts, observations, scores, missed goals, test commands and speech/device limits.
- **Next action** Review one correct tap and one wrong tap, then give the same goal again on the resulting screen. The [handoff](../HANDOFF.md) includes the launch command.

### Repository checkpoint · November 28, 2026 IST

- Created `anmoltiwari0712/Sarthi2.0` on GitHub with private visibility and pushed the full `main` history.
- GitHub reported `isPrivate: true`, the default branch is `main`, and the local branch tracks `origin/main`.
- Going forward, every milestone must be tested, committed and pushed before its owner-review handoff.

### M3 · November 28, 2026 IST

Owner approved M2. Implementation `54400aa` is awaiting review on emulator `emulator-5582`. The local Brain guided actual font-size changes, and the client paired again after a service restart. The test used typed input. Recordings, test limits and restart instructions are in the [M3 report](evidence/m3/REPORT.md) and [handoff](../HANDOFF.md). Await owner feedback before M4.

### M4 · November 28, 2026 IST

Owner approved M3. Android recovered from Clock and Sound detours and accepted a typed ordinal choice. The Console privacy example paused before contacting the model. The M4 report records measured results and remaining device and language checks. Await owner feedback before M5.

## Submission evidence

| Check | Current state | Evidence to record |
|---|---|---|
| Exact challenge, rubric, eligibility and portal cutoff | Unverified | Dashboard wording/date and eligibility confirmation where needed |
| Public source and clean Compose start | Pending | Public URL, commit and anonymous clone result |
| Android release | Pending | APK link, corresponding commit and install result |
| Demo video | Pending | Public URL, runtime and logged-out playback result |
| Pitch PDF | Pending | File or dashboard link and second-device open result |
| Final portal verification | Pending | Eligible entrant's receipt or returned-draft reason |

### M3 voice repair during M4 review · November 28, 2026 IST

Installed the repaired Android client on the visible API 36 emulator and launched the matching Docker Brain. Android and Chrome accepted a generated spoken goal and played the Brain’s response. Android also played the next instruction after a real Settings tap. See the [voice record](evidence/m4/VOICE.md) for reproduction, checks and remaining acceptance. M4 awaits the owner’s review.

### M4 owner voice feedback · November 28, 2026 IST

Replaced the original synthesizer with Piper in all three languages, separated spoken prompts from numbered captions and reduced restarts during layout changes. The owner selected the MacBook Air microphone, tested the visible API 36 emulator and confirmed live levels and transcription. The owner also confirmed clear playback through the whole first English instruction in Settings. The [test record and voice sample](evidence/m4/VOICE.md#owner-feedback-and-second-voice-build) include reproduction and remaining listening checks. M4 remains awaiting review.

### M5 · November 28, 2026 IST

Owner advanced from M4. Installed M5, launched Android and the Console and recorded the language and accessibility checks in the M5 report. Await human follow-up and multilingual review.


### M5 repair · November 28, 2026 IST

The owner reported that asking to increase font size led to a generic question at the Settings root. Reproduced on `dd73813`. The Android repair kept the goal through a wrong turn and a detour to Clock. Verified a change from 1.00 to 1.15 and confirmed completion on API 36. The demo also continued during a USB connection interruption. Debug and release assembly, Android unit tests and lint passed. The review emulator is back at 1.00 with SARTHI on its home screen. Awaiting the owner's hands-on and listening review before M6. [Walkthrough, evidence and outstanding checks](evidence/m5/FONT_SIZE.md).


### M5 repair · Hands-free Android replies · November 28, 2026 IST

The live overlay now opens as a microphone circle. Debug and release builds, Android unit tests and lint passed. On API 36 the local Brain transcribed synthetic replies delivered through the emulator microphone. “Keep guiding” resumed the font-size task. “Yes, finish” produced a spoken close and released capture. Verified the touch fallback on the actual Settings screen and restored the laptop microphone, direct Brain connection and 1.15 starting scale. Owner listening review remains open. [Steps and screenshot evidence](evidence/m5/FONT_SIZE.md#hands-free-review-on-api-36).
