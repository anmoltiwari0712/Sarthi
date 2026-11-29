# SARTHI — Codebase Summary

A quick file-by-file map of **Sarthi2.0**, organized cleanly into **Part A (Primary Web App + Local Brain Server)** and **Part B (Optional Native Android App Prototype)**.

---

## Repository Layout

```text
Sarthi2.0/
├── console/                  # Part A: React + Vite Interactive SARTHI Web App (served at localhost:8080)
├── server/                   # Part A & B: Python FastAPI Brain + local Whisper/TTS & session planner
├── protocol/                 # Shared turn/screen schema fixtures (examples & demo)
├── scripts/                  # Smoke tests, env checks, and Brain evaluator
├── Readme/                   # Pitch Deck, Judge Guide, Developer Guide, Architecture, Diagrams, Summary
├── docs/                     # Milestone progress, decisions, original brief, and test evidence
├── Dockerfile                # Multi-stage build: Web App + whisper.cpp + female Piper voices + FastAPI
├── docker-compose.yml        # Publishes sarthi-guide-brain on port 8080
└── android/                  # Part B (Optional): Kotlin + Jetpack Compose Android app (targetSdk 36, minSdk 30)
```

<br>

---

# Part A — Primary Web App & Brain Server (`console/` + `server/`)

### 1. Interactive Web App (`console/`)

| File | Responsibility |
| :--- | :--- |
| [`console/src/main.tsx`](../console/src/main.tsx) | Top-level React shell rendering `SarthiPhoneApp` directly with live Brain + Android Companion status popover (`/v1/status`, `/v1/connections`). |
| [`console/src/SarthiPhoneApp.tsx`](../console/src/SarthiPhoneApp.tsx) | Always-on voice interactive SARTHI phone experience matching the Android UI (English/Hindi/Tamil, **Try Out Voice Guide**, glowing green ring, clickable wrong-turn recovery across all icons/rows, font-size slider + comfort check, sequential TTS prefetch + `ttsWatchdog`, secondary collapsed text fallback) backed by `/v1/voice/transcribe` and `/v1/voice/speak`. |
| [`console/src/voiceSimilarityMatrix.ts`](../console/src/voiceSimilarityMatrix.ts) | TypeScript port of Android's `VoiceSimilarityMatrix.kt`, `FontSizeGuide.matches`, and `VoiceAnswer.comfortAnswer` (including Devanagari-English phonetic variants like `"येज़"`, `"फाँन"`, `"आँ"`) to rescue Whisper mis-hearings in English, Hindi, and Tamil. |
| [`console/src/voice.ts`](../console/src/voice.ts) | Persistent browser microphone (`AlwaysOnMic`) with continuous adaptive VAD, native-to-16 kHz resampling, muted monitor gain, `380 ms` pre-roll, TTS echo pause/resume, and screen-aware silence cutoffs (`1050 ms` goals / `650 ms` confirmations). |
| [`console/src/styles.css`](../console/src/styles.css) | Complete styling preserving `#FAF8F2` paper, `#233E2C` deep forest ink, `#D3ED95` lime highlight ring, and responsive phone frame. |

<br>

### 2. Python Brain Server (`server/`)

| File | Responsibility |
| :--- | :--- |
| [`server/main.py`](../server/main.py) | FastAPI app (`SARTHI Brain` `0.2.0`), prewarms speech in `lifespan`, exposes health/status/planning/verification endpoints, WebSocket `/v1/session`, and mounts `public/` at `/`. |
| [`server/sarthi/speech.py`](../server/sarthi/speech.py) | Keeps `whisper-server` daemons warm on `127.0.0.1:18081` (`whisper.bin`, `min_ctx=256`) and `18082` (`whisper-small.bin`, `min_ctx=512` + `1024` retry); synthesizes speech via Edge-TTS neural voices (`en-IN-NeerjaExpressiveNeural`, `hi-IN-SwaraNeural`, `ta-IN-PallaviNeural`) with female Piper ONNX fallback (`hi_IN-priyamvada-medium`) and a 256-entry LRU cache. |
| [`server/sarthi/session.py`](../server/sarthi/session.py) | Paired WebSocket guidance state machine (`serve`), managing snapshot verification and planner turns. |
| [`server/sarthi/core/planner.py`](../server/sarthi/core/planner.py), [`screen.py`](../server/sarthi/core/screen.py), [`verifier.py`](../server/sarthi/core/verifier.py) | Deterministic label-matching planner, optional Ollama planner wrapper (`providers.py`), screen normalization, and transition verifier. |
| [`server/sarthi/contracts.py`](../server/sarthi/contracts.py) & [`localization.py`](../server/sarthi/localization.py) | Pydantic request/response contracts (`Language`, `Plan`, `Decision`, `Verify`) and localized server prompts. |
| [`Dockerfile`](../Dockerfile) & [`docker-compose.yml`](../docker-compose.yml) | Compiles `whisper.cpp`, bundles Whisper + female Piper models (`en-IN`, `hi-IN-priyamvada`, `ta-IN`), builds `console/dist` into `public/`, and serves Uvicorn on `0.0.0.0:8080` (published as `${SARTHI_PORT:-8080}:8080`). |

