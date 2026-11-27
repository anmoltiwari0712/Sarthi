#!/usr/bin/env bash
set -euo pipefail
if [[ -f .env ]]; then
  echo "Run the no-key smoke check from a checkout without .env." >&2
  exit 1
fi
export SARTHI_LLM_API_KEY="" SARTHI_OLLAMA_MODEL=""
docker compose up --build -d --wait
python3 - <<'PY'
import json
import os
from urllib.request import urlopen
base = "http://127.0.0.1:" + os.getenv("SARTHI_PORT", "8080")
assert "SARTHI" in urlopen(base).read().decode()
assert json.load(urlopen(base + "/healthz"))["status"] == "ok"
status = json.load(urlopen(base + "/v1/status"))
assert status["planner"] == "key_not_set" and not status["live_guidance"]
assert json.load(urlopen(base + "/v1/examples/turn"))["step"]["target"]
print("Keyless Compose smoke passed.")
PY
docker compose exec -T brain python -m unittest discover -s server
docker compose exec -T brain python - < scripts/check_session.py
python3 scripts/check_voice.py
