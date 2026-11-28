# November 28–30 build and release plan

Use [the architecture](ARCHITECTURE.md) and keep the milestone numbers from the [original specification](ORIGINAL_BRIEF.md). The dates below are targets in IST, assuming prompt owner reviews. Plan to finish the rehearsal and submission by November 29, the public Round 2 submission date. The exact cutoff still needs dashboard confirmation. [Organizer schedule](https://hackos.scaler.com/wispr/).

## M0 · Runnable foundations and design direction · Nov 28

- [x] Initialize Git and the Android, Brain, Console and protocol directories. Add the first shared screen, step and observation examples. Record the architecture decisions in the repo.
- [x] Boot FastAPI, health, provider status and branded Console in Compose with no keys or environment file. Document variables in `.env.example`. Add clean-start, contract, Android build and secret checks.
- [x] Launch the Kotlin home screen and Console home with a common identity. Android centers “What would you like to do?”, a microphone action, language selection and a discoverable Stop control during sessions. Use a warm neutral background, dark text and one high-contrast accent for action and guidance. Bundle or use system font support for all three scripts.
- **Launch and stop:** Open the actual Console and emulator home screen. Check visual hierarchy on desktop and phone. Show actual provider status. The owner reviews the visual direction and the architecture before feature work.

## M1 · Retire device and provider risks · Nov 28

- [x] On a test emulator, inspect labelled and unlabelled controls across Settings and another app. Capture consented, redacted fixtures. Record model, OS and accessible coverage.
- [x] Draw a ring around a live target. Confirm a real finger tap reaches the underlying control, scroll moves or clears the ring, and the next settled screen is observed.
- [x] Test push-to-talk with another app foregrounded, then device speech output. Check available English, Hindi and Tamil voices. Probe an available planner with redacted fixtures and record valid target selections, errors and latency. Use the result to select a configurable default. Record a missing provider as an open dependency.
- **Trial evidence:** [M1 measurements](evidence/m1/REPORT.md). Tap-through passed with emulator-injected touches. A physical finger on a real phone and actual speech recognition accuracy remain open.
- **Launch and stop:** Open the spike on an emulator or connected device with a real external screen. Have the owner try speaking and tapping. Record independently what worked for the microphone, overlay and model.

## M2 · Build the Brain as a separately testable service · Nov 28

- [x] Implement the five stages in [Inside the Brain](ARCHITECTURE.md#inside-the-brain), the versioned session and single-step APIs, in-memory session expiry, model adapter, deterministic test provider and labelled keyless fallback.
- [x] Add a Console Try-it surface for arbitrary spoken goals, with transcript fallback. Display the actual selected element and verifier result. Expose provider mode and redacted trace replay.
- [x] Test invalid IDs, stale snapshots, incompatible actions, no keys, provider timeout, ambiguous goals and changed screens. Keep prompt examples disjoint from evaluation tasks. Add a check for demo routes in core code.
- **Review evidence:** [Development evaluation and browser checks](evidence/m2/REPORT.md). M2 awaits owner review.
- **Launch and stop:** Open Compose Try-it. The owner gives two different goals on one screen, then tries one goal on a different screen. Save the actual inputs, provider mode and outcomes. Mark live planner acceptance pending if only the fallback ran.

## M3 · Connect Android to the Brain · Nov 28–29

- [x] Implement localized disclosure and consent, active-session serialization, device-side redaction, paired USB transport and reconnect. Include a short on-device practice for first-time users.
- [x] Wire push-to-talk → transcript → Brain decision → current target ring → caption → speech → observation. Keep the microphone silent while SARTHI speaks. Implement local repeat, slower, guide back and stop, plus quiet waiting.
- [ ] Exercise the text-size goal from Home and an unrelated Settings screen. Save a redacted trace and usable footage. Stage on the emulator and repeat on the physical phone as soon as it becomes available.
- **Launch and stop:** Open Android and the Brain. The owner says the goal in their own words, taps the highlighted controls and confirms the result. Record the device, input method and any manual intervention.

Emulator review and its remaining physical-phone and speech checks are recorded in the [M3 report](evidence/m3/REPORT.md).

## M4 · Recovery, choices and honest limits · Nov 29

- [x] Handle an unexpected app, an unexpected page, a pending tap, a dialog and an unchanged screen. Build numbered choices, low-confidence clarification, loop breaking and user-confirmed completion.
- [x] Exercise a stale target, blank accessibility tree, lost connection and sensitive screen. Verify sensitive content never reaches the provider. Verify two reminders at most after 30 and 75 seconds. Save a redacted replay of a real recovery.
- **Launch and stop:** Let the owner deliberately open the wrong app and observe the response. Then show a choice and a safe synthetic sensitive-screen test. Collect the owner’s feedback on wording and pacing.

[M4 emulator recording and test scope](evidence/m4/REPORT.md).

## M5 · Language and product-quality UI · Nov 29

Review build launched November 28. [Measurements, screenshots and remaining human checks](evidence/m5/REPORT.md).

- [x] Repair and demonstrate the increase-font-size workflow from the Settings root. Verify the measured change, a wrong turn and disconnected guidance on the review emulator. [Device checks and demo recording](evidence/m5/FONT_SIZE.md).
- [ ] Complete human voice acceptance on the actual review setup. Owner confirmed that the laptop microphone drives the Android meter and their speech is transcribed. Owner heard the full first English instruction clearly. Human review of the follow-up remains. Evidence is in the [voice record](evidence/m4/VOICE.md). Have a person speak a new goal, check the recognized words, hear the Brain’s instruction, tap the highlighted control, and hear the follow-up or Repeat. Record device, language, speech engines and listener confirmation. Show actionable status when either engine is unavailable.

- [ ] Finish Android listening, thinking, guiding, waiting, recovering and completion states. Keep captions away from targets, 20sp or larger by default, and touch controls at least 48dp. Respect reduced motion. Check at 200% font size.
- [x] Finish responsive Console Try-it, replay, phone connection, provider status and results. Clearly distinguish the live phone, a replay and the keyless matcher. Review keyboard navigation, microphone-denied fallback and narrow layouts.
- [ ] Run English, Hindi and Tamil input, speech output, comprehension and local commands. Record what was understood, recognition errors and reviewer observations per language. Mark unavailable voices or missing native review explicitly.
- **Launch and stop:** Open both products. Switch languages, increase text size, repeat an instruction, and stop a session. Save screenshots in each script and fix clipping or inaccessible controls before approval.

## M6 · Independent evaluation and freeze · Nov 29

- [ ] Freeze prompt, configuration and candidate revision. A tester who did not tune the prompt supplies unseen safe tasks, including one in a different app, and an impossible or sensitive case. Open the sealed set only now. Run with hints off and, if enabled in the product, on.
- [ ] Record actual attempts, target accuracy, first-try validity, completion, recovery within two steps, false refusals, language results, latency and cost where usage is available. Link evidence. Distinguish device and emulator, typed and spoken, real model and fallback. Keep failures in the denominator.
- [ ] Run a clean Compose start without keys, APK install, accessibility permission revocation, missing-provider, disconnect and secret checks. Test a physical phone as soon as available. Qualify only the platforms tested.
- **Launch and stop:** Run the frozen build with a tester-chosen task. Open the evaluation results and show one failure alongside successes. Get the owner's decision on the release candidate.

## M7 · Submission package and rehearsal · Nov 29 public submission date

Use the [judge walkthrough](JUDGE_WALKTHROUGH.md) as the acceptance script for the release README. Check the default keyless browser run, configured live AI run and optional Android connection separately.

- [ ] **Portal:** Confirm exact challenge wording, eligibility, deadline/timezone, judging rubric, dashboard fields and whether the Console meets the main-screen requirement. Keep the draft accurate. Record which facts come from the dashboard.
- [ ] **Repository:** Prepare meaningful original source, build instructions, Dockerfile, Compose, complete placeholder-only `.env.example`, and release APK tied to the candidate commit. Verify the brief's approximate 300-line requirement. After authorized publication, test anonymous clone and keyless `docker compose up`.
- [ ] **Video:** Target 2:45. Show the spoken goal, human tap, wrong turn, recovery, confirmation, and Docker experience. Subtitle non-English speech. Verify public YouTube playback logged out and duration under 3:00.
- [ ] **Pitch PDF:** Cover problem and solution, users and market, dependencies and costs, fallbacks and launch strategy. Add observed results, limits and the Round 3 roadmap. Verify readability on another device.
- **Launch and stop:** Open the release build and judge Console from a fresh checkout. Rehearse from the README, open the exact APK, video and PDF, and record checks in the tracker. The eligible entrant handles the irreversible portal submission and records verification or a return to draft.

## Deadline cuts

At every review, compare remaining time to the next launch and release rehearsal. If time slips, move cloud TTS, screenshot fallback, live mirroring, a second rehearsed journey, extra provider comparisons and the second phone to Round 3, in that order as applicable. Keep the full benchmark sizes in the original brief as later targets. Publish the sample sizes actually achieved by the submission cutoff. Protect general planning, grounded validation, observed recovery, the language checks, the keyless judge experience and time to package the evidence.
