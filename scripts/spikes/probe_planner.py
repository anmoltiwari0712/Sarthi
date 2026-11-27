"""Run the M1 grounding probe on reviewed, exported emulator fixtures."""
import argparse
import json
import time
from pathlib import Path
from urllib.error import URLError
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[2]
FIXTURES = ROOT / "docs/evidence/m1"


def probe(model, case, named_choices):
    screen = json.loads((FIXTURES / case["fixture"]).read_text())
    controls = [{k: control[k] for k in ("id", "role", "label")}
                for control in screen["elements"] if control["label"]]
    if not any(control["label"] == case["expected_label"] for control in controls):
        raise ValueError("The gold label is missing from the saved fixture")
    body = {
        "model": model,
        "messages": [
            {"role": "system", "content": "Suggest one visible control for the person's goal. Choose its exact id. Return null if none is useful."},
            {"role": "user", "content": json.dumps({"goal": case["goal"], "controls": controls})},
        ],
        "format": {"type": "object", "properties": {"id": {"type": ["string", "null"]}}, "required": ["id"]},
        "stream": False, "options": {"temperature": 0},
    }
    if named_choices:
        # Constrain each generated choice to a current ID and its visible label together.
        options = {c["id"] + " | " + c["label"]: c["id"] for c in controls}
        body["messages"][0]["content"] = "Choose the most useful visible control for the person's goal. Return the supplied id | label pair, or null if none fits."
        body["format"]["properties"]["id"] = {"enum": [*options, None]}
    request = Request("http://127.0.0.1:11434/api/chat", data=json.dumps(body).encode(),
                      headers={"Content-Type": "application/json"})
    start = time.perf_counter()
    result = dict(case, valid=False, correct=False)
    try:
        with urlopen(request, timeout=90) as response:
            payload = json.load(response)
        prediction = json.loads(payload["message"]["content"])["id"]
        if named_choices:
            prediction = options.get(prediction)
        match = next((c for c in controls if c["id"] == prediction), None)
        result.update(valid=match is not None, correct=bool(match and match["label"] == case["expected_label"]),
                      selected_label=match["label"] if match else None)
    except (URLError, TimeoutError, ValueError, KeyError, TypeError) as error:
        result["error"] = type(error).__name__
    result["latency_ms"] = round((time.perf_counter() - start) * 1000)
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", required=True)
    parser.add_argument("--named-choices", action="store_true")
    args = parser.parse_args()
    cases = json.loads((FIXTURES / "probe-cases.json").read_text())
    print(json.dumps({"model": args.model, "named_choices": args.named_choices, "results": [probe(args.model, c, args.named_choices) for c in cases]}, indent=2))
