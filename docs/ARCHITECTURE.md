# SARTHI system design and call reference

**Implemented system · 28 November 2026 · source revision `7220dbe`**

SARTHI helps someone operate their own Android phone. The user says what they want, hears one instruction, and taps the highlighted control. Three pieces have different jobs. **The APK sees the phone. The Brain turns a goal and a screen into a checked instruction. Ollama runs the language model the Brain can consult.** The browser is a second way to exercise the Brain with recorded screens. One important exception runs on the phone itself: the increase-font-size demo.

## Start here   What happens on the judge’s laptop

The judge runs `docker compose up` from the project folder and opens `http://localhost:8080` in a browser. **Docker starts the judge’s own copy of the Brain and serves the website.** Here, “localhost” means the judge’s laptop. Your development Mac can be switched off. To try language-model planning, the judge also starts Ollama on their laptop, installs the configured Llama model and gives the Brain its address.

```mermaid
flowchart TB
    Phone["SARTHI Android app<br/>Sees the real phone screen"]
    subgraph Laptop["Judge's laptop"]
        Browser["Web browser<br/>Shows recorded Android screens"]
        subgraph Docker["Started together by Docker Compose"]
            Brain["SARTHI Brain on port 8080<br/>Serves the website and checks each step"]
            Whisper["Whisper<br/>Speech to text"]
            Piper["Piper<br/>Text to spoken audio"]
        end
        Ollama["Ollama on port 11434<br/>Runs the optional Llama model"]
    end
    Browser <-->|"HTTP: send goal and screen, receive guidance"| Brain
    Phone <-->|"ADB bridge: voice calls and live guidance"| Brain
    Brain <-->|"Recorded voice in, words back"| Whisper
    Brain <-->|"Instruction in, audio back"| Piper
    Brain <-->|"Local AI: send possible actions, receive a suggestion"| Ollama
```

**Read one request through the arrows.** Imagine the judge selects **Local AI** on the website and types **“Open Timer.”**

1. **Browser → Brain.** The browser sends the goal and the controls on the captured Clock screen. Typing skips speech recognition.
2. **Brain → Ollama → Brain.** The Brain asks which available action fits. Llama selects Timer. The Brain checks that the suggestion belongs to the current screen and builds the instruction “You can tap Timer.”
3. **Brain → Browser.** The browser receives the instruction and highlights Timer. For spoken output it separately requests audio from the Brain, which uses Piper. The person hears the instruction and chooses whether to tap.
4. **Browser → Brain again.** After a simulated tap, the browser sends the resulting captured screen. The Brain reports whether the expected change occurred. On Android, the APK fills the browser’s role in this loop using the actual screen before and after the person’s tap.

| What the judge wants to try | What they run | Who chooses the next step |
|---|---|---|
| Web demo with basic guidance | Docker and a browser | The Brain matches words in the goal to visible control labels. |
| Web demo with Local AI | Docker, a browser, and configured Ollama with the model installed | Llama suggests a step. The Brain checks it. |
| Android font-size voice demo | Docker, the APK on a phone or emulator, and an ADB connection | The phone finds the font control and checks the actual font scale. Docker supplies speech. Ollama can be off. |
| General Android guidance with Local AI | Docker, the APK, ADB, and configured Ollama with the model installed | The APK sends live controls to the Brain. The Brain consults Llama when a model decision is needed and sends guidance back. |

**How a phone finds the laptop.** With an authorized phone connected by USB, run `adb reverse tcp:8080 tcp:8080` on the laptop. This connects port 8080 on the phone to port 8080 on the laptop. The APK can then reach the Brain while Settings is open and the laptop’s browser is closed. An Android emulator uses the same command without a physical cable.

## Where each component lives

![SARTHI deployment diagram showing the web and Android connections to Docker and the optional host model](sarthi-connections.png)

