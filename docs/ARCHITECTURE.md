# SARTHI architecture

SARTHI helps someone who knows what they want but may not know the phone's vocabulary. They can say “the writing is too small.” SARTHI reads the current screen, offers one instruction, and watches what happens when they act. The person confirms when the result feels right.

```mermaid
flowchart TD
    A["Android app · real phone screen"]
    W["Judge's browser · recorded phone screen"]
    subgraph Docker["Docker on the judge's computer"]
        B["SARTHI Brain · remembers the goal and checks each step"]
        S["Local speech · Whisper listens, Piper reads aloud"]
        C["Console files · the web app"]
    end
    M["AI model · suggests one next move"]
    C -->|"Serves the web app"| W
    W -->|"Try-it sends goal and recorded controls"| B
    B -->|"Checked instruction"| W
    A -->|"Goal, visible controls and what changed"| B
    B -->|"What to highlight and say"| A
    A <-->|"Recorded voice in, spoken instruction out over USB"| S
    W <-->|"Recorded voice in, spoken instruction out"| S
    B -->|"Goal, current controls and recent steps"| M
    M -->|"Suggested control and expected change"| B
```

## What runs where

| Component | Owns |
|---|---|
| Android client | Explicit consent and active-session capture, accessibility events, fresh screen snapshots, device-side redaction, initial push-to-talk, session microphone and speech output, local commands, pass-through ring and caption, patience timers and reconnect. |
| Brain service | Python 3.12, FastAPI and Pydantic. Owns goal and recent turn history, second redaction pass, policy, model calls, deterministic validation and verification, opt-in redacted traces, replay and evaluation. Sessions expire after 30 idle minutes. Provider secrets stay here. |
| Console | Vite, React and TypeScript compiled to static assets served by the Brain at `/`. Shows Try-it, replay and provider status. A paired live view can show the target and observed verifier verdict when implemented. Recorded screens enter the same planning path as live screens. |
| Runtime | One default Docker Compose service starts the Brain and Console on port 8080. Android ships separately as an APK. A paired local USB connection uses `adb reverse tcp:8080 tcp:8080`. Public hosting and a containerized Android emulator are outside the deadline path. |

Android handles the increase-font-size demo locally. It recognizes requests to enlarge text, inspects visible controls in the resolved system Settings app and associates each adjustment button with its slider. After a tap it reads the system font scale and asks the person to confirm comfort when the value increases. Its recovery button opens Android’s text settings. This capability uses the same speech services as general guidance and works with captions when disconnected. It creates no planner session. Other goals continue through the Brain below.

While setup is visible, Android starts a microphone foreground service for the live session. The client waits until spoken playback ends before listening. It detects the end of a reply on device and sends the short audio clip to the existing Brain transcription endpoint. A clear comfort answer continues or finishes the current task. The compact overlay expands on tap for captions and touch controls. Stop, lock, service interruption and session expiry release capture.

## Inside the Brain

**Who decides what?** The model connects everyday words to possible actions. Code checks that a suggested control exists and can be used. The person taps it. Code then compares the next screen with the expected change. Only the person can confirm that the overall result meets their need.

| Situation | Decision |
|---|---|
| A relevant control is visible and passes the checks | Highlight it and speak one instruction. |
| Several controls could fit the request | Ask the person to choose. |
| A proposed target disappeared or never existed | Discard it and reconsider the current screen. |
| The tap happened and the screen is still loading | Wait. |
| An unexpected screen appeared | Keep the goal and plan from the screen the person reached. |
| The screen is sensitive, unreadable, or the goal appears complete | Pause on sensitive content, explain an unreadable screen, or ask the person to confirm completion, respectively. |

1. **Read the turn.** Receive the language, utterance, redacted screen, session and snapshot identifiers. Check safety before any provider call. Keep only relevant visible elements. Inherit labels from children of clickable containers, derive roles and location words from bounds, and distinguish the keyboard and dialogs.
2. **Interpret the goal.** Preserve the person's own words and unresolved choices. The goal remains active across app changes. Ask a short question when several intents fit.
3. **Propose one step.** A versioned prompt takes the goal, current elements, recent guidance and observations. A configurable provider returns a typed decision with an expected outcome. Available actions cover guidance for tap, long press, typing, scrolling, Back and Home, along with wait, clarify, choose, confirm success and decline. Keep model IDs and provider settings in configuration.
4. **Validate before showing or speaking.** Check the schema, target membership in the referenced snapshot, action compatibility, visibility, language and policy. Retry an invalid model response once with the validation error, then clarify or explain the limit. Android checks that the snapshot and target are still current before rendering.
5. **Verify the human action.** Compare the next observation with the previous expectation. Examples include a keyboard becoming visible, a field gaining focus, a label appearing, or an expected app change. Classify expected progress, a pending target tap, no change, a wrong app, an interruption, or another unexpected screen. Wait or replan from what actually appeared. Ask the person to confirm success.

