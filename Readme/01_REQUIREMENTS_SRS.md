# SARTHI — Software Requirements Specification (SRS)

**Primary System (Part A):** SARTHI Interactive Always-On Voice Web App (`console/`) + Local Brain Server (`sarthi-guide-brain`, Docker port `8080`)  
**Bonus Prototype (Part B, Optional):** Native Android Application (`in.sarthi.guide`, `minSdk = 30` / `targetSdk = 36`)

---

<br>

## 1. Purpose & Scope

SARTHI enables elderly and low-digital-literacy users to complete smartphone tasks through **spoken natural-language guidance in English, Hindi, and Tamil** without relinquishing screen control.

- **Part A (Primary Hackathon Deliverable):** A self-contained, zero-key Dockerized web application served directly at `http://localhost:8080/` demonstrating the full end-to-end, always-on voice-first **"Increase Font Size"** walkthrough and clickable wrong-turn recovery using live Whisper ASR and neural TTS.
- **Part B (Optional Native Android Prototype):** An installable Android APK overlaying green highlight rings and spoken guidance directly on real Android OS **Settings** via `AccessibilityService`, verified on system `FONT_SCALE`.

<br>

---

## 2. Part A Requirements — Web App & Local Brain (`:8080`)

| ID | Requirement | Implementing Components |
| :--- | :--- | :--- |
| **FR-A1** | **Interactive App Directly on Docker Port `8080`:** Opening `http://localhost:8080/` must launch the interactive SARTHI phone experience (not a static/default server landing page). | `docker-compose.yml`, `Dockerfile`, `server/main.py`, `console/src/main.tsx`, `SarthiPhoneApp.tsx` |
| **FR-A2** | **Always-On Continuous Voice Input:** On starting **Try Out Voice Guide**, open a persistent browser microphone stream with zero tap-to-speak buttons; pause cleanly while TTS speaks and resume automatically afterward. | `console/src/voice.ts` (`AlwaysOnMic`), `console/src/SarthiPhoneApp.tsx` |
| **FR-A3** | **Local Multilingual Speech Pipeline:** Transcribe `16 kHz` PCM16 audio via warm `whisper-server` daemons (`ggml-tiny.bin` for English; `ggml-small-q5_1.bin` with `audio_ctx >= 512` for Hindi/Tamil) and synthesize speech via Edge-TTS with female offline Piper ONNX fallback (`en-IN`, `hi-IN-priyamvada`, `ta-IN`). | `server/sarthi/speech.py`, `Dockerfile` |
| **FR-A4** | **Cross-Script Phonetic Rescue:** Resolve noisy Whisper transcriptions—including Devanagari phonetic spellings of English confirmations (`"येज़"`, `"येस"`, `"ओके"`) and Hinglish font requests (`"बज़े अपनी फाँई साईज बड़ाना है"`)—with conflict guards against `"smaller"` / `"volume"` / `"brightness"`. | `console/src/voiceSimilarityMatrix.ts` |
| **FR-A5** | **Clickable Phone Controls & Wrong-Turn Recovery:** Make every App Drawer icon (8), Settings row (6), Display row (4), and `−`/`+` slider button interactive so wrong taps open localized recovery screens and guide back cleanly; provide a collapsed secondary text fallback for mic-less setups. | `console/src/SarthiPhoneApp.tsx`, `console/src/styles.css` |

<br>

---

## 3. Part B Requirements — Native Android Prototype *(Optional · Not Required)*

<details>
<summary><strong>Click to expand Functional Requirements for Optional Android App (FR-B1 to FR-B10)</strong></summary>

<br>

