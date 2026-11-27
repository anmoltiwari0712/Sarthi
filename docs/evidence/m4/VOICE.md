# Two-way voice · November 28, 2026

## Initial voice build · 019ff31

**Review setup.** API 36 AOSP emulator `emulator-5582`, no installed Android recognition or synthesis service, USB reverse on port 8080, Docker Brain with whisper.cpp multilingual tiny and eSpeak NG, local Ollama `llama3.2:latest`. Audio was generated for testing. No personal recording was used.

| Check | Observed |
|---|---|
| Android microphone to goal | Injected “Open display settings” into the virtual microphone while the app was recording. The editable goal showed “Open Display Settings.” |
| First instruction and Repeat | Starting in Settings produced an Ollama step highlighting Display. The caption read “Try tapping ‘Display’.” Android reported playback completion. Repeat produced a second completion and measurable audio on the emulator output. |
| Follow-up | Tapping Display opened the Display page. The Brain reported EXPECTED_MET and Android played the next instruction. It suggested Navigate up even though the requested page was already open. Goal completion still needs planner evaluation. |
| Spoken reply | A numbered question on the Display page offered two choices with the same “Scrollable area” label. Reply → Speak a reply transcribed “The second one.” Keep guiding accepted option 2 and the Brain reported a user-selected step. The labels still need clearer descriptions. |
| Browser | In isolated Chrome, a generated microphone stream produced “Open Display Settings.” The Console requested a step automatically and its audio element reached the ended event. Browser hardware permissions and speaker volume need human review. |
| Language and validation | English audio was transcribed. English, Hindi and Tamil synthesis produced non-silent WAV files. Silence returned HTTP 422 and an oversized recording returned HTTP 413. Native-speaker comprehension remains open. |

**Reproduce.** Launch the [Android live guide](../../../README.md#use-live-android-guidance) and use a fresh spoken goal. For the API regression run `python3 scripts/check_voice.py` against the running Brain. It uses generated audio. Android debug/release builds, debug unit tests and lint passed. The Brain’s 22 tests and paired WebSocket smoke passed. Source remains private; no human microphone recording is needed for CI.

**Review gate.** Check that the Mac microphone picks up the owner's own words, verify the first instruction and a follow-up through the actual speakers, and record whether the voice is understandable at normal and slower speeds. The first English output was audible at the virtual device boundary; re-transcription of the synthesizer’s “Try tapping Display” was imperfect. The fallback voice is synthetic. Multilingual listening and physical-phone checks belong to the remaining acceptance work.

## Owner feedback and second voice build

The owner found the initial synthesizer choppy and the numbered choices awkward. The Mac's default input and output both pointed to Bluetooth earbuds. With owner approval, selected the built-in MacBook Air microphone as the system input, refreshed emulator host forwarding and verified the 48 kHz input route. The owner tapped Speak and confirmed the meter moved and their words appeared.

The Docker Brain now uses Piper neural voices in all three languages. Each revision-pinned voice ships with its upstream card at `/opt/sarthi/voices/<language>.MODEL_CARD`. The English voice was trained on LJ Speech. The Hindi and Tamil cards identify their Indic TTS datasets and terms. [English model card](https://huggingface.co/rhasspy/piper-voices/blob/5ec43b186ef915a195d3ddbcfd9916e76c503c3f/en/en_US/ljspeech/medium/MODEL_CARD) · [Hindi model card](https://huggingface.co/rhasspy/piper-voices/blob/5ec43b186ef915a195d3ddbcfd9916e76c503c3f/hi/hi_IN/rohan/medium/MODEL_CARD) · [Tamil model card](https://huggingface.co/ezhilkumaran/piper-tamil/tree/5e700a5c256baee2c49198afb25add46ab4b1ae8)

A real keyless plan on two labelled controls produced the caption “Which did you mean? 1. Display / 2. Storage” and the separate spoken sentence “Did you mean Display or Storage?” Whisper transcribed that entire sentence from both normal-speed and slower audio. One warm synthesis took 0.11 seconds for 2.11 seconds of English audio. The slower rendition lasted 2.36 seconds. [Listen to the returned WAV](spoken-choice.wav).

Android now plays the Brain's speech field and lets a sentence finish when only target geometry changes. A new instruction, an invalidated target, a privacy stop or an explicit replay can still interrupt. Silence displays input-routing help and the meter reads actual microphone samples. The Android builds, unit tests and lint passed. The Brain's 23 tests, paired WebSocket and three-language speech smoke passed. The owner tested the English instruction in Settings and reported “Clear through the whole sentence.” Isolated Chrome also transcribed a generated spoken goal and played its response to completion. Hindi and Tamil listener review and physical-phone acceptance remain open.

### Hindi input spot check

On the running Brain, synthesized “मुझे फोन की आवाज़ बढ़ानी है।” with the Hindi Rohan voice and sent the returned audio to the Hindi transcriber as 16 kHz mono PCM. It returned “模jiphone ki avas bahani hai”. The result included a stray character and missed words. This was one generated utterance. Hindi UI, prompts and voice output are implemented. Free-form Hindi recognition and end-to-end guidance need native-speaker testing.