| Component | Runtime and location | Responsibility |
|---|---|---|
| Android APK | Kotlin, Jetpack Compose, OkHttp 4.12.0, Java 17. Minimum API 30, compile and target API 36. Installed on a phone or emulator. | Capture a spoken goal, inspect the foreground accessibility tree, redact it, show the ring, speak and listen, and observe the user's action. |
| Web Console | React 19.1, TypeScript 5.8, Vite 7.3. Node 22 builds static assets. The browser executes them. | Try a goal against captured Android controls, choose a suggested option, simulate a tap, inspect the verdict, or browse a recorded replay. |
| Brain | One Compose service named `brain`. Uvicorn serves FastAPI on container port 8080. Python 3.12, FastAPI 0.115.12, Pydantic 2.11.7. | Serve the Console, accept both clients' requests, filter screens, plan one step, validate choices, verify observations, and hold live session state in process memory. |
| Speech engines | Inside the Brain image. Whisper.cpp 1.7.6 runs transcription. Piper 1.3.0 runs speech synthesis. | Audio becomes text on input. Instruction text becomes WAV audio on output. Both clients use the same two HTTP endpoints. |
| Ollama and Llama | A separately running Ollama service on the development Mac loads the installed model tagged `llama3.2:latest`. The tag is configurable. | Ollama is the model server. Llama interprets a text goal against the actions available on this screen. The Brain owns the prompt, calls Ollama, and checks its answer. |

**What “localhost” means.** On the judge’s laptop, Docker publishes the Brain at `127.0.0.1:8080`. The judge opens `http://localhost:8080` there. On the phone, the same address points back to the phone. Android Debug Bridge (ADB) forwards that device port to the judge’s computer. Inside the container, localhost points back to the container. To reach Ollama, the Brain therefore uses a *host address*. The observed Colima configuration was `http://host.lima.internal:11434`. Docker Desktop’s configured default is `http://host.docker.internal:11434`. Only the Brain needs to know that address. [Compose configuration](../docker-compose.yml) · [Image build](../Dockerfile) · [Android build](../android/app/build.gradle.kts)

## Journey one   Try a goal in the browser

1. The browser loads `/` and the built JavaScript and CSS from the Brain. Startup requests provider status and a sample turn. Try-it loads a library of captured screens, their known destinations, and replay entries. Opening connection details polls the count of paired live sessions every three seconds.
2. The user selects a captured Clock screen and types “Open Timer”, or records it. Recording adds one transcription call. Try-it sends the goal, language, mode, current capture and up to eight previous outcomes to `POST /v1/plan`. The default is keyless. Choosing **Local AI** requests Ollama.
3. The Brain returns a decision. The Console draws its target, shows its source and caption, and requests speech for its spoken text. If the step asks a choice, selecting an option calls `POST /v1/choice`, which returns a new step.
4. A simulated tap resolves the selected control through the capture’s destination map. A missing destination leaves the same capture in view. The Console sends the before screen, current step, tap and resulting screen to `POST /v1/verify`. It displays the verdict, keeps the latest eight outcomes, and can request another step. Changing the goal resets the local history. Recorded replay reads the stored trace. It does not require a phone or a new model decision.

**An actual response.** On November 28 the running Brain returned `GUIDE_TAP` for control `n23` (Timer) on snapshot `m1-1964337`. Its caption was “Try tapping ‘Timer’”, its spoken instruction was “You can tap Timer”, and its expected outcome was `screen_changed=true`. The receipt reported `provider=ollama`, `detail=validated`, one planner attempt and 5,631 ms. That duration is one observation. The tap opens the captured Timer tab. Starting a real countdown is a different outcome. [Console implementation](../console/src/BrainConsole.tsx) · [Browser microphone](../console/src/voice.ts)

## Journey two   Follow a general goal on Android

A **snapshot** is a description of one visible screen. A **step** names one suggested action on that snapshot. An **observation** describes what the phone saw after the person acted. Android uses a persistent two-way connection, called a WebSocket, so the Brain can keep the goal and recent outcomes together. The sequence starts after the user accepts setup and starts a general task.