| ID | Requirement | Implementing Components |
| :--- | :--- | :--- |
| **FR-B1** | **Launch Permissions Pop-Up:** Immediately on app launch, prompt user to grant Microphone (`RECORD_AUDIO` / `POST_NOTIFICATIONS`) and enable `LiveGuide` Accessibility service unless already granted. | `MainActivity.kt`, `SplashScreen.kt`, `PermissionsGate.kt` |
| **FR-B2** | **6-Step Bilingual Onboarding:** Present 3 visual intro cards followed by 3 hands-free voice onboarding questions (Language, Name, Age). | `OnboardingScreen.kt`, `OnboardingVoice.kt`, `UserProfile.kt` |
| **FR-B3** | **Pre-Home Permissions Gate:** Prevent entering `HomePage` after onboarding until both Microphone and Accessibility permissions are granted. | `MainActivity.kt`, `PermissionsGate.kt` |
| **FR-B4** | **Centered Home Try-Out & Minimize:** Feature **"Try Out Voice Guide"** on Home that starts `LiveGuide.beginOpenEnded(tag)`, minimizes SARTHI to Android Home, and opens the floating voice pop-up. | `HomePage.kt`, `LiveSetup.kt`, `LiveGuide.kt`, `TrialOverlay.kt` |
| **FR-B5** | **Voice Recognition & TTS Loop:** Record `16 kHz` PCM16 speech via `BrainVoice.Recording`, transcribe via `/v1/voice/transcribe`, and speak via `/v1/voice/speak` (`SpokenReply`) with on-device `TextToSpeech` fallback. | `BrainVoice.kt`, `SpeechTurnQueue.kt`, `SessionMicrophone.kt`, `speech.py` |
| **FR-B6** | **On-Device Phonetic Rescue:** Resolve noisy Whisper/ASR transcriptions into intended languages, commands, font-size requests, ages, and comfort answers. | `VoiceSimilarityMatrix.kt`, `VoiceAnswer.kt`, `FontSizeGuide.kt`, `OnboardingVoice.kt` |
| **FR-B7** | **End-to-End Home → Font Size Navigation:** Guide user step-by-step from Android Home → App Drawer → Settings → Display & touch / Display → Display size and text → `+` beside Font size in English, Hindi, and Tamil. | `FontSizeGuide.kt`, `LiveGuide.kt`, `TrialScreen.kt`, `values*/live_strings.xml` |
| **FR-B8** | **Wrong-Action Recovery & Fallbacks:** Detect and recover when user opens a wrong app, opens a wrong Settings submenu (`Navigate up`), taps `−`, or taps a wrong control on the same screen. | `FontSizeGuide.kt`, `LiveGuide.kt` |
| **FR-B9** | **Measured `FONT_SCALE` Comfort Loop:** Detect `Settings.System.FONT_SCALE > baseline`, ask if text is comfortable (`font_success`), and finish (`FINISH`) or continue (`CONTINUE`). | `LiveGuide.kt`, `VoiceAnswer.kt` |
| **FR-B10** | **General Brain Guidance Session:** Support stateful paired WebSocket guidance (`/v1/session`) for general screen tasks (`planner.py`, `verifier.py`). | `server/main.py`, `server/sarthi/session.py` |

</details>

<br>

---

## 4. Non-Functional Requirements

| Category | Requirement & Enforcement Mechanism |
| :--- | :--- |
| **User Autonomy (Zero Auto-Tap)** | SARTHI never executes hidden taps (`performAction` / `dispatchGesture`); users perform every action themselves with overlay/spoken guidance. |
| **Zero-Key Container Execution** | `docker compose up -d --build` runs end-to-end without `.env` or paid API keys (`SARTHI_OLLAMA_MODEL` is strictly optional). |
| **Privacy & Data Minimization** | Audio buffers are processed in memory and discarded without disk/log persistence (`speech.py`). Core Android & server filters redact sensitive fields (`SENSITIVE`, `IDENTIFIER`, `UNSAFE_ACTION`, `password`). |
| **Latency & Caching** | Warm `whisper-server` daemons in RAM (`18081`, `18082`), server 256-entry WAV cache (`prewarm_voice()`), sequential web prefetch + `ttsWatchdog`, and Android 24-entry `SpokenReply.cache` minimize turn latency. |
| **Offline Female Fallback Resilience** | Edge-TTS falls back automatically to embedded female Piper ONNX models (`en-IN`, `hi-IN-priyamvada`, `ta-IN`) without poisoning `_audio_cache`. |
