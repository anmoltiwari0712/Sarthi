# SARTHI

A voice-first Android guide for people learning to use their phones. SARTHI is being built one reviewable milestone at a time. M0 provides the native home screen, a local Brain service and an interactive example of the proposed guidance protocol.

## Open the Console

From the project root with Docker Engine and Compose available:

```sh
docker compose up
```

Open [the local Console](http://localhost:8080). Select **Show the guidance**, **See the result**, then **Restart preview**. Select **Brain online** to inspect the actual configuration. This milestone uses a synthetic example. The model adapter, screen capture and live voice sessions are scheduled in later milestones.

No environment file or credentials are required. If port 8080 is occupied, set `SARTHI_PORT` to an available port and open that port. The local HTTP endpoints are `/healthz`, `/v1/status` and `/v1/examples/turn`. Stop the local service with `docker compose down`.

## Open the Android home

Use JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK. From the project root with one authorized emulator or device:

```sh
cd android
./gradlew :app:installDebug
adb shell am start -n in.sarthi.guide/.MainActivity
```

Use the language selector for English, Hindi or Tamil. Select **Preview a guidance step** to see the example target from the shared fixture. The home screen works independently of Docker at M0. No microphone or accessibility permission is requested by this build.

## Verify the foundation

```sh
python3 scripts/check_env_example.py
bash scripts/smoke_compose.sh
(cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug)
```

The Compose smoke test runs from a checkout without `.env` and leaves the Console open for review. The Python service and Android tests consume the same sample turn. CI also runs a secret scan. The protocol schemas are a foundation draft. Production session handling and full validation belong to M2.

See the [handoff](HANDOFF.md), [decisions](docs/DECISIONS.md), [milestone tracker](docs/PROGRESS.md), and [planned judge experience](docs/JUDGE_WALKTHROUGH.md).