```mermaid
sequenceDiagram
    actor U as Person
    participant A as Android APK
    participant B as Docker Brain
    participant M as Host Ollama
    U->>A: Speak a goal and finish recording
    A->>B: POST /v1/voice/transcribe with audio
    B-->>A: Recognized text for review
    U->>A: Start guidance
    A->>B: GET /v1/pairing
    B-->>A: Pairing code
    A->>B: Open /v1/session and send session.start with code
    B-->>A: Session ID and idle timeout
    A->>B: turn with goal and redacted snapshot
    opt Local AI requested and policy permits planning
      B->>M: POST /api/chat to select an available step
      M-->>B: Selection
      opt Selection names a control
        B->>M: POST /api/chat to check relevance
        M-->>B: Boolean answer
      end
    end
    B-->>A: step with target, expectation, caption and spoken text
    A->>B: POST /v1/voice/speak
    B-->>A: WAV audio
    A-->>U: Speak and highlight
    U->>A: Tap underlying app
    A->>B: observation with step ID, gesture and fresh screen
    B-->>A: Verdict, plus a new decision when appropriate
```

**What the device sees.** Android’s accessibility service reads visible controls, their roles, actions and screen bounds. It avoids reading editable values, groups adjustment buttons with slider labels, and stops traversal on a password node or when depth exceeds 40 or nodes exceed 700. The service samples about every 250 ms. It waits for roughly 450 ms of stability before sending ordinary updates, allows one pending decision, and checks a returned snapshot ID before drawing. The ring lets touches pass to the foreground app. Click and scroll events with matching bounds can identify the control the user operated. The wire format also supports actions such as typing and long press, but gesture evidence varies by device and control.

**Who owns state.** The APK retains the goal, language, current snapshot, pending gesture and current instruction. The server owns the paired session ID, previous request and decision, recent outcomes, a pending tap and a recovery destination. A socket loss starts a new pairing attempt with exponential delays from one to eight seconds. The phone resubmits the current goal and screen. The previous server history expires with the old connection. The browser operates independently and can be closed throughout the phone demo. [Live guide](../android/app/src/main/java/in/sarthi/guide/LiveGuide.kt) · [Connection](../android/app/src/main/java/in/sarthi/guide/BrainConnection.kt) · [Screen reader](../android/app/src/main/java/in/sarthi/guide/TrialScreen.kt)

## Journey three   Increase font size from Android Settings

This is the strongest end-to-end demo and the exception to the general planner sequence.

1. **Hear the goal.** Android sends a short recording to Whisper via the Brain. The user can edit the transcript. Starting the task checks for a text-size subject and an increase request, excludes selected conflicting terms and resolves the system Settings app. A match activates the local font guide and records the starting system font scale.
2. **Find the control.** The guide examines the current Settings screen for known destinations such as Display and Display size and text. On the adjustment page it associates the enabled plus with the vertical bounds of the Font size slider. Display size has its own plus and changes a different value. Android highlights the correct control and calls the Brain for speech. This route opens no planning socket and makes no Ollama call.
3. **Recover.** On the wrong Settings page, the instructions offer Back or Text settings. In another app, the guide retains the goal and offers a return. An Android settings intent can reopen the text panel. If the plus is ambiguous, the guide can suggest moving the slider. At maximum it explains the limit. Some device-specific branches still need physical-phone checks.
4. **Check completion.** The person taps. Android reads `Settings.System.FONT_SCALE` again. Only a value above the baseline triggers the comfort question. A spoken “keep guiding” is transcribed, recognized by local reply rules and sets a new baseline. A clear “yes” produces the closing instruction and ends the session. Unclear comfort replies can prompt clarification. The circle expands for captions and touch controls.

The emulator demonstrated a change from 1.00 to 1.15, recovery through Sound and Clock, and continued visual guidance during a USB interruption. Generated replies exercised continue and finish. The full human spoken journey and broader Hindi, Tamil and manufacturer-specific coverage remain review items. [Font guide implementation](../android/app/src/main/java/in/sarthi/guide/FontSizeGuide.kt) · [Demo evidence](evidence/m5/FONT_SIZE.md)

## Inside the Brain

**The Brain is ordinary application code with an optional model call.** The provider produces a suggestion. Deterministic code decides what data can be used, what actions are legal, what instruction to render, and what counts as an observed change.

