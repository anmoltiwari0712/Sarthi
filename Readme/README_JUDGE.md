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

## 2. Step-by-Step Setup: Spin Up Docker & Connect Android (Fresh Laptop Guide)

These instructions work on a **brand-new Windows or macOS laptop** with zero prior coding setup.

### Prerequisites
1. **Docker Desktop:** Install and open [Docker Desktop](https://www.docker.com/products/docker-desktop/) and wait until the bottom-left indicator says **Running**.
2. **Project Files (No `git` needed):** Download the repository as a ZIP from GitHub (**Code → Download ZIP**) and unzip it (e.g., `Sarthi2.0-main`), or run `git clone https://github.com/anmoltiwari0712/Sarthi2.0.git`.
3. **Android Target (Choose one):**
   - **Real Android Phone (Android 11+):** Enable **Developer Options → USB Debugging** on the phone, connect via USB, and tap **Allow USB debugging**.
   - **Android Emulator (API 36):** Install [Android Studio](https://developer.android.com/studio), open **More Actions → Virtual Device Manager → Create Device** (Pixel, API 36), and start the emulator.

---

### Step A — Start the Local Brain (Docker) *(Required for Both Options)*

Open **Terminal** (Mac/Linux) or **PowerShell** (Windows), `cd` into the project root folder (`Sarthi2.0` or `Sarthi2.0-main`), and run:

```sh
docker compose up -d --build
```

> **First-time build note:** The initial `docker compose up -d --build` takes **3–4 minutes** because it compiles `whisper.cpp`, builds the status console, and downloads `ggml-tiny.bin`, `ggml-small-q5_1.bin`, and three Piper `.onnx` voices into the Docker image. Every subsequent start takes **2–3 seconds**.

![Docker build finished](images/judge/01_docker_build_finished.jpg)

![Docker container started](images/judge/02_docker_container_started.png)

Verify the Brain container is healthy and ready:

- **Mac / Linux (Terminal):**
  ```sh
  curl -fsS http://127.0.0.1:8080/healthz
  # Expected: {"status":"ok"}
  ```
- **Windows (PowerShell):**
  ```powershell
  Invoke-RestMethod http://127.0.0.1:8080/healthz
  # Expected: status : ok
  ```

![Health check ok](images/judge/03_healthz_ok.jpg)

Open **[http://localhost:8080/](http://localhost:8080/)** in your browser. You will see **"Sarthi Brain is ready."** along with live speech engine status and active Android session count.

![Sarthi Brain console ready](images/judge/04_brain_console_ready.jpg)

---

### Step B — Connect Android & Launch SARTHI (Choose Option 1 or Option 2)

> **Important (`adb` not recognized?):** On a fresh laptop, `adb` is not in the system `PATH`.
> - **Windows PowerShell (with Android Studio installed):** run `cd "$env:LOCALAPPDATA\Android\Sdk\platform-tools"` first, then prefix every command with `.\adb` (for example, `.\adb devices`).
> - **Windows PowerShell (with standalone Platform-Tools ZIP):** `cd` into your unzipped `platform-tools` folder, then use `.\adb`.
> - **Mac Terminal:** run `export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"` (or `cd` into `platform-tools` and use `./adb`).

![Export Android SDK platform-tools PATH on Mac](images/judge/05_adb_path_mac.png)

#### Option 1 — Build & Run from Source (Docker + Terminal or Android Studio)

**Using Terminal / PowerShell (Recommended — fastest from source):**

1. Confirm your phone or emulator is visible and forward port `8080` to Docker:
   ```sh
   adb devices
   adb reverse tcp:8080 tcp:8080
   ```
   *(On Windows PowerShell inside `platform-tools`, use `.\adb devices` and `.\adb reverse tcp:8080 tcp:8080`.)*

   ![adb reverse port 8080](images/judge/06_adb_reverse.jpg)

2. From the `android/` subfolder inside the project, build and install the app:
   - **Mac / Linux:**
     ```sh
     cd android
     ./gradlew :app:installDebug
     ```
   - **Windows (PowerShell):**
     ```powershell
     cd android
     .\gradlew.bat :app:installDebug
     ```

   ![Gradle installDebug succeeded](images/judge/07_gradle_install_debug.jpg)

3. Launch SARTHI:
   ```sh
   adb shell am start -n in.sarthi.guide/.MainActivity
   ```

**Using Android Studio UI instead of Terminal:**
1. In Android Studio, click **Open** and select the **`android/` subfolder** inside `Sarthi2.0` (do **not** open the outer `Sarthi2.0` root folder, or Gradle will not sync and the **Run ▶** button will stay grayed/blurred out).
2. Wait 1–2 minutes for the bottom-right **Gradle Sync** progress bar to finish.
3. Make sure your emulator/phone is selected in the top device dropdown, then click the green **Run ▶** button.
4. Still run `adb reverse tcp:8080 tcp:8080` in Terminal/PowerShell (or Android Studio's **Terminal** tab) so the app can reach the Docker Brain on port `8080`.

---

#### Option 2 — Docker + Pre-Built APK (Fastest — No Android Studio or Gradle Build Needed)

If you have the pre-built **`app-debug.apk`** (from GitHub Releases or `android/app/build/outputs/apk/debug/app-debug.apk`) and only want to run without compiling:

1. Ensure your Android phone (USB debugging ON) or Emulator is running.
2. Download [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) (only ~15 MB, no Android Studio needed) and unzip it, or use Android Studio's `platform-tools` folder.
3. Open Terminal / PowerShell inside the `platform-tools` folder and run:

   - **Mac / Linux:**
     ```sh
     ./adb devices
     ./adb reverse tcp:8080 tcp:8080
     ./adb install -r /path/to/app-debug.apk
     ./adb shell am start -n in.sarthi.guide/.MainActivity
     ```
   - **Windows (PowerShell):**
     ```powershell
     .\adb devices
     .\adb reverse tcp:8080 tcp:8080
     .\adb install -r C:\path\to\app-debug.apk
     .\adb shell am start -n in.sarthi.guide/.MainActivity
     ```
   *(If you are using an Android Emulator, you can also just **drag and drop `app-debug.apk`** directly onto the emulator screen to install it, then run the `adb reverse` command.)*

---

### Quick Troubleshooting
- **Android Studio Run button is grayed/blurred out:** You opened `Sarthi2.0/` instead of `Sarthi2.0/android/`. Close the project (**File → Close Project**) and open the **`android`** folder directly, then wait for Gradle sync to finish.
- **`adb` is not recognized:** Run `adb` from inside the `platform-tools` folder and use `.\adb` on Windows PowerShell or `./adb` on Mac.
- **`adb devices` shows `unauthorized`:** Look at your phone or emulator screen and tap **Allow USB debugging** (then re-run `adb devices` until it says `device`).
  ![adb devices unauthorized example](images/judge/09_adb_unauthorized_example.jpg)
- **Emulator Microphone Tip:** Open **Emulator Extended Controls (`...`) → Microphone** and enable **Enable Host Microphone Access** (or **Virtual microphone uses host audio input**), and ensure OS microphone permission is granted to the emulator.
  ![Emulator Extended Controls Microphone setting](images/judge/08_emulator_mic_setting.png)
- **App says it cannot reach the Brain:** Re-run `adb reverse tcp:8080 tcp:8080` whenever you reconnect the phone or restart the emulator.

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
