# SARTHI — Judge Evaluation Guide

**SARTHI** is a voice-first accessibility guide built for elderly users and first-time smartphone users.

Instead of taking over the screen or tapping behind the user's back, SARTHI listens in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, highlights one control at a time with a glowing green ring, speaks calm step-by-step instructions, and recovers automatically when the user taps a wrong app, submenu, or button.

---

> ### What to Evaluate
>
> - **Product Demo Video:** [**Watch the SARTHI Demo on YouTube**](https://www.youtube.com/watch?v=V32LU13kSes)
>
> - **Part A — Interactive Web App at `http://localhost:8080/` (Primary Hackathon Submission):**
>   Runs completely inside Docker with zero API keys and zero Android setup. **Start here.**
>
> - **Part B — Native Android App Prototype (Optional Bonus):**
>   We also built a working Android APK (`in.sarthi.guide`) that runs over real Android OS **Settings** using `AccessibilityService`. It is **not required** for hackathon grading, and full instructions are cleanly separated at the bottom.

---

<br>

# Part A — Primary Evaluation: Always-On Voice Web App

Everything below works on a **brand-new Windows, macOS, or Linux laptop** using only Docker.

---

### Prerequisites

1. Install and open **[Docker Desktop](https://www.docker.com/products/docker-desktop/)**, then wait until it says **Running**.

2. Download this repository as a ZIP from GitHub (**Code → Download ZIP**) and unzip it (or run `git clone https://github.com/anmoltiwari0712/Sarthi2.0.git`).

<br>

---

### Step 1 — Start SARTHI with Docker Compose

Open **Terminal** (Mac/Linux) or **PowerShell** (Windows), `cd` into the repository folder, and run:

```sh
docker compose up -d --build
```

> **First-time build note:** The initial build takes **3–4 minutes** while Docker compiles `whisper.cpp`, builds the React web app, and bundles Whisper + female Piper neural voices inside the container. Subsequent starts take **2–3 seconds**.

<br>

![Docker build finished](images/judge/01_docker_build_finished.png)

<br>

![Docker container started](images/judge/02_docker_container_started.png)

<br>

---

### Step 2 — Verify Health

Check that the local Brain & speech container is healthy:

- **Mac / Linux (Terminal):**
  ```sh
  curl -fsS http://127.0.0.1:8080/healthz
  # Expected output: {"status":"ok"}
  ```

- **Windows (PowerShell):**
  ```powershell
  Invoke-RestMethod http://127.0.0.1:8080/healthz
  # Expected output: status : ok
  ```

<br>

![Health check ok](images/judge/03_healthz_ok.png)

<br>

---

### Step 3 — Open the SARTHI App in Your Browser

Open **[http://localhost:8080/](http://localhost:8080/)** in Chrome, Edge, or Safari.

You will land directly on the **Interactive SARTHI App** (phone frame on the right, live caption and `VoiceSimilarityMatrix` diagnostics on the left).

<br>

![Interactive SARTHI Web App ready at localhost:8080](images/judge/04_web_app_ready.jpg)

<br>

---

### Step 4 — Test the Always-On Voice Walkthrough

#### 1. Choose a Language & Start

- Click **English**, **हिन्दी**, or **தமிழ்** (and optionally `Pace: Normal` / `Pace: Slow`).

- Click **"Try Out Voice Guide"** (or the glowing green wave orb).

- Click **Allow** when your browser asks for **Microphone permission**.

  > **Always-On Voice (No Tap-to-Speak):** SARTHI keeps your microphone continuously open. It pauses automatically while SARTHI speaks an instruction, then turns green (`● Mic always on` / `● माइक हमेशा चालू है`) right after audio finishes so you can speak naturally.
  >
  > *(No microphone attached? Click the subtle **"Can’t use mic? Type instead"** link below the voice banner as a secondary fallback.)*

<br>

#### 2. Speak Your Goal

Try speaking naturally in English or Hindi/Hinglish:

- **English:** *"I want to increase the font size"*

- **Hindi / Hinglish:** *"मुझे अपनी font size बढ़ाना है"* (or *"अक्षर बड़े करने हैं"*)

Even if Whisper phonetically approximates words (for example *"बज़े अपनी फाँई साईज बड़ाना है"*), `VoiceSimilarityMatrix` catches the intent and begins live guidance.

<br>

#### 3. Navigate & Test Wrong-Turn Recovery

Every single app icon and Settings row inside the phone screen is clickable:

1. **App Drawer (8 icons):** Tap **Settings** inside the glowing green ring — or tap any wrong app (**Contacts**, **Files**, **Messages**, **Phone**, **Photos**, **Clock**, **YouTube**). SARTHI catches the wrong app, speaks *"You opened {App}. Tap Back to return to the App Drawer."*, and highlights **`← Back`**.

2. **Settings (6 rows):** Tap **Display & touch** — or tap any wrong submenu (**Network & internet**, **Connected devices**, **Apps**, **Sound & vibration**, **Wallpaper & style**) to see submenu recovery.

3. **Display & touch (4 rows):** Tap **Display size and text** — or tap **Brightness level / Screen timeout / Dark theme** to test submenu recovery.

4. **Font Size Slider:** Tap **`+`** to enlarge the preview text (`1.00× → 1.15×`). Tapping **`−`** triggers SARTHI's recovery warning (*"That made the text smaller. Tap the plus button to make it larger."*).

<br>

#### 4. Confirm Comfort Hands-Free

Once text grows above starting size, SARTHI asks aloud whether it feels comfortable to read:

- Say **"Yes"**, **"Yes, finish"**, **"हाँ"**, **"ha"**, **"hi"**, **"ठीक है"**, or even Hindi-mode English **"Yes"** (which Whisper transcribes as `"येज़"`) to complete.

- Say **"No"**, **"Keep guiding"**, **"नहीं"**, or **"और बड़ा"** to enlarge one more step.

<br>

#### 5. Live Voice Commands Anytime

While navigating, you can also speak **"Repeat"**, **"Slower"**, **"Back"**, **"Stop"**, or **"Text settings"** hands-free.

<br>
<br>

---

# Part B — Bonus Prototype: Native Android App *(Optional · Not Required)*

In addition to the primary Docker web app above, we also built a native **Android (`in.sarthi.guide`)** prototype that guides users across real Android OS **Settings** using Android's `AccessibilityService` and floating `TYPE_ACCESSIBILITY_OVERLAY` ring.

<details>
<summary><strong>Click to expand Optional Android Setup Instructions (Source Build or Pre-Built APK)</strong></summary>

<br>

### Android Prerequisites
- Keep the **Docker Brain running** from Step 1 (`docker compose up -d --build`).
- Attach an **Android Emulator (`API 36` recommended)** or a **physical Android 11+ phone** with USB Debugging enabled.
- Ensure `adb` is in your `PATH`:
  - **Mac Terminal:** `export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"`
  - **Windows PowerShell:** `cd "$env:LOCALAPPDATA\Android\Sdk\platform-tools"` and use `.\adb`

![Export Android SDK platform-tools PATH on Mac](images/judge/05_adb_path_mac.png)

<br>

---

### Option B1 — Build & Install from Source

1. Check device connection and bridge port `8080` to Docker:
   ```sh
   adb devices
   adb reverse tcp:8080 tcp:8080
   ```

   ![adb reverse port 8080](images/judge/06_adb_reverse.jpg)

2. Build & install from the `android/` subfolder (on Windows PowerShell use `.\gradlew.bat :app:installDebug`):
   ```sh
   cd android
   ./gradlew :app:installDebug
   ```

   ![Gradle installDebug succeeded](images/judge/07_gradle_install_debug.jpg)

3. Launch SARTHI:
   ```sh
   adb shell am start -n in.sarthi.guide/.MainActivity
   ```

*(If opening in **Android Studio**, open the **`Sarthi2.0/android/`** subfolder rather than the outer repo root so the **Run ▶** button activates.)*

<br>

---

### Option B2 — Install the Pre-Built APK (No Android Studio Build Needed)

Using the included `android/app/build/outputs/apk/debug/app-debug.apk`:

- **Mac / Linux:**
  ```sh
  adb devices
  adb reverse tcp:8080 tcp:8080
  adb install -r android/app/build/outputs/apk/debug/app-debug.apk
  adb shell am start -n in.sarthi.guide/.MainActivity
  ```

- **Windows PowerShell:**
  ```powershell
  .\adb devices
  .\adb reverse tcp:8080 tcp:8080
  .\adb install -r android\app\build\outputs\apk\debug\app-debug.apk
  .\adb shell am start -n in.sarthi.guide/.MainActivity
  ```

<br>

---

### Android Walkthrough & Troubleshooting

- **Walkthrough:** Grant **Microphone** & **Live guidance (Accessibility)** permissions → complete 6-step voice onboarding → tap **Try Out Voice Guide** → speak *"I want to increase the font size"* / *"मुझे अपनी font size बढ़ाना है"* → follow the ring across real Android **Settings → Display & touch → Display size and text → `+`** → confirm verbally (`yes` / `हाँ`).
- **`adb devices` shows `unauthorized`:** Tap **Allow USB debugging** on the phone/emulator screen.

  ![adb devices unauthorized example](images/judge/09_adb_unauthorized_example.jpg)

- **Emulator microphone:** Enable **Extended Controls (`...`) → Microphone → Enable Host Microphone Access** (or *Virtual microphone uses host audio input*).

  ![Emulator Extended Controls Microphone setting](images/judge/08_emulator_mic_setting.png)

- **App cannot reach Brain:** Re-run `adb reverse tcp:8080 tcp:8080` after restarting the emulator or reconnecting USB.

</details>
