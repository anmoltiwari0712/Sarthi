# How SARTHI connects and how a judge will run it

This is the planned Round 2 experience. The build and release links are pending. The default entry point is a web app on the judge's computer. A separate Android install lets the judge use SARTHI over real phone apps.

## Where the Brain lives

“Brain” is our name for the server program. Docker starts a copy on whichever computer runs the project. On your Mac, `localhost` means your Mac. On a judge’s laptop, the same address means their laptop. **The judge runs their own copy. Your Mac can be switched off.** Buying a server or sharing your laptop’s network address is unnecessary for this submission design.

![Implemented connections between the browser, the Android app, Docker and the optional model](sarthi-connections.png)

The browser and APK are independent clients. Closing the browser leaves Android guidance available while Docker keeps running. The browser shows captured screens and the number of paired planning sessions. Live phone mirroring is a future feature.

## Follow three requests through the diagram

| A person does this | Calls made by the client | What happens next |
|---|---|---|
| Opens the website and tries “Open Timer” on a captured Clock screen | Browser gets the Console from `/`, examples from `/v1/demo` and provider status from `/v1/status`. Try-it posts the goal and captured controls to `/v1/plan`. | The Brain returns a suggested step and its source. A choice uses `/v1/choice`. A simulated tap uses `/v1/verify` with the resulting observation. Getting to the captured Timer tab demonstrates navigation. Starting a real countdown requires the Android device. |
| Asks for general guidance on an actual phone screen | Android fetches a pairing code at `/v1/pairing`, opens `/v1/session` and sends the code. This WebSocket keeps a two-way connection open. Android sends a turn containing the goal and privacy-filtered controls. | The Brain checks the screen, selects and validates a step, and sends it back. Android highlights and speaks it. The person taps. Android sends an observation, and the Brain checks the result before guiding again. A dropped connection starts a fresh session with the goal and current screen. |
| Says “I want to increase the font size” on Android | Android posts audio to `/v1/voice/transcribe`. The returned words activate the phone’s font-size guide. Android requests spoken instructions from `/v1/voice/speak`. | The phone chooses the control using the real Settings screen, measures the change in system font scale, asks about comfort, and handles a transcribed “yes” or “keep guiding”. Navigation uses local rules, so the Console’s paired-session count can stay at zero through a successful demo. |

**What calls AI?** Both clients can use the Brain’s Whisper speech recognition and Piper speech synthesis. For general planning, Android requests Local AI and the browser lets the judge select it. Only the Brain calls Ollama. It checks installed models at `/api/tags` and requests a decision at `/api/chat`. Keyless planning matches words to visible controls. It is the browser default and a fallback when the Brain cannot obtain a valid model answer. Entering a paid API key alone adds no cloud planner.

**What has been demonstrated?** The emulator font-size workflow reached a measured increase from 1.00 to 1.15. Other runs recovered from a wrong Settings page and a detour into Clock. With the USB connection interrupted, the font guide continued visually. Generated spoken replies continued and finished the task. The browser demonstrated wrong-turn recovery on captured Clock screens. The remaining release checks include a physical phone, a full human voice run and unfamiliar goals. [Android walkthrough](evidence/m5/FONT_SIZE.md) · [Recovery checks](evidence/m4/REPORT.md) · [Browser results](evidence/m2/REPORT.md).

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
3. Choose **Try now** for the scripted font-size walkthrough. Tap Display, Display size and text and the plus, then reply to the comfort question. To inspect planning, open **Test the Brain**. Choose **Recorded replay** to watch a recorded session, or **Try it** to give a goal using the microphone or text fallback on a recorded screen. Try-it sends the goal and visible controls to the local Brain via `POST /v1/plan`.
4. Check the visible provider status. With the default keyless configuration, replay works and Try-it uses limited local control matching. With **Local AI** selected, the Brain calls a configured Ollama model and validates its proposal. The browser shows the actual decision source. Replay works in both configurations.

## How judges can run AI

