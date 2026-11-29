# SARTHI — High-Level & Low-Level Architecture Design (HLD & LLD)

---

## 1. High-Level System Architecture (HLD)

SARTHI uses a **Privacy-Preserving Hybrid Client-Local Server** pattern with **two client tiers** talking to the same containerized **Local Brain (`:8080`)**:
- **Part A — Web Client Tier (`console/`, served at `http://localhost:8080/`):** Interactive React phone walkthrough (`SarthiPhoneApp`), continuous browser mic VAD (`AlwaysOnMic` in `voice.ts`), and cross-script phonetic rescue (`voiceSimilarityMatrix.ts`).
- **Part B — Android Client Tier (`android/`, `in.sarthi.guide`):** Native UI tree inspection, `TYPE_ACCESSIBILITY_OVERLAY` green ring rendering, adaptive microphone VAD (`BrainVoice.Recording` + `SessionMicrophone`), phonetic NLU rescue (`VoiceSimilarityMatrix`), and deterministic Font-Size navigation (`FontSizeGuide`) over `adb reverse tcp:8080 tcp:8080`.
- **Brain Tier (Docker Container):** FastAPI (`uvicorn`) hosts speech microservices (`/v1/voice/transcribe`, `/v1/voice/speak`), planner/verifier services (`/v1/plan`, `/v1/choice`, `/v1/verify`, `/v1/session`), and the interactive Web App bundle (`public/`).
- **Optional LLM Tier (Host Machine):** Ollama (`SARTHI_OLLAMA_URL`) is invoked only when `SARTHI_OLLAMA_MODEL` is configured for general open-ended tasks.

### HLD Diagram

```mermaid
flowchart LR
    User["User\n(Voice + Touch)"] --> WebClient
    User --> Client

    subgraph WebClient["Part A: Interactive Web App (:8080)"]
        WebUI["SarthiPhoneApp\nAll Controls Clickable + Recovery"]
        WebMic["AlwaysOnMic VAD (16 kHz)\n+ voiceSimilarityMatrix.ts"]
    end

    subgraph Client["Part B: Native Android App (in.sarthi.guide)"]
        Compose["Compose UI\nSplash, Onboarding, Gate, Home"]
        Live["LiveGuide AccessibilityService\n+ TrialOverlay + FontSizeGuide"]
        VoiceClient["BrainVoice (VAD + SpokenReply)\n+ VoiceSimilarityMatrix"]
    end

    WebClient <-->|"HTTP /v1/voice/transcribe & /v1/voice/speak"| Server
    Client <-->|"adb reverse 127.0.0.1:8080\nHTTP Speech + WS /v1/session"| Server

    subgraph Server["Docker Brain Tier (sarthi-guide-brain :8080)"]
        FastAPI["FastAPI App (server/main.py)\n+ Interactive Web App (public/)"]
        Speech["Speech Engine (speech.py)\nwhisper-server :18081/:18082 + Edge-TTS/Piper"]
        Core["Guidance Core\nsession.py + planner.py + verifier.py"]
        FastAPI --> Speech
        FastAPI --> Core
    end

    Core -.->|"HTTP (Optional AI mode)\nhost.docker.internal:11434"| Ollama["Host Ollama Tier\nLocal LLM"]
```

---

## 2A. Low-Level Design (LLD): Part A — Interactive Web App (`console/`)

- **Entry Shell (`console/src/main.tsx`, `styles.css`):** Mounts `SarthiPhoneApp` directly at `/` alongside the live Brain health and Android companion connection bar (`/v1/status`, `/v1/connections`).
- **Always-On Browser Microphone (`console/src/voice.ts` — `AlwaysOnMic`):**
  - Captures single-stream audio via `getUserMedia({ audio: { channelCount: 1, echoCancellation: true, noiseSuppression: true, autoGainControl: true } })`, creates an `AudioContext` (resampling hardware 44.1/48 kHz streams to **exact `16 kHz` mono PCM16**), and mutes destination output through a zero-gain `GainNode`.
  - Runs continuous VAD with `380 ms` pre-speech `leadIn`, 2-frame onset + peak gate (`maxPeak >= 0.035`), and screen-aware silence cutoffs (`1050 ms` on `ask_goal`, `650 ms` on Yes/No comfort confirmation).
  - Pauses capture automatically during SARTHI TTS playback (`setPaused(true)`) and resumes `180 ms` after playback finishes (with `ttsWatchdog` preventing stalled audio states).
