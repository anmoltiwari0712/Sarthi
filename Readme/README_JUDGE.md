# SARTHI — Judge Guide & Evaluation Walkthrough

**SARTHI** is a voice-first accessibility guide built for elderly users and first-time smartphone users. Instead of taking over the screen or performing hidden taps, SARTHI listens in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, highlights one control at a time with a glowing green ring, speaks calm instructions, and detects/recovers automatically when the user taps the wrong app, submenu, or button.

> **Two Ways to Evaluate SARTHI:**
> - **Part A (Recommended Primary Path — Zero Android Setup):** Run `docker compose up` and test the full **Interactive Always-On Voice Web App** directly in your browser at **`http://localhost:8080/`**.
> - **Part B (Optional Full OS Experience):** Connect an Android Emulator or physical Android phone to run the **Native Android App (`in.sarthi.guide`)** over real Android Settings (either built from source or via our pre-built APK).

---

## 1. Architecture Overview (Web App, Android App & Local Brain)

```mermaid
flowchart LR
    subgraph Web["Part A: Interactive Web App (:8080)"]
        W1["Always-On Browser Mic (AlwaysOnMic)\n16 kHz Resampling + Adaptive VAD"]
        W2["Interactive Phone UI (SarthiPhoneApp)\nAll Icons/Rows Clickable + Wrong-Turn Recovery"]
        W3["Phonetic Rescue Engine\n(voiceSimilarityMatrix.ts)"]
    end

    subgraph Android["Part B (Optional): Native Android App (in.sarthi.guide)"]
        A1["6-Step Voice Onboarding + Permissions Gate"]
        A2["AccessibilityService (LiveGuide)\n+ TrialOverlay Green Ring"]
        A3["BrainVoice VAD + VoiceSimilarityMatrix\n+ FontSizeGuide"]
    end

    subgraph Brain["Sarthi's Brain (Docker Container :8080)"]
        B1["FastAPI Server (server/main.py)\nServes Web App (public/) + APIs"]
        B2["Speech Recognition (speech.py)\nwhisper-server :18081 (tiny en) / :18082 (small hi/ta)"]
        B3["Neural Voice Output\nEdge-TTS + Female Piper ONNX Fallback"]
    end

    Web <-->|"HTTP /v1/voice/transcribe & /v1/voice/speak"| Brain
    Android <-->|"adb reverse tcp:8080 tcp:8080\nHTTP Speech + WS /v1/session"| Brain
```

---

## 2. Step 0 — Start the Local Brain & Web App (Docker) *(Required)*

These steps work on a **fresh Windows, macOS, or Linux laptop** with zero prior coding tools or API keys.

