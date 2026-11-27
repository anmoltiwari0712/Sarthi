# M1 device and planner trial · November 28, 2026 IST

## What ran

An Android 16 / API 36 ARM64 AOSP emulator ran the debug accessibility trial with Settings and DeskClock. A separate API 36 Google Play image ran the same APK’s offline speech capability check. All interactions used test emulators. The probe sent filtered fixtures to an already-installed Ollama service on the host’s loopback interface. No cloud credentials were used.

## Screen and overlay

| Observation | Result |
|---|---|
| Settings landing page | 50 visited nodes. All 10 clickable controls had local labels, including inherited labels. The exported sample retained seven reviewed labels. |
| Clock tab | One snapshot had 34 visited nodes and five labelled clickable controls. Four labels survived export filtering. After tapping Alarm, the new screen had 36 visited nodes and 9 labelled controls among 11 clickable controls. |
| Tap through the ring | Android delivered a test touch to the highlighted Settings search control and opened search. The trial ended when the foreground moved outside the selected app. Clock delivered a target-overlapping click and the observer reported the changed screen roughly 301 ms after an action event. This single observation includes polling and event timing. |
| Scroll and Stop | Selected a Settings row, scrolled it out of view, saw the ring disappear and the panel request a new selection. Stop removed the trial. Touches were injected by the emulator test driver. Physical finger taps on a handset remain unqualified. |

[Settings fixture](settings.json) · [Clock fixture](clock.json) · [Settings ring](settings-ring.png) · [Clock ring](clock-ring.png) · [After scrolling](after-scroll.png)

**Privacy.** The debug service is scoped to two test packages, starts only after disclosure and explicit session start, and has no planner transport. Editable content is skipped, obvious identifiers are filtered, and unreviewed labels are omitted from saved fixtures. The sample-export vocabulary is for test evidence. Screen selection uses the current tree. Screenshots here were captured separately by the test operator.

## Voice

| Image | Offline recognition | Speech output |
|---|---|---|
| AOSP API 36 | No offline recognizer. With Settings foregrounded, one explicit Mic tap delivered 18,944 samples at 16 kHz; buffers were discarded. | TTS initialization unavailable for English, Hindi and Tamil. |
| Google Play API 36 | Android reported no installed language match for English, Hindi or Tamil. | The offline English sample reached the TTS completion callback. No installed offline voice matched Hindi or Tamil. |

Microphone access and TTS completion are separate from recognizing a spoken goal or a person rating the audio. Recognition accuracy and listener comprehension remain unmeasured. Use runtime capability checks and captions. Qualify the full voice loop on the physical phone before promising support. The debug trial panel uses English controls; the disclosure and entry buttons support all three scripts.

## Planner

The six hand-labelled **development** prompts use the same two filtered fixtures. One English pair tested Timer versus Stopwatch. Hindi and Tamil were tested as text inputs. No prompts from the sealed evaluation set were opened. Both variants used the local llama3.2:latest model (3.2B parameters, Q4_K_M, model digest prefix a80c4f17acd5).

| Output constraint | Valid current IDs | Expected controls | Median observed request |
|---|---:|---:|---:|
| Ask for a visible ID | 6/6 | 2/6 | 835 ms |
| Require an exact ID-and-label choice | 6/6 | 2/6 | 1,605 ms |

The first baseline request took 23,762 ms. The runs were sequential, with different warm-up and host load, so the timing is descriptive. Both variants selected Storage and Timer correctly. Both confused pairing headphones with Sound, a Hindi notifications request with Network, and timing a race with Timer. Both missed the Tamil alarm request.

**G1 recommendation for review.** Keep the keyless default. Use the installed model as an optional, configurable M2 development adapter. Its accuracy on this small set does not justify choosing it as the default live guide. Compare an eligible, budgeted provider on the same frozen fixtures when available, and retain deterministic target validation and user choice. Keep English device TTS where runtime support succeeds. Defer the recognition default for each language until a supported phone or authorized provider is measured.

[Cases](probe-cases.json) · [ID results](planner-results.json) · [ID and label results](planner-named-results.json)

To reproduce from the repository root with the referenced local model installed:

```sh
python3 scripts/spikes/probe_planner.py --model llama3.2:latest
python3 scripts/spikes/probe_planner.py --model llama3.2:latest --named-choices
```

The review covers one operating-system version, two emulator images and two foreground apps. A physical handset, the full speech comparison, larger grounding benchmark and hosted CI run remain open.