- **Interactive Phone UI & Recovery (`console/src/SarthiPhoneApp.tsx`):**
  - Sequential `prefetchWalkthroughTts()` + in-memory `ttsCache` prevent Edge-TTS burst timeouts.
  - Every App Drawer icon (8), Settings row (6), Display row (4), and `−`/`+` control triggers real transitions or localized wrong-turn recovery (`app_detour`, `settings_detour`, `display_detour`).
- **Web Phonetic NLU (`console/src/voiceSimilarityMatrix.ts`):** Mirrors `VoiceSimilarityMatrix.kt` + `FontSizeGuide.matches` + `VoiceAnswer.comfortAnswer`, adding Devanagari-English phonetic variants (`येज़`, `येस`, `यस`, `ओके`, `डन`, `नो`, `फाँन`, `आँ`) for Hindi/Hinglish/English accuracy.

---

<br>

---

## 2B. Low-Level Design (LLD): Part B — Native Android Prototype *(Optional Bonus)*

<details>
<summary><strong>Click to expand Optional Android LLD (Modules, Permissions, Accessibility Overlay, VAD & Privacy)</strong></summary>

<br>

### LLD Diagram — Android Internal Modules & Data Flow

```mermaid
flowchart TD
    MA["MainActivity\n(LaunchStage State)"] -->|SPLASH / PERMISSIONS| PG["PermissionsGate\n(Mic + A11y Check)"]
    MA -->|ONBOARDING| OB["OnboardingScreen + OnboardingVoice\n(6 Pages + SiriVoiceOrb)"]
    MA -->|MAIN| HP["HomePage\n(Center Try-Out Button)"]

    HP -->|"startTryOut()"| LS["LiveSetup\nrememberLiveGuidanceLauncher"]
    LS -->|"beginOpenEnded(tag)"| LG["LiveGuide (AccessibilityService)"]

    LG -->|Foreground Mic| SM["SessionMicrophone"]
    LG -->|250ms UI Poll| TS["TrialScreen.readTrialScreen()"]
    LG -->|Target & Hint| FG["FontSizeGuide.hint()"]
    LG -->|Confirmation| VA["VoiceAnswer.comfortAnswer()"]
    FG --> VSM["VoiceSimilarityMatrix\n(Weighted Acoustic Distance)"]
    VA --> VSM
    OB --> VSM

    LG -->|Highlight Box & Card| TO["TrialOverlay\n(TYPE_ACCESSIBILITY_OVERLAY)"]
    LG -->|Audio Capture & Play| BV["BrainVoice\n(Recording VAD + SpokenReply Cache)"]
```

### 2.1 App Lifecycle & Permissions State (`MainActivity.kt`, `PermissionsGate.kt`, `SplashScreen.kt`)
- `LaunchStage` enum governs root navigation: `SPLASH` → `ONBOARDING` → `PERMISSIONS` (conditional) → `MAIN`.
- `readSarthiPermissions(context)` evaluates:
  - `hasMic = checkSelfPermission(RECORD_AUDIO) == PERMISSION_GRANTED`
  - `hasAccessibility = LiveGuide.instance != null || isLiveGuideEnabledViaAccessibilityManagerOrSettingsSecure(context)` (prevents false permission prompts during asynchronous `AccessibilityService` binding on cold start).
- When `LaunchStage == SPLASH` and `!permState.allGranted && !launchPopupDismissed`, `LaunchPermissionsPopup` renders cleanly while `SplashScreen(autoAdvance = !showLaunchPopup)` pauses its 2600 ms timer.
- At `OnboardingScreen.onComplete`, `MainActivity` inspects `readSarthiPermissions(context).allGranted` synchronously and routes to `PERMISSIONS` if incomplete, or `MAIN` if complete.

### 2.2 Voice Onboarding (`OnboardingScreen.kt`, `OnboardingVoice.kt`)
- `HorizontalPager` has `TOTAL_PAGES = 6`:
  - Indices `0..2`: `IntroTileContent` (How it works, Privacy, Languages).
  - Indices `3..5`: `VoiceLanguageTile`, `VoiceNameTile`, `VoiceAgeTile` driven by `OnboardingVoiceController` + `SiriVoiceOrb`.
- Controller transitions: `SPEAKING` → `LISTENING` (continuous hands-free capture after TTS finishes + 120 ms echo guard) → `PROCESSING` → transcript callback → next step or 2-tier conversational fallback (`fallback_*_1`, `fallback_*_2`).

