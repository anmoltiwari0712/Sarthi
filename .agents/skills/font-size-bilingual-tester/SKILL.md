---
name: font-size-bilingual-tester
description: >-
  Aggressively tests the end-to-end "Increase Font Size" workflow in both English
  and Hindi/Hinglish, probes Whisper speech transcription for real mis-hearings,
  learns missing phonetic variants into VoiceSimilarityMatrix without breaking
  conflict guards, and verifies recovery from intentional wrong tasks and taps.
  Use when asked to stress-test, audit, improve, or debug the font size voice
  and live-guidance workflow in Hindi or English.
---

# Font Size Bilingual Tester

Run a closed-loop stress test on SARTHI's **Increase Font Size** workflow (`en-IN` and `hi-IN`). Each cycle captures real Whisper ASR outputs, learns missing phonetic transcriptions into `VoiceSimilarityMatrix.kt`, tests intentional wrong tasks and wrong taps, fixes every failure, and re-runs until clean.

## Prerequisites

- **Brain container running** on `http://127.0.0.1:8080` (`curl -sf http://127.0.0.1:8080/healthz`). If down, start it from `server/` (`docker compose up -d`).
- **Android SDK / Gradle** available in `android/` (`./gradlew testDebugUnitTest lintDebug`).
- **Optional live device check:** Android emulator (`adb devices`) with accessibility enabled for end-to-end wrong-tap UI checks.

## Step 1: Probe Bilingual Speech Transcriptions

Run the bundled probe script to synthesize English and Hindi/Hinglish utterances via `/v1/voice/speak` (plus optional multi-speaker `edge-tts` voices inside the Brain container if available), resample to 16 kHz mono PCM16, and send each clip to `/v1/voice/transcribe`:

```bash
python3 .agents/skills/font-size-bilingual-tester/scripts/probe_transcriptions.py \
  --out /tmp/sarthi_font_probe.json
```

Inspect every returned `transcript` across all categories in [test_corpus.json](./references/test_corpus.json):
- `en_goal_positive` & `hi_goal_positive` — legitimate ways an elder or user asks to enlarge text/font.
- `en_comfort_yes` & `hi_comfort_yes` — affirmative replies at the comfort prompt (`yes`, `हाँ`, `ठीक है`, `हो गया`, `haa`).
- `en_comfort_no` & `hi_comfort_no` — requests to keep enlarging (`no`, `नहीं`, `और बड़ा`, `abhi chhota hai`).
- `voice_commands` — live navigation commands (`repeat`, `दोहराएँ`, `slower`, `धीरे`, `back`, `वापस`, `stop`, `रोकें`).
- `negative_conflict` — phrases that **must NOT** trigger Increase Font Size (`increase the volume`, `make the text smaller`, `change font color`, `अक्षर छोटे करने हैं`, `आवाज़ बढ़ाओ`).

If an Android emulator is active, also inspect live microphone transcriptions caught during manual/automated runs:

```bash
adb logcat -d -s SarthiLive:I | grep -E "voice_heard=|open_ended_heard=|comfort_heard="
```

## Step 2: Evaluate Transcripts & Learn Into the Similarity Matrix

Verify every captured transcript against the real Kotlin matching logic:
1. Check `FontSizeGuide.matches(transcript)` ([FontSizeGuide.kt](../../../android/app/src/main/java/in/sarthi/guide/FontSizeGuide.kt)) for all positive goals and negative conflicts.
2. Check `comfortAnswer(transcript)` ([VoiceAnswer.kt](../../../android/app/src/main/java/in/sarthi/guide/VoiceAnswer.kt)) for all comfort yes/no variants.
3. Check `localCommand` / `VoiceSimilarityMatrix.bestMatch(transcript, VoiceSimilarityMatrix.liveCommandMatrix, 0.78)` ([GuideReply.kt](../../../android/app/src/main/java/in/sarthi/guide/GuideReply.kt), [VoiceSimilarityMatrix.kt](../../../android/app/src/main/java/in/sarthi/guide/VoiceSimilarityMatrix.kt)) for live voice commands.

When a valid English or Hindi/Hinglish utterance fails because Whisper mis-transcribed it (for example Hindi homophones like `"फार्ट साईस"`, `"फंट साइज"`, `"बड़ाना"`, `"बदाना"`, `"हाँ जी"`):