1. **Gate the request.** Sensitive goals, screens and selected unsafe actions yield `CANNOT_HELP`. Hidden or unreadable screens also yield a limit. A dialog yields `WAIT`. Recovery can yield Back, wait or clarification before model selection.
2. **Build a menu.** Normalize text and redact identifier-like strings. Remove unusable controls, inherit labels when appropriate, replace editable labels with “Text field”, sort by position, and keep at most 150 controls. For each supported capability the adapter creates a menu entry such as `GUIDE_TAP 3 | Timer`, mapped internally to the actual control ID. Other entries permit clarification or refusal. Completion checking becomes an option when history exists.
3. **Call Ollama if requested.** The adapter sends `POST /api/chat` with the configured model tag, a system instruction, and a user message containing the goal, language, allowed steps and bounded history. It requests a JSON selection from an enumeration, temperature zero and a non-streamed response. On a target selection, a second chat request asks if that control is relevant to the goal and expects a Boolean. The Brain maps the selection back to an ID and expectation. The model receives the filtered action menu, not audio, screenshots or raw Android nodes.
4. **Handle failure and ambiguity.** An invalid proposal can receive one retry. A transport failure can fall back immediately. The keyless matcher scores word overlap with visible labels, asks a choice for ties, and requests clarification for no match. An explicit label can resolve a model clarification. Duplicate labels and repeated failed steps receive additional checks. The Brain generates localized caption and speech strings from the selected action.
5. **Verify the observation.** The verifier compares the old screen and step with the new screen and gesture. Targets must belong to the original screen. A screen fingerprint uses package, keyboard, dialog and filtered control properties, so regenerated control IDs alone do not imply change. The general predicates are screen change, keyboard visibility, editable focus and package change. Even a correctly observed transition can lead to a page that does not accomplish the overall goal.

**Reading the receipt.** `attempts` counts planner attempts. One attempt may include two HTTP chat calls. `provider` describes the decision source (`ollama`, `keyless`, `policy`, or `user` for a chosen option; the schema also permits `test`). `detail` explains cases such as `provider_fallback` or `ambiguous_label`. `latency_ms` measures planning time. The protocol returns a checkable expectation; it exposes no calibrated confidence score. [Planner](../server/sarthi/core/planner.py) · [Model adapter](../server/sarthi/providers.py) · [Prompt](../server/sarthi/prompts/step-v1.txt) · [Verifier](../server/sarthi/core/verifier.py)

**One selection across three interfaces.** Suppose a filtered screen has one clickable button named Timer. Below are abbreviated excerpts from the three different messages for that example. The menu number is assigned for this request. The element ID belongs to the supplied snapshot.

```text
Client → Brain       goal="Open Timer", screen.elements=[{id:"n23", label:"Timer", clickable:true, …}]
Ollama → Brain       message.content='{"selection":"GUIDE_TAP 1 | Timer"}'
Brain → client       step.kind="GUIDE_TAP", step.target="n23", step.say="You can tap Timer."
```

The model chooses a menu entry. The Brain supplies the target ID and localized wording. Android already has that element’s bounds, so it can draw a ring without sending another request. If the screen changes first, Android discards the late decision.

## HTTP call reference

Paths beginning with `/v1` below belong to the Brain. Planning requests are JSON. HTTP plan, choice and verify requests are stateless; the caller supplies the required context on every call.

