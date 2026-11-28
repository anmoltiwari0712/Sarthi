# Increase font size on Android

Review device: Android API 36 emulator, English system Settings, November 28. [Watch the earlier 42-second navigation walkthrough](font-size-demo.mp4). This earlier recording has the previous expanded panel, a typed goal and no audio. The current build uses a microphone circle. Test voice separately using the steps below.

## Try it on the review build

1. Open **Set up live guidance → Speak a goal**. Say “I want to increase the font size”, finish recording and check the transcript. You can edit the text before choosing **Start in Settings**.
2. Follow the ring to **Display → Display size and text**. For a deliberate wrong turn, open **Sound** from the main Settings screen. Follow the recovery instruction to go back, or say **Text settings** to jump to the controls.
3. Tap the highlighted plus beside **Font size**. The separate **Display size** control changes a different setting. SARTHI checks the system font scale before asking “The text is larger. Is this comfortable to read?”
4. When the spoken question ends, say **yes** to finish or **no** to make another adjustment. The small circle turns light green while listening. Speak **Repeat**, **Slower** or **Stop** between instructions. Tap the circle for captions and touch controls, then tap it again to collapse.

## Hands-free review on API 36

The review emulator used a typed initial goal and the paired local speech service. Generated English replies entered through the emulator microphone. After the first increase (1.15 to 1.30), the recognizer returned “Keep guiding” and SARTHI highlighted the correct plus again. After the second increase (1.30 to 1.50), the recognizer returned “Yes, finish”; SARTHI spoke its closing, removed the overlay and stopped the microphone service. A short injected clip on the finish turn required a retry. The successful clip included a quiet lead-in. Human timing, ambient noise and this hands-free flow on a physical phone remain review items. The original font scale, host microphone and direct Brain connection were restored.

[Listening circle](listening-circle.png) · [Instructions shown after tapping](tapped-circle.png).

## What the emulator demonstrated

| Check | Observation |
|---|---|
| Original build with local AI ready | The exact request reached Settings and elicited a generic clarification. |
| Repaired build with the same typed request | The ring led from the Settings root to the plus belonging to the font slider. The measured font scale moved from 1.00 to 1.15. The user could then confirm completion. |
| Wrong page | Opening Sound preserved the goal. Returning to Display resumed the walkthrough. |
| Wrong app | Opening Clock showed a return instruction. **Text settings** reopened the real system panel. |
| Another increase | Choosing **Keep guiding** after the first increase reset the comparison point. The scale moved from 1.15 to 1.30 on the next increase. |
| Connection interrupted during guidance | With USB forwarding removed, the caption and target still guided an increase to 1.15 and the completion question appeared. Forwarding and the original 1.00 scale were restored after testing. |

## Fallbacks and limits

If the app recognizes the slider but cannot confidently identify its plus button, it asks the person to use the slider. If Android reports the slider at its maximum, SARTHI explains the limit. A dialog pauses targeting until dismissed. If the device cannot open the text settings shortcut, SARTHI offers the main Settings screen and a manual hint. These branches need further checks on other Android Settings implementations. Matching installed Android voices provide a speech fallback when the Brain is unreachable. Captions remain available. The recorded run does not establish offline audio quality.

The Android client uses task-specific intent and screen-label rules for this demo. The controls, slider position and completion value come from the current device. The general Brain still handles other goals. Count this as a known demo in evaluation. English, Hindi and Tamil captions are present. Physical devices, localized system menus and a listener’s review of this entire spoken flow remain open.

## Reproduce the measurements

From the repository root, use the Android project’s Gradle wrapper for `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`. On the review setup, connect the Brain with `adb -s emulator-5582 reverse tcp:8080 tcp:8080` and open the app with `adb -s emulator-5582 shell am start -n in.sarthi.guide/.MainActivity`. Read the value before and after each tap with `adb -s emulator-5582 shell settings get system font_scale`. Restore the emulator’s font size in Settings before another demonstration.
