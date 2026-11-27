# Two-way voice · November 28, 2026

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
