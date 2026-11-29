# SARTHI — Developer Onboarding & Deep Technical Guide

This README gives an engineer a complete technical walkthrough of **Sarthi2.0**: every repository module, runtime engine, speech/ML model, IPC mechanism, voice activity detector, phonetic similarity engine, Accessibility overlay loop, and developer workflow.

---

## 1. Big Picture: 3 Components, Module Placement & Communication

Before diving into individual files, here is the simplest mental model of how SARTHI is split across **three components** and which module runs inside each one:

```mermaid
flowchart LR
    subgraph Android["1. Android App (in.sarthi.guide)"]
        A1["Voice Detection (VAD)\nBrainVoice.Recording + SessionMicrophone"]
        A2["Word Similarity & Font Guide\nVoiceSimilarityMatrix + FontSizeGuide + VoiceAnswer"]
        A3["UI Screens & Overlay Ring\nMainActivity, HomePage, LiveGuide, TrialOverlay"]
    end

    subgraph Brain["2. Sarthi's Brain (Docker Container :8080)"]
        B1["FastAPI API + Status Console\nserver/main.py + public/"]
        B2["Speech Recognition (ASR)\nspeech.py -> whisper-server :18081 / :18082"]
        B3["Voice Output (TTS)\nEdge-TTS Neural + Piper ONNX + 256 WAV Cache"]
        B4["Session, Planner & Verifier\nsession.py, core/planner.py, core/verifier.py"]
    end

    subgraph Ollama["3. Ollama (Host Machine :11434 - Optional)"]
        O1["Local LLM (e.g. llama3.2)\nUsed only when SARTHI_OLLAMA_MODEL is set"]
    end

    Android <-->|"adb reverse (127.0.0.1:8080)\nHTTP PCM Audio & WAV Replies + WS /v1/session"| Brain
    Brain <-.->|"HTTP POST /api/chat & /api/tags\n(host.docker.internal:11434)"| Ollama
```

- **How Android talks to Sarthi's Brain:** USB/emulator port-forwarding (`adb reverse tcp:8080 tcp:8080`) maps device `127.0.0.1:8080` straight to Docker `127.0.0.1:8080`. Voice audio is uploaded as raw 16 kHz PCM (`POST /v1/voice/transcribe`), speech comes back as WAV (`POST /v1/voice/speak`), and general guidance sessions use WebSocket (`/v1/session`).
- **How Sarthi's Brain talks to Ollama:** Only if `SARTHI_OLLAMA_MODEL` is configured, `providers.py` calls Ollama on the host machine over HTTP (`SARTHI_OLLAMA_URL`, default `http://host.docker.internal:11434`). For the **Font Size** prototype, everything runs deterministically between Android and the Brain's Speech endpoints without needing Ollama.

---

## 2. Repository Structure & Technology Stack

| Layer | Directory / Files | Tech Stack & Versions |
| :--- | :--- | :--- |
| **Android App** | [`android/`](../android) | Kotlin, Jetpack Compose (`compose-bom:2025.10.01`, `material3`, `activity-compose:1.11.0`), Android SDK `compileSdk = 36`, `targetSdk = 36`, `minSdk = 30`, JVM Toolchain 17, `OkHttp 4.12.0`, `Gson 2.11.0`, `JUnit 4.13.2`. |
| **Local Brain Server** | [`server/`](../server) | Python 3.12 (`python:3.12-slim`), FastAPI `0.115.12`, Uvicorn `0.34.3`, Pydantic `2.11.7`, WebSockets `15.0.1`, JSONSchema `4.24.0`. |
| **Speech Engines (ASR & TTS)** | [`Dockerfile`](../Dockerfile), [`server/sarthi/speech.py`](../server/sarthi/speech.py) | **`whisper.cpp` v1.7.6** (`whisper-server` + `whisper-cli`) with `ggml-tiny.bin` (`en`) & quantized `ggml-small-q5_1.bin` (`hi`/`ta`); **`edge-tts 7.3.1`** (`miniaudio 1.73`) neural TTS + **`piper-tts 1.3.0`** offline ONNX neural fallback. |
| **Optional LLM Planner** | [`server/sarthi/providers.py`](../server/sarthi/providers.py) | Local **Ollama** (`/api/tags`, `/api/chat` JSON-schema constrained selection) configured only via server env vars `SARTHI_OLLAMA_MODEL` / `SARTHI_OLLAMA_URL`. |
| **Brain Status Console** | [`console/`](../console) | React `19.1.0`, TypeScript `5.8.3`, Vite `7.3.8`, compiled into `public/` inside the Docker image and mounted at `/` in FastAPI. |
| **Protocol Fixtures & Scripts** | [`protocol/`](../protocol), [`scripts/`](../scripts) | JSON schemas & fixtures (`sarthi.screen/v1`, `sarthi.step/v1`, `sarthi.observation/v1`), Brain eval script, Compose smoke test, and route/env checkers. |

