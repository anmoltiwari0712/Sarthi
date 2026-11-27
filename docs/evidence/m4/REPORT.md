# M4 recovery review

November 28, 2026 IST. Android API 36 emulator `emulator-5582`, USB port reversal, Docker Brain, local Ollama `llama3.2:latest`. Inputs were typed or tapped.

| Check | Result |
|---|---|
| Wrong app | While guiding toward Display in Settings, the tester opened Clock. The Brain returned LEFT_APP and a Back instruction. Android Back restored Settings, the Brain recognized the original app and guidance resumed. |
| Wrong page | The tester tapped Sound instead of Display. The Brain identified the unexpected page and asked the person to go back. Returning to the original controls restored the Display instruction. |
| Choice | “Display or Storage” on Settings produced two numbered badges and two panel buttons. Entering “the second one” via Reply highlighted Storage. Reply also accepts a unique option name or a digit. The person then operates the highlighted control. |
| Connection loss | Recreating the Brain interrupted the socket. Android fetched a fresh pairing code and obtained a new step for the current goal. Previous turn history is lost on reconnect. |
| Sensitive screen | In Console Try-it select Privacy check, choose Local AI and enter an ordinary goal. The visible privacy pause matched the API response, which reported zero model attempts. Provider-spy tests also covered synthetic sensitive and blank screens during an observation. |
| Waiting and interruptions | Unit tests covered a pending tap followed by a delayed page change, an unchanged screen, stale responses, an interruption and resuming from a different page. The Android timer test advanced a simulated clock across 30 and 75 seconds, then through ten minutes and observed only two reminders. Device dialog detection depends on accessibility events from the operating system. |

[Watch the 25-second emulator replay](recovery.mp4) and [inspect the redacted verdicts](emulator-trace.txt). The capture contains ordinary emulator Settings and Clock screens.

## Reproduce

Start the local Brain and Android as described in the [README](../../../README.md#use-live-android-guidance). Start in Settings and scroll until Display and Storage are visible. Enter “Display or Storage,” choose a number, then deliberately tap a different row. Android Back returns to the prior page. The Console privacy example is available independently of Android.

Both Android builds and lint passed. Six Android unit tests, 22 Brain tests and the paired WebSocket smoke passed. Run `python3 scripts/eval_brain.py --mode ollama` to reproduce the single-step development evaluation. The reviewed relevance check scored 27/30 on this machine and clarified both unrelated goals. It also requested clarification for three legitimate paraphrases covering notifications, a timer and a morning alarm. M2 scored 28/30 and guessed visible controls on the unrelated goals. [Per-case measurements](development.json).

Physical-device acceptance, voice recognition of choice replies and listening quality remain open. The release uses the existing local model. The longer brief’s second-phone benchmark, screenshot fallback and escalation to a stronger model remain outside this compressed milestone. A user may need to scroll to find a suggested choice on a different device.
