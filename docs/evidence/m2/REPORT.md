# M2 Brain review · November 28, 2026 IST

## What ran

The local Compose service served the React Console, FastAPI and the session socket. Ollama ran separately on the development Mac with the installed tag `llama3.2:latest`. Only the server contacted the model. No paid service was used. The browser test used typed goals.

| Browser check | Observed result |
|---|---|
| Clock, Local AI, “I need to count down ten minutes” | Suggested Timer in 837 ms. |
| Clock, Local AI, “Please wake me up early” | Suggested Alarm in 670 ms. |
| Tap Stopwatch while Alarm is highlighted | Verifier reported “Different control or screen observed.” The Console displayed the captured Stopwatch screen. |
| Plan again from Stopwatch with the same wake-up goal | Suggested Alarm in 801 ms. Tapping Alarm produced “Expected change observed.” |
| Open Recorded replay | First entry displayed the recorded Clock → Timer tap. Two further entries cover Timer → Stopwatch and Stopwatch → Alarm. |

The simulator maps taps to available screen captures. A control with no captured destination can produce a pending observation. A successful step means the screen changed as expected. Setting a timer duration or confirming a wake-up time on a real device requires Android integration and additional observations.

## Development evaluation

| Requested mode | Correct next decisions | Actual source |
|---|---:|---|
| [Keyless](keyless.json) | 24/30 | 28 label-matcher decisions and two privacy pauses. The matcher missed all six indirect goals. |
| [Local AI](ollama.json) | 28/30 | 28 model decisions and two privacy pauses. The model answered 26/28 correctly on its first attempt. Every model response passed structural validation on the first attempt. |

The first six cases reuse M1's developmental prompts. Twenty cases name visible controls, two are unrelated goals and two require a privacy pause. Local AI handled all six indirect goals, including the Hindi and Tamil inputs. Its two misses were “Paint a watercolor” on Clock (selected Alarm) and “Open a cookbook” on Settings (selected Apps). Both should have asked for clarification. Structural validation can reject an unavailable control while still accepting an irrelevant one. Broader ambiguity, unrelated goals and held-out tasks belong in M4 and M6. The 28 model decisions took 563–969 ms, median 635 ms on this machine.

In the first adapter trial the model filled incompatible fields and fell back on all 28 non-policy cases. The reviewed adapter builds a menu of supported actions from the current screen. Ollama selects one entry and the validator checks it before display. The evaluation set was used during development. These figures measure single-step decisions on these screens.

## Reproduce

Start Compose using the [README](../../../README.md#open-the-console). From the repo root:

```sh
python3 scripts/check_no_routes.py
python3 scripts/check_env_example.py
docker compose exec -T brain python -m unittest discover -s server
docker compose exec -T brain python - < scripts/check_session.py
python3 scripts/eval_brain.py --mode keyless
python3 scripts/eval_brain.py --mode ollama
```

Eighteen service and contract tests passed. The live socket test paired a local client, issued a turn, repeated it, verified a screen change, rejected a stale observation, ended the session and rejected an invalid pairing attempt. The environment and demo-route checks passed. Spoken input quality, physical-phone guidance, hosted CI and held-out evaluation remain unverified at M2.

A fresh local Git clone of implementation `3396b9e` also passed `scripts/smoke_compose.sh` with no environment file, credentials or model configuration on port 18080. Its isolated container was closed after the check. The owner preview remains on port 8080.