- **Update** [VoiceSimilarityMatrix.kt](../../../android/app/src/main/java/in/sarthi/guide/VoiceSimilarityMatrix.kt) (`fontSubjects`, `fontIncreases`, `comfortMatrix`, or `liveCommandMatrix`) — or [FontSizeGuide.kt](../../../android/app/src/main/java/in/sarthi/guide/FontSizeGuide.kt) / [VoiceAnswer.kt](../../../android/app/src/main/java/in/sarthi/guide/VoiceAnswer.kt) only if tokenization or normalization is the root cause.
- **Guard conflict safety:** Never add overly short or ambiguous tokens (`< 3` chars without word boundaries, or generic verbs/volume/color/smaller words) that could match `negative_conflict` phrases or weaken `fontConflicts` (`0.80`).
- **Lock into regression tests:** Add every newly learned transcript and negative control to:
  - [FontSizeGuideTest.kt](../../../android/app/src/test/java/in/sarthi/guide/FontSizeGuideTest.kt)
  - [VoiceAnswerTest.kt](../../../android/app/src/test/java/in/sarthi/guide/VoiceAnswerTest.kt)
  - [VoiceSimilarityMatrixTest.kt](../../../android/app/src/test/java/in/sarthi/guide/VoiceSimilarityMatrixTest.kt)

Re-run `./gradlew testDebugUnitTest` after updates and verify zero false negatives and zero false positives.

## Step 3: Deliberate Wrong-Task & Wrong-Click Torture Test

Do not stop at happy paths. Purposefully perform wrong actions across every stage of the workflow and verify SARTHI recovers cleanly:

| Stage | Deliberate Wrong Action | Expected SARTHI Response |
| :--- | :--- | :--- |
| Try-Out voice | Say `"open whatsapp"`, `"volume badhao"`, `"make text smaller"`, `"अक्षर छोटे करने हैं"` | Rejects match (`FontSizeGuide.matches == false`), speaks `live_tryout_fallback` asking for font-size phrase |
| Home / Launcher | Launch wrong app (Chrome, YouTube, Dialer) instead of Settings | Returns `font_wrong_app` telling user to go Home and open **Settings** |
| Settings root | Tap wrong submenu (`Network & internet`, `Apps`, `Battery`, `Sound`) | Returns `font_wrong_submenu`, highlights `Navigate up` / back arrow |
| Font Size screen | Tap `-` (`Make smaller` / `छोटा करें`) instead of `+` | Fires `font_tapped_smaller`, warns user to tap `+` (`Make larger`) |
| Any active step | Tap a sibling button outside the pulsing highlight ring | Fires `font_wrong_tap` (or screen-specific wrong-tap hint), keeps ring on target |
| Comfort check | Answer `"no"` / `"नहीं"` / `"अभी छोटा है"` | Returns `ComfortAnswer.CONTINUE`, keeps guide active for another `+` tap, then finishes on `"yes"` / `"हाँ"` |

Verify both:
1. **Deterministic unit tests** in `FontSizeGuideTest.kt` and `VoiceAnswerTest.kt` (add any missing wrong-submenu/wrong-app/comfort-continue scenario).
2. **Live emulator verification (when connected):** Build & install (`cd android && ./gradlew installDebug`), launch the app, walk from Home into Settings → wrong app (`am start` Chrome) → Settings → wrong submenu (`Apps`) → Display → Display size and text → tap `-` (`Make smaller`), and verify `adb logcat -d -s SarthiLive:I` plus `adb exec-out screencap -p` confirm accurate guidance cards and zero crashes.

## Step 4: Reiterate, Fix, and Verify Gate

If Step 1–3 uncovered any failure or gap:
1. List every gap clearly (missed transcript, conflict leak, missing/unclear fallback hint, UI ring stall).
2. Implement the fix cleanly in code and tests.
3. Re-run Step 1 (if speech/matching changed), Step 3 wrong-task checks, and the full Android quality gate:

```bash
cd android && ./gradlew testDebugUnitTest lintDebug assembleDebug
```

Report a summary table covering: **Transcripts Probed**, **Mis-transcriptions Learned**, **Wrong-Task Recovery Results**, and **Gradle Test/Lint Status**.