| Method and path | Caller and request | Response and purpose |
|---|---|---|
| GET `/` and static assets | Browser opens the published port | Compiled Console HTML, JavaScript and CSS. |
| GET `/healthz` | Compose health check or operator | `{"status":"ok"}` establishes that the server responds. Compose checks every 5 s with a 3 s timeout and 12 retries. |
| GET `/v1/status` | Console startup or operator | Brain status, protocol, default mode, planner readiness and Ollama tag/state. When a tag is configured the adapter queries the model server. Readiness indicates that the tag is available. A planning request exercises inference. |
| GET `/v1/examples/turn` | Console startup and test scripts | Example utterance, screen, step and observation for the foundation preview. |
| GET `/v1/demo` | Console Try-it and replay | Recorded screen library, destination mappings and replay trace. |
| GET `/v1/connections` | Console connection details | `{"active_sessions":N}` counts currently paired planning sockets. No phone screen or audio appears in this response. |
| POST `/v1/plan` | Console or test client sends Plan | Decision and provider receipt. The default mode is keyless. |
| POST `/v1/choice` | Console sends goal, language, screen, previous step and selected ID | Valid offered selection becomes a new decision. Expired or invalid choice can return 409. |
| POST `/v1/verify` | Console sends before screen, issued step and observation | A verdict string inside `{"verdict":...}`. The caller can use the verdict in a subsequent plan. |
| GET `/v1/pairing` | Android requests a code | Process-scoped pairing code with `Cache-Control: no-store`. Disallowed browser origin returns 403. |
| POST `/v1/voice/transcribe?language=en-IN` | Either client sends raw mono PCM16, 16 kHz, little-endian, `application/octet-stream` | `{"text":"…"}`, at most 500 characters. Language defaults to English. Other supported tags are `hi-IN` and `ta-IN`. |
| POST `/v1/voice/speak` | Either client sends `{"text":"You can tap Timer.","language":"en-IN","slow":false}` | WAV bytes, `audio/wav`, no-store. Text must contain 1–650 characters. |
| GET `/docs`, `/redoc`, `/openapi.json` | Developer or reviewer | FastAPI’s generated HTTP references. The live socket protocol is documented below. |

**Outbound calls from the Brain to Ollama.** `GET /api/tags` compares the configured tag against installed model names (2 s timeout). `POST /api/chat` performs selection and conditional relevance checking (12 s timeout per request). A missing tag, unreachable service or incompatible output can leave the web and speech paths working while general planning uses a fallback. A paid API key alone enables no cloud adapter. Package and model downloads during Docker build are separate from these runtime calls. [API routes](../server/main.py) · [Speech routes](../server/sarthi/speech.py) · [Provider implementation](../server/sarthi/providers.py)

## Running M2 protocol

The live protocol introduced in M2 now powers general Android sessions. Connect to `ws://127.0.0.1:8080/v1/session`. Each message is a JSON object with `version: 1`, `session_id`, `type`, and `payload`. The following example uses placeholders for the pairing code and IDs.

```json
{"version":1,"session_id":"new","type":"session.start","payload":{"pairing_code":"<code from HTTP>"}}
```

| Client message | Payload | Server reply and state |
|---|---|---|
| `session.start` | Pairing code | `session.start` envelope with assigned session ID and `expires_in_seconds:1800`. Use the assigned ID thereafter. |
| `turn` | Same Plan body as HTTP | `step` envelope whose payload contains the decision. The server supplies its own stored history. A changed goal clears prior history and recovery destination. |
| `observation` | Current screen, `after_step`, optional user action | `step` envelope with a verdict. Unchanged and pending states can return only the verdict. A settled transition generally carries a new decision too. |
| `choice` | `step_id`, `snapshot_id`, `selected_id` | A fresh user-selected step if it belongs to the current choices. |
| `command` | `{"command":"repeat"}`, `{"command":"continue","step_id":"…"}`, or `{"command":"stop"}` | Returns existing step for repeat, replans via clarification on a current general confirmation, or ends the session. Android also implements ordinary speech replay locally. |
| `session.end` | Empty object | Acknowledges end and closes. Closing the client socket also releases server session state. |

A client has 20 seconds to send the first envelope. An incorrect pairing code closes with 1008. A wrong browser origin is rejected before pairing. Malformed or stale messages can return an `error` envelope with `code: invalid_message`. Idle expiry closes with 1001. The server removes the ID from its active set when the connection ends. Pairing codes last for the Brain process lifetime; this local pairing mechanism would need replacement for public multi-user access. [Session implementation](../server/sarthi/session.py) · [Android socket client](../android/app/src/main/java/in/sarthi/guide/BrainConnection.kt)

## Data shared across the boundary