<br>

---

# Part B — Bonus Prototype: Native Android App (`android/`) *(Optional · Not Required)*

<details>
<summary><strong>Click to expand Native Android Modules & Unit Tests (<code>in.sarthi.guide</code>)</strong></summary>

<br>

### App Shell, Onboarding & Permissions
| File | Responsibility |
| :--- | :--- |
| [`MainActivity.kt`](../android/app/src/main/java/in/sarthi/guide/MainActivity.kt) | Entry activity managing `LaunchStage` (`SPLASH`, `ONBOARDING`, `PERMISSIONS`, `MAIN`), locale configuration (`en`, `hi`, `ta`), launch-time `LaunchPermissionsPopup`, post-onboarding `PermissionsGateScreen`, and bottom navigation (`Home`, `Settings`, `Profile`). |
| [`SplashScreen.kt`](../android/app/src/main/java/in/sarthi/guide/SplashScreen.kt) | Animated splash screen with `autoAdvance` control (pauses cleanly while `LaunchPermissionsPopup` is open). |
| [`PermissionsGate.kt`](../android/app/src/main/java/in/sarthi/guide/PermissionsGate.kt) | Unified Microphone (`RECORD_AUDIO`, `POST_NOTIFICATIONS`) + Accessibility (`LiveGuide`) checker (`readSarthiPermissions`). |
| [`OnboardingScreen.kt`](../android/app/src/main/java/in/sarthi/guide/OnboardingScreen.kt) | 6-page onboarding (`HorizontalPager`): 3 intro cards + 3 hands-free voice profile cards (Language, Name, Age). |
| [`OnboardingVoice.kt`](../android/app/src/main/java/in/sarthi/guide/OnboardingVoice.kt) | Voice onboarding state controller (`OnboardingVoiceController`), animated `SiriVoiceOrb`, and bilingual parsers backed by `VoiceSimilarityMatrix`. |
| [`UserProfile.kt`](../android/app/src/main/java/in/sarthi/guide/UserProfile.kt) | SharedPreferences-backed user profile model (`name`, `age`, `favorites`, `speechPace`). |

<br>

### Main Tabs & Setup
| File | Responsibility |
| :--- | :--- |
| [`HomePage.kt`](../android/app/src/main/java/in/sarthi/guide/HomePage.kt) | Revamped Home centered on **"Try Out Voice Guide"**; verifies permissions, starts `LiveGuide.beginOpenEnded`, and minimizes Sarthi to Android Home. |
| [`LiveSetup.kt`](../android/app/src/main/java/in/sarthi/guide/LiveSetup.kt) | Shared `rememberLiveGuidanceLauncher` helper checking Accessibility + mic permissions before launching guidance. |
| [`SettingsPage.kt`](../android/app/src/main/java/in/sarthi/guide/SettingsPage.kt) | Displays Microphone & Accessibility status cards, speech speed preference (`normal` vs `slow`), and permission actions. |
| [`ProfilePage.kt`](../android/app/src/main/java/in/sarthi/guide/ProfilePage.kt) | Editable saved user details and Replay Onboarding action. |
| [`ThemeAndIcons.kt`](../android/app/src/main/java/in/sarthi/guide/ThemeAndIcons.kt) | Palette (`Paper`, `Ink`, `Lime`, `CardSurface`, `ActivePill`, `WarnSurface`), `SarthiWave` logo, `StatusChip`, and `SarthiBottomBar`. |

