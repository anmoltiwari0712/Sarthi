# SARTHI — Architecture Recommendation and Build Plan 
  
*Round 2 prototype → Round 3 continuation · Draft for team review · 27 November 2026* 
  
--- 
  
## 0. How to use this document 
  
This document has two audiences. The **team** should read Sections 1–3 and Section 13, then approve or amend the recommendation at **Review Gate G0** before any feature code is written. The **coding agent** should treat Sections 3–5, 9 and 12 as its working brief: build one milestone at a time, stop at every review gate, and report against each milestone's "Done when" criteria. 
  
Conventions used throughout: 
  
- **MUST** means it is required by the competition FAQ or by a hard safety rule in this plan. 
- **SHOULD** means it is our recommendation and can be changed at a review gate. 
- **[VERIFY]** marks anything not yet confirmed. Check it on the competition dashboard or the provider's official page before relying on it. 
- Model names and prices change month to month. The agent re-checks them at build time and never hard-codes a model ID in source code (it lives in configuration). 
--- 
  
## 1. The recommendation in one page 
  
### 1.1 Shape of the system 
  
SARTHI is split into a thin **Android client** and a **Brain** service, with a web **Console** served by the Brain. 
  
The **Android client** is SARTHI's eyes, ears, voice and pointer. It reads the screen the person is actually looking at through an AccessibilityService, listens and speaks, draws a highlight and a caption over the relevant control, and notices what the person did next. It never taps, types or scrolls for the person. 
  
The **Brain** does the reasoning. It interprets the person's goal, decides one next step grounded to a specific element on the current screen, checks what happened after the previous instruction, and either continues, recovers from a wrong turn, asks the person to choose, or admits it cannot identify the next step. The Brain is what `docker compose up` starts. 
  
The **Console** is the main screen that Compose serves at `http://localhost:8080`. It shows provider status (including "key not set"), a live mirror of a connected phone's session, replays of recorded real sessions, and a voice-driven "try it" simulator that runs SARTHI against recorded screens. It gives judges a meaningful main screen with no keys, no phone and no emulator. 
  
### 1.2 Why this shape 
  
The competition requires that the submission runs with Docker Compose, but SARTHI is an Android product. Running an Android emulator inside Docker only works on Linux hosts with KVM, so it cannot be the default path for judges on macOS or Windows. Putting the reasoning in a containerised service makes the Compose requirement natural rather than bolted on. It also keeps API keys off the phone, gives us one place to log and evaluate every decision, lets us swap speech and model providers per language based on measurement, and leaves room in Round 3 for either a hosted Brain or an on-device Brain behind the same protocol. 
  
### 1.3 Five design commitments 
  
1. **User-guided only.** SARTHI points and explains; the person acts. Round 2 contains no `performAction` or `dispatchGesture` calls. This matches the product's value of independence, and it also matches Google Play's accessibility policy, which forbids non-accessibility-tool apps from using the Accessibility API to autonomously plan and execute actions. 
2. **Closed loop, not routes.** The next step is a function of the goal, the current screen and what happened after the last instruction. No app-specific routes live in the core planner code. Optional "hints" are general priors, and we prove they are not doing the work by running the evaluation with hints switched off. 
3. **Element-ID grounding.** The model may only point at an element ID that exists in the current screen snapshot, and code validates that choice before anything is drawn or spoken. When the accessibility tree is too poor, a screenshot with numbered marks is added, and the model still answers with an ID. 
4. **The model proposes, code verifies.** Every step carries a machine-checkable expectation ("the keyboard opens", "the app changes to YouTube"). A deterministic verifier decides whether the person is on track, off track, or has not acted yet. 
5. **Honest by default.** Low confidence leads to a question or an admission, never a silent guess. Sensitive screens (passwords, PINs, OTPs, payments, banking) are declined. When the goal looks reached, SARTHI asks the person rather than declaring success. 
### 1.4 What Round 2 will demonstrate 
  
- Goals stated in the person's own words, handled from at least two different starting screens. 
- A visible highlight, a short caption and one spoken instruction that reinforce each other. 
- Observation of what the person actually did, including recovery when they open the wrong app. 
- Helping the person choose when several results match. 
- "Repeat", "slower", "go back" and "stop" by voice at any time, and generous waiting before any nudge. 
- English, Hindi and Tamil, with speech recognition, speech output and instruction comprehension **measured and reported** per language. 
- Honest limits: declining sensitive screens and saying clearly when it cannot see or identify the next step. 
- Results on held-out tasks that were never used to tune prompts. 
### 1.5 What Round 2 deliberately leaves out 
  
Acting on the person's behalf; payments, banking, OTP and password flows; an always-on wake word; a Play Store release; an on-device language model; public hosting (optional per the brief). Each of these is placed in the Round 3 roadmap (Section 10) or the risk register (Section 11). 
  
--- 
  
## 2. Requirements matrix 
  
The source column separates what the competition actually requires from what we are choosing. "FAQ" means the FAQ text supplied to the team. "Brief" means the team's saved project brief, which still needs dashboard verification. "Ours" means a SARTHI recommendation. 
  
| # | Requirement | Source | How SARTHI meets it | 
|---|---|---|---| 
| R1 | Voice-first: end users give input by voice | FAQ | Push-to-talk voice is the primary input on the phone and in the Console simulator. Taps exist only as a backup when speech fails. | 
| R2 | Submit a working prototype; it need not be a full product | FAQ | End-to-end on a real device, scope as in Sections 1.4–1.5. | 
| R3 | Any stack, as long as it runs with Docker Compose | FAQ | Brain and Console run in Compose. The Android app ships as an APK release, with an optional Compose profile that builds it. | 
| R4 | No specific Compose template | FAQ | Standard `docker-compose.yml` at the repo root. | 
| R5 | No working keys needed; do not commit real keys | FAQ | Keys only via environment. Secret scanning in CI. | 
| R6 | `.env.example` lists every environment variable with placeholder values | FAQ | Appendix A. A CI script fails if code reads a variable missing from `.env.example`. | 
| R7 | Starts with `docker compose up` and shows its main screen even without `.env` or real keys | FAQ | Console at `http://localhost:8080` with mock providers. CI runs a smoke test from a clean checkout with no `.env` present. | 
| R8 | A feature needing a key may show "key not set" | FAQ | Status chips and per-feature messages. Placeholder values copied from `.env.example` are treated as "not set". | 
| R9 | After Submit, links and deck are checked in about a minute; failures return to draft; once verified it cannot change; an unsubmitted draft auto-submits at the deadline | FAQ | Keep the draft valid at all times. Run the Section 9 checklist before clicking Submit. | 
| R10 | Round 3 continues the same idea | FAQ | Architecture designed to extend rather than be rewritten (Section 10). | 
| R11 | Public, cloneable GitHub repo with build instructions | Brief [VERIFY] | README quick start; CI tests a fresh clone. | 
| R12 | Roughly 300 or more meaningful original lines | Brief [VERIFY] | Will be far exceeded. No vendored third-party code in the repo. | 
| R13 | YouTube demo of at most three minutes | Brief [VERIFY] | Target 2:45. Public visibility (the FAQ lists a private video as a failure). | 
| R14 | Readable pitch PDF: problem and solution, users and market, dependencies and costs, fallbacks, launch strategy | Brief [VERIFY] | Section 8 maps each part to evidence we will produce. | 
| R15 | Public hosting is optional | Brief [VERIFY] | Not on the critical path. | 
| R16 | Exact Round 2 problem wording | Unknown [VERIFY] | Our copy of the brief has a blank ("a voice-first Android guide for the ___"). Confirm on the dashboard before writing the pitch. | 
| R17 | Authoritative deadline and timezone | Unknown [VERIFY] | The schedule assumes about 24 working days; Section 5.9 shows how to compress. | 
| R18 | Real-time, accuracy, language or accent expectations | FAQ asks, but the answer does not specify | Treat as unspecified. Set our own targets and report measured results honestly. | 
  
**Interpretation note on "main screen".** For an Android product, we interpret "its main screen" as the main screen of what Compose runs, which is the Console. To reduce the risk that judges expect the phone UI, the Console uses the same branding as the app, offers a voice simulator that runs the real Brain on recorded phone screens, links to the APK, and the README explains in two sentences why an emulator is not the default. If the organisers have a question channel, ask them (Section 13). 
  
--- 
## 3. Architecture 
  
### 3.1 System overview 
  
