# SARTHI

A voice-first Android guide for people learning to use their phones. SARTHI is being built one reviewable milestone at a time. The local Brain selects one action from the controls on a supplied screen. The web Console lets you try your own goals against recorded Android screens. The M1 Android debug build adds an opt-in trial on real Settings and Clock screens.

## Open the Console

From the project root with Docker Engine and Compose available:

```sh
docker compose up
```

Open [the local Console](http://localhost:8080). Select **Try now** to practise increasing the font size on a simulated Android phone. The browser chooses the steps and uses the existing speech endpoints for narration and optional spoken confirmation. Select **Test the Brain** to explore the planner. Choose a recorded screen, type a goal and select **Find my next step**. Try tapping the suggested control, then repeat with a different control to see the verifier’s response. **Recorded replay** shows three emulator taps. For voice, choose **Speak a goal**, allow microphone access, speak, then choose **Stop listening**. The Console transcribes your goal, requests the next step and plays it. **Hear instruction** replays it if the browser pauses playback.

The default planner uses label matching and requires no credentials. To enable local AI with an existing Ollama installation, set the exact installed tag in `SARTHI_OLLAMA_MODEL` and a URL reachable from Docker in `SARTHI_OLLAMA_URL`. On the development Mac with Colima the tested command is:

```sh
SARTHI_OLLAMA_URL=http://host.lima.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up --build -d --wait
```

Docker Desktop defaults to `http://host.docker.internal:11434`. Select **Local AI** in the Console after **Brain online** shows the model is ready. Each instruction names the provider that actually produced it. A cloud API key by itself does not enable an adapter. Set `SARTHI_PORT` to change the Console port. Stop it with `docker compose down`.

The [interactive API reference](http://localhost:8080/docs) includes the stateless plan, choice and verify calls. For Android integration see the [session message flow](docs/ARCHITECTURE.md#running-m2-protocol). [M2 measurements and limitations](docs/evidence/m2/REPORT.md).

## Open the Android home

Use JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK. From the project root with one authorized emulator or device:

```sh
cd android
./gradlew :app:installDebug
adb shell am start -n in.sarthi.guide/.MainActivity
```

Use the language selector for English, Hindi or Tamil. Select **Preview a guidance step** to see the example target from the shared fixture. The home screen works independently of Docker.

### Use live Android guidance

Start the Brain as described above and connect your test phone or emulator to the same computer. Run `adb -s SERIAL reverse tcp:8080 tcp:8080`, replacing SERIAL with its entry in `adb devices`. Open SARTHI → **Set up live guidance**, read the disclosure and enable the Android accessibility service named **Live guidance**. Return to SARTHI. Choose **Speak a goal**, allow microphone access, speak, then tap **Tap to finish recording**. Check the recognized goal. You can edit it or record it again. **Start from Home** lets you choose an app. **Start in Settings** opens Android Settings. For general goals, Android shares the current redacted screen with the paired local Brain.

**Try the font-size demo.** Say or type “I want to increase the font size” and choose **Start in Settings**. Follow the ring to **Display → Display size and text**, then tap the plus beside **Font size**. SARTHI checks the system font scale and asks whether the text is comfortable. After SARTHI asks if the text is comfortable, say **no** or **keep guiding** for another increase. Say **yes** to finish. To try recovery, open Sound on the way and say **Text settings**, or tap the circle and choose it. This specific workflow runs on Android, so the Console’s paired-session counter does not increase. The local Brain still provides speech services. [Recording and recovery checks](docs/evidence/m5/FONT_SIZE.md).

SARTHI speaks one instruction at a time. The small microphone circle turns light green when it is listening. Speak after the instruction ends. Say **Repeat**, **Slower**, or **Stop**. When asked to choose, say the option name or number. Tap the circle to see the instruction and touch controls. The ring points at a control. Tap it yourself, then wait for the caption to update. **Back** explains the system Back gesture. **Done** asks you to confirm completion. **Stop** closes the session. For general guidance, Android requests the configured Ollama planner, and the Brain uses its limited matcher if the model is unavailable. Reconnection starts a fresh session with the current goal and screen. See the [M3 test record](docs/evidence/m3/REPORT.md).

The first Docker build downloads Whisper tiny for English, quantized multilingual Whisper small for Hindi and Tamil, and three pinned Piper neural voices for English, Hindi and Tamil. Once built, the Brain transcribes recordings locally and can synthesize instructions without keys or an internet connection. Android and the Console play the Brain’s spoken instruction. Android can fall back to a matching installed offline voice. For an emulator, enable **Extended controls → Microphone → Virtual microphone uses host audio input** and allow the emulator microphone access in macOS if prompted. In **System Settings → Sound → Input**, select the microphone you intend to speak into. Bluetooth earbuds can become the Mac’s default input. The in-app level meter should move as you speak. If it stays flat, also check **Privacy & Security → Microphone** for the app that launched the emulator. Tap **Speak a goal** to record the initial request for up to 20 seconds. During guidance, Android keeps the microphone available between instructions. It detects speech locally and sends short replies to the paired Brain. Finishing or stopping the session releases the microphone.

### Try the M1 device trial

Use a test emulator. Open **Try a real screen**, read the disclosure and select **I agree**. Enable **Sarthi device trial** through Android Accessibility settings and return to the app. The optional microphone grant enables a session-scoped microphone test. **Check speech in three languages** reports installed support and attempts a stock phrase in each language.

Select **Start in Settings** or **Start in Clock**. **Next** cycles labelled controls visible now. Tap through the ring yourself or scroll the target away. **Mic** uses offline recognition when available, otherwise it checks a short burst of microphone samples. **Hear** reads the chosen label when the device has a matching local voice. **Save** explicitly writes a filtered fixture to the app's private no-backup folder. **Stop** closes the trial. A session also expires after five minutes; returning to the app lets you start again. The release variant excludes the trial service. Live voice requests microphone permission when you tap Speak or start guidance.

See the [device and planner measurements](docs/evidence/m1/REPORT.md).

## Verify the foundation

```sh
python3 scripts/check_env_example.py
bash scripts/smoke_compose.sh
(cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug)
```

The Compose smoke test runs from a checkout without `.env` and leaves the Console open for review. The Python service and Android tests consume the same sample turn. CI also runs a secret scan. The smoke check exercises the paired WebSocket. The development set can be rerun with `python3 scripts/eval_brain.py --mode keyless` or `--mode ollama`.

See the [handoff](HANDOFF.md), [decisions](docs/DECISIONS.md), [milestone tracker](docs/PROGRESS.md), and [planned judge experience](docs/JUDGE_WALKTHROUGH.md).
