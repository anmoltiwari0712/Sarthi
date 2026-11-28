# SARTHI — Judge Guide & Quick-Start Demo

**SARTHI** is a voice-first Android accessibility guide built for elderly users and people who are unfamiliar with smartphone menus. Instead of taking over the screen or performing hidden taps, SARTHI listens to natural spoken requests in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, draws one high-contrast glowing green ring over the exact control the user needs to tap next, speaks calm step-by-step instructions, and automatically detects and guides recovery if the user taps the wrong app, submenu, or slider control.

---

## 1. Simple Architecture Overview (3 Components)

SARTHI has **three simple components** and only needs the **Android App + Docker Brain** running for the prototype (Ollama is optional for extra general tasks):

```mermaid
flowchart LR
    subgraph App["1. Android App (Phone / Emulator)"]
        A1["UI & Permissions Gate\n(Splash, 6-Step Onboarding, Home)"]
        A2["Voice Detection (VAD)\n+ Audio Playback\n(BrainVoice + SessionMic)"]
        A3["Word Matching & Font Guide\n(VoiceSimilarityMatrix + FontSizeGuide)"]
        A4["Green Ring & Floating Pop-Up\n(LiveGuide + TrialOverlay)"]
    end

    subgraph Brain["2. Sarthi's Brain (Docker :8080)"]
        B1["FastAPI Server (main.py)\n& Brain Status Page"]
        B2["Speech-to-Text (whisper-server)\ntiny (en) + small (hi/ta)"]
        B3["Text-to-Speech\nEdge-TTS + Piper ONNX"]
        B4["Step Planner & Verifier\n(Keyless Matcher)"]
    end

    subgraph LLM["3. Ollama (Optional Local AI :11434)"]
        C1["Local LLM (e.g. llama3.2)\nFallback / General AI Planning"]
    end

    App <-->|"USB / adb reverse (127.0.0.1:8080)\nVoice audio (HTTP) & UI steps (WebSocket)"| Brain
    Brain <-.->|"HTTP POST /api/chat\n(Optional: host.docker.internal:11434)"| LLM
```

**Where key modules live & how they talk:**
- **Inside the Android App (`in.sarthi.guide`):** Voice detection (VAD deciding when you started/stopped speaking), word-similarity rescue (`VoiceSimilarityMatrix`), Font Size step logic (`FontSizeGuide`), Accessibility screen reader (`LiveGuide`), and the green highlight ring (`TrialOverlay`) all run on the phone.
- **Inside Sarthi's Brain (`Docker :8080`):** Heavy speech engines (`whisper-server` for Hindi/English/Tamil transcription, `Edge-TTS` / `Piper` for voice output), server audio cache, and the WebSocket session planner/verifier live inside the Docker container. They communicate with the phone over `adb reverse tcp:8080 tcp:8080`.
- **Inside Ollama (`:11434`, Optional):** Runs outside Docker on the host machine only if you configure `SARTHI_OLLAMA_MODEL` for open-ended non-prototype tasks. The Brain calls Ollama over HTTP; the Font Size prototype does not need Ollama at all.

### Component Responsibilities

| Component | Location | Role |
| :--- | :--- | :--- |
| **Android App** (`in.sarthi.guide`) | [`android/`](../android) | Voice UI, permissions gate, Android Accessibility service (`LiveGuide`), glowing ring overlay (`TrialOverlay`), offline-capable `VoiceSimilarityMatrix`, and deterministic `FontSizeGuide`. |
| **Local Brain Server** | [`server/`](../server) | Dockerized FastAPI backend on `127.0.0.1:8080` running persistent `whisper-server` daemons (`ggml-tiny.bin` + `ggml-small-q5_1.bin`), Edge-TTS neural voices with Piper ONNX fallback, and WebSocket planner/verifier. |
| **Optional Ollama LLM** | Host machine (`:11434`) | Local model adapter (`SARTHI_OLLAMA_MODEL`) for open-ended non-prototype planning; not required for the Font Size demo. |

---

## 2. Step-by-Step Setup: Spin Up Docker & Connect Android

### Prerequisites
- **Docker Engine** and **Docker Compose** (`docker compose`)
- **JDK 17** and **Android SDK Platform 36 / Build Tools 35.0.0** (`ANDROID_HOME` set)
- An **Android Emulator (API 36)** or physical Android device (Android 11 / API 30+) with USB debugging enabled.

### Step A — Start the Local Brain (Docker)

From the root of the repository:

```sh
docker compose up -d --build
```

Verify the Brain container is healthy and ready:

```sh
curl -fsS http://127.0.0.1:8080/healthz
# Expected output: {"status":"ok"}

curl -fsS http://127.0.0.1:8080/v1/status
# Expected output: {"brain":"online","protocol":"v1",...}
```