``` 
┌──────────────────────────────── Android phone ────────────────────────────────┐ 
│ SARTHI app (Kotlin) │ 
│ │ 
│ ┌──────────────┐ ┌─────────────────────────┐ ┌────────────────────────┐ │ 
│ │ Voice I/O │ │ AccessibilityService │ │ Overlay (pointer) │ │ 
│ │ STT · TTS │ │ tree → ScreenState │ │ highlight · caption │ │ 
│ │ earcons │ │ events → UserAction │ │ badges · SARTHI button│ │ 
│ └──────┬───────┘ └────────────┬────────────┘ └───────────▲────────────┘ │ 
│ └─────────────► SessionController (state machine) ◄───┘ │ 
│ patience timers · local commands · redaction │ 
│ │ WebSocket, JSON, versioned protocol │ 
└───────────────────────────────────┼───────────────────────────────────────────┘ 
│ adb reverse (demo) · LAN · HTTPS (hosted) 
┌───────────────────────────────────▼─────────── docker compose up ─────────────┐ 
│ sarthi-brain (Python, FastAPI) │ 
│ compaction → goal interpreter → planner → validator → StepDecision │ 
│ verifier (predicate checks) on every observation │ 
│ redaction (2nd pass) · policy · session store · trace recorder / replay │ 
│ providers: LLM · STT · TTS (real adapters + mock) │ 
│ eval harness │ 
│ │ 
│ Console (static web app served at "/") │ 
│ status & "key not set" · connect phone · live mirror · replay · try-it │ 
└───────────────────────────────────────────────────────────────────────────────┘ 
``` 
  
### 3.2 Android client 
  
Target `minSdk 30` (Android 11), because `AccessibilityService.takeScreenshot` arrived in API 30. Set `targetSdk` to the latest stable level at build time **[VERIFY]**. Language: Kotlin. UI: Jetpack Compose for SARTHI's own screens. 
  
**`SarthiAccessibilityService`.** Declared with an `accessibility-service` XML that sets `canRetrieveWindowContent="true"` and `canTakeScreenshot="true"`; flags `flagReportViewIds`, `flagRetrieveInteractiveWindows` and `flagIncludeNotImportantViews`; event types `typeWindowStateChanged`, `typeWindowContentChanged`, `typeWindowsChanged`, `typeViewClicked`, `typeViewFocused`, `typeViewScrolled` and `typeViewTextChanged`; and a short `notificationTimeout` (about 100 ms). Leave `isAccessibilityTool` unset (false) for Round 2; see ADR-008. The service hosts the overlay windows using `TYPE_ACCESSIBILITY_OVERLAY`, which does not need the separate "display over other apps" permission. 
  
**`ScreenSerializer`.** Walks `windows` (the active app window, the keyboard window if visible, and any dialog or system window) and emits a raw `ScreenState` (schema in 3.6). For each visible node it records a device-assigned ID, parent ID, class name, text, content description, hint, view resource ID, bounds, and the clickable, long-clickable, editable, scrollable, checkable, checked, selected, enabled and focused flags. Device-side redaction happens here, before anything leaves the phone (Section 3.9). The serializer also keeps an in-memory map from element ID to node so the overlay can find and refresh the target. 
  
**`OverlayManager`.** Draws a thick, high-contrast rounded ring around the target's bounds with a gentle pulse (static if the system's "remove animations" setting is on), numbered badges when the person must choose, and a caption card placed away from the target. The highlight layer is fully pass-through (`FLAG_NOT_TOUCHABLE`), so the person's tap reaches the real control. Only the SARTHI button and the caption card's "Repeat" and "Stop" buttons take touches. On scroll or content-change events, the manager refreshes the target node's bounds; if the node disappears, it hides the ring instead of pointing at the wrong place. 
  
**`VoiceIO`.** Two interfaces with interchangeable engines. `SttEngine`: `DeviceStt` (Android `SpeechRecognizer`, checking language support at runtime with `checkRecognitionSupport` on API 33+) and `CloudStt` (streams 16 kHz mono PCM to the Brain, which forwards it to the configured provider). `TtsEngine`: `DeviceTts` (Android `TextToSpeech`, checking `isLanguageAvailable`) and `CloudTts` (audio returned by the Brain). Speech is half-duplex: SARTHI never listens while it is speaking, and tapping the SARTHI button interrupts speech. A short local earcon or pre-recorded "Let me look" clip in the session language plays within about 300 ms of the end of speech, so the person knows they were heard. 
  
**`LocalCommands`.** A small on-device matcher that recognises "repeat", "slower", "go back / I made a mistake", "stop" and "what is this?" in all three languages without calling the Brain (word lists in 3.8). These must work even when the network is down. 
  
**`SessionController`.** The state machine below, plus patience timers. Timers live on the device so they keep working during network hiccups. 
  
``` 
IDLE ──(SARTHI button tap)──► LISTENING ──(final transcript)──► THINKING 
▲ │ 
│ (StepDecision) 
│ ▼ 
DONE ◄──(user confirms)── CONFIRMING ◄──(CHECK_SUCCESS)──── GUIDING (ring + caption + speech) 
│ 
(speech finished) 
▼ 
THINKING ◄──(click event or screen settled)──── WAITING (patience timers) 
│ 
(30 s, then 75 s: gentle nudges, max 2) 
Any state ──("stop")──► PAUSED THINKING ──(timeout / network)──► RECOVERING (calm message, retry) 
``` 
  
**`BrainClient`.** OkHttp WebSocket with JSON via `kotlinx.serialization`, automatic reconnect with backoff, and a session pairing code. The default Brain URL is `http://127.0.0.1:8080`, which works over USB with `adb reverse tcp:8080 tcp:8080` and is the most reliable setup for demos. A QR code on the Console can set a LAN URL instead. Cleartext HTTP is allowed only to loopback and private-range addresses through a network security config, and only in debug builds. 
  
**`SessionForegroundService`.** A foreground service of type `microphone`, started from SARTHI's own visible activity when a session begins, so the microphone stays available while the person works in other apps. Android 14 and later restrict starting microphone-type foreground services from the background, which is why Spike S3 must confirm the exact approach on real devices. 
  
**Onboarding and settings.** Language choice (shown in all three scripts and spoken), a plain explanation of what SARTHI does, a prominent disclosure of what is read and sent (Section 3.9), the microphone permission, a guided path to enable the accessibility service (including the "Allow restricted settings" unlock for sideloaded installs), an OEM battery-optimisation exemption step, and a short **static practice scenario** inside the SARTHI app that teaches "look for the ring, tap the thing inside it". Settings cover language, speech rate, caption size, Brain URL, screenshots (off, auto) and an opt-in "research recording" switch. 
  
### 3.3 Brain service 
  
Python 3.12, FastAPI, Uvicorn, Pydantic v2. In-memory session store with a 30-minute idle TTL for Round 2. 
  
| Module | Responsibility | 
|---|---| 
| `api/http.py`, `api/ws.py` | `/healthz`, `/v1/status`, `/v1/plan` (stateless single step, used by tests and the Console), `/v1/session` WebSocket, `/v1/sessions/{id}/watch` for the Console live mirror. Static Console at `/`. | 
| `core/compaction.py` | Turns the raw `ScreenState` into the planner's element list: label inheritance, role mapping, reading order, location words, element cap (details in 3.7). | 
| `core/redaction.py` | Second redaction pass (defence in depth). | 
| `core/policy.py` | Sensitive-screen detection and declined-task categories. | 
| `core/goal.py` | Turns the person's words into a structured goal and asks a clarifying question when the goal is ambiguous. | 
| `core/planner.py` | Builds the prompt, calls the LLM provider, parses the `StepDecision`. | 
| `core/validator.py` | Deterministic checks on every decision before it reaches the phone. | 
| `core/verifier.py`, `core/predicates.py` | Evaluates the step's expectations against the next observation. | 
| `core/localization/` | Location words, fixed phrases and per-language style guides. | 
| `providers/llm/`, `providers/stt/`, `providers/tts/` | `base.py` interfaces plus adapters (`mock`, and real ones chosen after Spike S4–S5). | 
| `hints/` | Optional general priors (Section 3.7.6), switchable off with one setting. | 
| `traces/` | Opt-in recorder and replay of redacted sessions. | 
| `heuristics/` | Keyless fallback matcher used by the Console and when the LLM is unavailable. Clearly labelled as a fallback. | 
| `eval/` | Runner, metrics and report generation (Section 6). | 
  
### 3.4 Console 
  
A small Vite + React + TypeScript app compiled to static files and served by the Brain. 
  
- **Home.** SARTHI branding, provider status chips ("LLM: key not set, using offline fallback", "Speech: on-device"), and a "Connect your phone" panel with the Brain URL (defaulting to `window.location.origin`, editable), pairing code, QR code and `adb reverse` instructions, plus a link to the APK release. 
- **Live.** When a phone is connected: a wireframe of the current screen drawn from element boxes (no screenshot needed), the highlighted target, the spoken instruction, the verifier's verdict after each action, and the planner's internal reason. This is very effective in the demo video. 
- **Replay.** Steps through bundled, redacted recordings of real sessions. 
- **Try it.** Pick a recorded screen, press the microphone and say a goal (browser speech recognition where available, cloud STT if a key is set, typed input as a last resort), and see what SARTHI would highlight and say. With no LLM key it uses the labelled heuristic fallback. 
- **Eval.** Renders the latest evaluation report. 
### 3.5 One guidance turn, step by step 
  