<br>

### Live Accessibility Guidance & Overlay
| File | Responsibility |
| :--- | :--- |
| [`LiveGuide.kt`](../android/app/src/main/java/in/sarthi/guide/LiveGuide.kt) | Android `AccessibilityService` driving the live guidance loop (`tick` every 250 ms): open-ended Home Try-Out, `FontSizeGuide`, general Brain WebSocket planning, hands-free commands, `-` smaller warning, and wrong-click recovery. |
| [`TrialOverlay.kt`](../android/app/src/main/java/in/sarthi/guide/TrialOverlay.kt) | `TYPE_ACCESSIBILITY_OVERLAY` window rendering the pulsing green highlight ring + collapsible floating card, auto-flipped so it never covers target bounds. |
| [`TrialScreen.kt`](../android/app/src/main/java/in/sarthi/guide/TrialScreen.kt) | Reads active accessibility window hierarchy (`readTrialScreen`) into redacted `TrialControl` items. |
| [`SessionMicrophone.kt`](../android/app/src/main/java/in/sarthi/guide/SessionMicrophone.kt) | Foreground `microphone` service keeping background mic capture permitted while Sarthi is minimized. |
| [`GuideReply.kt`](../android/app/src/main/java/in/sarthi/guide/GuideReply.kt) | Fallback quick-reply & command chooser dialog plus voice command helpers. |

<br>

### Speech, NLU & Font-Size Logic
| File | Responsibility |
| :--- | :--- |
| [`BrainVoice.kt`](../android/app/src/main/java/in/sarthi/guide/BrainVoice.kt) | `Recording`: 16 kHz PCM16 capture with relative RMS/peak VAD and quiet-noise rejection (`maxPeakSeen < 1400`). `SpokenReply`: in-memory 24-entry WAV `LruCache`, `prefetch()`, Brain TTS client, and local `TextToSpeech` fallback. |
| [`SpeechTurnQueue.kt`](../android/app/src/main/java/in/sarthi/guide/SpeechTurnQueue.kt) | Serializes TTS playback and microphone listening turns so prompts never collide with user speech capture. |
| [`FontSizeGuide.kt`](../android/app/src/main/java/in/sarthi/guide/FontSizeGuide.kt) | Matches larger-text requests using regex + `VoiceSimilarityMatrix` while rejecting conflicts (`smaller`, `color`, `volume`, `brightness`), and computes exact navigation hints across Launcher & Settings. |
| [`VoiceAnswer.kt`](../android/app/src/main/java/in/sarthi/guide/VoiceAnswer.kt) | Parses confirmation replies into `FINISH` (`yes`, `haa`, `हाँ`, `ठीक है`) or `CONTINUE` (`no`, `ना`, `नहीं`, `और बड़ा`). |
| [`VoiceSimilarityMatrix.kt`](../android/app/src/main/java/in/sarthi/guide/VoiceSimilarityMatrix.kt) | Acoustic weighted edit-distance engine with Devanagari/Latin phonetic groups and curated matrices. |
| [`BrainConnection.kt`](../android/app/src/main/java/in/sarthi/guide/BrainConnection.kt) & [`ExampleTurn.kt`](../android/app/src/main/java/in/sarthi/guide/ExampleTurn.kt) | WebSocket client for `/v1/session` and parser for `assets/turn.json`. |

<br>

### Android Unit Tests (`android/app/src/test/java/in/sarthi/guide/`)
- `FontSizeGuideTest.kt` — Positive/negative font-size matching, Launcher swipe/Settings icon, wrong app, Settings/Display scrolling, wrong submenu (`Navigate up`).
- `VoiceSimilarityMatrixTest.kt` — Language rescue (`HINTI`, `हिन्टी`), font-size typo rescue, conflict rejection, intents, comfort answers, Hindi ages, and favorites.
- `VoiceAnswerTest.kt` — English/Hindi/Tamil comfort replies.
- `OnboardingVoiceTest.kt` — Language, Hindi word ages, name extraction, spoken intents.
- `RecoveryTest.kt`, `ExampleTurnTest.kt`, `FontSizeBilingualAuditTest.kt` — Voice command shortcuts, fixture sanity checks, and bilingual phonetic stress tests.

</details>