Open **[http://localhost:8080/](http://localhost:8080/)** in your browser. You will see **"Sarthi Brain is ready."** along with live speech engine status and active Android session count.

> **Note on first build:** The initial `docker compose up -d --build` compiles `whisper.cpp` and downloads `ggml-tiny.bin`, `ggml-small-q5_1.bin`, and three Piper `.onnx` voices into the image. Subsequent starts take only a couple of seconds.

### Step B — Bridge & Launch the Android App

With your Android emulator or USB-debugging phone attached:

```sh
# 1. Verify device visibility
adb devices

# 2. Forward port 8080 from the Android device/emulator to the Docker Brain
adb reverse tcp:8080 tcp:8080

# 3. Build and install the debug APK
cd android
./gradlew :app:installDebug

# 4. Launch SARTHI
adb shell am start -n in.sarthi.guide/.MainActivity
```

> **Emulator Microphone Tip:** If testing live voice on the Android Emulator, open **Emulator Extended Controls (`...`) → Microphone** and enable **Virtual microphone uses host audio input**, and ensure macOS/OS microphone permission is allowed for the emulator process.

---

## 3. Judge Prototype Walkthrough ("Increase Font Size" End-to-End)

The screening prototype showcases one complete, voice-guided workflow in both **Hindi** and **English** starting directly from the Android Home screen:

1. **Launch Permissions Pop-Up:**
   - On first launch, **Allow Sarthi Permissions** appears over the splash screen requesting both **Microphone access** and **Live guidance service** (Android Accessibility). You can approve immediately or skip and complete onboarding first.

2. **6-Step Voice Onboarding:**
   - **Pages 1–3:** Visual introduction showing that SARTHI highlights one control at a time and never taps or acts automatically.
   - **Page 4 (Language):** SARTHI asks in voice which language you prefer — say **"Hindi"**, **"English"**, or **"Tamil"** (even noisy Whisper outputs like `"HINTI"` or `"हिन्टी"` are rescued automatically to Hindi).
   - **Page 5 (Name):** Speak your name (or skip/type).
   - **Page 6 (Age):** Speak your age (e.g., `"65"` or `"पैंसठ"`) or say `"skip"`.

3. **Pre-Home Permissions Gate:**
   - If Microphone or Accessibility was skipped at launch, **One quick step before Home** appears right after onboarding so all required permissions are active before reaching Home.

4. **Revamped Home → Centered Try-Out Pop-Up:**
   - On SARTHI's Home screen, tap the centered **"Try Out Voice Guide"** button (or center wave orb).
   - SARTHI minimizes to the **Android Home screen** and opens only its expanded floating pop-up asking what you want to do.
   - Speak cleanly:
     - **Hindi / Hinglish:** *"मुझे अपनी font size बढ़ाना है"* (or *"अक्षर बड़े करने हैं"*)
     - **English:** *"I want to increase the font size"*

5. **Step-by-Step Navigation from Android Home → Font Size:**
   - **Android Home:** SARTHI prompts you to swipe up to open the app drawer (`font_swipe_apps`).
   - **App Drawer:** A bright green ring highlights the **Settings** icon (`font_tap_settings`).
   - **Settings Root:** Prompts you to scroll down to **Display & touch** / **Display** (`font_scroll_settings`), then rings it.
   - **Display Submenu:** Prompts you to scroll down to **Display size and text** (`font_scroll_display`), then rings it.
   - **Font Size Slider:** Rings the **`+` (Make larger)** button beside **Font size** (`font_increase`).
   - **Comfort Confirmation:** Once the system font scale increases above baseline, SARTHI asks if the new size is comfortable (`font_success`):
     - Say **"हाँ"**, **"haa"**, **"ठीक है"**, or **"yes"** to finish (`voice_finished`).
     - Say **"नहीं"**, **"और बड़ा"**, or **"no"** to keep guiding and enlarge further.

6. **Wrong-Click Fallbacks You Can Trigger Live:**
   - **Wrong app opened from Home/Drawer** (e.g., Chrome): SARTHI tells you another app opened and to return to Settings (`font_wrong_app`).
   - **Wrong Settings submenu opened** (e.g., **Apps** or **Network & internet**): SARTHI rings the top-left **`Navigate up` (←)** arrow and asks you to go back (`font_wrong_submenu`).
   - **Tapped `-` instead of `+`:** SARTHI warns *"Oops, that made text smaller"* / *"अरे, इससे अक्षर छोटे हो गए"* and keeps the ring on `+` (`font_tapped_smaller`).
   - **Wrong control tapped on the same screen:** SARTHI reminds you to tap inside the bright green ring (`font_wrong_tap`).