### Prerequisites
1. Install and open **[Docker Desktop](https://www.docker.com/products/docker-desktop/)** (wait until the indicator says **Running**).
2. Download the repository as a ZIP (**Code → Download ZIP**) and unzip it (or `git clone https://github.com/anmoltiwari0712/Sarthi2.0.git`).

### Start Docker Compose
Open **Terminal** (Mac/Linux) or **PowerShell** (Windows), `cd` into the repository folder, and run:

```sh
docker compose up -d --build
```

> **First-time build note:** The initial build takes **3–4 minutes** while Docker compiles `whisper.cpp`, bundles the React Web App (`console/`), and downloads `ggml-tiny.bin`, `ggml-small-q5_1.bin`, and three female Piper ONNX voices (`en-IN`, `hi-IN-priyamvada`, `ta-IN`). Subsequent starts take **2–3 seconds**.

![Docker build finished](images/judge/01_docker_build_finished.jpg)

![Docker container started](images/judge/02_docker_container_started.png)

Verify the container is healthy:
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

---

## PART A — Test the Voice-First Web App (Primary · Zero Setup)

Open **[http://localhost:8080/](http://localhost:8080/)** in Chrome, Edge, or Safari. You will land directly on the **Interactive SARTHI Web App** (with the phone UI on the right and live caption/transcript/VoiceSimilarityMatrix diagnostics on the left).

### Step A1 — Pick a Language & Start Hands-Free Voice
1. Select **English**, **हिन्दी**, or **தமிழ்** (you can also toggle `Pace: Normal` / `Pace: Slow`).
2. Click **"Try Out Voice Guide"** (or the pulsing green orb in the phone frame).
3. **Allow Microphone Access** when the browser prompts.
   - SARTHI uses an **always-on continuous microphone (`AlwaysOnMic`)**—there is **no tap-to-speak button**. It automatically pauses while SARTHI is speaking TTS and turns green (`● Mic always on` / `● माइक हमेशा चालू है`) right after audio finishes.
   *(Note: If testing on a machine without a microphone, click the subtle **"Can’t use mic? Type instead"** link under the voice banner as a secondary fallback.)*

### Step A2 — Speak Your Goal (Bilingual + Phonetic Rescue Test)
Speak naturally—even if Whisper mis-hears words or transcribes English/Hindi phonetically, `VoiceSimilarityMatrix` catches it:
- **English:** *"I want to increase the font size"*
- **Hindi / Hinglish:** *"मुझे अपनी font size बढ़ाना है"* (or *"अक्षर बड़े करने हैं"*)

Watch the left card show **Whisper heard: "..."** and how `VoiceSimilarityMatrix` matched it!

### Step A3 — Test Full Interactive Navigation & Wrong-Turn Recovery
Every single app icon and Settings row inside the phone is clickable:
1. **App Drawer (`8` icons):** Tap **Settings** (highlighted with the glowing green ring), or deliberately tap any wrong app (**Contacts**, **Files**, **Messages**, **Phone**, **Photos**, **Clock**, **YouTube**).
   - *Wrong turn:* SARTHI detects the wrong app, speaks *"You opened Clock. Tap Back to return to the App Drawer."*, and moves the green ring to **`← Back`**.
2. **Settings Root (`6` rows):** Tap **Display & touch**, or tap any wrong submenu (**Network & internet**, **Connected devices**, **Apps**, **Sound & vibration**, **Wallpaper & style**) to verify submenu recovery.
3. **Display & touch (`4` rows):** Tap **Display size and text**, or tap **Brightness level / Screen timeout / Dark theme** to test submenu recovery.
4. **Display size and text:** Tap **`+`** to enlarge text (or tap **`−`** to trigger SARTHI's warning *"That made the text smaller. Tap the plus button to make it larger."*).
5. **Hands-Free Comfort Confirmation:**
   - As text grows (`1.00× → 1.15×`), SARTHI asks aloud whether it is comfortable to read.
   - Simply speak **"Yes"**, **"Yes, finish"**, **"हाँ"**, **"ha"**, **"hi"**, **"ठीक है"**, or even Hindi-mode English **"Yes"** (transcribed as `"येज़"`) to complete!
   - Or say **"No"**, **"Keep guiding"**, **"नहीं"**, or **"और बड़ा"** to enlarge another step.
6. **Live Voice Commands at Any Screen:** While navigating, you can also speak **"Repeat"**, **"Slower"**, **"Back"**, **"Stop"**, or **"Text settings"** hands-free.

---

## PART B — Test the Native Android App (Optional)

If you also want to verify SARTHI operating over real Android OS **Settings** (`Settings.System.FONT_SCALE` + Android `AccessibilityService`), connect an Android Emulator (`API 36` recommended) or a physical Android 11+ phone with USB Debugging enabled.

> **Important (`adb` not recognized?):** On a fresh laptop, `adb` is not in the system `PATH`.
> - **Windows PowerShell (with Android Studio):** `cd "$env:LOCALAPPDATA\Android\Sdk\platform-tools"` and prefix commands with `.\adb`.
> - **Windows PowerShell (Platform-Tools ZIP):** `cd` into your unzipped `platform-tools` folder and use `.\adb`.
> - **Mac Terminal:** `export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"`

![Export Android SDK platform-tools PATH on Mac](images/judge/05_adb_path_mac.png)

### Option B1 — Build & Run Android from Source (Docker + Terminal or Android Studio)

**Using Terminal / PowerShell:**
1. Verify your device is attached and forward port `8080` to the running Docker Brain:
   ```sh
   adb devices
   adb reverse tcp:8080 tcp:8080
   ```
   ![adb reverse port 8080](images/judge/06_adb_reverse.jpg)

2. Build and install the debug APK from the `android/` subfolder:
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

**Using Android Studio UI:**
1. Open the **`android/` subfolder** inside `Sarthi2.0` (do **not** open the outer `Sarthi2.0` root folder, or Gradle will not sync and the **Run ▶** button will stay grayed out).
2. Wait for **Gradle Sync** to finish, select your device/emulator, and click **Run ▶**.
3. Run `adb reverse tcp:8080 tcp:8080` in Terminal/PowerShell so Android reaches Docker on port `8080`.

### Option B2 — Docker + Pre-Built APK (No Android Studio / Gradle Build Needed)

Use the pre-built **`android/app/build/outputs/apk/debug/app-debug.apk`** (from the repo or GitHub Releases) with [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools):

- **Mac / Linux:**
  ```sh
  ./adb devices
  ./adb reverse tcp:8080 tcp:8080
  ./adb install -r android/app/build/outputs/apk/debug/app-debug.apk
  ./adb shell am start -n in.sarthi.guide/.MainActivity
  ```
- **Windows (PowerShell):**
  ```powershell
  .\adb devices
  .\adb reverse tcp:8080 tcp:8080
  .\adb install -r android\app\build\outputs\apk\debug\app-debug.apk
  .\adb shell am start -n in.sarthi.guide/.MainActivity
  ```
*(Emulator tip: you can also drag-and-drop `app-debug.apk` onto the emulator window, then run `adb reverse tcp:8080 tcp:8080`.)*

### Android End-to-End Flow
1. **Permissions Pop-Up:** Grant **Microphone access** and **Live guidance service** (Android Accessibility).
2. **6-Step Voice Onboarding:** Speak your preferred **Language** (**English** / **Hindi** / **Tamil**), **Name**, and **Age** (or skip).
3. **Home → Try Out Voice Guide:** Tap **"Try Out Voice Guide"**; SARTHI minimizes to the Android Home screen and opens a floating prompt.
4. **Live Navigation & Verification:** Say *"I want to increase the font size"* / *"मुझे अपनी font size बढ़ाना है"*, follow the glowing green ring through **App Drawer → Settings → Display & touch → Display size and text → `+`**, confirm comfort by voice (`Yes` / `हाँ`), and test recovery by opening Chrome, opening Sound, or tapping `−`.

### Android Troubleshooting
- **Android Studio Run button is grayed/blurred out:** Open `Sarthi2.0/android/` instead of `Sarthi2.0/`.
- **`adb devices` shows `unauthorized`:** Tap **Allow USB debugging** on the phone/emulator screen and re-run `adb devices`.
  ![adb devices unauthorized example](images/judge/09_adb_unauthorized_example.jpg)
- **Emulator Microphone Tip:** Open **Emulator Extended Controls (`...`) → Microphone** and enable **Enable Host Microphone Access** / **Virtual microphone uses host audio input**, and ensure macOS/Windows microphone access is allowed for the emulator.
  ![Emulator Extended Controls Microphone setting](images/judge/08_emulator_mic_setting.png)
- **Android cannot reach Brain:** Re-run `adb reverse tcp:8080 tcp:8080` after reconnecting USB or restarting the emulator.