| Object | Fields and guarantees |
|---|---|
| Screen | `schema: sarthi.screen/v1`, `snapshot_id`, app `package`, `ime_visible` (keyboard visibility), list of elements. Optional screen size and hidden, sensitive or dialog flags. Up to 700 elements, each ID unique within the snapshot. |
| Element | ID, label, role, four bounds in screen pixels (left, top, right, bottom), clickable/editable/scrollable flags. Optional long-click, enabled, focused, password and parent fields have defaults. The Android serializer sends a subset. |
| Plan | Goal (1–500 characters), screen, language (default `en-IN`), mode (default `keyless`), up to eight history entries. Each history entry holds a step kind, control label and verdict. |
| Step | `schema: sarthi.step/v1`, unique `step_id`, source `snapshot_id`, kind, optional target, up to three choices, optional expectation, visual caption and spoken sentence. |
| Observation | `schema: sarthi.observation/v1`, prior `after_step`, fresh screen, optional `user_action` with action type and optional element ID. The step reference prevents a late tap from advancing the wrong instruction. |
| Decision | Step plus provider, detail, planning latency in ms and attempt count. Extra fields in these protocol models are rejected. |

**Action vocabulary.** The model menu can offer tap, type, scroll or long press when a control advertises the corresponding capability. The protocol also represents Back, Home, choice, clarification, success check, refusal and wait. Some of these are generated by policy or user handling. Support in the schema alone does not establish a tested journey.

**A runnable first request.** Start Docker first. Run these commands on the same laptop. The first fetches the captured Clock screen with a Timer control. The second requests one live model decision from that screen. With the model unavailable, inspect the returned provider to see whether the fallback answered. The example requires `curl` and `jq`.

```sh
curl -fsS http://localhost:8080/v1/demo |
  jq '{goal:"Open Timer", language:"en-IN", mode:"ollama",
       screen:(first(.screens[].screen | select(any(.elements[]; .label == "Timer"))))}' |
  curl -fsS -H 'Content-Type: application/json' --data-binary @- http://localhost:8080/v1/plan
```

Use the checked-in sample to see a full before screen, target ID and after screen together. In a live request, copy the actual returned IDs into subsequent messages. [Complete turn example](../protocol/examples/turn.json) · [Exact types, defaults and limits](../server/sarthi/contracts.py) · [Versioned schemas](../protocol/schemas)

## Voice timing and failure handling

**Input.** A person starts the first recording explicitly. Both clients cap it at 20 seconds (640,000 bytes). The server rejects oversized audio with 413, wrong content type with 415, and short, incomplete or inaudible input with 422. A recognition subprocess failure or timeout returns 503. Whisper tiny handles English and a quantized multilingual small model handles Hindi and Tamil. Each recognition process gets two threads and a 45 s timeout. A semaphore allows two concurrent recognitions per server process. The recognizer uses a temporary directory for the WAV and transcript, then removes it.

**Output and hands-free replies.** Piper caches up to three voices and serializes synthesis with a lock. Android plays WAV audio using MediaPlayer. It can try a matching installed offline voice when output fails. During a live session a microphone foreground service lets recording continue while Settings is visible. Playback cancels current capture. After speech completes the client allows about 250 ms before listening. The hands-free detector requires two voiced frames, retains a short lead-in, and ends the utterance after about 0.9 s of quiet or roughly 10 s of buffered speech. Each clip goes to Whisper. Recognized commands can repeat, slow down or stop guidance. Stale recordings and pending playback callbacks are discarded. The initial goal, editable transcript, captions and touch controls offer recovery when voice fails.

**Session boundaries.** Android stops the guide on device lock, service interruption or the 30-minute device session limit. The Brain separately applies a 30-minute *idle* timeout. On an unreadable active window Android can pause targeting and display a hint. Heuristics filter sensitive goals, packages, control labels and password nodes locally, and the Brain filters again before planning. They do not guarantee detection of every private screen. Spoken audio necessarily reaches the local speech endpoint before its transcript can be screened as a planning goal. [Recording and playback](../android/app/src/main/java/in/sarthi/guide/BrainVoice.kt) · [Foreground service](../android/app/src/main/java/in/sarthi/guide/SessionMicrophone.kt) · [Server screen filtering](../server/sarthi/core/screen.py)

