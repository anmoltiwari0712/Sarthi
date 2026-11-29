# Implementation Plan: Local Zero-Key Ollama Integration for General End-to-End Android Workflows

## Goal Description
Extend SARTHI beyond the verified English & Hindi **Font Size** prototype so that any general Android workflow spoken by a user (for example, opening Clock and starting a timer, navigating Settings for Bluetooth/Battery/Brightness, or switching apps from the Home screen) works end-to-end using a **local, keyless Ollama LLM** warmed automatically alongside Docker.

The existing deterministic **Font Size** workflow (`FontSizeGuide`, `VoiceSimilarityMatrix`, `VoiceAnswer`) remains the fast-path for larger-text goals so its tested English and Hindi behavior and sub-second responsiveness stay completely intact.

---

## User Review Required

> [!IMPORTANT]
> **Ollama Execution Trade-off (Mac/Windows Docker VM vs. Host GPU)**
> On macOS (16 GB RAM observed, `llama3.2` already present in `~/.ollama/models`), containers inside Docker Desktop/Colima run in a Linux VM without Apple Metal GPU access (CPU-only), whereas native host `ollama` uses Apple Silicon GPU (~0.5–1.5s/turn vs ~6–15s/turn inside CPU Docker).
> - **Recommended approach:** Run a containerized `ollama` service in `docker-compose.yml` (so a judge who only runs `docker compose up` gets Ollama out-of-the-box with zero manual install) **AND** let `server/sarthi/providers.py` prefer `host.docker.internal:11434` when host Ollama is running, falling back automatically to `http://ollama:11434`.

> [!WARNING]
> **Keyless Smoke Test Compatibility (`scripts/smoke_compose.sh`)**
> `scripts/smoke_compose.sh` explicitly exports `SARTHI_OLLAMA_MODEL=""` and asserts `/v1/status` returns `planner == "key_not_set"` and `live_guidance == false`. Any default Compose model configuration will use `${SARTHI_OLLAMA_MODEL-llama3.2:1b}` (or `${VAR-...}` only when unset, not when explicitly set to empty string `""`) so existing keyless CI/smoke tests keep passing unchanged.

---

## Open Questions

Please confirm your preferences on these three design choices before we begin coding:

1. **Docker + Ollama Setup Mode:**
   - **Option A (Recommended — Hybrid Auto-Fallback):** Include an `ollama` container + persistent volume in `docker-compose.yml` (pulling/warming automatically on startup) *and* have the Brain auto-check host Ollama (`host.docker.internal:11434`) first before using `ollama:11434`. Best of both worlds: fast GPU on your Mac, zero-setup Docker-only for judges.
   - **Option B (Host-only Ollama):** Expect the judge to run `ollama serve` natively outside Docker. Faster on Mac, but requires an extra non-Docker step for judges.
2. **Default Model for Speed + Multilingual Support:**
   - **Option A (`qwen2.5:1.5b` or `llama3.2:1b`):** Small (~1–1.3 GB), loads quickly and runs reliably inside CPU-only Docker VMs; `qwen2.5:1.5b` has notably stronger Hindi/Devanagari understanding than `llama3.2:1b`.
   - **Option B (`llama3.2` / `3b`, already cached on your Mac):** Higher accuracy in English, heavier/slower inside a CPU-only Docker container.
3. **Scroll Handling When Target Is Off-Screen (Home App Drawer / Settings Lists):**
   - Should Ollama proactively emit `GUIDE_SCROLL` on scrollable containers (`RecyclerView` / Launcher) when the user asks for an app or setting not currently visible on screen, rather than immediately asking `ASK_CLARIFY`? (Recommended: **Yes**, with an `at_most_2_scrolls` loop guard via `history` so it falls back cleanly to `ASK_CLARIFY` if still not found.)

---

## Architecture Overview (Proposed End-to-End Routing)

