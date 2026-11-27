"""Evaluate the running Brain on development data. Never reads held-out tasks."""
import argparse
import json
from pathlib import Path
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]


def run(base, mode, limit):
    cases = json.loads((ROOT / "protocol/demo/development.json").read_text())
    with urlopen(base + "/v1/demo", timeout=5) as r:
        captures = {c["key"]: c["screen"] for c in json.load(r)["screens"]}
    results = []
    for case in cases[:limit]:
        screen = captures[case["screen"]]
        request = Request(base + "/v1/plan", json.dumps({"goal": case["goal"], "screen": screen,
                          "mode": mode, "language": case.get("language", "en-IN")}).encode(),
                          {"Content-Type":"application/json"})
        with urlopen(request, timeout=65) as response:
            decision = json.load(response)
        step = decision["step"]
        selected = next((e["label"] for e in screen["elements"] if e["id"] == step["target"]), None)
        correct = step["kind"] == case["kind"] and selected == case.get("label")
        results.append(dict(case, actual_kind=step["kind"], selected=selected, correct=correct,
                            provider=decision["provider"], attempts=decision["attempts"],
                            latency_ms=decision["latency_ms"], detail=decision["detail"]))
    return {"set":"development", "requested_mode":mode, "cases":len(results),
            "correct":sum(r["correct"] for r in results), "results":results}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    parser.add_argument("--mode", choices=["keyless","ollama"], default="keyless")
    parser.add_argument("--limit", type=int, default=30)
    args = parser.parse_args()
    print(json.dumps(run(args.base, args.mode, args.limit), ensure_ascii=False, indent=2))
