# SARTHI — Software Requirements Specification (SRS)

**System:** SARTHI (`in.sarthi.guide` Android Application + `sarthi-guide-brain` Server)  
**Target Environment:** Android `minSdk = 30` / `targetSdk = 36` + Local Docker Container (`127.0.0.1:8080`)

---

## 1. Purpose & Scope
SARTHI enables elderly and low-digital-literacy Android users to accomplish real device tasks through **spoken natural-language guidance in English, Hindi, and Tamil**. The initial screening prototype guarantees an end-to-end, fault-tolerant workflow for **increasing device font size directly from the Android Home screen**, while preserving general Brain planning/verification infrastructure.

---

## 2. Functional Requirements

| ID | Requirement | Implementing Components |
| :--- | :--- | :--- |
| **FR-01** | **Launch Permissions Pop-Up:** Immediately on app launch (pausing splash auto-advance), prompt user to grant Microphone (`RECORD_AUDIO` / `POST_NOTIFICATIONS`) and enable `LiveGuide` Accessibility service unless both are already enabled in system settings. | `MainActivity.kt`, `SplashScreen.kt`, `PermissionsGate.kt` (`LaunchPermissionsPopup`, `readSarthiPermissions`) |
| **FR-02** | **6-Step Bilingual Onboarding:** Present 3 visual intro cards followed by 3 hands-free voice onboarding questions (Language, Name, Age), omitting Favorite Activities from onboarding. | `OnboardingScreen.kt` (`TOTAL_PAGES = 6`), `OnboardingVoice.kt`, `UserProfile.kt` |
| **FR-03** | **Pre-Home Permissions Gate:** Prevent entering `HomePage` after onboarding if either Microphone or Accessibility permission was skipped, holding at `PermissionsGateScreen` until both are granted. | `MainActivity.kt` (`LaunchStage.PERMISSIONS`), `PermissionsGate.kt` (`PermissionsGateScreen`) |
| **FR-04** | **Centered Home Try-Out & Minimize:** Feature a central **"Try Out Voice Guide"** action on Home that verifies permissions, starts `LiveGuide.beginOpenEnded(tag)`, minimizes SARTHI (`ACTION_MAIN` + `CATEGORY_HOME`), and opens the expanded floating voice pop-up on Android Home. | `HomePage.kt`, `LiveSetup.kt`, `LiveGuide.kt`, `TrialOverlay.kt` |
| **FR-05** | **Voice Recognition & TTS Loop:** Record 16 kHz mono PCM16 speech via hands-free adaptive VAD (`Recording`), transcribe via Brain `/v1/voice/transcribe`, and speak instructions via `/v1/voice/speak` (`SpokenReply`) with on-device `TextToSpeech` fallback. | `BrainVoice.kt`, `SessionMicrophone.kt`, `server/sarthi/speech.py` |
| **FR-06** | **Phonetic / Typo Similarity Rescue:** Resolve noisy Whisper/ASR transcriptions (e.g., `HINTI`, `फांट`, `बदाना`, `फार्ट साईस`, `haa`, `हैं`) into intended languages, commands, font-size requests, ages, and comfort answers. | `VoiceSimilarityMatrix.kt`, `VoiceAnswer.kt`, `FontSizeGuide.kt`, `OnboardingVoice.kt` |
| **FR-07** | **End-to-End Home → Font Size Navigation:** Guide user step-by-step from Android Home → App Drawer → Settings → Display & touch / Display → Display size and text → `+` (`icon_end_frame`) beside Font size, in English, Hindi, and Tamil. | `FontSizeGuide.kt`, `LiveGuide.kt`, `TrialScreen.kt`, `values*/live_strings.xml` |
| **FR-08** | **Wrong-Action Recovery & Fallbacks:** Detect and guide recovery when user: (a) opens wrong app from Home/Drawer, (b) taps wrong Settings submenu (highlight `Navigate up` back arrow), (c) taps `-` (`Make smaller`) instead of `+`, or (d) taps wrong control on same screen. | `FontSizeGuide.kt`, `LiveGuide.kt` |
| **FR-09** | **Comfort Confirmation Loop:** Detect `Settings.System.FONT_SCALE > baseline` inside Settings, ask if text is comfortable (`font_success`), and either finish on `FINISH` (`yes`/`haa`/`हाँ`) or raise `baseline` to continue enlarging on `CONTINUE` (`no`/`ना`/`नहीं`). | `LiveGuide.kt`, `VoiceAnswer.kt` |
| **FR-10** | **General Brain Guidance & Status Console:** Support stateful paired WebSocket guidance (`/v1/session`) for general screen tasks (`planner.py`, `verifier.py`) and serve a clean Brain Status UI at `http://127.0.0.1:8080/` (with legacy web simulator removed). | `server/main.py`, `server/sarthi/session.py`, `console/src/main.tsx` |

---

## 3. Non-Functional Requirements

| Category | Requirement & Enforcement Mechanism |
| :--- | :--- |
| **User Autonomy (Zero Auto-Tap)** | SARTHI only draws an overlay ring (`WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE` for `ring`) and never invokes `performGlobalAction` or Accessibility click/scroll gestures on external apps. |
| **Privacy & Data Minimization** | Audio buffers are processed in memory and discarded without disk/log persistence (`speech.py`). `privateGoal()` and `core/screen.py` (`SENSITIVE`, `IDENTIFIER`, `UNSAFE_ACTION`, `e.password`, `screen.sensitive`) block banking/wallet/OTP/password screens and strip email/URL/phone tokens. |
| **Localhost Isolation** | Docker binds strictly to `127.0.0.1:${SARTHI_PORT:-8080}:8080`; WebSocket `/v1/session` enforces origin checks (`allowed_origin`) and pairing secret (`PAIRING`). |
| **Latency & Responsiveness** | Persistent `whisper-server` processes in RAM (`18081`, `18082`), server 256-entry WAV cache + `prewarm_voice()`, Android 24-entry `SpokenReply.cache` + `prefetch()`, and 400 ms `quietLimitBytes = 12800` end-of-speech cutoff minimize turn latency. |
| **Offline / Fallback Resilience** | Edge-TTS (`6.0 s` timeout) falls back automatically to embedded Piper ONNX models; Android HTTP TTS falls back to device `TextToSpeech`; `GuideReply` provides touch command buttons if microphone fails (`micFailed`). |
| **Accessibility Compliance** | Supports large display font scaling (`fontScale >= 1.5f` compact responsive layouts in Compose) and `USAGE_ASSISTANCE_ACCESSIBILITY` speech audio routing. |
