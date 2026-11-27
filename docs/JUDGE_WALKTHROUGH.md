# How a judge will run SARTHI

This is the planned Round 2 experience. The build and release links are pending. The default entry point is a web app on the judge's computer. A separate Android install lets the judge use SARTHI over real phone apps.

## What the submission includes

| Item | What the judge gets |
|---|---|
| Public GitHub repository | Source for Android, the Brain and the web Console, plus the Docker recipe, placeholder configuration, recorded demo screens, and README. The README will identify the tested release and give the commands below. |
| Android APK attached to the release | An installable copy of the phone app from the same revision. The judge can skip this for the browser review. |
| Public YouTube video | An under-three-minute recording showing the tested product, the user's own taps, a wrong turn and recovery. Label footage and provider mode as recorded. |
| Pitch PDF | The problem, who it serves, how the product works, measured results, dependencies, costs, fallbacks and launch plan. |

## First five minutes on the judge's computer

1. Clone the submission repo. With Docker running, open a terminal in the repo and run `docker compose up`.
2. Open `http://localhost:8080` in a browser. Docker runs the Brain and serves the Console files. The browser displays the Console. The phone and an Android emulator are both optional for this review.
3. Choose **Replay** to watch a recorded session, or **Try it** to give a goal using the microphone or text fallback on a recorded screen. Try-it sends the goal and visible controls to the local Brain via `POST /v1/plan`.
4. Check the visible provider status. With the default keyless configuration, replay works and Try-it uses limited local control matching. With live mode enabled, the Brain calls the configured external model over the internet, checks its proposed step against the current controls, and returns one instruction to the browser. Replay plays its recording in either configuration.

## How live AI becomes available

The team builds the goal handling, model adapter, validation and recovery logic. To enable the external model on a local copy, a reviewer with provider access can copy `.env.example` to `.env`, choose the supported live provider and model, supply their own valid key, and recreate the Brain service with `docker compose up -d --force-recreate`. The release README must name the actual supported provider, exact variable names and tested model after the M1 provider decision. Check status and run one real test goal. An enabled account, internet connection and available provider quota are needed. Provider keys belong only on the server.

A team-hosted Brain could supply live access to judges without requiring them to configure a key. This is an optional deployment decision with a separate hosting and API budget. The Round 2 baseline is local Docker. Use the video to show a tested live-model run and label it accurately. Do not promise a hosted URL unless it is deployed and checked.

## Optional real-phone review

Keep the Brain running on the computer. Install the release APK on an Android phone and follow the README's consent and permission setup. For the planned USB demo, authorize the test phone, run `adb reverse tcp:8080 tcp:8080`, and pair SARTHI with the local Brain. A compatible demo APK and this transport must be verified together before release.

The Android app sends the spoken goal and a privacy-filtered description of the **actual** screen to the Brain over `/v1/session`. When a live decision is needed, the Brain calls the model. The model proposes a control and expected change. The Brain validates the proposal and the app points and speaks. The person taps and the phone reports what changed. The same provider configuration governs live AI for both clients. The default keyless Android path offers device speech, practice, and clear live-provider status.

## Release rehearsal

- [ ] From an anonymous checkout, launch Compose with no environment file, no phone and no provider credentials. Open the main screen, complete replay, and try local matching.
- [ ] With an authorized live configuration, try a new goal, verify an actual model response and confirm the interface identifies live mode. Remove the test credentials from the reviewer environment afterward.
- [ ] Install the exact release APK and verify its documented connection to the Brain. Record separately whether the test used a phone or emulator.
- [ ] Verify the public video and PDF, and confirm the dashboard accepts the chosen submission fields and Compose main screen.
