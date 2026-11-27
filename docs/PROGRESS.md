# SARTHI milestone tracker

Last updated November 28, 2026 IST. M0 is running and awaiting owner review. See the [current handoff](../HANDOFF.md) for the next action and the [build plan](BUILD_PLAN.md) for individual tasks.

| ID | Milestone | Status | Evidence, preview and owner decision |
|---|---|---|---|
| M0 | Foundations and first UI | AWAITING REVIEW | Implementation `32d72fd`. Console and Android home launched. Owner review pending. |
| M1 | Device and provider spikes | TODO | — |
| M2 | Brain core, protocol and Console Try-it | TODO | — |
| M3 | Android closed loop | TODO | — |
| M4 | Recovery, choices and limits | TODO | — |
| M5 | Languages and product UI | TODO | — |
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

## Submission evidence

| Check | Current state | Evidence to record |
|---|---|---|
| Exact challenge, rubric, eligibility and portal cutoff | Unverified | Dashboard wording/date and eligibility confirmation where needed |
| Public source and clean Compose start | Pending | Public URL, commit and anonymous clone result |
| Android release | Pending | APK link, corresponding commit and install result |
| Demo video | Pending | Public URL, runtime and logged-out playback result |
| Pitch PDF | Pending | File or dashboard link and second-device open result |
| Final portal verification | Pending | Eligible entrant's receipt or returned-draft reason |
