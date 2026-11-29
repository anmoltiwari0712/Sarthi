# SARTHI — Architecture & Flow Diagrams

Clean diagrams representing **Part A (Primary Interactive Voice Web App + Local Brain)** and **Part B (Optional Native Android Prototype)**.

---

## 1. System Overview (Part A Web App, Brain Server & Optional Part B Android)

```mermaid
flowchart LR
    User["User\n(Voice + Touch)"] --> WebApp
    User -.-> Android

    subgraph WebApp["Part A (Primary): Interactive Web App (:8080)"]
        WebUI["SarthiPhoneApp\n(All Controls Clickable + Recovery)"]
        WebVAD["AlwaysOnMic VAD (16 kHz)\n+ voiceSimilarityMatrix.ts"]
    end

    subgraph Brain["Local Brain (Docker :8080)"]
        FastAPI["FastAPI Server (main.py)\n& Web App Bundle (public/)"]
        Whisper["whisper-server Daemons\ntiny :18081 (en) + small :18082 (hi/ta, ac>=512)"]
        TTS["Neural TTS\nEdge-TTS + Female Piper ONNX"]
        Planner["Session & Planner\n(session.py, planner.py, verifier.py)"]
    end

    subgraph Android["Part B (Optional Prototype): Android App (in.sarthi.guide)"]
        UI["PermissionsGate + 6-Step Voice Onboarding + Home"]
        Overlay["LiveGuide AccessibilityService + TrialOverlay"]
    end

    WebApp <-->|"Voice HTTP (/v1/voice/transcribe & /v1/voice/speak)"| Brain
    Android <-.->|"adb reverse tcp:8080\nVoice HTTP + Guidance WS"| Brain
    Brain <-.->|"HTTP /api/chat (Optional Ollama)"| Ollama["Host Ollama (:11434)"]
```

<br>

---

## 2. Part A — Always-On Voice Flow (Web App at `http://localhost:8080/`)

```mermaid
sequenceDiagram
    actor User
    participant UI as SarthiPhoneApp
    participant VAD as AlwaysOnMic (voice.ts)
    participant Brain as Docker Brain (:8080)
    participant Matrix as voiceSimilarityMatrix.ts

    User->>UI: Clicks "Try Out Voice Guide"
    UI->>VAD: Acquire single continuous mic stream
    UI->>Brain: POST /v1/voice/speak (sequential prefetch)
    Note over UI,VAD: Mic paused during TTS playback
    Brain-->>User: Spoken Hindi / English / Tamil prompt
    Note over UI,VAD: 180ms after audio ends (or ttsWatchdog), mic unpauses
    User->>VAD: Speaks naturally (e.g. "मुझे अपनी font size बढ़ाना है" / "येज़")
    Note over VAD: 380ms pre-roll + silence cutoff (1050ms goal / 650ms confirm), resampled to 16 kHz
    VAD->>Brain: POST /v1/voice/transcribe
    Brain-->>UI: Transcript from whisper-server
    UI->>Matrix: Exact/Regex -> Weighted acoustic rescue
    Matrix-->>UI: Matched goal, command, or Yes/No confirmation
```

<br>

---

## 3. Showcased Interactive Font-Size & Recovery Flow

```mermaid
flowchart TD
    Home["Sarthi Home Screen\nClick 'Try Out Voice Guide'"] --> Ask["Always-On Voice Prompt\nSpeak English / Hindi / Tamil goal"]
    Ask -->|Mis-heard words| Matrix["VoiceSimilarityMatrix Rescues\n(e.g. 'फाँई साईज' -> font size)"] --> Drawer
    Ask -->|Matched| Drawer["App Drawer (8 clickable icons)\nHighlight 'Settings'"]

    Drawer -->|Wrong app tapped| AppBack["Wrong-App Recovery\nHighlight '← Back'"] --> Drawer
    Drawer -->|Settings| Settings["Settings (6 clickable rows)\nHighlight 'Display & touch'"]

    Settings -->|Wrong row tapped| SubBack["Submenu Recovery\nHighlight '← Back'"] --> Settings
    Settings -->|Display & touch| Display["Display & touch (4 clickable rows)\nHighlight 'Display size and text'"]

    Display -->|Wrong row tapped| DispBack["Display Recovery\nHighlight '← Back'"] --> Display
    Display -->|Display size and text| Slider["Font Size Slider\nHighlight '+' button"]

    Slider -->|"Tapped '-'"| Warn["Warn text shrunk\nKeep ring on '+'"] --> Slider
    Slider -->|"Tapped '+'"| Comfort["Comfort Check:\n'Is this comfortable to read?'"]

    Comfort -->|"No / नहीं / और बड़ा"| Slider
    Comfort -->|"Yes / हाँ / ha / hi / येज़"| Done["Verified Completion (1.00× -> 1.15×+)"]
```

<br>

---

## 4. Part B — Optional Android Prototype Architecture & Flows

<details>
<summary><strong>Click to expand Optional Android Voice Sequence & General WebSocket Guidance Diagrams</strong></summary>

<br>

### A. Android Hands-Free Turn Sequence (`BrainVoice.kt` + `SpeechTurnQueue.kt`)

```mermaid
sequenceDiagram
    actor User
    participant App as Android (LiveGuide / Onboarding)
    participant VAD as BrainVoice (Recording VAD)
    participant Brain as Docker Brain (:8080)
    participant Matrix as VoiceSimilarityMatrix

    App->>Brain: POST /v1/voice/speak (or play from LruCache)
    Brain-->>User: Spoken instruction (Edge-TTS / Piper WAV)
    Note over App,VAD: 130ms after audio ends, mic opens hands-free
    User->>VAD: Speaks reply (16 kHz PCM16)
    Note over VAD: Stops after 400ms silence; drops noise peak < 1400
    VAD->>Brain: POST /v1/voice/transcribe
    Brain-->>App: Transcript text (whisper-server)
    App->>Matrix: Regex check -> Weighted similarity rescue
    Matrix-->>App: Matched goal, language, command, or "haa"
```

<br>

### B. General Brain WebSocket Guidance Loop (Non-Font-Size Tasks)

```mermaid
sequenceDiagram
    participant App as LiveGuide (Android)
    participant Brain as session.py + planner.py + verifier.py
    participant LLM as Ollama (Optional)

    App->>Brain: GET /v1/pairing -> WS /v1/session (session.start)
    App->>Brain: turn (goal + redacted elements)
    alt mode=ollama & configured
        Brain->>LLM: JSON-schema control pick + relevance check
        LLM-->>Brain: Selected control ID
    else keyless / fallback
        Brain->>Brain: Normalized label token match
    end
    Brain-->>App: step (caption, say, target ID)
    App->>Brain: observation (click/scroll + new screen)
    Brain-->>App: verdict + next step (or GUIDE_BACK recovery)
```

</details>