```mermaid
flowchart TD
    Speak["User Speaks Goal on Home Try-Out or Mic Tab"] --> CheckFont{"FontSizeGuide.matches(goal)?"}
    CheckFont -->|"Yes (English / Hindi Font Size)"| FastPath["Existing FontSizeGuide\n(Zero change, verified baseline)"]
    CheckFont -->|"No (Any General Task)"| Session["BrainConnection WS /v1/session\n(mode = ollama)"]

    Session --> Redact["core/screen.py\nFilter sensitive & offscreen nodes"]
    Redact --> Plan["planner.py -> Ollama\n(Single structured JSON call + keep_alive=30m)"]
    Plan --> Overlay["TrialOverlay Ring + Edge-TTS/Piper Audio"]
    Overlay --> Obs["AccessibilityEvent Observation\n+ core/verifier.py"]
    Obs -->|"EXPECTED_MET"| Plan
    Obs -->|"LEFT_APP / UNEXPECTED_SAME_APP"| Recover["GUIDE_BACK / return_app Recovery"]
```

---

## Proposed Changes

### 1. Docker & Fast Ollama Startup (`docker-compose.yml`, `server/`)

#### [MODIFY] [docker-compose.yml](file:///Users/bilkulanmol/Dev/Sarthi2.0/docker-compose.yml)
- Add an `ollama` service (`image: ollama/ollama:latest`, persistent volume `ollama_models:/root/.ollama`, memory/keep-alive env vars `OLLAMA_KEEP_ALIVE=30m`, healthcheck on `/api/tags`).
- Add a lightweight one-shot init/warmup step (or startup hook in `brain` calling `POST /api/pull` + `/api/chat` warmup asynchronously during `lifespan`) so the configured lightweight model is pulled once into the Docker volume and held warm in RAM (`keep_alive: "30m"`).
- Default `SARTHI_OLLAMA_MODEL` using shell unset-only syntax (`${SARTHI_OLLAMA_MODEL-qwen2.5:1.5b}` or chosen model) so `SARTHI_OLLAMA_MODEL=""` in `scripts/smoke_compose.sh` remains respected.

#### [MODIFY] [providers.py](file:///Users/bilkulanmol/Dev/Sarthi2.0/server/sarthi/providers.py)
- Support ordered endpoint probing (`SARTHI_OLLAMA_URL` if set → `http://host.docker.internal:11434` → `http://ollama:11434`) caching the reachable URL so there is zero manual config on either host-Ollama or pure-Docker systems.
- **Latency optimization (2x faster per step):** Currently `Ollama.suggest()` makes **two sequential** LLM calls per turn (`suggest()` + `relevant()`). Consolidate into **one** structured JSON-schema response (`{"selection": ..., "plausible": boolean, "reason": string}` or explicit `ASK_CLARIFY` training in the prompt) with `"keep_alive": "30m"` and `"num_predict": 96`, cutting per-step LLM time in half while preserving schema validation.
- Add `warmup()` helper called at startup so model weights are already loaded in RAM before the user speaks their first goal.

#### [MODIFY] [step-v1.txt](file:///Users/bilkulanmol/Dev/Sarthi2.0/server/sarthi/prompts/step-v1.txt) & [planner.py](file:///Users/bilkulanmol/Dev/Sarthi2.0/server/sarthi/core/planner.py)
- Refine prompt guidance so Ollama knows:
  1. On Android Home / App Drawer, look for the target app or choose `GUIDE_SCROLL` on the workspace/drawer (`All apps` / scrollable view) if the requested app isn't visible yet.
  2. In Settings or app submenus, prefer `GUIDE_SCROLL` on the scrollable list when a matching section could be below the fold (while respecting `history` to avoid infinite scroll loops → `ASK_CLARIFY` after 2 scrolls).
  3. Select `CHECK_SUCCESS` once observed `history` shows the final requested action succeeded (e.g., toggle flipped or timer/alarm started).
- Retain `validate()` strict schema enforcement so Ollama can never reference fabricated IDs or incompatible actions; retain keyless matcher fallback if Ollama is unreachable or times out.

#### [MODIFY] [main.py](file:///Users/bilkulanmol/Dev/Sarthi2.0/server/main.py) & [speech.py](file:///Users/bilkulanmol/Dev/Sarthi2.0/server/sarthi/speech.py)
- Pre-warm Ollama alongside `prewarm_voice()` inside FastAPI `lifespan` (`asyncio.create_task`), without blocking `/healthz`.

---

### 2. Android General-Workflow Routing & Overlay Support (`android/`)