---

## 2. Engines & Models: What Runs Where

### A. Speech Recognition (ASR) — `server/sarthi/speech.py`
Audio arrives at `POST /v1/voice/transcribe?language={en-IN|hi-IN|ta-IN}` as raw **mono 16 kHz 16-bit PCM** (`application/octet-stream`, max `MAX_BYTES = 16000 * 2 * 20` = 20 seconds, min `3200` bytes = 100 ms; silent buffers `< 100` peak amplitude return HTTP `422`).
- **Model Selection by Language (`recognize()`):**
  - `en-IN` → `/opt/sarthi/whisper.bin` (**`ggml-tiny.bin`**) — fast low-latency English decoding.
  - `hi-IN` & `ta-IN` → `/opt/sarthi/whisper-small.bin` (**`ggml-small-q5_1.bin`**) — quantized multilingual Small model chosen for accurate Hindi/Hinglish and Tamil recognition.
- **Persistent Server Daemons (`_ensure_whisper_server()`):**
  - Rather than spawning `whisper-cli` cold per request, `speech.py` keeps long-lived **`whisper-server`** child processes warm in RAM on loopback ports:
    - `127.0.0.1:18081` → `whisper.bin`
    - `127.0.0.1:18082` → `whisper-small.bin`
  - Invoked with `-t 2 -bo 1 -bs 1 -nf -nt` (2 threads, greedy best-of-1/beam-size-1, no temperature fallback, no timestamps) and dynamic `audio_ctx = min(1500, max(160, int((duration_s + 1.2) * 50)))` for minimal decode latency.
  - If `whisper-server` is unavailable, `recognize()` falls back automatically to **`whisper-cli`**.
  - Concurrency is bounded with `workers = asyncio.Semaphore(2)` and runs in `run_in_threadpool`.

### B. Text-to-Speech (TTS) — `server/sarthi/speech.py` + `BrainVoice.kt`
Audio synthesis is requested via `POST /v1/voice/speak` (`{"text": "...", "language": "en-IN|hi-IN|ta-IN", "slow": bool}`) and returns **WAV** (`audio/wav`, `Cache-Control: no-store`).
1. **Primary Neural Voice Engine (`edge-tts` + `miniaudio`):**
   - `en-IN` → `en-IN-NeerjaExpressiveNeural`
   - `hi-IN` → `hi-IN-SwaraNeural`
   - `ta-IN` → `ta-IN-PallaviNeural`
   - `rate` is `"-5%"` normally and `"-22%"` when `slow=True`. MP3 stream chunks are decoded in-memory via `miniaudio.decode` into **24 kHz mono PCM16 WAV** with a 6.0 s `asyncio.wait_for` timeout (`SARTHI_TTS_MODE=auto`).
