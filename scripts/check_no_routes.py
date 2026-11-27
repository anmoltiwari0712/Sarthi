"""Keep evaluation examples and Android-specific routes outside the Brain core."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
cases = json.loads((root / "protocol/demo/development.json").read_text())
captures = json.loads((root / "protocol/demo/review.json").read_text())["screens"]
forbidden = {s["screen"]["package"] for s in captures} | {c["goal"] for c in cases if len(c["goal"]) >= 14}
for path in [*(root / "server/sarthi/core").glob("*.py"), *(root / "server/sarthi/prompts").glob("*.txt")]:
    text = path.read_text().casefold()
    for phrase in forbidden:
        if phrase.casefold() in text:
            raise SystemExit(f"Demo-specific route or goal in {path.name}: {phrase}")
print("No development goals or demo package identifiers in core or prompts.")
