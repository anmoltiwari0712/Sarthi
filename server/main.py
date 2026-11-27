"""SARTHI M0. Serve readiness and the shared protocol review surface."""
import json
import os
from pathlib import Path

from fastapi import FastAPI
from fastapi.staticfiles import StaticFiles

ROOT = Path(__file__).resolve().parents[1]
app = FastAPI(title="SARTHI Brain", version="0.1.0")


@app.get("/healthz")
def health():
    return {"status": "ok"}


@app.get("/v1/status")
def status():
    key = os.environ.get("SARTHI_LLM_API_KEY", "").strip().lower()
    missing = not key or key.startswith(("your-", "set-", "change-me", "pin-"))
    return {
        "brain": "online",
        "protocol": "v1",
        "planner": "key_not_set" if missing else "adapter_pending",
        "live_guidance": False,
    }


@app.get("/v1/examples/turn")
def example_turn():
    return json.loads((ROOT / "protocol/examples/turn.json").read_text())


if (ROOT / "public").is_dir():
    app.mount("/", StaticFiles(directory=ROOT / "public", html=True), name="console")