2. **Offline Fallback Engine (`piper-tts` ONNX):**
   - Controlled by `SARTHI_TTS_MODE=piper` or triggered automatically when `edge-tts` fails/times out (e.g., offline environment).
   - Uses pinned pre-downloaded ONNX models in `/opt/sarthi/voices/`:
     - `en-IN.onnx` (`en_US-hfc_female-medium`)
     - `hi-IN.onnx` (`hi_IN-priyamvada-medium`)
     - `ta-IN.onnx` (`ta_IN-roja-medium`)
   - Serialized safely with `synthesis_lock` (`length_scale = 1.22` when `slow=True`), cached via `@lru_cache(maxsize=3)`.
3. **Multi-Layer Caching & Prewarming:**
   - **Server LRU cache (`_audio_cache`):** `OrderedDict` of up to **256** rendered WAV buffers keyed by `(text, language, slow, mode)`, populated eagerly at startup by `prewarm_voice()` in `server/main.py`'s `lifespan`.
   - **Android LRU cache (`SpokenReply.cache`):** `LruCache<Triple<String, String, Boolean>, ByteArray>(24)` + deduplicated `inflight` set (`SpokenReply.prefetch()`), played directly from memory using `MediaPlayer` + `MediaDataSource` with `AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY` and `CONTENT_TYPE_SPEECH`.
   - **Device Fallback:** If Brain HTTP `/v1/voice/speak` fails or times out on Android, `OnboardingVoiceController` / `LiveGuide` falls back to Android's on-device `android.speech.tts.TextToSpeech` (`speechRate = 0.72f` when slow).

### C. Hands-Free Voice Activity Detection (VAD) — `BrainVoice.kt` (`Recording`)
Because SARTHI keeps the microphone open automatically between prompts during onboarding and live guidance (`handsFree = true`):
1. `AudioRecord` captures **16 kHz mono PCM16** in 640-byte (20 ms) frames (`VOICE_RECOGNITION` audio source when hands-free, `MIC` otherwise).
2. Maintains an adaptive ambient noise baseline `noiseRms` (EMA clamped to `30.0..500.0`) and keeps a 10-frame (`200 ms`) `leadIn` ring buffer so the first syllable is never clipped.
3. Dynamic speech detection gates on both energy and peak:
   - `thresholdRms = maxOf(170.0, noiseRms * 2.2, speechRms * 0.18)`
   - `thresholdPeak = maxOf(550, (noiseRms * 4.0).toInt(), (speechPeak * 0.10).toInt())`
   - Requires `3` consecutive voiced frames (`voicedFrames >= 3`) to latch `hasSignal = true`.
4. After speech starts, tracks `quietBytes` during silence and stops cleanly once `quietBytes >= quietLimitBytes` (`12800` bytes = **400 ms** in live guidance/onboarding, `14400` bytes = 450 ms default) or max buffer `192000` bytes (~6 s hands-free / 20 s manual).
5. Trims trailing silence (`trimBytes`) down to `5120` bytes (160 ms padding), checks `if (handsFree && maxPeakSeen < 1400) return null` to drop quiet ambient clicks before calling Whisper, and POSTs PCM bytes to `/v1/voice/transcribe`.

