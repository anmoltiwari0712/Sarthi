# SARTHI — SDLC Architecture & Prototype Flow Diagrams

Clean, readable diagrams representing strictly what is built and showcased in **Sarthi2.0**.

---

## 1. System Overview (Part A Web App, Part B Android App, Docker Brain & Ollama)

```mermaid
flowchart LR
    User["User\n(Voice + Touch)"] --> WebApp
    User --> Android

    subgraph WebApp["Part A: Interactive Web App (http://localhost:8080)"]
        WebUI["SarthiPhoneApp\n(All Controls + Recovery)"]
        WebVAD["AlwaysOnMic VAD\n+ voiceSimilarityMatrix.ts"]
    end

    subgraph Android["Part B (Optional): Native Android App (in.sarthi.guide)"]
        UI["Screens & Center Try-Out\n(MainActivity, HomePage, PermissionsGate)"]
        VoiceDet["Voice Detection (VAD) & Cache\n(BrainVoice + SessionMicrophone)"]
        NLU["Word Matrix & Font Guide\n(VoiceSimilarityMatrix + FontSizeGuide)"]
        Overlay["Floating Pop-Up & Ring\n(LiveGuide + TrialOverlay)"]
    end

    WebApp <-->|"Voice HTTP (/v1/voice/*)"| Brain
    Android <-->|"adb reverse 127.0.0.1:8080\nVoice HTTP + Guidance WebSocket"| Brain

    subgraph Brain["Sarthi's Brain (Docker :8080)"]
        FastAPI["FastAPI Server (main.py)\n& Interactive Web App (public/)"]
        Whisper["Speech-to-Text (whisper-server)\ntiny (en) + small (hi/ta, ac>=512)"]
        TTS["Text-to-Speech\nEdge-TTS Neural + Female Piper ONNX"]
        Planner["Session & Planner\n(session.py, planner.py, verifier.py)"]
    end

    Brain <-.->|"HTTP /api/chat\n(Optional: host.docker.internal:11434)"| Ollama["Ollama (Host :11434)\nOptional Local LLM"]
```

---

## 2. Showcased Prototype Flow (Launch → Font Size → Finish)

```mermaid
flowchart TD
    Launch["Launch Sarthi App"] --> Popup["Launch Permissions Pop-Up\n(Mic + Live Guidance Accessibility)"]
    Popup --> Onboard["6-Step Voice Onboarding\n3 Intro Cards -> Language -> Name -> Age"]
    Onboard --> Gate{"Both Permissions\nApproved?"}
    Gate -->|No| PreHome["Permissions Gate Screen\n(Approve Mic & Accessibility)"]
    PreHome --> Home["Sarthi Home Screen\nTap Center 'Try Out Voice Guide'"]
    Gate -->|Yes| Home

    Home --> Minimize["Sarthi Minimizes to Android Home\nOpens Expanded Floating Pop-Up"]
    Minimize --> AskGoal["Speak Goal:\n'I want to increase the font size' /\n'मुझे अपनी font size बढ़ाना है'"]
    AskGoal -->|Unrecognized| RetryGoal["Play Helpful Fallback\nListen Again"] --> AskGoal
    AskGoal -->|Matched| Drawer["Guide Step 1:\nSwipe up to App Drawer"]

    Drawer --> SettingsIcon["Guide Step 2:\nTap Highlighted 'Settings' Icon"]
    SettingsIcon --> DisplayRow["Guide Step 3:\nScroll Settings -> Tap 'Display & touch'"]
    DisplayRow --> TextRow["Guide Step 4:\nScroll Display -> Tap 'Display size and text'"]
    TextRow --> PlusBtn["Guide Step 5:\nTap Highlighted '+' beside Font Size"]
    PlusBtn --> Comfort["Comfort Check:\n'Is this comfortable to read?'"]

    Comfort -->|"No / नहीं / और बड़ा"| PlusBtn
    Comfort -->|"Yes / haa / हाँ / ठीक है"| Done["Finish & Close Guidance"]
```

---

## 3. Hands-Free Voice Turn Sequence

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

---

## 4. Font-Size Wrong-Click Fallbacks (Recovery Flows)

```mermaid
flowchart LR
    Action["User Action During Guidance"] --> Case1["Opened Wrong App\nfrom Home/Drawer"]
    Action --> Case2["Tapped Wrong Row\nin Settings (e.g. Apps)"]
    Action --> Case3["Tapped '-' Instead of '+'\non Font Size Slider"]
    Action --> Case4["Tapped Wrong Control\non Same Screen"]

    Case1 --> Fix1["font_wrong_app:\nTell user to return Home / Settings"]
    Case2 --> Fix2["font_wrong_submenu:\nRing top-left Back arrow (Navigate up)"]
    Case3 --> Fix3["font_tapped_smaller:\nWarn text shrunk & keep ring on '+'"]
    Case4 --> Fix4["font_wrong_tap:\nRemind to tap inside green ring"]
```

---

## 5. General Brain WebSocket Guidance Loop (Non-Font-Size Tasks)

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