For example, a step points at the search control and expects the keyboard to open. If the person opens a different app, its snapshot cannot satisfy that expectation. The Brain keeps the original goal, clears the old target, and offers guidance from the new screen. This behavior applies to any app that exposes enough accessible information.

## The shared v1 contract

| Interface | Responsibility |
|---|---|
| `ScreenState` | Snapshot identity, package, screen dimensions, keyboard state, visible elements with temporary IDs, labels, roles, bounds and interaction flags. |
| `StepDecision` | Step and source snapshot identity, action kind, current target or choices, localized spoken instruction and caption, confidence and machine-checkable expectation. |
| `Observation` | Previous step reference, observed action if available, and the fresh screen. The phone never applies a late step to a different snapshot. |
| `WS /v1/session` | Paired session lifecycle, turns, observations and step responses. Stop and session expiry clear transient state. |
| `POST /v1/plan` | Stateless single-step entry point for Console Try-it and fixture tests using the same planner and validator. |
| `GET /healthz`, `GET /v1/status` | Health and actual provider readiness, including missing or placeholder keys. |
| `/v1/sessions/{id}/watch` | Optional paired, read-only live view. Replay remains usable with no connected phone. |

Version JSON Schemas and example messages under `protocol/`. Run Kotlin and Python contract tests against the same examples. Keep production reasoning under `server/sarthi/core/`, model and speech integrations under `providers/`, and versioned prompts outside source code. Keep recordings, test fixtures and demo navigation in their own directories. See sections 3.2–3.13 of the [original brief](ORIGINAL_BRIEF.md) for the full design.

## Generalization, privacy and Round 3

- The planner gets current UI evidence and history. Package names may be observed or used by safety policy. Demo-specific package branches, navigation sequences, fixed coordinates, canned goals and device-specific IDs are excluded from guidance code. Test with paraphrases, reordered elements, regenerated IDs, unexpected screens and sealed tasks with hints disabled.
- On a hidden or unreadable screen, explain the limit. On a sensitive goal or screen, pause locally before transmitting screen content. Capture only in a consented active session. Keep screenshots and research recording off by default. Use test accounts for recordings. The Android overlay only points and explains.
- With no keys, serve a labelled limited matcher and recorded replay. A configured provider must pass a real free-form task before the team claims live model guidance. Both clients send tap-to-speak PCM audio to the local Brain. Both clients play the WAV synthesized by the Brain’s local Piper model. Android can use an installed offline voice if playback fails. The planner returns a numbered caption for display and a separate spoken sentence using the same validated option order. Optional providers use the same interfaces and are evaluated per language.
- Round 3 retains the protocol and evaluation corpus. Move the session-store implementation to shared storage when multiple Brain instances are needed. Extend provider adapters for hosted or on-device inference, add OEM fixtures, benchmark additional languages, and evaluate screenshot grounding behind consent and policy checks. Each extension must pass the existing grounding and recovery tests.

## Running M2 protocol

The Console calls `POST /v1/plan` with the goal, language, mode, current screen and up to eight prior outcomes. The Brain filters the screen, then builds an action menu from the capabilities of the visible controls. Ollama chooses from that menu using the goal and observed history. The server attaches the original snapshot and control IDs, checks the selection, and renders a localized instruction. A model failure gets a labelled keyless fallback. The keyless path compares the goal with visible labels and offers choices for ties. `POST /v1/choice` validates the user's selection. `POST /v1/verify` compares the before screen, the proposed step and the observation. A verified transition establishes one step of progress. Goal completion requires the person's confirmation.

For a stateful client, fetch `GET /v1/pairing` on the local service. Connect to `WS /v1/session` and send the [example session envelope](../protocol/examples/session.json) with that code. Use the server's returned session ID thereafter. Send `turn` with a plan request, then `observation` with the issued step ID, observed gesture and fresh screen. The server returns the verdict and, for a settled transition, a fresh decision. Use `command` with `{"command":"repeat"}` or `{"command":"stop"}`. Disconnect or 30 minutes idle releases the in-memory session. Pairing is local to this single Brain process. A shared session store and authenticated remote pairing are deployment work for Round 3. Android transport integration is M3. The optional live watcher is outside the M2 review.