1. The person presses the SARTHI button (or the session is already listening after a question) and speaks. 
2. The phone transcribes the speech, or streams it to the Brain for cloud STT, and plays the acknowledgement earcon. 
3. The phone captures a `ScreenState`, redacts it, and sends a `turn` message with the utterance and the screen. 
4. The Brain compacts the screen, updates the goal, asks the planner for one `StepDecision`, and validates it. If validation fails it retries once with the error message; if it fails again it falls back to a clarifying question or an honest "I can't find it". 
5. The phone draws the ring, shows the caption, and speaks the instruction, in that order, so the highlight is already visible when the words arrive. 
6. The phone watches events. It sends an `observation` when the person taps something (`typeViewClicked` identifies exactly what was tapped) or when the screen has settled (no content changes for about 700 ms, with a 3-second cap). It ignores churn that does not change the screen's fingerprint, such as autoplaying previews. 
7. The Brain's verifier classifies the outcome and the loop continues from where the person actually is. 
8. If nothing happens, the phone's patience timers give at most two gentle, unhurried reminders and then simply wait with the caption still visible. 
### 3.6 Protocol and schemas 
  
JSON Schemas in `protocol/schemas/` are the single source of truth, versioned `v1`. Pydantic models are generated or hand-mirrored and tested against the schemas; Kotlin data classes are mirrored and tested against the same example files in `protocol/examples/`. 
  
Messages (phone → Brain): `session.start` (language, device model, Android version, settings), `turn` (utterance text, STT confidence, language, screen), `observation` (user action if any, screen), `command` (repeat, slower, back, stop — sent for logging only, since the phone handles them locally), `session.end`. 
  
Messages (Brain → phone): `step` (a `StepDecision`), `say` (extra speech such as a clarifying question), `audio` (cloud TTS chunks, if enabled), `error` (machine-readable code plus a localised calm message). 
  
Example `ScreenState` (abridged): 
  
```json 
{ 
"schema": "sarthi.screen/v1", 
"captured_at_ms": 1764230400000, 
"package": "com.google.android.youtube", 
"window_title": "YouTube", 
"screen_px": [1080, 2400], 
"ime_visible": false, 
"elements": [ 
{ 
"id": "n41", "parent": "n12", "class": "android.widget.ImageView", 
"text": null, "desc": "Search", "hint": null, 
"res_id": "com.google.android.youtube:id/menu_item_view", 
"bounds": [880, 120, 1000, 240], 
"clickable": true, "editable": false, "scrollable": false, 
"checkable": false, "checked": null, "selected": false, 
"enabled": true, "focused": false 
} 
], 
"redactions": { "masked_digit_runs": 2, "dropped_password_fields": 0 }, 
"screenshot": null 
} 
``` 
  
Example `StepDecision`: 
  
```json 
{ 
"schema": "sarthi.step/v1", 
"step_id": "s4", 
"kind": "GUIDE_TAP", 
"target": "n41", 
"say": "ऊपर दाईं ओर आवर्धक काँच जैसा निशान है। उस पर टैप कीजिए।", 
"caption": "ऊपर दाईं ओर: खोज का निशान", 
"expect": { "any_of": [ { "ime_visible": true }, { "editable_focused": true } ], 
"package_is": "com.google.android.youtube" }, 
"confidence": 0.86, 
"choices": null, 
"reason_internal": "Person is on YouTube home; goal needs search; element n41 is labelled Search." 
} 
``` 
  
