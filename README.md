# SARTHI

A voice-first Android guide for people learning to use their phones. SARTHI is being built one reviewable milestone at a time. The local Brain and Console show a shared example turn. The M1 Android debug build adds an opt-in trial on real Settings and Clock screens.

## Open the Console

From the project root with Docker Engine and Compose available:

```sh
docker compose up
```

Open [the local Console](http://localhost:8080). Select **Show the guidance**, **See the result**, then **Restart preview**. Select **Brain online** to inspect the actual configuration. The Console uses a synthetic example. M1 device and model experiments run separately from the web app.

No environment file or credentials are required. If port 8080 is occupied, set `SARTHI_PORT` to an available port and open that port. The local HTTP endpoints are `/healthz`, `/v1/status` and `/v1/examples/turn`. Stop the local service with `docker compose down`.

## Open the Android home

Use JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK. From the project root with one authorized emulator or device:

```sh
cd android
./gradlew :app:installDebug
adb shell am start -n in.sarthi.guide/.MainActivity
```

Use the language selector for English, Hindi or Tamil. Select **Preview a guidance step** to see the example target from the shared fixture. The home screen works independently of Docker.

### Try the M1 device trial

Use a test emulator. Open **Try a real screen**, read the disclosure and select **I agree**. Enable **Sarthi device trial** through Android Accessibility settings and return to the app. The optional microphone grant enables a session-scoped microphone test. **Check speech in three languages** reports installed support and attempts a stock phrase in each language.

Select **Start in Settings** or **Start in Clock**. **Next** cycles labelled controls visible now. Tap through the ring yourself or scroll the target away. **Mic** uses offline recognition when available, otherwise it checks a short burst of microphone samples. **Hear** reads the chosen label when the device has a matching local voice. **Save** explicitly writes a filtered fixture to the app's private no-backup folder. **Stop** closes the trial. A session also expires after five minutes; returning to the app lets you start again. The release variant excludes the trial service and microphone permission.

See the [device and planner measurements](docs/evidence/m1/REPORT.md).

## Verify the foundation

```sh
python3 scripts/check_env_example.py
bash scripts/smoke_compose.sh
(cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug)
```

The Compose smoke test runs from a checkout without `.env` and leaves the Console open for review. The Python service and Android tests consume the same sample turn. CI also runs a secret scan. The protocol schemas are a foundation draft. Production session handling and full validation belong to M2.

See the [handoff](HANDOFF.md), [decisions](docs/DECISIONS.md), [milestone tracker](docs/PROGRESS.md), and [planned judge experience](docs/JUDGE_WALKTHROUGH.md).