### D. On-Device Phonetic NLU & Fallback Engine — `VoiceSimilarityMatrix.kt` + `FontSizeGuide.kt` + `VoiceAnswer.kt`
Whisper frequently produces Devanagari phonetic approximations for Hinglish/English words (e.g., `"HINTI"` / `"हिन्टी"` for Hindi, `"फार्ट साईस"` for `"font size"`, `"बदाना"` for `"बढ़ाना"`, `"हैं"`/`"हूँ"`/`"haa"` for `"हाँ"`).
- **Stage 1 (Exact & Regex):** `FontSizeGuide.matches()`, `VoiceAnswer.comfortAnswer()`, and `OnboardingVoice` parsers run fast exact/regex checks first (including conflict rejection like `smaller`, `color`, `volume`, `नहीं`, `छोटा`).
- **Stage 2 (Weighted Acoustic Edit-Distance Matrix):** `VoiceSimilarityMatrix` normalizes inputs (`NFKC`/lowercase, strips punctuation, removes Devanagari nukta `\u093C`, folds `ँ -> ं`, collapses Latin digraphs `ph->f`, `sh->s`, `th->t`, `dh->d`, `bh->b`, `kh->k`, `gh->g`, collapses repeated Latin chars) and scores 1–2 word candidate spans (`candidateSpans`) using **weighted Levenshtein distance**:
  - Same-group Latin (`{t,d,r}`, `{p,b,f,v,w}`, `{k,c,g,q}`, `{s,z}`, `{m,n}`, `{a,e,i,o,u,y}`) or Devanagari (`{त..ढ}`, `{प..व}`, `{क..घ}`, `{च..झ}`, `{स,श,ष}`, `{न,ण,म,ं}`, `{र,ल,व}`, `{ि,ी,इ,ई,े,ै}`, `{ु,ू,उ,ऊ,ो,ौ}`, `{अ,आ,ा,ॉ}`) substitution costs **`0.25`** instead of `1.0`.
  - Light vowel/matra insertion or deletion costs **`0.45`** instead of `1.0`.
  - Calibrated thresholds per domain: `languageMatrix = 0.74`, `intentMatrix = 0.78`, `ageWordsMatrix = 0.78`, `comfortMatrix = 0.76` (with `minChars = 2` so 2-char normalized tokens like `"haa" -> "ha"` work), `fontSubjects = 0.68`, `fontIncreases = 0.75`, `fontConflicts = 0.80`.

### E. Live Screen Guidance & Planning Engines
SARTHI uses two complementary guidance modes inside [`LiveGuide.kt`](../android/app/src/main/java/in/sarthi/guide/LiveGuide.kt) (`AccessibilityService`):
1. **Deterministic Font-Size State Machine (`FontSizeGuide.kt`):**
   - Triggers when `FontSizeGuide.matches(goal)` is true (either started from `HomePage` via `beginOpenEnded` → voice goal, or from `MicPage` via `begin`).
   - Polls `rootInActiveWindow` every `250 ms` via `readTrialScreen(root, live = true)` (`TrialScreen.kt`) and evaluates `FontSizeGuide.hint(app, fresh, launcherPackage, reachedSettings)`:
     - On Launcher without `Settings` icon → `font_swipe_apps`
     - On Launcher with `Settings` icon → highlights `Settings` icon (`font_tap_settings`)
     - Outside Launcher & Settings → wrong-app recovery (`font_wrong_app`)
     - Inside Settings with `fontSlider` → highlights `icon_end_frame` (`+` Make larger) inside slider Y-bounds (`font_increase`) or `font_limit` if max
     - Inside Settings with visible destination row (`Display size and text`, `Font size`, `Display & touch`, `Display`, `Accessibility`, including Hindi labels) → highlights row (`font_open`)
     - Inside Display submenu (detected by `Brightness`, `Lock screen`, `Screen timeout`, `Dark theme`, etc.) → `font_scroll_display`
     - Inside any *other* Settings submenu (`Navigate up` clickable icon present without Display labels) → highlights `Navigate up` (`font_wrong_submenu`)
     - Inside unscrolled Settings root (`Network & internet`, `Apps`, etc.) → `font_scroll_settings`
   - Real-time wrong-action handling in `LiveGuide`:
     - **Tapped `-` (Make smaller):** Detects `currentScale < lastFontScale` inside Settings and speaks/displays `font_tapped_smaller` while keeping the ring on `+`.
     - **Wrong control tapped on same screen:** `onAccessibilityEvent(TYPE_VIEW_CLICKED)` checks if clicked bounds intersect `currentTargetBox`; if disjoint and screen hasn't transitioned after `450 ms`, speaks `font_wrong_tap`.
     - **Completion & Comfort Check:** When `fontScale() > guide.baseline`, enters `confirming = true` (`font_success`) and listens via `comfortAnswer(words)` for `FINISH` (`yes`, `haa`, `हाँ`, `ठीक है`) or `CONTINUE` (`no`, `ना`, `नहीं`, updates `baseline = fontScale()`).