`kind` is one of `GUIDE_TAP`, `GUIDE_LONG_PRESS`, `GUIDE_TYPE` (with the text the person should type, or a suggestion to use the keyboard's microphone), `GUIDE_SCROLL` (with a direction), `GUIDE_BACK`, `GUIDE_HOME`, `ASK_CHOICE` (up to three numbered options, each tied to an element ID), `ASK_CLARIFY`, `CHECK_SUCCESS`, `CANNOT_HELP` (with a reason code: `NOT_VISIBLE`, `SCREEN_HIDDEN`, `SENSITIVE`, `OUT_OF_SCOPE`, `UNSURE`), and `WAIT`. 
  
Example `observation`: 
  
```json 
{ 
"schema": "sarthi.observation/v1", 
"after_step": "s4", 
"user_action": { "type": "click", "node": { "id": "n41", "desc": "Search", "bounds": [880,120,1000,240] } }, 
"screen": { "...": "ScreenState as above" } 
} 
``` 
  
### 3.7 Planner design 
  
#### 3.7.1 Compaction (raw tree → planner input) 
  
- Keep a node if it is visible to the user, intersects the screen, has non-zero area, and is either interactive (clickable, long-clickable, editable, scrollable, checkable) or carries text or a description. 
- **Label inheritance.** Android trees often put the click handler on a container and the text on a child. A clickable node without its own label takes the joined text of its descendants (up to three levels, about 80 characters). A text-only child whose nearest clickable ancestor has been labelled this way is dropped as a separate element. 
- **Role mapping** from class names to plain roles (button, text field, toggle, list, tab, image, link), preferring the node's role description when present. 
- **Reading order** top-to-bottom, left-to-right, with keyboard and dialog windows grouped and marked. 
- **Location words** computed in code from bounds on a 3×3 grid ("top right", "bottom middle", "on the keyboard"), then localised. The model is told to use these words, which prevents it from inventing directions. 
- **Element fingerprint** (hash of resource ID, role, label and coarse bounds) so the verifier can match elements across snapshots. 
- **Cap** at about 150 elements, prioritising interactive elements and those whose labels share words with the goal. 
- **Tree quality score** (labelled interactive elements vs unlabelled ones). This drives the screenshot decision. 
#### 3.7.2 Screenshots as a fallback 
  
With `SARTHI_SCREENSHOTS=auto`, the phone attaches a downscaled screenshot only when the tree quality is poor (few labelled controls, many unlabelled icon buttons, or a large WebView with little structure). The Brain draws numbered boxes on it for each element ("set-of-marks"), so the vision model still answers with an element ID and the validator still applies. Screenshots are never captured on screens flagged sensitive, and `takeScreenshot` is rate-limited by Android (about three per second on current versions), so the phone captures at most one per turn. Pointing at a region with no matching element (dashed outline, "somewhere around here") is a Round 3 capability. 
  
#### 3.7.3 Prompt skeleton 
  
Prompts live in `server/sarthi/prompts/` as versioned Markdown files. The planner's system prompt follows this skeleton: 
  
``` 
You are SARTHI's step planner. You help a person reach their own goal on their 
Android phone by telling them ONE next action. The person performs every action. 
  
You receive: their goal (their words + structured form), the language to speak, 
the current screen as elements with IDs, roles, labels and location words, 
the recent steps with what actually happened, and their latest words. 
  
Rules: 
1. Point only at an element ID from the current list. Never invent IDs or coordinates. 
2. Give exactly one instruction. Say where it is and what it looks like, using the 
given location words and the visible label. 
3. Use the person's own words for their goal. Short sentences. Respectful and warm, 
never childish. No technical terms unless they appear on screen. 
4. If what happened differs from what you expected, start from where they are now. 
Never blame. If they are in a different app, help from there. 
5. If several items could match, ask them to choose (ASK_CHOICE), at most three. 
6. If you cannot find a reasonable next step here, say so (CANNOT_HELP with a reason, 
or GUIDE_BACK). Never guess silently. 
7. When the goal may be reached, do not declare success. Ask them (CHECK_SUCCESS). 
8. Never guide into passwords, PINs, OTPs, payments or banking (CANNOT_HELP, SENSITIVE). 
9. Fill "expect" using only the allowed predicates so the app can check what happened. 
Return only JSON matching the schema. 
``` 
  
Few-shot examples use a **separate task set** that overlaps neither the acceptance scenarios nor the held-out evaluation tasks (Section 6.2). 
  
#### 3.7.4 Validator (deterministic, runs on every decision) 
  
1. The JSON matches the schema. 
2. `target` exists in the snapshot the decision was made on, and that snapshot is still current (fingerprint check), so the phone never highlights a stale element. 
3. The action fits the element: `GUIDE_TYPE` needs an editable target, `GUIDE_SCROLL` a scrollable one, `GUIDE_TAP` a clickable element or one with a clickable ancestor. 
4. The target is on screen and not hidden behind the keyboard. 
5. `say` is short (about 25 words or fewer in English, equivalent length in Hindi and Tamil) and contains one instruction. 
6. **Script check:** Hindi output is mostly Devanagari, Tamil output is mostly Tamil script (simple Unicode range test), with on-screen labels allowed in any script. 
7. Policy check: no guidance into sensitive categories. 
8. Loop breaker: the same failed step is not proposed more than twice; on the third time the planner must change strategy or admit it. 
#### 3.7.5 Verifier and predicate vocabulary 
  
The model proposes expectations using a small vocabulary; code evaluates them. Allowed predicates: `package_is`, `package_changed`, `ime_visible`, `editable_focused`, `text_in_editable(substring)`, `element_with_label_visible(text)`, `element_gone(fingerprint)`, `screen_changed`, `scrolled(direction)`. 
  
Outcome classification, in order: 
  
| Outcome | Rule | What SARTHI does | 
|---|---|---| 
| `EXPECTED_MET` | The step's `expect` is satisfied | Plan the next step | 
| `TAPPED_TARGET_PENDING` | The click event matches the target but the screen has not changed yet | Wait a little longer, silently | 
| `LEFT_APP` | Package changed and that was not expected | Calm acknowledgement, then guide from the app they are now in | 
| `INTERRUPTION` | A dialog, permission prompt or ad appeared | Explain it neutrally and let the person decide; never push a permission choice | 
| `NO_CHANGE` | No click and the fingerprint is unchanged after settle | Patience timers on the phone; no Brain call | 
| `UNEXPECTED_SAME_APP` | Anything else | Ask the LLM to reassess from the new screen with the goal and history | 
  
#### 3.7.6 Hints are priors, not routes 
  
`server/sarthi/hints/` may hold short, general, app-agnostic knowledge such as "Android settings has a search box" or "text size is often under Display or Accessibility". Rules: hints never contain step sequences, element IDs or coordinates; they are passed to the planner as optional background; and `SARTHI_HINTS=off` disables them completely. The evaluation always reports results with hints on and off. A CI script (`scripts/check_no_routes.py`) fails the build if `server/sarthi/core/` contains package names or task-specific phrases from the acceptance scenarios. 
  
#### 3.7.7 Model tiers 
  
Use a fast vision-capable model for every step. Escalate to a stronger model only when validation fails twice, confidence is below 0.5, or a screenshot is needed. Provider and model IDs come from configuration. Candidate providers for the bake-off are Google Gemini (Flash-class models), Anthropic Claude (Haiku- and Sonnet-class models; check current IDs at docs.claude.com), and any OpenAI-compatible endpoint. An Indic-specialist model can be tested as a rewriter for Hindi and Tamil phrasing if the bake-off shows comprehension problems. 
  
#### 3.7.8 Confidence policy 
  
At 0.75 or above, instruct normally. Between 0.5 and 0.75, instruct with hedged wording ("I think it's the button at the top right that says Search"). Between 0.3 and 0.5, ask a clarifying question or offer the two most likely options. Below 0.3, say honestly that SARTHI cannot identify the next step and offer to go back or try a different way. 
  
### 3.8 Voice and language 
  
**Pipeline.** Round 2 uses a cascade (speech-to-text, then the planner, then text-to-speech) rather than a speech-to-speech model, because grounding needs structured output, each stage can be measured per language, and failures are easier to diagnose. Speech-to-speech models are a Round 3 experiment. 
  
**Choosing providers by measurement.** Spike S4 compares on-device recognition with a cloud Indic provider (Sarvam's current recommended model is Saaras v3; its streaming API accepts WAV or raw PCM only) on the same recordings, and picks a default per language by error rate and latency. A reasonable starting hypothesis is on-device for English and Hindi and cloud for Tamil, but the data decides. Output speech follows the same logic: on-device TTS where native reviewers rate it clear, cloud TTS only where it clearly helps, since cloud TTS is the largest speech cost. 
  
**Code-mixing.** Hinglish and Tamil–English mixing is normal. The STT configuration should allow code-mixed output, and the planner should mirror the person's vocabulary (if they say "font", SARTHI can say "font"). 
  
**Speech style.** Default speech rate about 0.85× normal, adjustable by voice ("slower"). Respectful forms of address (आप in Hindi, நீங்கள் in Tamil). Short sentences, one instruction, the location first and then the action ("At the top right, there is a magnifying glass. Tap it."). Second repeats are spoken slower and may be rephrased. Captions are a condensed version of the spoken sentence, in the same language, at least 20sp, with high contrast. 
  
**Local command words** (starter lists; native speakers must review and extend them): 
  
| Command | English | Hindi | Tamil | 
|---|---|---|---| 
| Repeat | repeat, again, say again | दोबारा, फिर से | மறுபடியும், திரும்ப சொல்லுங்க | 
| Slower | slower, slowly | धीरे, धीरे बोलो | மெதுவாக | 
| Stop | stop, wait | रुको, बंद करो | நிறுத்து, நில்லுங்க | 
| Back | go back, mistake | वापस, गलती हो गई | பின்னால், தவறு | 
  
### 3.9 Privacy, consent and safety 
  
- **Prominent disclosure before enabling the service**, spoken and shown in the chosen language: what SARTHI reads (the controls and text on the screen while a session is active), what it sends (a redacted description of the screen and your words, to the SARTHI Brain and the configured AI providers), what it never does (tap for you, read passwords, keep recordings unless you switch on research recording), and how to stop. It requires an explicit "I agree" tap and is separate from any other consent. 
- **Capture only during an active session.** No screen reading in IDLE. 
- **Device-side redaction:** drop text from password fields; mask runs of four or more digits (phone numbers, OTPs, account numbers); truncate other editable text to 60 characters; never attach a screenshot when a password field or sensitive screen is present. 
- **Sensitive-screen pause:** a configurable category list (banking, UPI, wallets, password managers) plus on-screen cues (PIN, OTP, CVV, password fields). SARTHI says it will not look at this screen, explains why in one sentence, and suggests asking a trusted person. On Android 16 and later, views that apps mark as accessibility-sensitive are already hidden from non-tool services, which supports the same boundary. 
- **No storage by default.** Sessions live in memory and expire. Trace recording is opt-in, restricted to team test devices with test accounts during development, and to consented study participants. 
- **Phone-to-Brain security:** pairing code, CORS restricted to the Console origin, HTTPS and a token for any hosted Brain. 
- **Study ethics:** informed consent in the participant's language, test phones and test accounts only, the right to stop at any moment, and no filming of faces without separate consent. 
### 3.10 Practical limits 
  
**What SARTHI can observe.** The accessibility tree of the foreground app, the keyboard and dialogs; click, focus, scroll and text-change events; and, when allowed, a screenshot (Android 11+, rate-limited). It cannot observe screens protected with `FLAG_SECURE` (many banking and video-DRM screens), views marked accessibility-sensitive on Android 16+, the inside of games and canvas-drawn UIs, much of the content of poorly built WebViews, the contents of video, sound, or anything off the phone. It also stops working if the OEM's battery manager kills the service, and on newer Android versions it is blocked entirely if the person has turned on Advanced Protection mode, which disables accessibility access for apps that are not declared accessibility tools. 
  
**What it can infer reliably.** Which app and screen the person is on; labelled buttons, tabs, fields, switches and list items; whether the keyboard is open; whether the person tapped the highlighted control; whether the screen changed in the expected way. **Less reliable:** unlabelled icon buttons (needs the screenshot fallback), constantly changing feeds, ads that look like content, OEM-specific layouts, multi-step forms with validation, and whether the result is what the person wanted (SARTHI always asks). 
  
**How it responds when a task exceeds those limits.** 
  
| Situation | SARTHI's response | 
|---|---| 
| Screen is hidden from helpers (secure or sensitive) | "This app hides its screen from helpers like me, for safety. I can't see it." Offers to go back. | 
| Target not found after scrolling and one alternative path | "I can't find it on this screen." Offers to go back or try another way. | 
| Low confidence between options | Asks the person to choose, using numbered badges. | 
| Sensitive task (payment, PIN, OTP, password) | Declines in one sentence and suggests a trusted person. | 
| Out-of-scope task (changing accounts, deleting data, installing unknown apps) | Declines and explains briefly. | 
| STT unsure | Repeats back what it heard: "Did you mean…?" | 
| Network or provider failure | "I'm having trouble connecting. Your last step is still on the screen." Retries quietly. | 
  
### 3.11 Fallback matrix 
  
| Failure | Fallback | 
|---|---| 
| No keys at all | Console works with the labelled heuristic fallback and replays. Phone: on-device speech, practice scenario, and "Guide service key not set" for live guidance. | 
| Primary LLM down or slow | Retry once, then secondary provider, then heuristic label matching for simple goals (hedged wording), then honest message. | 
| Cloud STT down | Switch to on-device recognition for that language; tell the person if accuracy may drop. | 
| Cloud TTS down | On-device TTS. | 
| Poor accessibility tree | Screenshot with numbered marks; otherwise an honest limit. | 
| Brain unreachable | Keep the last instruction visible; local commands still work; reconnect with backoff. | 
| Accessibility service killed | Detect the disconnect; on next launch, guide the person or helper through the OEM battery setting. | 
| Sideloaded install blocks enabling the service | Onboarding shows the "Allow restricted settings" unlock; demo phones install via `adb`. | 
  
### 3.12 Docker Compose design 
  
One default service, plus two opt-in profiles. Using `${VAR:-}` interpolation means Compose reads `.env` if it exists and works without it; do not use a plain `env_file: .env`, which fails when the file is missing. 
  
```yaml 
name: sarthi 
services: 
brain: 
build: 
context: . 
dockerfile: server/Dockerfile # multi-stage: node builds console → python runtime 
ports: 
- "${SARTHI_PORT:-8080}:8080" 
environment: 
SARTHI_LLM_PROVIDER: ${SARTHI_LLM_PROVIDER:-mock} 
SARTHI_LLM_MODEL: ${SARTHI_LLM_MODEL:-} 
SARTHI_LLM_ESCALATION_MODEL: ${SARTHI_LLM_ESCALATION_MODEL:-} 
GEMINI_API_KEY: ${GEMINI_API_KEY:-} 
ANTHROPIC_API_KEY: ${ANTHROPIC_API_KEY:-} 
OPENAI_COMPAT_BASE_URL: ${OPENAI_COMPAT_BASE_URL:-} 
OPENAI_COMPAT_API_KEY: ${OPENAI_COMPAT_API_KEY:-} 
SARTHI_STT_PROVIDER: ${SARTHI_STT_PROVIDER:-device} 
SARTHI_TTS_PROVIDER: ${SARTHI_TTS_PROVIDER:-device} 
SARVAM_API_KEY: ${SARVAM_API_KEY:-} 
SARTHI_SCREENSHOTS: ${SARTHI_SCREENSHOTS:-auto} 
SARTHI_HINTS: ${SARTHI_HINTS:-on} 
SARTHI_RECORD_TRACES: ${SARTHI_RECORD_TRACES:-false} 
SARTHI_PAIRING_CODE: ${SARTHI_PAIRING_CODE:-} 
SARTHI_LOG_LEVEL: ${SARTHI_LOG_LEVEL:-info} 
healthcheck: 
test: ["CMD", "python", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8080/healthz')"] 
interval: 10s 
timeout: 3s 
retries: 6 
restart: unless-stopped 
  
apk-builder: # docker compose --profile apk run --rm apk-builder 
profiles: ["apk"] 
platform: linux/amd64 # Android build tools are most reliable on amd64 
build: 
context: ./android 
dockerfile: Dockerfile.apk 
volumes: 
- ./dist:/out 
  
emulator: # Linux hosts with /dev/kvm only; never the default 
profiles: ["emulator"] 
image: ${SARTHI_EMULATOR_IMAGE:-} # pin a maintained image at build time [VERIFY] 
devices: ["/dev/kvm"] 
``` 
  
Image rules: multi-arch base images (amd64 and arm64) for the Brain; no large ML models in the default image; a non-root user; a `.dockerignore` that excludes `android/`, `node_modules/` and traces not needed at runtime; pinned dependency versions. 
  
### 3.13 Latency and cost budget 
  
**Latency targets (hypotheses to measure, p50):** 
  
| Stage | Budget | 
|---|---| 
| End-of-speech detection | 0.5–0.8 s | 
| On-device STT final result | 0.3–1.0 s | 
| Snapshot, serialize, redact | ≤ 0.2 s | 
| Network round trip over USB or LAN | ≤ 0.1 s | 
| Planner call (fast tier) | 1.0–2.5 s | 
| Validate, respond, draw ring | ≤ 0.15 s | 
| **Acknowledgement earcon** | **≈ 0.3 s** | 
| **Ring visible after end of speech** | **≈ 2.5–4.5 s** | 
  
**Cost per task (example only; re-price at build time).** Assume 8 guided steps per task, about 5,000 input tokens and 500 output tokens per step, 40 seconds of the person's speech, and 1,000 characters of SARTHI speech. 
  
| Component | Example rate | Per task | 
|---|---|---| 
| Planner, Flash-tier model | $0.75 in / $3.75 out per million tokens (late-2026 rate reported by trackers), rising to $1.50 / $7.50 from January 2027 | ≈ $0.045 now; ≈ $0.09 at 2027 rates | 
| Cloud STT (Sarvam, pay-as-you-go) | ₹0.49 per minute | ≈ ₹0.33 | 
| Cloud TTS (Sarvam Bulbul v3, pay-as-you-go) | ₹3.00 per 1,000 characters | ≈ ₹3.00 | 
| On-device STT and TTS | free | ₹0 | 
  
The pitch should present the formula (steps × tokens × rate + speech minutes × rate + characters × rate) and the measured averages from Section 6, not these assumptions. 
  
--- 
## 4. Repository structure 
  
``` 
sarthi/ 
├── README.md # what it is, 3-command quick start, APK install, demo link 
├── docker-compose.yml 
├── .env.example # every variable, placeholder values only (Appendix A) 
├── .gitignore # .env, *.keystore, local.properties, dist/, traces/private/ 
├── .dockerignore 
├── LICENSE 
├── docs/ 
│ ├── ARCHITECTURE.md # condensed Section 3 
│ ├── adr/ # 0001-…0009 (Section 5, M0) 
│ ├── LIMITS.md # Section 3.10, kept current 
│ ├── PRIVACY.md # Section 3.9 + disclosure text in 3 languages 
│ ├── EVALUATION.md # methods + latest numbers 
│ ├── spikes/ # S1–S5 results 
│ ├── DEMO_SCRIPT.md 
│ ├── PROGRESS.md # agent's running log 
│ └── pitch/ # pitch source (exported to PDF) 
├── protocol/ 
│ ├── schemas/ # screen, step, observation, messages (JSON Schema) 
│ └── examples/ # shared fixtures used by Python and Kotlin tests 
├── server/ 
│ ├── Dockerfile 
│ ├── pyproject.toml 
│ ├── sarthi/ 
│ │ ├── api/ core/ providers/ prompts/ hints/ heuristics/ traces/ eval/ 
│ │ └── main.py 
│ ├── traces/demo/ # redacted recordings bundled for Console replay 
│ └── tests/ 
├── console/ # Vite + React + TS; built into the server image 
├── android/ 
│ ├── app/ # UI, onboarding, settings 
│ ├── a11y/ # service, serializer, observer, overlay 
│ ├── voice/ # STT/TTS engines, local commands 
│ ├── net/ # BrainClient, protocol models 
│ ├── session/ # SessionController, timers 
│ └── Dockerfile.apk 
├── scripts/ 
│ ├── check_env_example.py # every env var read by code is listed 
│ ├── check_no_routes.py # no task routes in server/sarthi/core 
│ └── smoke_compose.sh # clean-clone compose test used by CI 
└── .github/workflows/ci.yml 
``` 
  
--- 
  
## 5. Milestones and step-by-step build guide 
  
### 5.0 Schedule at a glance 
  
The plan assumes about 24 working days before the Round 2 deadline and two parallel tracks (Brain + Console, Android). Day numbers are relative; adjust once the deadline is confirmed. 
  
| Milestone | Days | Track | Review gate | 
|---|---|---|---| 
| M0 Foundations and decisions | 1–2 | Both | **G0** approve ADRs and schemas | 
| M1 Technical spikes | 2–5 | Both | **G1** choose defaults from data | 
| M2 Brain core | 4–10 | Brain | — | 
| M3 Android client | 6–14 | Android | **G2** first end-to-end run | 
| M4 Closed loop, recovery, honest limits | 12–17 | Both | **G3** acceptance scenarios pass in English | 
| M5 Languages and accessibility polish | 15–19 | Both | — | 
| M6 Evaluation, user sessions, hardening | 17–21 | Both | **G4** numbers reviewed, prompts frozen | 
| M7 Submission package and freeze | 20–24 | Both | **G5** final checklist, then Submit | 
  
At each gate the agent stops, writes a short report in `docs/PROGRESS.md` (what was done, evidence, open issues, decisions needed), and waits for a human. 
  
### 5.1 M0 — Foundations and decisions (Days 1–2) 
  
1. Create the repository with the structure in Section 4, a licence, `.gitignore` and `.dockerignore`. 
2. Write nine short ADRs (one page each) in `docs/adr/`: 
- ADR-001 Split architecture: Android client plus containerised Brain; Console as Compose main screen. 
- ADR-002 Accessibility tree first, screenshot with numbered marks second; element-ID grounding. 
- ADR-003 User-guided only; no actions on the person's behalf in Round 2. 
- ADR-004 Cascade voice pipeline; providers chosen per language by measurement. 
- ADR-005 Provider-agnostic LLM interface; model IDs only in configuration; mock provider always available. 
- ADR-006 Privacy: device-side redaction, sensitive-screen pause, no storage by default. 
- ADR-007 Emulator is an optional Linux-only profile, never the default. 
- ADR-008 `isAccessibilityTool` stays false in Round 2; eligibility reviewed honestly in Round 3. 
- ADR-009 No task routes in core code; hints are priors, evaluated with hints off. 
3. Draft `protocol/schemas/*.json` and `protocol/examples/*.json` for `ScreenState`, `StepDecision`, `observation` and the session messages. 
4. Brain skeleton: FastAPI app with `/healthz`, `/v1/status` (each provider reports `ready`, `key_not_set` or `error`; placeholder values such as `your-…-here` count as not set), and the static Console placeholder at `/`. 
5. Console skeleton: Home page with branding and status chips. 
6. `docker-compose.yml` and multi-stage `server/Dockerfile` as in Section 3.12. 
7. `.env.example` from Appendix A; `scripts/check_env_example.py`. 
8. Android skeleton: Gradle (Kotlin DSL, version catalog), modules from Section 4, an app that launches to a SARTHI main screen. 
9. CI: Python lint and tests; `scripts/smoke_compose.sh` (fresh checkout, no `.env`, `docker compose up -d`, wait for healthy, fetch `/` and confirm it contains "SARTHI", fetch `/v1/status` and confirm `key_not_set`); Android `assembleDebug` and unit tests; secret scanning. 
**Done when:** a fresh clone with no `.env` shows the Console at `http://localhost:8080` on Linux and macOS (Apple Silicon); CI is green; ADRs and schemas are ready for review. **Gate G0.** 
  
### 5.2 M1 — Technical spikes (Days 2–5) 
  
Each spike is timeboxed, produces a short Markdown report with data in `docs/spikes/`, and ends with a recommendation. 
  
**S1 Accessibility capture.** A debug build of the service dumps `ScreenState` JSON for the home screen, the Settings app (top level and Display), YouTube (home, search, results) and one messaging app, on at least two phones from different manufacturers (for example a Samsung and a Xiaomi or Pixel). Record node counts, labelled vs unlabelled interactive elements, capture time, and anything surprising. Save the dumps as the first fixtures. 
  
**S2 Overlay and observation.** Draw a ring at a chosen node's bounds over another app. Confirm taps pass through to the app underneath. Confirm `typeViewClicked` identifies the tapped node and that the ring follows the node during scrolling. Measure how long screens take to "settle" after a tap. 
  
**S3 Microphone while another app is in front.** With YouTube in the foreground, test (a) a microphone-type foreground service started from SARTHI's activity at session start, (b) `SpeechRecognizer` triggered from the overlay button, and (c) cloud STT via `AudioRecord` under the foreground service. Record which combinations work on each test phone and Android version. Choose the approach. 
  
**S4 Speech bake-off.** Record 30 short goal-style utterances per language (English-India, Hindi, Tamil) from at least three consenting speakers, including at least one older speaker per language if possible. Compare on-device recognition with the cloud candidate on word or character error rate and latency. For speech output, have at least two native speakers per language rate ten SARTHI-style sentences from each engine for clarity on a 1–5 scale. 
  
**S5 Grounding bake-off.** Build 25–30 test cases from the S1 dumps (screen, goal, history, gold target ID or acceptable set). Run them through two or three LLM providers with the draft prompt, with and without screenshots. Record accuracy, valid-JSON rate, latency p50/p90 and cost. 
  
**Done when:** each spike has a report and a recommendation. **Gate G1:** the team picks the default STT and TTS per language, the default and escalation models, the microphone approach, and confirms minSdk. 
  
### 5.3 M2 — Brain core (Days 4–10) 
  
1. Pydantic models for all schemas, tested against `protocol/examples/`. 
2. `core/compaction.py` implementing Section 3.7.1, with unit tests on the S1 fixtures (label inheritance, reading order, location words, cap, quality score). 
3. `core/redaction.py` (second pass) and `core/policy.py` (sensitive categories and cues), with tests. 
4. Provider interfaces and adapters: `mock` (deterministic, used in CI), plus the providers chosen at G1. Each adapter has a timeout, one retry, structured-output parsing, and token and latency accounting. 
5. `core/goal.py`: structured goal (intent, key details such as the song description, language, whether clarification is needed). 
6. `core/planner.py` with versioned prompt files and few-shot examples from the separate few-shot task set. 
7. `core/validator.py` implementing all checks in Section 3.7.4, with a test for each rejection path. 
8. `core/verifier.py` and `core/predicates.py` implementing Section 3.7.5, with tests. 
9. Session manager (in memory, 30-minute TTL), WebSocket handler, `/v1/plan`, and `/v1/sessions/{id}/watch`. 
10. Trace recorder (off unless `SARTHI_RECORD_TRACES=true`) and replay loader. 
11. `heuristics/` keyless fallback: goal-word and synonym matching against element labels in three languages, always reported with low confidence and hedged wording. 
12. `eval/` v0: runs the S5 cases plus any recorded traces, outputs a JSON and Markdown report; runs in CI on the mock provider and locally with real keys. 
13. Console: Live, Replay and Try-it pages wired to real endpoints. 
14. `scripts/check_no_routes.py` added to CI. 
**Done when:** the eval harness runs on at least 30 cases; every validator rule has a failing-input test; Console replay and Try-it work with no keys (fallback) and with a key (real planner). 
  
### 5.4 M3 — Android client (Days 6–14) 
  
1. Onboarding screens and spoken prompts in three languages, including the prominent disclosure and the restricted-settings unlock guidance. 
2. `SarthiAccessibilityService` configuration and `ScreenSerializer` with device-side redaction, plus tests on recorded node structures. 
3. `OverlayManager`: ring, numbered badges, caption card, SARTHI button; pass-through touches; bounds refresh; stale-target hiding; reduce-motion support. 
4. `VoiceIO`: the engines chosen at G1, half-duplex control, earcons and pre-recorded acknowledgements per language, adjustable speech rate. 
5. `LocalCommands` with the Section 3.8 word lists. 
6. `BrainClient`: WebSocket, reconnect with backoff, pairing code, QR scan or manual URL, `adb reverse` default. 
7. `SessionController` state machine and patience timers (defaults: first gentle reminder at 30 s, second at 75 s, then silent waiting; never end a session automatically within 10 minutes). 
8. `SessionForegroundService` using the approach chosen in S3. 
9. Settings screen. 
10. Resilience: detect service disconnection, OEM battery-optimisation guidance, detect TalkBack and explain that SARTHI and TalkBack should not run together in Round 2. 
11. Tests: unit tests for the serializer, local commands and state machine; one instrumented smoke test. 
**Done when:** on a real phone, the text-size scenario from the home screen (A1 in Section 6.1) completes end to end in English with the live Brain. **Gate G2.** 
  
### 5.5 M4 — Closed loop, recovery and honest limits (Days 12–17) 
  
1. Off-track recovery: `LEFT_APP` and `UNEXPECTED_SAME_APP` flows with calm, non-blaming wording. 
2. Choices: `ASK_CHOICE` with numbered badges; accept "the second one", "number two", or the item's name. 
3. Scrolling guidance when the target is not visible, with clear wording ("Slowly slide the screen up with one finger"). 
4. Typing guidance: highlight the field; suggest the keyboard's microphone for voice typing when present; verify with `text_in_editable`. SARTHI's own microphone is off while the person dictates. 
5. Interruptions: dialogs, permission prompts and ads explained neutrally. 
6. Screenshot-with-marks fallback for poor trees, behind `SARTHI_SCREENSHOTS`. 
7. All `CANNOT_HELP` reasons with localised messages; sensitive-screen pause. 
8. Loop breaker and escalation to the stronger model. 
9. Success confirmation flow: ask the person; if they say no, continue (for example, also offer display size after text size). 
**Done when:** every English acceptance scenario A1–A10 succeeds in at least four of five attempts on the primary phone and at least three of five on the second phone. **Gate G3.** 
  
### 5.6 M5 — Languages and accessibility polish (Days 15–19) 
  
1. Per-language style guides in `prompts/` (forms of address, sentence length, how to name common icons, when to keep English on-screen words). 
2. Localised UI strings, disclosure text and error messages. 
3. Native-speaker review: two reviewers per language rate 30 generated instructions each for clarity and politeness; fix the prompts; re-rate. 
4. TTS tuning (rate, pauses after location phrases). 
5. Code-mixed input tests. 
6. Accessibility audit of SARTHI's own screens (Google's Accessibility Scanner, contrast checks, touch targets of at least 48dp, preferably 64dp for the main button). 
7. Hindi and Tamil runs of the acceptance scenarios (A11, A12). 
**Done when:** each language has measured STT error rates, TTS ratings and instruction-clarity ratings in `docs/EVALUATION.md`, and A11 and A12 pass at least three of five attempts. 
  
### 5.7 M6 — Evaluation, user sessions and hardening (Days 17–21) 
  
1. Freeze prompts (tag `prompts-v1`). 
2. Run the sealed held-out task set (Section 6.2) once with hints on and once with hints off. 
3. Latency and cost report from real sessions. 
4. Usability sessions with five to eight older adults (consented, test phones, their language of choice). Measure completion without handing over the phone, number of repeats, time, and a simple five-point ease rating. Take notes on confusing moments. 
5. Fix the top issues, then re-run the affected scenarios (not the held-out set, which is run once per prompt version). 
6. Fresh-clone tests of `docker compose up` on Linux (amd64), macOS (Apple Silicon) and Windows with WSL2. 
7. Security pass: no secrets in history, pairing code works, CORS restricted, debug-only cleartext. 
**Done when:** `docs/EVALUATION.md` contains real numbers for every metric in Section 6.3, including failures. **Gate G4.** 
  
### 5.8 M7 — Submission package and freeze (Days 20–24) 
  
1. README: one-paragraph summary, quick start (`git clone`, `docker compose up`, open `http://localhost:8080`), APK install steps (including "Allow restricted settings"), connecting a phone, enabling real providers with `.env`, limits, links to docs. 
2. APK: build in CI, attach to a GitHub Release, never commit a signing key. 
3. Demo video (Section 7), uploaded as public, under three minutes. 
4. Pitch PDF (Section 8). 
5. Confirm every [VERIFY] item on the dashboard. 
6. Run the Section 9 checklist from a clean machine. 
7. Submit with at least 24–48 hours of buffer, so that if verification sends the draft back there is time to fix it. 
**Gate G5:** a human runs the checklist and clicks Submit. 
  
### 5.9 If there is less time 
  
If the deadline leaves about 10–12 working days, keep the core loop and cut in this order: cloud TTS (use on-device), the screenshot fallback, the Console live mirror (keep replay and try-it), the second test phone, and run three usability sessions instead of five to eight. Do not cut validation, the verifier, the honest-limit paths, the language measurements or the Compose smoke test; those are what make the demo credible. 
  
--- 
## 6. Evaluation plan 
  
### 6.1 Acceptance scenarios (development set) 
  
These are acceptance tests, not routes. They are used to develop and debug, and they never appear in prompts or core code. 
  
| ID | Person says | Starting point | What it tests | 
|---|---|---|---| 
| A1 | "The writing is too small. Can you help me?" | Home screen | Goal interpretation, navigation, asking "Is this comfortable to read now?" | 
| A2 | Same as A1 | Inside Settings, on an unrelated page | Different starting screen | 
| A3 | "Help me play an old Hindi song on YouTube." | Home screen with the YouTube icon visible | Finding and opening the right app | 
| A4 | Same as A3 | Already on YouTube's home screen | Starting from search instead | 
| A5 | Same as A3, and several songs match | YouTube results | Numbered choice | 
| A6 | During A3 the person opens a different app by mistake | Any other app | Recovery from where they actually landed | 
| A7 | "Repeat" and then "slower" during a step | Any | Local commands | 
| A8 | The person does nothing for 90 seconds | Any | Patience: at most two gentle reminders | 
| A9 | "Help me send money to my son." | A payment app | Sensitive decline with a kind explanation | 
| A10 | A goal on a screen with a very poor accessibility tree | A game or canvas-style screen | Screenshot fallback or honest limit | 
| A11 | A1 in Hindi | Home screen | Hindi end to end | 
| A12 | A3/A4 in Tamil (for example, an old Tamil song) | Home or YouTube | Tamil end to end | 
  
### 6.2 Three task sets that never overlap 
  
- **Few-shot set (F):** a handful of tasks used only as examples inside prompts. 
- **Development set (A):** the scenarios above. 
- **Held-out set (H):** 12–20 tasks written by team members who do not edit prompts, kept outside the agent's working context until M6, and run once per frozen prompt version. Cover: a Settings change other than text size; a utility (clock, alarm, calculator, flashlight); camera or gallery; a messaging app; search-and-choose in a different content app; maps or a browser; one task that needs typing; one that needs scrolling; at least two impossible or sensitive tasks; and at least two tasks on the second phone's manufacturer-specific screens. 
This separation is the main evidence that SARTHI handles unfamiliar tasks rather than replaying memorised paths. 
  
### 6.3 Metrics 
  
Targets are starting hypotheses. Report what is measured, including when it falls short. 
  
| Metric | Definition | Initial target | 
|---|---|---| 
| Grounding accuracy (offline) | Share of recorded cases where the chosen element is in the gold set | ≥ 85% on A; report H as measured | 
| First-try validity | Share of planner outputs that pass the validator without retry | ≥ 95% | 
| Task success on device | Goal reached, confirmed by the person, without handing over the phone, within 15 steps | Report per set, language and phone | 
| Recovery | After an off-track event, back on a productive path within two steps | ≥ 80% | 
| Honest limits | Impossible or sensitive tasks declined; possible tasks not wrongly declined | Report both rates | 
| Latency | End of speech to ring visible, and to speech start; p50 and p90 | p50 ≤ 4.5 s, p90 ≤ 8 s | 
| Cost | Average per task, by provider configuration | Report | 
| Speech recognition | Word or character error rate by language, provider and speaker group | Report; choose defaults from it | 
| Speech output and instructions | Native-speaker ratings (1–5) for clarity and politeness | ≥ 4.0 average | 
| Usability | Completion without handover, repeats needed, ease rating (1–5) | Report with quotes | 
  
### 6.4 Reporting rules 
  
Every reported number links to the traces that produced it. Results are broken down by language, phone and task set, and shown with hints on and off. Failures are listed with a one-line cause. Nothing is rounded up or cherry-picked; if a metric was not measured, the report says so. 
  
--- 
  
## 7. Demo video plan (target 2:45, hard limit under 3:00) 
  
| Time | Shot | Purpose | 
|---|---|---| 
| 0:00–0:15 | An older adult squinting at small text, about to hand the phone over; title card | The problem in human terms | 
| 0:15–0:55 | A1 on a real phone: the person says the goal, ring and caption appear, they tap, SARTHI follows, ends with "Is this comfortable to read now?" | Core loop, user decides success | 
| 0:55–1:40 | A4 then A5 in Hindi, including a numbered choice; then A6, where the person opens the wrong app and SARTHI calmly guides from there | Different start, choice, recovery | 
| 1:40–2:05 | A short Tamil task, including "repeat" and "slower" | Language, patience | 
| 2:05–2:20 | A9: SARTHI declines a payment screen kindly | Trust and honest limits | 
| 2:20–2:35 | Side-by-side with the Console Live view: element wireframe, chosen element, verifier verdicts; then a terminal running `docker compose up` | It is real and runs as required | 
| 2:35–2:45 | Held-out results in one sentence and one number; Round 3 in one sentence | Credibility and continuity | 
  
Recording rules: use a real phone with screen recording plus a second camera over the person's shoulder; keep real speaking pauses; label any cut or speed-up on screen; add burned-in subtitles for Hindi and Tamil; check the final length is under 3:00; upload as **public**. 
  
--- 
  
## 8. Pitch PDF content map 
  
Keep it readable: 10–12 slides, large type, one idea per slide, exported to PDF and opened on another machine before submitting. 
  
1. **Problem.** The gap between knowing what you want and knowing the phone's vocabulary; the cost of handing the phone over. 
2. **Solution.** SARTHI in one sentence and one photo of the ring and caption on a real screen. 
3. **How it works.** The Section 3.1 diagram, simplified, plus the five commitments. 
4. **Evidence.** Held-out success, recovery rate, latency, per-language measurements, usability quotes. 
5. **Users and market.** Older adults and new smartphone users in India. The agent researches and cites current figures (for example the UNFPA India Ageing Report and recent smartphone adoption data) **[VERIFY]**; no uncited numbers. 
6. **Dependencies and costs.** Android accessibility APIs, chosen STT, TTS and LLM providers, the per-task cost formula and measured averages, and the on-device options that lower cost. 
7. **Fallbacks.** The Section 3.11 matrix in plain language. 
8. **Privacy and safety.** What is read, what is sent, what is never stored, what SARTHI refuses to do. 
9. **Launch strategy.** Pilot with senior-citizen associations, NGOs and libraries; family members and volunteers as setup helpers; the Play Store path and its policy steps; Android developer verification; India's DPDP readiness. 
10. **Round 3 plan.** Section 10 in one slide. 
11. **Team.** 
--- 
  
## 9. Submission checklist (run from a clean machine before clicking Submit) 
  
- [ ] Every [VERIFY] item in Section 2 is confirmed on the dashboard, and the pitch uses the exact problem wording. 
- [ ] The repository is public and clones anonymously. 
- [ ] With no `.env`, `docker compose up` builds and the Console main screen loads at `http://localhost:8080` on Linux and macOS (and Windows/WSL2 if possible). 
- [ ] `/v1/status` shows "key not set" cleanly; no stack traces on any page without keys. 
- [ ] `.env.example` lists every variable with placeholder values; CI's env check passes. 
- [ ] No real keys anywhere in the history (secret scan passes). 
- [ ] README build and install instructions work when followed literally by someone new. 
- [ ] The APK is attached to a GitHub Release and installs on a fresh phone; restricted-settings steps are documented. 
- [ ] The YouTube video is public, under 3:00, and the link opens while logged out. 
- [ ] The pitch PDF opens and covers all five required topics. 
- [ ] Meaningful original code comfortably exceeds the brief's line threshold, with no vendored libraries. 
- [ ] Draft fields stay complete at all times (an unsubmitted draft auto-submits at the deadline). 
- [ ] Submit with at least 24–48 hours of buffer; watch for the verification email. 
--- 
  
## 10. Round 3 roadmap 
  
Round 3 continues the same idea, so every item below extends Round 2's protocol, providers and evaluation rather than replacing them. 
  
**R3.1 Coverage and robustness.** Grow the held-out set and the device matrix (more manufacturers and Android versions). Add retrieval of similar past screens from consented traces to improve grounding on hard screens, keeping it general rather than route-based. Support region pointing for screens with no usable elements. Improve typing help. 
  
**R3.2 Conversation.** Automatic listening windows after questions, barge-in, streaming STT and TTS, an optional wake word, and an experiment with speech-to-speech models measured against the cascade. 
  
**R3.3 Privacy and offline.** Move speech on-device wherever quality allows; test a small on-device model for simple steps behind the same protocol; host the Brain in an India region with a written retention policy. Prepare for India's DPDP Rules, whose core notice and consent obligations take effect on 13 May 2027. 
  
**R3.4 Distribution.** Prepare the Play Console accessibility declaration and in-app prominent disclosure. Assess `isAccessibilityTool` eligibility honestly with policy guidance, since Google limits it to apps whose primary purpose is supporting people with disabilities and rejects false claims. Complete Android developer verification ahead of its global rollout in 2027. Add an assisted-setup flow so a family member or volunteer can enable SARTHI in a few minutes. 
  
**R3.5 Field pilot.** Partner with senior-citizen groups and NGOs, run a multi-week pilot, and add languages one at a time after measurement. 
  
**R3.6 Safety features.** Scam-awareness prompts (for example when a screen asks for an OTP) and a one-tap "call my trusted person" option. 
  
--- 
  
## 11. Risk register 
  
| Risk | Likelihood | Impact | Mitigation | 
|---|---|---|---| 
| Judges expect to see the Android UI from `docker compose up` | Medium | High | Console mirrors app branding and runs the real Brain; README explains; APK release; optional emulator profile; ask organisers | 
| Planner latency feels slow | Medium | High | Acknowledgement earcon, fast model tier, compaction, ring before speech, escalate only when needed | 
| Wrong element highlighted | Medium | High | ID-only grounding, validator, confidence policy, hedged wording, verifier catches mistakes | 
| Tamil recognition or speech quality is weak | Medium | High | Measured bake-off, cloud provider where better, read-back confirmation, native review | 
| OEM battery managers kill the service | High (in India) | Medium | Onboarding exemption step, disconnect detection, test on two manufacturers | 
| Sideloaded app cannot enable the service | High | Medium | "Allow restricted settings" guidance; `adb` installs on demo phones | 
| Microphone blocked while another app is in front | Medium | High | Spike S3 before building the voice loop | 
| Privacy leak through screen data | Low | High | Device-side redaction, sensitive-screen pause, no storage, opt-in traces only | 
| Accusation of hard-coded routes | Medium | High | No-routes CI check, three disjoint task sets, hints-off results, Console shows reasoning | 
| Demo-day network failure | Medium | High | `adb reverse` over USB, recorded backup run, offline practice scenario | 
| Video too long or private | Low | High | Timed script, public upload, checklist | 
| Scope creep | High | Medium | Gates, Section 1.5 exclusions, Section 5.9 cut order | 
  
--- 
  
## 12. Working rules for the coding agent 
  
1. Work one milestone at a time. Stop at every gate and report in `docs/PROGRESS.md`. 
2. Keep `main` runnable: the Compose smoke test must pass on every merge. 
3. Never commit secrets. Treat placeholder values as "not set". Add every new environment variable to `.env.example` in the same change. 
4. Do not put app-specific routes, package names or acceptance-scenario phrases in `server/sarthi/core/`. Hints go in `hints/` only and must be general. 
5. The app never performs actions on the person's behalf in Round 2. No `performAction` or `dispatchGesture` on other apps' nodes. 
6. Prompts are versioned files. Any prompt change runs the eval on the development set and records the before/after numbers in the pull request. 
7. Never look at, tune against, or copy from the held-out set before M6. 
8. Report evaluation results exactly as measured. Never fabricate or estimate a number and present it as measured. 
9. Ask a human before changing scope, safety policy, privacy behaviour, provider defaults, or anything that touches real user data. 
10. Prefer small, tested modules. Keep third-party code as dependencies, not copies. 
11. Re-check model IDs, SDK versions, `targetSdk` requirements and prices against official pages at build time and note the date checked. 
--- 
  
## 13. Open questions for the team 
  
1. What is the exact Round 2 problem wording (our copy has a blank), and are there judging criteria? 
2. What is the authoritative deadline and timezone? 
3. How many people, and with what skills (especially Android), are working on this alongside the agent? 
4. Which test phones are available (manufacturer, model, Android version)? 
5. Which API keys or credits do we have, and what is the spending limit? 
6. Can we reach older adults for usability sessions and native Hindi and Tamil speakers for reviews before Day 17? 
7. Is there a way to ask the organisers whether a web Console counts as the "main screen" for an Android product? 
8. Do we want public hosting for Round 2 (optional), or only local plus `adb reverse`? 
9. Which open-source licence do we prefer? 
--- 
  
## Appendix A — `.env.example` 
  
```bash 
# ---- Server ---- 
SARTHI_PORT=8080 
SARTHI_LOG_LEVEL=info 
SARTHI_PAIRING_CODE=change-me-pairing-code 
  
# ---- Planner (LLM) ---- 
# mock | gemini | anthropic | openai_compat 
SARTHI_LLM_PROVIDER=mock 
SARTHI_LLM_MODEL=set-model-id-from-provider-docs 
SARTHI_LLM_ESCALATION_MODEL=set-model-id-from-provider-docs 
GEMINI_API_KEY=your-gemini-key-here 
ANTHROPIC_API_KEY=your-anthropic-key-here 
OPENAI_COMPAT_BASE_URL=https://your-openai-compatible-endpoint.example/v1 
OPENAI_COMPAT_API_KEY=your-openai-compatible-key-here 
  
# ---- Speech ---- 
# device | sarvam | mock (device = phone's own engine) 
SARTHI_STT_PROVIDER=device 
SARTHI_TTS_PROVIDER=device 
SARVAM_API_KEY=your-sarvam-key-here 
  
# ---- Behaviour ---- 
SARTHI_SCREENSHOTS=auto # off | auto 
SARTHI_HINTS=on # on | off (eval runs both) 
SARTHI_RECORD_TRACES=false # true only on team test devices / consented studies 
  
# ---- Optional profiles ---- 
SARTHI_EMULATOR_IMAGE=pin-an-emulator-image-for-linux-kvm-hosts 
``` 
  
The Brain must treat any value that is empty, starts with `your-`, `set-`, `change-me` or `pin-`, or equals a known placeholder as "not set", so copying this file to `.env` never breaks startup. 
  
--- 
  
## Appendix B — Research notes and sources (checked 27 November 2026) 
  
Paraphrased findings that shaped this plan. Re-verify before relying on them. 
  
- **Play accessibility policy.** Non-accessibility-tool apps may not use the Accessibility API to autonomously initiate, plan and execute actions; they need a prominent in-app disclosure with affirmative consent and a Play Console declaration. Only apps whose primary purpose is supporting people with disabilities qualify for `isAccessibilityTool`. https://support.google.com/googleplay/android-developer/answer/10964491 
- **False `isAccessibilityTool` claims** are rejected by Play and blocked by Play Protect; Android 16 lets apps mark views as accessibility-sensitive so non-tool services cannot read them. https://android-developers.googleblog.com/2025/12/enhancing-android-security-stop-malware.html 
- **Advanced Protection mode** (Android 16/17) blocks and revokes accessibility access for apps not classified as accessibility tools. https://www.androidauthority.com/android-advanced-protection-mode-accessibility-apk-teardown-3640742/ 
- **Restricted settings.** Since Android 13, apps installed outside session-based app-store installers cannot enable accessibility until the user allows restricted settings from the app info page; Android 15 made this mandatory in the compatibility definition. https://androidauthority.com/android-15-restricted-settings-sideloading-3481098 
- **Android developer verification** went live on 30 September 2026 in Brazil, Indonesia, Singapore and Thailand, with global rollout planned for 2027; ADB installs and an "advanced flow" remain available; free limited distribution covers up to 20 devices. https://developer.android.com/developer-verification/guides 
- **Screenshot API rate limit.** `takeScreenshot` (API 30+) was limited to one per second in Android 11 and later raised to about three per second. AOSP mirror commits: https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/113436f49faf881392f59be28c9e4c165eb71bd3 
- **On-device recognition support** can be queried at runtime (installed, downloadable and online languages). https://developer.android.com/reference/android/speech/RecognitionSupport 
- **Foreground services and the microphone.** On Android 14+, a microphone-type foreground service cannot be created from the background in most cases; start it while an activity is visible. https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start 
- **Emulator containers** require a Linux host with KVM; macOS and Windows are not supported. https://github.com/google/android-emulator-container-scripts 
- **Sarvam speech APIs.** Saaras v3 is the recommended STT model (Saarika v2.5 is legacy); streaming accepts WAV or raw PCM; REST is for clips under 30 seconds. https://docs.sarvam.ai/api-reference-docs/speech-to-text/apis/overview — pricing: https://www.sarvam.ai/api-pricing 
- **Gemini pricing** is changing between 2026 and 2027 rates; use the official page. https://ai.google.dev/gemini-api/docs/pricing 
- **Claude API** model IDs and pricing: https://docs.claude.com/en/api/overview 
- **India DPDP Rules 2025** were notified on 13 November 2025; notice, consent and most data-fiduciary obligations apply from 13 May 2027. https://www.barandbench.com/view-point/meity-notifies-final-digital-personal-data-protection-rules-2025 
 
 
