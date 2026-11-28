"""SARTHI Brain and local judge Console."""
import asyncio
from contextlib import asynccontextmanager
import json
import os
from pathlib import Path

from fastapi import FastAPI, HTTPException, Request, WebSocket
from urllib.parse import urlsplit
from server.sarthi.contracts import Choice, Decision, Plan, Verify
from server.sarthi.core.planner import choose, plan
from server.sarthi.core.verifier import verify
from server.sarthi.providers import Ollama
from server.sarthi.speech import prewarm_voice, router as voice_router
from server.sarthi.session import PAIRING, active_sessions, serve
from fastapi.staticfiles import StaticFiles

ROOT = Path(__file__).resolve().parents[1]


@asynccontextmanager
async def lifespan(_app: FastAPI):
    task = asyncio.create_task(prewarm_voice())
    try:
        yield
    finally:
        task.cancel()


app = FastAPI(title="SARTHI Brain", version="0.2.0", lifespan=lifespan)
app.include_router(voice_router)


@app.get("/healthz")
def health():
    return {"status": "ok"}


@app.get("/v1/status")
def status():
    key = os.environ.get("SARTHI_LLM_API_KEY", "").strip().lower()
    missing = not key or key.startswith(("your-", "set-", "change-me", "pin-"))
    adapter = Ollama()
    model_state = adapter.state()
    return {
        "brain": "online",
        "protocol": "v1",
        "planner": "ready" if model_state == "ready" else ("key_not_set" if missing else "adapter_pending"),
        "live_guidance": model_state == "ready",
        "default_mode": "keyless",
        "ollama": {"state": model_state, "model": adapter.model or None},
    }


@app.get("/v1/examples/turn")
def example_turn():
    return json.loads((ROOT / "protocol/examples/turn.json").read_text())


@app.get("/v1/connections")
async def connections():
    return {"active_sessions": len(active_sessions)}


@app.get("/v1/demo")
def demo():
    return json.loads((ROOT / "protocol/demo/review.json").read_text())


@app.post("/v1/plan", response_model=Decision)
def plan_turn(request: Plan):
    return plan(request, Ollama() if request.mode == "ollama" else None)


@app.post("/v1/choice", response_model=Decision)
def select_choice(request: Choice):
    try:
        return choose(request)
    except ValueError as exc:
        raise HTTPException(409, "Choose again on the current screen.") from exc


@app.post("/v1/verify")
def verify_step(request: Verify):
    return {"verdict": verify(request)}


def allowed_origin(origin, host):
    return not origin or urlsplit(origin).netloc == host


@app.get("/v1/pairing")
def pairing(request: Request):
    if not allowed_origin(request.headers.get("origin"), request.headers.get("host")):
        raise HTTPException(403)
    from fastapi.responses import JSONResponse
    return JSONResponse({"pairing_code": PAIRING}, headers={"Cache-Control": "no-store"})


@app.websocket("/v1/session")
async def session(ws: WebSocket):
    if not allowed_origin(ws.headers.get("origin"), ws.headers.get("host")):
        await ws.close(1008)
        return
    await serve(ws, Ollama())


if (ROOT / "public").is_dir():
    app.mount("/", StaticFiles(directory=ROOT / "public", html=True), name="console")
