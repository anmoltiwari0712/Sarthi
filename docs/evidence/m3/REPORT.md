# M3 Android guidance review

November 28, 2026 IST. API 36 test emulator `emulator-5582`, USB port reversal, Docker Brain and host Ollama `llama3.2:latest`. The test used typed English goals and emulator touch input.

| Trial | What happened |
|---|---|
| Home | “Make the writing on my phone bigger” initially produced an unhelpful launcher suggestion. The revised Home entry asks the user to swipe up and choose the app. Choosing Settings started a real model turn on the resulting screen. |
| Settings | For “Please make the letters larger,” the model highlighted Display, Display size and text, then the font-size increase button. Taps passed through to Settings. After correction of spurious scroll events, the Brain returned EXPECTED_MET for each transition. Android's system font scale changed from 1.0 to 1.15. It was restored for review. |
| Unrelated screen | The test harness opened Sound & vibration while the goal was active. The Brain suggested scrolling. The tester used Back and navigated to Settings root to resume. Independent recovery from this detour remains an M4 test case. The current screen-change predicate can also accept an unrelated page change as progress. |
| Reconnect | Restarting the Brain caused the running Android client to fetch a new pairing code, open a new WebSocket and receive fresh guidance. A fresh session preserves the goal on the device and starts a new history. |
| Completion | Done displayed the confirmation question. Choosing finish removed the overlay. Stop is available throughout active guidance. |

[19-second emulator recording](display.mp4) shows the Settings portion. The [redacted device log](emulator-trace.txt) records source and verdict from development runs, including the original misclassified observations. Recordings contain test Settings screens. The normal app keeps session screen data in memory.

Both debug and release builds, four Android unit tests and debug lint completed. Lint reported nine warnings. The APK includes a speech-intent input and local TTS when available. The test image reported no activity for the speech-recognition intent. Spoken input, speech quality and the physical-phone walkthrough remain open. The user chooses and operates the foreground app. The planner can still suggest an irrelevant visible control.

## Reproduce on the review emulator

Follow the [Android setup](../../../README.md#use-live-android-guidance). Enter “Please make the letters larger” and select Start in Settings. Starting Settings can resume its last page. For a repeatable review, return to Settings root and scroll until Display is visible. Tap the highlighted row and follow the next instruction. Inspect the text preview before confirming with Done. A new agent can repeat the same procedure without a recording or a scripted task route.
