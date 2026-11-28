# SARTHI — Judge Walkthrough & Quick-Start Guide

**SARTHI** is a voice-first Android accessibility guide built for older adults and first-time smartphone users. Instead of automating taps behind the scenes, SARTHI stays voice-first, draws one glowing ring around the exact control to tap next, explains each step calmly in **English**, **Hindi (हिन्दी)**, or **Tamil (தமிழ்)**, and recovers gracefully when the user taps the wrong app, submenu, or slider button.

This prototype demonstrates an **end-to-end "Increase Font Size" flow starting right from the Android Home screen** in both Hindi and English.

---

## 1. Architecture at a Glance

| Component | Location | Role |
| :--- | :--- | :--- |
| **Android App** (`in.sarthi.guide`) | [`android/`](../android) | Voice UI, permissions gate, Android Accessibility service (`LiveGuide`), glowing ring overlay (`TrialOverlay`), offline-capable `VoiceSimilarityMatrix`, and deterministic `FontSizeGuide`. |
| **Local Brain Server** | [`server/`](../server) | Dockerized FastAPI backend on `127.0.0.1:8080` running persistent `whisper-server` daemons (tiny English + multilingual small Hindi/Tamil), Edge-TTS neural voices with offline Piper ONNX fallback, and WebSocket planner/verifier. |
| **Brain Status Console** | [`console/`](../console) | Lightweight status page served at `http://localhost:8080/` showing Brain health, active Android connections, and speech readiness. |

---

## 2. Start the Local Brain (Docker)

From the repository root with Docker Engine and Docker Compose installed:

```sh
docker compose up -d --build
```

Verify the Brain is healthy and inspect the status page:

```sh
curl -fsS http://127.0.0.1:8080/healthz
# Expected: {"status":"ok"}

curl -fsS http://127.0.0.1:8080/v1/status
# Expected: {"brain":"online","protocol":"v1",...}
```

Open [http://localhost:8080/](http://localhost:8080/) in a browser to see **"Sarthi Brain is ready."**

> [!NOTE]
> The first Docker build downloads `whisper.cpp` models (`ggml-tiny.bin` and `ggml-small-q5_1.bin`) and Piper ONNX voice models. Subsequent restarts reuse the cached image layers and start in seconds.

---

## 3. Run the Android Prototype

### Prerequisites
- **JDK 17**, **Android SDK Platform 36**, **Build Tools 35.0.0** (`ANDROID_HOME` configured)
- An Android emulator (`API 36` recommended) or USB-debugging Android phone with host microphone input enabled:
  - In Android Studio / Emulator Extended Controls: **Microphone → Virtual microphone uses host audio input**
  - On macOS: verify System Settings **Privacy & Security → Microphone** allows the emulator and the active input device is your intended mic.

### Build, Bridge, Install & Launch

```sh
# 1. Forward port 8080 from the emulator/device to the Docker Brain
adb reverse tcp:8080 tcp:8080

# 2. Build and install the debug APK
cd android
./gradlew :app:installDebug

# 3. Launch Sarthi
adb shell am start -n in.sarthi.guide/.MainActivity
```

*(If running on an already-configured emulator where Accessibility was toggled off during reinstall, enable **SARTHI / Live guidance** in Android Accessibility settings or via the in-app permission prompt.)*

---

## 4. End-to-End Prototype Demo Flow

### Step 1 — Launch Permissions Pop-Up
- Immediately at app launch (over the Splash screen), Sarthi presents **Allow Sarthi Permissions** covering both **Microphone access** and **Live guidance service** (Accessibility).
- You can approve right away or skip for now.

### Step 2 — Voice Onboarding (6 Steps)
- **Pages 1–3:** Quick visual introduction to how Sarthi guides one step at a time without tapping or typing without consent.
- **Page 4 (Language):** Sarthi asks which language feels comfortable. Say **"Hindi"**, **"English"**, or **"Tamil"** (phonetic transcription rescues like `"HINTI"` / `"हिन्टी"` automatically resolve to Hindi).
- **Page 5 (Name):** Say your name (or tap/type/skip).
- **Page 6 (Age):** Say your age (e.g., `"65"`, `"पैंसठ"`) or `"skip"`.

### Step 3 — Pre-Home Permissions Gate
- Before entering the Home screen, if Microphone or Accessibility was skipped earlier, Sarthi stops at **One quick step before Home** until both are enabled.

### Step 4 — Center "Try Out" & Floating Home Pop-Up
1. On Sarthi's revamped **Home** screen, tap the centered **"Try Out Voice Guide"** button (or central green wave orb).
2. Sarthi minimizes straight to the **Android Home screen** and opens only the expanded floating **Sarthi pop-up** asking what you want to do.
3. Speak either:
   - **Hindi / Hinglish:** *"मुझे अपनी font size बढ़ाना है"* (or *"अक्षर बड़े करने हैं"*)
   - **English:** *"I want to increase the font size"*

### Step 5 — Live Navigation & Fallback Recovery
Follow Sarthi's voice and green highlight ring all the way from the Home screen:
1. **Home Screen:** Swiping up opens the App Drawer (`font_swipe_apps`).
2. **App Drawer:** Bright ring highlights the **Settings** icon (`font_tap_settings`).
3. **Settings Root:** Prompts you to scroll down to **Display & touch** / **Display** (`font_scroll_settings`), then highlights the row.
4. **Inside Display:** Prompts you to scroll to **Display size and text** (`font_scroll_display`), then highlights it.
5. **Font Size Controls:** Highlights the **`+` (Make larger)** button beside **Font size** (`font_increase`).
6. **Comfort Confirmation:** Once system `font_scale` increases above baseline, Sarthi asks *"देखिए, अक्षर अब बड़े हो गए हैं! क्या यह आकार पढ़ने में आरामदायक है?"* / *"The text is larger. Is this comfortable to read?"*.
   - Say **"हाँ"**, **"haa"**, **"ठीक है"**, or **"yes"** to finish.
   - Say **"नहीं"**, **"और बड़ा"**, or **"no"** to keep making text larger.

#### Fallbacks You Can Test Live
- **Open the wrong app from Home/Drawer** (e.g., Chrome or Play Store): Sarthi detects you are outside Settings and guides you back (`font_wrong_app`).
- **Tap the wrong Settings category** (e.g., **Apps** or **Network & internet**): Sarthi highlights the top-left **Navigate up (←)** back arrow (`font_wrong_submenu`).
- **Tap `-` instead of `+`:** Sarthi immediately warns you that text got smaller and keeps the ring on `+` (`font_tapped_smaller`).
- **Tap another control on the same screen:** Sarthi reminds you to tap inside the bright green ring (`font_wrong_tap`).

---

## 5. Additional Documentation in `docs/`
- [**Codebase Summary**](CODEBASE_SUMMARY.md) — Fast file-by-file map of Android, Brain Server, and Console modules.
- [**SDLC Architecture & Flow Diagrams**](DIAGRAMS.md) — System architecture, state machines, sequence diagrams, navigation recovery flow, and privacy boundaries.
- [**SDLC Test Plan, APIs & Runbook**](SDLC_TEST_AND_DEPLOYMENT.md) — Requirements traceability, REST/WebSocket contract, test suite breakdown, and judge-day troubleshooting.