#### [MODIFY] [LiveGuide.kt](file:///Users/bilkulanmol/Dev/Sarthi2.0/android/app/src/main/java/in/sarthi/guide/LiveGuide.kt)
- **Open-ended Try-Out routing (`handleVoice` when `awaitingGoal == true`):**
  - Keep `if (FontSizeGuide.matches(words))` unchanged (uses deterministic `FontSizeGuide`).
  - For any other non-empty, non-private spoken goal (not a local voice command like `stop`/`repeat`/`slower`), transition out of `awaitingGoal`: set `goal = words.trim().take(500)`, `awaitingGoal = false`, call `panel()`, call `connect()`, and run `sample()` to immediately send the current screen to the Brain/Ollama!
  - Only play `live_tryout_fallback` when the transcript is empty/unusable or matches nothing meaningful.
- **Allow Launcher/App Drawer screen inspection for general goals:**
  - Remove the `if (fontGuide == null && app == launcher)` early return that previously blocked sending the Home screen to the Brain and forced generic `live_pick_app`. Keep `launcher = null` behavior only where needed so Ollama can directly highlight apps like **Clock**, **Settings**, **Phone**, or **Chrome** on the Home screen/Drawer.
- **Handle `GUIDE_BACK` and `CHECK_SUCCESS` cleanly:**
  - When Brain returns `kind == "GUIDE_BACK"` and no explicit target ID is provided, check visible controls for clickable `"Navigate up"` / `"Back"` so the green ring points directly to the back arrow when available.
  - When `confirming == true` on a Brain `CHECK_SUCCESS` step, continue supporting both English (`yes`/`no`) and Hindi (`हाँ`/`haa`/`नहीं`/`ना`) via `comfortAnswer(words)`.
- **Pre-warm WebSocket connection slightly faster & stabilize debounce:**
  - Trigger `connect()` immediately on `begin()` / switching from `awaitingGoal` so pairing completes before the 450 ms UI settle delay finishes.

#### [MODIFY] [HomePage.kt](file:///Users/bilkulanmol/Dev/Sarthi2.0/android/app/src/main/java/in/sarthi/guide/HomePage.kt) & String Resources (`values*/live_strings.xml`)
- Update the Try-Out prompt caption subtly in `en`/`hi`/`ta` so it welcomes *any* request while still showing `"I want to increase the font size"` / `"मुझे अपनी font size बढ़ाना है"` as a helpful example.

---

## Verification Plan

### Automated Tests
1. **Python Brain & Ollama Tests:**
   ```sh
   docker compose exec -T brain python -m unittest discover -s server
   python3 scripts/eval_brain.py --mode ollama
   bash scripts/smoke_compose.sh
   ```
   *(Add unit tests in `server/test_brain.py` validating single-call Ollama selection, URL resolution fallback, `GUIDE_SCROLL` preference, and keyless fallback.)*
2. **Android Unit Tests & Lint:**
   ```sh
   export ANDROID_HOME=/Users/bilkulanmol/Library/Android/sdk
   cd android && ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```
   Verify all existing 19 tests (including `FontSizeGuideTest`, `VoiceSimilarityMatrixTest`, `VoiceAnswerTest`, `OnboardingVoiceTest`) continue to pass with 0 regressions.

### Manual & Emulator Verification
1. **Docker Zero-Config Check:** From a clean `docker compose up -d --build`, confirm `/v1/status` reports `"planner": "ready"` and `"live_guidance": true` once Ollama warmup finishes.
2. **Regression Check — Font Size Flow (English & Hindi):**
   - Center **Try Out Voice Guide** → `"मुझे अपनी font size बढ़ाना है"` → verify identical fast `FontSizeGuide` flow from Home → Settings → `+` → `"haa"` finish.
3. **General End-to-End Workflows via Ollama (English & Hindi):**
   - **Workflow A (Clock Timer):** On Home Try-Out, say *"Set a timer for 5 minutes"* → verify Ollama guides opening **Clock** → **Timer** → digits/Start → `CHECK_SUCCESS`.
   - **Workflow B (Settings Feature):** Say *"I want to check my battery"* or *"Open Connected devices"* → verify Ollama guides Home/Drawer → **Settings** → scrolls if needed (`GUIDE_SCROLL`) → highlights target row → `CHECK_SUCCESS`.
   - **Workflow C (Wrong-Tap Recovery):** Tap a wrong menu item mid-flow and confirm `verifier.py` emits `LEFT_APP` / `UNEXPECTED_SAME_APP` → `GUIDE_BACK`.