2. **General Goal Brain Session (`server/sarthi/session.py` + `core/planner.py` + `core/verifier.py`):**
   - Used for non-font-size general goals over paired WebSocket `/v1/session`.
   - Pairing uses `GET /v1/pairing` (origin-checked) → `session.start` (`PAIRING` verified with `secrets.compare_digest`, 30-minute TTL).
   - Server redacts sensitive inputs (`core/screen.py` `clean`, `sensitive`, `controls`), runs either keyless normalized token-overlap matching (`match()` in `planner.py`) or `Ollama` constrained enum planning + semantic relevance verification (`providers.py`), and verifies UI state changes via `verify()` (`EXPECTED_MET`, `TAPPED_TARGET_PENDING`, `UNEXPECTED_SAME_APP`, `LEFT_APP`, `INTERRUPTION`, `SCREEN_BLOCKED`, `STALE_STEP`, `NO_CHANGE`) with automatic `GUIDE_BACK` recovery (`return_to`).

---

## 3. Codebase Navigation Map (File-by-File)

### Android (`android/app/src/main/java/in/sarthi/guide/`)
- **App Entry & Navigation:** `MainActivity.kt`, `SplashScreen.kt`, `PermissionsGate.kt`, `ThemeAndIcons.kt`
- **Voice Onboarding & Profile:** `OnboardingScreen.kt`, `OnboardingVoice.kt`, `UserProfile.kt`
- **Home & Goal Launch:** `HomePage.kt`, `MicPage.kt`, `LiveSetup.kt`, `SettingsPage.kt`, `ProfilePage.kt`
- **Accessibility & Overlay:** `LiveGuide.kt`, `TrialOverlay.kt`, `TrialScreen.kt`, `SessionMicrophone.kt`, `GuideReply.kt`
- **Voice & NLU:** `BrainVoice.kt`, `FontSizeGuide.kt`, `VoiceAnswer.kt`, `VoiceSimilarityMatrix.kt`, `BrainConnection.kt`, `ExampleTurn.kt`

### Python Server (`server/`)
- **Entrypoint & HTTP/WS Routes:** `server/main.py`
- **Speech Daemon & Caching:** `server/sarthi/speech.py`
- **Session State Machine:** `server/sarthi/session.py`
- **Planner, Verifier & Redaction:** `server/sarthi/core/planner.py`, `server/sarthi/core/verifier.py`, `server/sarthi/core/screen.py`
- **Schemas, Localization & Ollama Adapter:** `server/sarthi/contracts.py`, `server/sarthi/localization.py`, `server/sarthi/providers.py`, `server/sarthi/prompts/step-v1.txt`

### Web Console (`console/`)
- **Status Dashboard:** `console/src/main.tsx`, `console/src/styles.css`, `console/index.html`, `console/vite.config.ts`

---

## 4. Developer Workflows

### Run Android Unit Tests, Lint & Build
```sh
export ANDROID_HOME=/Users/bilkulanmol/Library/Android/sdk
cd android
./gradlew testDebugUnitTest lintDebug assembleDebug
```

### Build & Run Docker Brain + Web Console
```sh
# Rebuild console static bundle locally (optional sanity check)
cd console && npm run build && cd ..

# Build and launch multi-stage Docker container
docker compose up -d --build
```

### Enable Local Ollama AI Mode (Optional)
```sh
# Docker Desktop (Mac/Windows)
SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up -d --build
# Custom host URL (e.g., Colima)
SARTHI_OLLAMA_URL=http://host.lima.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up -d --build
```

### Inspect Live Voice & Accessibility Logs
```sh
adb logcat -s SarthiVoice SarthiLive SarthiSession
```
