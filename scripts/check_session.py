"""Exercise the paired v1 socket against a running local Brain, inside its container."""
import json
from urllib.request import urlopen
from websockets.sync.client import connect
from websockets.exceptions import ConnectionClosedError

base = "http://127.0.0.1:8080"
url = "ws://127.0.0.1:8080/v1/session"


def exchange(ws, session_id, kind, data):
    ws.send(json.dumps({"version": 1, "session_id": session_id, "type": kind, "payload": data}))
    return json.loads(ws.recv(timeout=5))


with connect(url) as ws:
    try:
        exchange(ws, "new", "session.start", {"pairing_code": "incorrect"})
        raise AssertionError("Invalid pairing accepted")
    except ConnectionClosedError as error:
        assert error.rcvd.code == 1008

with urlopen(base + "/v1/examples/turn") as response:
    sample = json.load(response)
with urlopen(base + "/v1/pairing") as response:
    token = json.load(response)
with connect(url) as ws:
    start = exchange(ws, "new", "session.start", token)
    session = start["session_id"]
    assert start["payload"]["expires_in_seconds"] == 1800
    result = exchange(ws, session, "turn", {"goal": "Search", "screen": sample["screen"]})
    step = result["payload"]["step"]
    assert step["target"] == "n1"
    assert exchange(ws, session, "command", {"command": "repeat"})["payload"]["step"] == step
    observation = dict(sample["observation"], after_step=step["step_id"])
    assert exchange(ws, session, "observation", observation)["payload"]["verdict"] == "EXPECTED_MET"
    assert exchange(ws, session, "observation", observation)["type"] == "error"
    assert exchange(ws, session, "command", {"command": "stop"})["type"] == "session.end"
print("Paired WebSocket turn, repeat, observation, stale replay, stop and invalid pairing passed.")
