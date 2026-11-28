"""One paired, isolated, in-memory session per live WebSocket."""
import asyncio
import secrets
import time
from typing import Literal
from pydantic import ValidationError
from fastapi import WebSocket, WebSocketDisconnect
from .contracts import Choice, History, Id, Observation, Plan, Verify, Wire
from .core.planner import choose, plan
from .core.screen import clean, controls, fingerprint, sensitive
from .core.verifier import verify

TTL = 30 * 60
PAIRING = secrets.token_urlsafe(18)
active_sessions = set()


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
        self.return_to = None
        self.pending_action = None

    def turn(self, request, provider, recovery=None):
        if self.request is None or clean(request.goal) != self.request.goal:
            self.history.clear()
            self.return_to = None
        self.pending_action = None
        result = plan(request.model_copy(update={"history": self.history}), provider, recovery=recovery)
        # Only compact, redacted controls live in session memory.
        blocked = result.detail == "sensitive"
        safe_screen = request.screen.model_copy(update={"elements": [] if blocked else controls(request.screen)})
        self.request = request.model_copy(update={"goal": "" if blocked else clean(request.goal), "screen": safe_screen,
                                                 "history": []})
        self.result = result
        return result.model_dump(by_alias=True)

    def choice(self, payload):
        if not self.result or self.result.step.step_id != payload.get("step_id"):
            raise ValueError("Expired choice")
        if self.request.screen.snapshot_id != payload.get("snapshot_id"):
            raise ValueError("Expired screen")
        self.result = choose(Choice(goal=self.request.goal, language=self.request.language,
                                    screen=self.request.screen, step=self.result.step,
                                    selected_id=payload.get("selected_id")))
        return self.result.model_dump(by_alias=True)

    def observe(self, obs, provider):
        if self.result is None:
            raise ValueError("A turn must precede an observation")
        if obs.user_action is None and self.pending_action is not None:
            obs = obs.model_copy(update={"user_action": self.pending_action})
        verdict = verify(Verify(before=self.request.screen, step=self.result.step, observation=obs))
        if verdict == "STALE_STEP":
            raise ValueError("Observation belongs to another step")
        if verdict == "TAPPED_TARGET_PENDING":
            self.pending_action = obs.user_action
        recovery = None
        if verdict == "SCREEN_BLOCKED":
            self.return_to = None
        elif self.return_to and verdict not in ("NO_CHANGE", "TAPPED_TARGET_PENDING", "INTERRUPTION"):
            old_package, old_view = self.return_to
            restored = obs.screen.package == old_package and (old_view is None or fingerprint(obs.screen) == old_view)
            verdict = "EXPECTED_MET" if restored else verdict
            if restored or old_view is not None:
                recovery = None if restored else "unresolved"
                self.return_to = None
            else:
                recovery = "return_app"
                verdict = "LEFT_APP"
        elif (verdict in ("LEFT_APP", "UNEXPECTED_SAME_APP") and self.result.step.kind.startswith("GUIDE_")
              and fingerprint(obs.screen) != fingerprint(self.request.screen)):
            if self.result.step.kind == "GUIDE_BACK":
                recovery = "unresolved"
            else:
                recovery = verdict
                self.return_to = (self.request.screen.package,
                                  fingerprint(self.request.screen) if verdict == "UNEXPECTED_SAME_APP" else None)
        reply = {"verdict": verdict}
        if verdict not in ("NO_CHANGE", "TAPPED_TARGET_PENDING"):
            last = self.result.step
            label = next((e.label for e in self.request.screen.elements if e.id == last.target), "")
            self.history = (self.history + [History(kind=last.kind, label=label, verdict=verdict)])[-8:]
            if not self.request.goal:
                self.request = self.result = None
            else:
                reply.update(self.turn(self.request.model_copy(update={"screen": obs.screen}), provider, recovery))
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
                    active_sessions.add(state.id)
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
                elif msg.type == "choice":
                    payload = state.choice(msg.payload)
                elif msg.type == "command" and msg.payload.get("command") == "continue":
                    if not state.result or msg.payload.get("step_id") != state.result.step.step_id:
                        raise ValueError("Expired confirmation")
                    payload = state.turn(state.request, provider, "unresolved")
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
    finally:
        if state:
            active_sessions.discard(state.id)