### 2.3 Floating Accessibility Overlay (`TrialOverlay.kt`, `LiveGuide.kt`, `SessionMicrophone.kt`)
- `TrialOverlay` attaches two `TYPE_ACCESSIBILITY_OVERLAY` windows to Android `WindowManager`:
  1. **`ring` View:** Full-screen `FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN` transparent canvas drawing an animated green halo (`ValueAnimator` 1600 ms pulse) + inner dark border around target `Rect` bounds (plus numbered badges for `ASK_CHOICE`).
  2. **`container` View:** `FLAG_NOT_FOCUSABLE` floating header/wave bubble (`dp(58)`) and expandable instruction card (`dp(400)` max width) with dynamic `atTop = focus.centerY() > screenHeight / 2` auto-flip so it never covers the highlighted target. `initialExpanded = awaitingGoal || fontGuide != null` opens the card automatically for Try-Out and Font Size flows.
- `SessionMicrophone` runs as `foregroundServiceType="microphone"` and invokes `LiveGuide.enableSessionMic()` (permitted whenever `goal.isNotEmpty() || awaitingGoal`) so continuous hands-free capture stays active when SARTHI is minimized behind other apps.

### 2.4 Adaptive Hands-Free VAD & Reply Cache (`BrainVoice.kt`)
- **VAD Parameters (`Recording` with `handsFree = true`):**
  - Sample format: 16 kHz, 16-bit signed PCM mono (`640` bytes per read = `20 ms`).
  - Dynamic floor: `noiseRms = (noiseRms * 0.88 + rms * 0.12).coerceIn(30.0, 500.0)`.
  - Speech trigger: `peak >= max(550, 4 * noiseRms, 0.10 * speechPeak)` AND `rms >= max(170, 2.2 * noiseRms, 0.18 * speechRms)` for `3` consecutive frames.
  - Pre-roll: 10 frames (`200 ms`) preserved from `leadIn`.
  - End-of-utterance cutoff: `quietBytes >= 12800` (`400 ms` in `LiveGuide` / `OnboardingVoice`, `14400` bytes default), capped at `192000` bytes (`6 s` PCM16 hands-free), trimmed by `quietBytes - 5120`.
  - Hallucination guard: Drops captures where `maxPeakSeen < 1400`.
- **Playback (`SpokenReply`):**
  - Client `LruCache` size = `24` WAV clips keyed on `(text, language, slow)`.
  - `prefetch()` preloads prompt & recovery clips asynchronously right after session start or page entry.

### 2.5 Phonetic Word Similarity Engine (`VoiceSimilarityMatrix.kt`)
- `weightedSimilarity(rawA, rawB)` computes `1.0 - (dist / maxLen)`:
  - Normalization folds case, strips punctuation, removes Devanagari nukta (`\u093C`), maps `ँ → ं`, normalizes half-nasal conjuncts (`([क-ह])(?:न्|म्|ण्)(?=[क-ह]) -> $1ं`), folds Latin digraphs (`ph->f`, `sh->s`, `th->t`, `dh->d`, `bh->b`, `kh->k`, `gh->g`), and collapses double Latin letters.
  - Acoustic substitution cost = `0.25` within acoustic groups (Devanagari includes `{'अ','आ','ा','ॉ'}`; Latin includes `{t,d,r}`, `{p,b,f,v,w}`, etc.); `1.0` across unrelated groups.
  - Light modifier/vowel insertion or deletion = `0.45`; consonant insertion/deletion = `1.0`.
- Thresholds:
  - `FontSizeGuide.matches`: `fontConflicts` @ `0.80` (checked first), `fontSubjects` @ `0.68`, `fontIncreases` @ `0.75`.
  - `VoiceAnswer.comfortAnswer`: `comfortMatrix` @ `0.76` with `minChars = 2` (covers `"haa"` → `"ha"`, `"जी"`, `"ना"`).
  - `OnboardingVoice`: `languageMatrix` @ `0.74`, `intentMatrix` @ `0.78`, `ageWordsMatrix` @ `0.78`.

### 2.6 Accessibility Control Extraction (`TrialScreen.kt`) & Privacy (`LiveGuide.kt`)
- `readTrialScreen(root, live = true)` recursively walks active window nodes, deduplicates overlapping controls, marks `sensitive` if any `EditText.isPassword` exists, detects the SeekBar + `+`/`-` row around `Font size` (`fontSlider`, `fontAtMaximum`), and maps bounds + clickable/editable/scrollable flags into `TrialControl`.
- `LiveGuide.sample()` aborts immediately if `packageName` matches `bank|wallet|payment|password|authenticator` or `fresh.sensitive == true`, and pauses guidance if Keyguard locks or session exceeds 30 minutes.