| Verifier result | Meaning and next behavior |
|---|---|
| `EXPECTED_MET` | Observed transition satisfies the step expectation; continue planning. Whole-task success still needs evidence and user confirmation. |
| `TAPPED_TARGET_PENDING` / `NO_CHANGE` | The intended control was tapped and its screen still looks the same, or neither an action nor a change was observed. Keep the pending action when available and wait for another snapshot. |
| `UNEXPECTED_SAME_APP` / `LEFT_APP` | Unexpected control, gesture, page or package. The session can remember the original page or app and suggest Back. A failed return can trigger clarification. |
| `INTERRUPTION` / `SCREEN_BLOCKED` | A dialog interrupted the action, or the new screen is hidden or sensitive. Wait or apply the privacy/visibility policy. |
| `STALE_STEP` | Step, screen or observation IDs no longer agree. Stateless verification returns the verdict. A stale observation on the socket yields an error. |

## Deployment and diagnosis

From the checkout on the judge’s computer, run `docker compose up --build -d --wait` and open `http://localhost:8080`. The initial build fetches dependencies and model assets. The image contains the Console, Brain, recorded examples, Whisper and Piper. The APK is installed separately. Replay and keyless planning are available without provider credentials.

For the tested Colima setup, first run Ollama on the host with the exact model tag installed and accessible from the container. Then start the Brain with its provider settings:

```sh
SARTHI_OLLAMA_URL=http://host.lima.internal:11434 SARTHI_OLLAMA_MODEL=llama3.2:latest docker compose up --build -d --wait
curl -fsS http://localhost:8080/healthz
curl -fsS http://localhost:8080/v1/status
```

| Symptom | Check |
|---|---|
| Console fails to load | Check `docker compose ps`, the published host port (`SARTHI_PORT`, default 8080), and health on that port. Uvicorn listens on all interfaces *inside* the container. Compose publishes only the host loopback address. |
| Brain online but Local AI unavailable | Read `ollama.state` and model tag in status. Confirm host service reachability from Docker and exact installed tag. Select Local AI in the Console, then inspect the decision receipt. |
| Browser works but Android cannot reach the Brain | Enable USB debugging on the review phone, authorize it, identify it with `adb devices`, install the APK and run `adb -s SERIAL reverse tcp:8080 tcp:8080`. Use the actual host port as the second port if changed. The APK expects device port 8080. Its cleartext exception is scoped to 127.0.0.1. |
| Android records silence | Verify Android microphone permission, accessibility setup for guidance, the Mac input selection and emulator host audio. The tested emulator needed `-allow-host-audio` and host microphone input enabled. Check the level meter before investigating Ollama. |
| Counter stays at zero during font demo | This counter measures paired sockets. Speech endpoints use independent HTTP requests. Local font navigation has no socket to count. |

**Verification at this revision.** The running service exposed all eleven application HTTP routes above in OpenAPI and reported the configured model ready. The live Timer request exercised inference. The paired-socket smoke passed successful pairing, turn, repeat, observed progress, stale replay rejection, stop and invalid pairing. To reproduce the socket check, run `docker compose exec -T brain python - < scripts/check_session.py`. For Android, web, recovery and language evidence, see the milestone records. [Socket test](../scripts/check_session.py) · [Milestone tracker](PROGRESS.md) · [Judge walkthrough](JUDGE_WALKTHROUGH.md)

## Design limits and next stage

**Task coverage.** Today the font-size route has a measurable system outcome. For general goals the planner chooses one visible action at a time and compares screen changes. It can choose a plausible control that fails the user's intent, or ask for clarification even when the goal is reasonable. The browser replay uses known captures. General clock navigation demonstrates selecting a tab, while actually running a requested countdown still needs a device test.

**Proposed extension.** Preserve the original goal and a small set of user-confirmed facts across clarifications. Generate a subgoal and a testable success condition each turn. For a timer, check for the requested duration and a running state before announcing success. Evaluate unfamiliar tasks, wrong turns, false completions and spoken latency across apps and phones before changing providers.

**Proposed hosted deployment.** A remote judge or user would need a configurable server address in the APK, HTTPS/WSS, authenticated device or user sessions, and appropriate limits for audio and model calls. Multiple Brain replicas would need shared session state or explicit session affinity and a deliberate recovery strategy. Speech concurrency and serialized synthesis currently limit throughput within one process. The release design uses local Docker plus USB. Hosted inference, durable accounts, live phone mirroring and screenshot-based planning are future work.
