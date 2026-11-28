# M5 language and interface review

November 28, 2026 IST. The review build runs on the API 36 emulator with the Docker Brain, local Ollama planner and three Piper voices. The Android home opens live setup from the microphone card. The overlay uses 20sp captions, rows of 48dp minimum-height controls and a thinking message while the Brain selects a step. The reply panel supports scrolling with the keyboard open. After opening Reply, users can speak or type the localized Repeat, Slower, Back or Stop label and confirm it with Keep guiding.

## Language checks

These are six generated utterances sent through the running synthesis and transcription APIs. English used Whisper tiny. Hindi and Tamil used the quantized multilingual small model. Times measure transcription on this machine.

| Input | Recognized words | Seconds |
|---|---|---:|
| Open display settings | Open Display Settings. | 0.82 |
| The second one | The second one. | 0.74 |
| मुझे फोन की आवाज़ बढ़ानी है। | मुदे पुन की अवाज बहानी है | 6.84 |
| दूसरा विकल्प | 2. वेकल्प | 6.03 |
| எழுத்தை பெரிதாக்க வேண்டும் | ஏழுத்தைப் பெரிதாக வேண்டும் | 7.91 |
| இரண்டாவது | இரண்டாவது | 12.89 |

Hindi recognition used Devanagari on the earlier failing volume goal but still changed words. Tamil retained the gist of the text-size request with transcription errors. Both languages need a human listening and free-speech review. The Android choice-parser tests include localized ordinals and punctuation. Edited transcripts and numbered buttons are available for corrections.

## Interface and service checks

Changed the emulator font setting to 2.0, switched languages through the Android picker and restored the original 1.0 setting. The home page scrolls vertically to reach lower actions. Review captures use the same emulator and font setting in [English](en-large.png), [Hindi](hi-large.png) and [Tamil](ta-large.png).

At a 360px Chrome viewport, Try it and Recorded replay switched correctly. Denied microphone access produced a message and left the editable goal available. Tab moved keyboard focus. The planner dropdown initially overflowed by 9px. After the layout correction, the page measured 360px and all controls fit horizontally. The Brain online control shows the count of active paired guidance sessions. A paired socket increased the count by one and disconnect restored the original count.

Both Android build variants, debug unit tests and lint passed, along with 23 Brain tests, a paired-session smoke test and the three-language voice API smoke. The owner previously confirmed the English laptop microphone and first spoken instruction. Human follow-up playback and Hindi/Tamil comprehension are still open. To review, start a live goal, tap the highlighted control, listen to the next instruction, then try Repeat and Slower.
