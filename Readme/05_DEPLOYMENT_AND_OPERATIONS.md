# SARTHI — Deployment, Build Pipeline & Operations Runbook

---

## 1. Multi-Stage Docker Build Architecture ([`Dockerfile`](../Dockerfile))

`docker-compose.yml` builds a single self-contained container image (`sarthi-guide-brain`) across five stages:

| Stage | Base Image | Actions & Artifacts Produced |
| :--- | :--- | :--- |
| **`web`** | `node:22-alpine` | Copies `console/package*.json`, runs `npm ci`, compiles the **Part A Interactive Web App** (`SarthiPhoneApp.tsx`, `voice.ts`, `voiceSimilarityMatrix.ts`) via `npm run build` → `/build/dist/`. |
| **`speech`** | `debian:bookworm-slim` | Compiles **`whisper.cpp` v1.7.6** targets `whisper-cli` and `whisper-server` (no OpenMP, non-native portable flags); downloads `ggml-tiny.bin` (SHA-256 verified) to `/tiny.bin`. |
| **`voices`** | `speech` | Downloads three pinned female **Piper** neural ONNX voice models (`en-IN`: `en_US-hfc_female-medium`, `hi-IN`: `hi_IN-priyamvada-medium`, `ta-IN`: `ta_IN-roja-medium` + `.onnx.json` configs & model cards). |
| **`multilingual`** | `speech` | Downloads quantized multilingual **`ggml-small-q5_1.bin`** (SHA-256 verified) to `/small.bin`. |
| **Final Runtime** | `python:3.12-slim` | Installs `libgomp1` & `libstdc++6`, Python deps (`server/requirements.txt`), copies binaries (`whisper-cli`, `whisper-server`), Whisper models (`/opt/sarthi/`), Piper voices (`/opt/sarthi/voices/`), `server/`, `protocol/`, and `web` bundle (`public/`); runs as non-root user `guide`, exposes `8080`, starts `uvicorn server.main:app --host 0.0.0.0 --port 8080`. |

---

## 2. Runtime Environment Variables & Port Map

### Ports
| Port | Binding | Service |
| :--- | :--- | :--- |
| **`8080`** | Host `${SARTHI_PORT:-8080}` → Container `8080` | Interactive Web App (`/`) + FastAPI HTTP + WebSocket (`/v1/session`) |
| **`18081`** | Container loopback `127.0.0.1:18081` | Warm `whisper-server` daemon loaded with `/opt/sarthi/whisper.bin` (`ggml-tiny`) |
| **`18082`** | Container loopback `127.0.0.1:18082` | Warm `whisper-server` daemon loaded with `/opt/sarthi/whisper-small.bin` (`ggml-small-q5_1`) |

### Environment Variables (`docker-compose.yml`)
| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `SARTHI_PORT` | `8080` | Host loopback port mapped to container `8080`. |
| `SARTHI_TTS_MODE` | `auto` | `auto` tries Edge-TTS neural voices (`6.0 s` timeout) then falls back to Piper ONNX; set `piper` for strictly offline synthesis. |
| `SARTHI_OLLAMA_URL` | `http://host.docker.internal:11434` | Host URL for optional local Ollama planning. |
| `SARTHI_OLLAMA_MODEL` | *(empty)* | Exact Ollama model tag to enable AI mode (e.g., `llama3.2:latest`). |
| `SARTHI_LLM_API_KEY` | *(empty)* | Checked for placeholder warnings in `/v1/status`. |

---

## 3. Android Build & Device Provisioning Runbook

### Build & Deploy APK
```sh
export ANDROID_HOME=/Users/bilkulanmol/Library/Android/sdk
export PATH=$PATH:$ANDROID_HOME/platform-tools

cd android
./gradlew testDebugUnitTest lintDebug assembleDebug
adb reverse tcp:8080 tcp:8080
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Start Dedicated Voice Emulator (`Sarthi_Voice_API_36`)
```sh
$ANDROID_HOME/emulator/emulator -avd Sarthi_Voice_API_36 -allow-host-audio -no-snapshot-load &
adb wait-for-device
adb reverse tcp:8080 tcp:8080
adb shell settings put system font_scale 1.0
adb shell am start -n in.sarthi.guide/.MainActivity
```

*(Note: Running `adb install -r` while `LiveGuide` is bound can temporarily leave Accessibility in a stale/crashed state until re-toggled. In Settings → Accessibility → Live guidance, toggle Off/On—or via `adb`: set `accessibility_enabled 0`, `force-stop in.sarthi.guide`, then restore `enabled_accessibility_services` and `accessibility_enabled 1`.)*

---

## 4. CI / GitHub Actions Configuration
- Workflow file: [`.github/workflows/foundation.yml`](../.github/workflows/foundation.yml)
- Configured with `on: workflow_dispatch` (manual trigger only so pushes do not fire unsolicited workflow failure notifications while still allowing on-demand runs from GitHub Actions).

---

## 5. Runtime Observability & Troubleshooting

| Symptom | Where to Inspect | Resolution |
| :--- | :--- | :--- |
| **Voice fails / Brain unreachable on phone** | `curl http://127.0.0.1:8080/healthz` & `adb reverse --list` | Ensure `sarthi-guide-brain-1` is running and `adb reverse tcp:8080 tcp:8080` is active (re-run after USB unplug or emulator restart). |
| **Emulator mic records silence (`maxPeak < 550`)** | `adb logcat -s SarthiVoice` | Enable **Extended controls → Microphone → Virtual microphone uses host audio input**, verify macOS microphone permission & input device. |
| **No overlay ring on Android Settings** | `adb shell dumpsys accessibility \| grep -E "Bound\|Crashed"` | Ensure `in.sarthi.guide/in.sarthi.guide.LiveGuide` appears in `Bound services` and `Crashed services:{}` is empty. |
| **Inspect live voice transcripts on device** | `adb logcat -s SarthiLive` | Logs `voice_heard=<transcript> confirming=... awaitingGoal=...` on every recognized turn. |
| **Clean local brain check** | `docker logs sarthi-guide-brain-1 --tail 50` | Confirms `200 OK` on `/v1/voice/transcribe` and `/v1/voice/speak` requests. |