</details>

<br>

---

## 3. Low-Level Design (LLD): Brain Server Subsystems

### LLD Diagram — Server Request & Model Routing

```mermaid
flowchart LR
    Req["Incoming Request on :8080"] --> Router{"FastAPI Route\n(server/main.py)"}

    Router -->|"/v1/voice/transcribe"| Rec["recognize() (speech.py)"]
    Rec -->|"en-IN"| W1["whisper-server :18081\nggml-tiny.bin"]
    Rec -->|"hi-IN / ta-IN"| W2["whisper-server :18082\nggml-small-q5_1.bin"]
    W1 -.->|"If down"| CLI["whisper-cli Fallback"]
    W2 -.->|"If down"| CLI

    Router -->|"/v1/voice/speak"| Spk["speak() LRU Cache (256)"]
    Spk -->|Miss| Edge["Edge-TTS Neural (6s timeout)\n-> miniaudio 24kHz WAV"]
    Edge -.->|Offline/Timeout| Piper["Piper ONNX (/opt/sarthi/voices)\nwith synthesis_lock"]

    Router -->|"/v1/session & /v1/plan"| Sess["session.py -> planner.py"]
    Sess --> Screen["core/screen.py Redaction"]
    Sess --> Ver["core/verifier.py"]
    Sess -.->|"mode=ollama"| Prov["providers.Ollama"]

    Router -->|"/"| Web["Interactive SARTHI Web App (public/)"]
```

### 3.1 HTTP & WebSocket API Contracts (`server/sarthi/contracts.py`)
All models subclass `Wire(BaseModel)` with `extra="forbid"`, `str_strip_whitespace=True`:
- `Screen`: `schema="sarthi.screen/v1"`, `snapshot_id`, `package`, `ime_visible`, `elements` (`<= 700` `Element`s with unique IDs), `sensitive`, `hidden`, `dialog`, `screen_px`.
- `Plan`: `goal`, `screen`, `language` (`en-IN`|`hi-IN`|`ta-IN`), `mode` (`keyless`|`ollama`), `history` (`<= 8`).
- `Decision` / `Step`: `schema="sarthi.step/v1"`, `step_id`, `snapshot_id`, `kind` (`GUIDE_TAP`|`GUIDE_TYPE`|`GUIDE_SCROLL`|`GUIDE_LONG_PRESS`|`GUIDE_BACK`|`GUIDE_HOME`|`ASK_CHOICE`|`ASK_CLARIFY`|`CHECK_SUCCESS`|`CANNOT_HELP`|`WAIT`), `target`, `choices` (`<= 3`), `expect`, `caption`, `say`, `provider`, `detail`, `latency_ms`.

### 3.2 WebSocket State Machine (`server/sarthi/session.py`)
- Handshake: `GET /v1/pairing` → client sends `session.start` with `pairing_code` checked via `secrets.compare_digest` → server replies `session.start` (`TTL = 1800 s`).
- `Session.observe()` compares `Verify(before, step, observation)` via `core/verifier.py`:
  - Rejects mismatched snapshot/step with `STALE_STEP`.
  - Clears session & returns `SCREEN_BLOCKED` on sensitive/hidden screens.
  - Emits `LEFT_APP` / `UNEXPECTED_SAME_APP` recovery plans (`GUIDE_BACK`) and remembers `return_to = (old_package, old_fingerprint)` until restored.
  - Emits `TAPPED_TARGET_PENDING` when click target matches `step.target` before layout finishes updating.

### 3.3 `speech.py` Architecture
- `_infer_via_server`: posts multipart form-data (`language`, `audio_ctx`, `response_format=json`, `best_of=1`, `beam_size=1`, `file=input.wav`) to warm loopback `whisper-server` on `18081` (`ggml-tiny.bin`, `min_ctx = 256`) / `18082` (`ggml-small-q5_1.bin`, `min_ctx = 512`, with `1024` retry fallback) using up to 4 threads (`20 s` timeout) and automatic `whisper-cli` fallback.
- `/v1/voice/speak`: LRU cache lookup (`256` max) → Edge-TTS (up to 2 attempts, `6.0 s` timeout per attempt, MP3 → 24 kHz mono PCM16 WAV via `miniaudio`) → female Piper ONNX fallback (`en_US-hfc_female`, `hi_IN-priyamvada`, `ta_IN-roja` with `synthesis_lock`). Stores in `_audio_cache` only for primary neural results (or explicit `piper` mode) so transient network timeouts never poison cache.
