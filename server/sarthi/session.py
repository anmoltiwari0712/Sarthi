"""One paired, isolated, in-memory session per live WebSocket."""
import asyncio
import secrets
import time
from typing import Literal
from pydantic import ValidationError
from fastapi import WebSocket, WebSocketDisconnect
from .contracts import History, Id, Observation, Plan, Verify, Wire
from .core.planner import plan
from .core.screen import clean, controls, sensitive
from .core.verifier import verify

TTL = 30 * 60
PAIRING = secrets.token_urlsafe(18)


class Envelope(Wire):
    version: Literal[1]
    session_id: Id
    type: str
    payload: dict


class Session:
    def __init__(self):
        self.id = secrets.token_urlsafe(16)
        self.last_active = time.monotonic()
        self.request = None
        self.result = None
        self.history = []

    def turn(self, request, provider):
        if self.request is None or clean(request.goal) != self.request.goal:
            self.history.clear()
        result = plan(request.model_copy(update={"history": self.history}), provider)
        # Only compact, redacted controls live in session memory.
        blocked = result.detail == "sensitive"
        safe_screen = request.screen.model_copy(update={"elements": [] if blocked else controls(request.screen)})
        self.request = request.model_copy(update={"goal": "" if blocked else clean(request.goal), "screen": safe_screen,
                                                 "history": []})
        self.result = result
        return result.model_dump(by_alias=True)

    def observe(self, obs, provider):
        if self.result is None:
            raise ValueError("A turn must precede an observation")
        verdict = verify(Verify(before=self.request.screen, step=self.result.step, observation=obs))
        if verdict == "STALE_STEP":
            raise ValueError("Observation belongs to another step")
        reply = {"verdict": verdict}
        if verdict not in ("NO_CHANGE", "TAPPED_TARGET_PENDING"):
            last = self.result.step
            label = next((e.label for e in self.request.screen.elements if e.id == last.target), "")
            self.history = (self.history + [History(kind=last.kind, label=label, verdict=verdict)])[-8:]
            if not self.request.goal:
                self.request = self.result = None
            else:
                reply.update(self.turn(self.request.model_copy(update={"screen": obs.screen}), provider))
        return reply


async def serve(ws: WebSocket, provider):
    await ws.accept()
    state = None
    async def send(kind, data):
        await ws.send_json({"version": 1, "session_id": state.id if state else "unpaired", "type": kind, "payload": data})
    try:
        while True:
            timeout = max(0, TTL - (time.monotonic() - state.last_active)) if state else 20
            try:
                msg = Envelope.model_validate(await asyncio.wait_for(ws.receive_json(), timeout))
                if state is None:
                    token = msg.payload.get("pairing_code")
                    if msg.type != "session.start" or not isinstance(token, str) or not token.isascii() or not secrets.compare_digest(token, PAIRING):
                        await ws.close(1008, "Pairing required")
                        return
                    state = Session()
                    await send("session.start", {"expires_in_seconds": TTL})
                    continue
                if msg.session_id != state.id:
                    raise ValueError("Mismatched session")
                state.last_active = time.monotonic()
                if msg.type == "session.end" or (msg.type == "command" and msg.payload.get("command") == "stop"):
                    await send("session.end", {})
                    await ws.close()
                    return
                if msg.type == "turn":
                    payload = await asyncio.to_thread(state.turn, Plan.model_validate(msg.payload), provider)
                elif msg.type == "observation":
                    payload = await asyncio.to_thread(state.observe, Observation.model_validate(msg.payload), provider)
                elif msg.type == "command" and msg.payload.get("command") == "repeat" and state.result:
                    payload = state.result.model_dump(by_alias=True)
                else:
                    raise ValueError("Unexpected message")
                await send("step", payload)
            except (ValidationError, ValueError, KeyError):
                await send("error", {"code": "invalid_message"})
            except asyncio.TimeoutError:
                await ws.close(1001, "Session expired")
                return
    except WebSocketDisconnect:
        return