The tested adapter is Ollama using a locally installed model. See the [README](../README.md#open-the-console) for the Docker command and tested tag. The judge needs Docker for replay and keyless matching. For AI they also need a running, reachable Ollama service and the configured model downloaded. Their browser connects only to their local Brain for planning. Speak a goal and finish recording. Both clients send a short audio turn to the local Brain at `POST /v1/voice/transcribe`. The Console plays its instruction from `POST /v1/voice/speak`. The Docker image includes the speech model and synthesizer.

A team-hosted Brain is a future deployment option. The current judge package runs locally. The Android APK is a separate deliverable. Its USB connection to the Brain is available for emulator review.

## Optional real-phone review

On Android, `127.0.0.1` means the **phone itself**. The current APK expects port 8080 there. Android Debug Bridge (ADB) makes that address work by forwarding connections to the judge’s computer. On an emulator this bridge runs locally. On a physical phone it uses an authorized USB debugging connection. Installing the APK alone opens the app, but its Brain-backed speech and general planning require the connection.

1. Keep Compose running with the default port. Install Android platform tools and connect one emulator or USB-debugging-enabled phone. Accept the phone’s authorization prompt.
2. Run the commands below from the computer. Substitute the actual path to the APK downloaded from the planned release. With multiple devices, add `-s SERIAL` after `adb` for each device command.

```sh
adb devices
adb install -r path/to/sarthi.apk
adb reverse tcp:8080 tcp:8080
adb reverse --list
```

3. Open SARTHI, enable **Live guidance** under Android accessibility settings and allow the microphone. Speak the font-size goal and start in Settings. The person performs each tap. On the tested Mac emulator, launch with `-allow-host-audio` and enable host microphone input.
4. If speech fails, open `http://localhost:8080/healthz` on the laptop first. If healthy, check the device is authorized, the port mapping is listed, and the Android microphone meter moves. The health endpoint checks the Brain. The separate `/v1/status` endpoint reports Ollama readiness.

The first Docker build needs internet to fetch dependencies and speech models. Replay, keyless planning and bundled speech need no paid provider key. For Local AI, run Ollama separately, download the configured model and let the container reach its address. The tested tag is `llama3.2:latest`. The default Compose port is bound to the computer’s loopback interface. [Platform-specific model configuration](../README.md#open-the-console).

## What happens before and after submission

- **Round 2 timing.** The public schedule lists November 29, 2026 for submission and December 2 for the shortlist. The earlier team plan used November 30. Plan against November 29 and confirm the exact cutoff, requested fields and acceptance of the Docker Console in the signed-in dashboard. The deliverables above describe our proposed package. [Organizer schedule and FAQ](https://hackos.scaler.com/wispr/).
- **M5 review.** Finish a human spoken run on the review build and record which languages and devices were actually tested.
- **M6 evaluation.** Freeze a candidate revision. Have an independent tester supply unfamiliar tasks, record completed outcomes and failures, and repeat the recovery checks. Keep the rehearsed font-size case separate from that score.
- **M7 packaging.** Build the installable release APK from that revision, rehearse a fresh Compose checkout on another computer, and check the repository, video and pitch links from a judge’s perspective. Publication and submission are pending. The working repository is private.
- **Round 3 if shortlisted.** The organizer lists an in-person finale on December 13. Our proposed continuation is to test across phones and apps, strengthen planning across multiple steps and verify actual task outcomes. If judges or users need an untethered phone demo, deploy the Brain at an authenticated HTTPS address, support secure WebSockets and update the APK’s server configuration. That would replace USB forwarding with an internet connection. A public service and the finale’s exact deliverables are still future work. [Organizer schedule](https://hackos.scaler.com/wispr/).

## Release rehearsal

- [ ] From an anonymous checkout, launch Compose with no environment file, no phone and no provider credentials. Open the main screen, complete replay, and try local matching.
- [ ] With an authorized live configuration, try a new goal, verify an actual model response and confirm the interface identifies live mode. Remove the test credentials from the reviewer environment afterward.
- [ ] Install the exact release APK and verify its documented connection to the Brain. Record separately whether the test used a phone or emulator.
- [ ] Verify the public video and PDF, and confirm the dashboard accepts the chosen submission fields and Compose main screen.
