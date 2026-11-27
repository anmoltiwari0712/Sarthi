import { useEffect, useRef, useState } from "react";
import { VoiceTurn } from "./voice";
import type { Status } from "./main";

type Control = { id: string; label: string; role: string; clickable: boolean };
type Screen = { snapshot_id: string; package: string; elements: Control[] };
type Capture = {
  synthetic?: boolean;
  key: string;
  title: string;
  screen: Screen;
  destinations: Record<string, string>;
};
type Replay = { before: string; after: string; element_id: string };
type Library = { screens: Capture[]; trace: Replay[] };
type Step = {
  kind: string;
  target: string | null;
  choices: string[];
  say: string;
  caption: string;
  snapshot_id: string;
  step_id: string;
};
type Result = {
  step: Step;
  provider: string;
  attempts: number;
  latency_ms: number;
  detail: string;
};
type History = { kind: string; label: string; verdict: string };
const verdicts: Record<string, string> = {
  EXPECTED_MET: "Expected change observed",
  NO_CHANGE: "Waiting for a change",
  TAPPED_TARGET_PENDING: "Target tapped · waiting for the next screen",
  UNEXPECTED_SAME_APP: "Different control or screen observed",
  LEFT_APP: "A different app opened",
  INTERRUPTION: "A dialog appeared",
  SCREEN_BLOCKED: "Screen access paused",
  STALE_STEP: "Previous step expired",
};
async function api<T>(url: string, body?: unknown): Promise<T> {
  const r = await fetch(
    url,
    body === undefined
      ? {}
      : {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(body),
        },
  );
  if (!r.ok) throw Error("The Brain couldn’t process this turn. Try again.");
  return r.json();
}

export function BrainConsole({ status }: { status?: Status }) {
  const [library, setLibrary] = useState<Library>();
  const [loadAttempt, setLoadAttempt] = useState(0);
  const [screenKey, setScreenKey] = useState("clock");
  const [goal, setGoal] = useState("");
  const [mode, setMode] = useState("keyless");
  const [language, setLanguage] = useState("en-IN");
  const [decision, setDecision] = useState<Result>();
  const [history, setHistory] = useState<History[]>([]);
  const [outcome, setOutcome] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [listening, setListening] = useState(false);
  const [replay, setReplay] = useState<number | null>(null);
  const serial = useRef(0);
  const mic = useRef<VoiceTurn | null>(null);
  const audio = useRef<HTMLAudioElement | null>(null);
  const tried = useRef(false);
  const controlList = useRef<HTMLDivElement>(null);
  useEffect(() => {
    let active = true;
    api<Library>("/v1/demo")
      .then((v) => {
        if (active) setLibrary(v);
      })
      .catch(() => {
        if (active) setError("Recorded screens could not load.");
      });
    return () => {
      active = false;
      stopAudio();
      serial.current++;
      mic.current?.abort();
    };
  }, [loadAttempt]);
  const getScreen = (key: string) =>
    library?.screens.find((s) => s.key === key);
  const event = replay !== null ? library?.trace[replay] : undefined;
  const capture = getScreen(event?.before ?? screenKey);
  const after = event ? getScreen(event.after) : undefined;
  const actual =
    decision?.step.snapshot_id === capture?.screen.snapshot_id
      ? decision
      : undefined;

  function stopAudio() {
    const player = audio.current;
    if (player) { player.pause(); URL.revokeObjectURL(player.src); audio.current = null; }
  }
  async function readStep(next: Result, sequence: number) {
    stopAudio();
    try {
      const response = await fetch("/v1/voice/speak", {method:"POST", headers:{"Content-Type":"application/json"},
        body: JSON.stringify({text:next.step.say, language})});
      if (!response.ok) throw Error();
      const blob = await response.blob();
      if (sequence !== serial.current || mic.current) return;
      const player = new Audio(URL.createObjectURL(blob));
      audio.current = player; player.onended = () => { if (audio.current === player) stopAudio(); };
      await player.play();
    } catch { if (sequence === serial.current) setError("Audio playback unavailable. Select Hear instruction to retry."); }
  }
  function reset() {
    mic.current?.abort(); mic.current = null; setListening(false); stopAudio();
    serial.current++;
    tried.current = false;
    setDecision(undefined);
    setOutcome("");
    setHistory([]);
    setBusy(false);
    setError("");
  }
  function changeGoal(text: string) {
    reset();
    setGoal(text);
  }
  async function requestStep(instruction = goal, previous = history) {
    if (!instruction.trim() || !capture || busy) return;
    stopAudio();
    const sequence = ++serial.current;
    tried.current = true;
    setBusy(true);
    setError("");
    setDecision(undefined);
    try {
      const next = await api<Result>("/v1/plan", {
        goal: instruction,
        mode,
        language,
        screen: capture.screen,
        history: previous,
      });
      if (serial.current === sequence) { setDecision(next); void readStep(next, sequence); }
    } catch (e) {
      if (serial.current === sequence) setError(String(e));
    } finally {
      if (serial.current === sequence) setBusy(false);
    }
  }
  async function tap(id: string) {
    if (!capture || !actual || busy || listening) return;
    stopAudio();
    if (actual.step.kind === "ASK_CHOICE") {
      const sequence = ++serial.current;
      setBusy(true);
      try {
        const next = await api<Result>("/v1/choice", {
          goal,
          language,
          screen: capture.screen,
          step: actual.step,
          selected_id: id,
        });
        if (serial.current === sequence) { setDecision(next); void readStep(next, sequence); }
      } catch (e) {
        if (serial.current === sequence) setError(String(e));
      } finally {
        if (serial.current === sequence) setBusy(false);
      }
      return;
    }
    if (!actual.step.target) return;
    const next = getScreen(capture.destinations[id]) ?? capture;
    const sequence = ++serial.current;
    setBusy(true);
    try {
      const receipt = await api<{ verdict: string }>("/v1/verify", {
        before: capture.screen,
        step: actual.step,
        observation: {
          schema: "sarthi.observation/v1",
          after_step: actual.step.step_id,
          user_action: { type: "click", element_id: id },
          screen: next.screen,
        },
      });
      if (serial.current !== sequence) return;
      const label =
        capture.screen.elements.find((e) => e.id === actual.step.target)
          ?.label ?? "";
      setHistory(
        [
          ...history,
          { kind: actual.step.kind, label, verdict: receipt.verdict },
        ].slice(-8),
      );
      setOutcome(verdicts[receipt.verdict] ?? receipt.verdict);
      setDecision(undefined);
      setScreenKey(next.key);
    } catch (e) {
      if (serial.current === sequence) setError(String(e));
    } finally {
      if (serial.current === sequence) setBusy(false);
    }
  }
  async function speak() {
    async function finish(turn: VoiceTurn) {
      if (mic.current !== turn) return;
      const pcm = turn.finish(); mic.current = null; setListening(false); setBusy(true);
      const sequence = ++serial.current;
      try {
        const res = await fetch("/v1/voice/transcribe?language="+encodeURIComponent(language), {
          method:"POST", headers:{"Content-Type":"application/octet-stream"}, body:pcm});
        if (!res.ok) throw Error(res.status === 422 ? "No speech heard. Check your microphone and retry." : "Voice connection failed.");
        const {text} = await res.json();
        if (sequence === serial.current) {
          changeGoal(text);
          void requestStep(text, []);
        }
      } catch (e) { if (sequence === serial.current) setError(String(e)); }
      finally { if (sequence === serial.current) setBusy(false); }
    }
    if (mic.current) { await finish(mic.current); return; }
    stopAudio(); setError("");
    const turn = new VoiceTurn(); mic.current = turn; setListening(true);
    try { await turn.start(() => void finish(turn)); }
    catch { if (mic.current === turn) { turn.abort(); mic.current = null; setListening(false); setError("Allow microphone access to speak."); } }
  }
  function switchView(index: number | null) {
    mic.current?.abort();
    mic.current = null;
    setListening(false);
    reset();
    setReplay(index);
  }
  const highlighted = event?.element_id ?? actual?.step.target;
  useEffect(() => {
    const list = controlList.current;
    const target = list?.querySelector<HTMLElement>(".selected");
    if (list)
      list.scrollTop = target
        ? target.offsetTop - list.offsetTop - list.clientHeight / 3
        : 0;
  }, [highlighted, actual, screenKey, replay]);
  const selectedLabel = capture?.screen.elements.find(
    (e) => e.id === highlighted,
  )?.label;
  return (
    <section className="workspace">
      <div className="workhead">
        <h1>
          Try the <em>Brain.</em>
        </h1>
        <div className="viewtabs" aria-label="Guidance mode">
          <button
            aria-pressed={replay === null}
            onClick={() => switchView(null)}
          >
            Try it
          </button>
          <button aria-pressed={replay !== null} onClick={() => switchView(0)}>
            Recorded replay
          </button>
        </div>
      </div>
      <div className="workgrid">
        <div className="workform">
          {replay === null ? (
            <>
              <h2>What would you like to do?</h2>
              <p>
                Give Sarthi a goal. It will look for one next step on the
                selected screen.
              </p>
              <div className="options">
                <label>
                  Practice screen
                  <select
                    value={screenKey}
                    onChange={(e) => {
                      reset();
                      setScreenKey(e.target.value);
                    }}
                  >
                    {library?.screens.map((s) => (
                      <option key={s.key} value={s.key}>
                        {s.title}
                      </option>
                    ))}
                  </select>
                </label>
                <label>
                  Planner
                  <select
                    value={mode}
                    onChange={(e) => {
                      reset();
                      setMode(e.target.value);
                    }}
                  >
                    <option value="keyless">Keyless label matching</option>
                    <option
                      value="ollama"
                      disabled={status?.ollama?.state !== "ready"}
                    >
                      Local AI
                      {status?.ollama?.state !== "ready"
                        ? " · unavailable"
                        : ""}
                    </option>
                  </select>
                </label>
              </div>
              <label className="field">
                Your goal
                <textarea
                  maxLength={500}
                  rows={2}
                  placeholder="What would you like to find?"
                  value={goal}
                  onChange={(e) => changeGoal(e.target.value)}
                />
              </label>
              <div className="voicebar">
                <button
                  className="secondary"
                  disabled={busy}
                  onClick={speak}
                  aria-pressed={listening}
                >
                  {listening ? "Stop listening" : "Speak a goal"}
                </button>
                <select
                  aria-label="Instruction language"
                  value={language}
                  onChange={(e) => {
                    mic.current?.abort();
                    reset();
                    setLanguage(e.target.value);
                  }}
                >
                  <option value="en-IN">English</option>
                  <option value="hi-IN">हिन्दी</option>
                  <option value="ta-IN">தமிழ்</option>
                </select>
              </div>
              <small>
                Tap to record up to 20 seconds. Your local Brain transcribes the audio.
              </small>
              <button
                className="primary"
                disabled={!goal.trim() || busy || listening || !capture}
                onClick={() => void requestStep()}
              >
                {busy
                  ? "Checking…"
                  : outcome && tried.current
                    ? "Plan from this screen"
                    : "Find my next step"}{" "}
                <span aria-hidden="true">→</span>
              </button>
            </>
          ) : (
            <>
              <h2>Follow a recorded tap</h2>
              <p>
                Step through three taps captured on the Android emulator. Only
                reviewed control labels are included.
              </p>
              <div className="traceitems">
                {library?.trace.map((t, i) => (
                  <button
                    key={i}
                    aria-pressed={replay === i}
                    onClick={() => setReplay(i)}
                  >
                    <span>0{i + 1}</span> {getScreen(t.before)?.title} →{" "}
                    {getScreen(t.after)?.title}
                  </button>
                ))}
              </div>
            </>
          )}
          {error && (
            <p role="alert">
              {error}{" "}
              {!library && (
                <button
                  onClick={() => {
                    setError("");
                    setLoadAttempt((v) => v + 1);
                  }}
                >
                  Reload
                </button>
              )}
            </p>
          )}
        </div>
        <div className="labscene">
          <div className="orbits" aria-hidden="true" />
          <section className="livephone" aria-label="Recorded Android controls">
            <div className="speaker" />
            <small>{capture?.synthetic ? "Synthetic privacy test" : "Android · captured screen"}</small>
            <h2>{capture?.title ?? "Loading…"}</h2>
            <div className="capturecontrols" ref={controlList}>
              {capture?.screen.elements
                .filter((e) => e.label)
                .map((e) => (
                  <button
                    key={e.id}
                    className={
                      "control " +
                      (highlighted === e.id ||
                      actual?.step.choices.includes(e.id)
                        ? "selected"
                        : "")
                    }
                    disabled={
                      busy ||
                      replay !== null ||
                      (!actual?.step.target &&
                        !actual?.step.choices.includes(e.id))
                    }
                    onClick={() => tap(e.id)}
                  >
                    {e.label}
                    <span aria-hidden="true">›</span>
                  </button>
                ))}
            </div>
            <div className="homebar" />
          </section>
        </div>
      </div>
      <div className="receipts" aria-live="polite">
        <div>
          <span>{event ? "Recorded action" : "Brain instruction"}</span>
          <strong>
            {event
              ? "Tapped “" + selectedLabel + "”"
              : (actual?.step.caption ??
                (outcome
                  ? "Ready for the next step."
                  : "Waiting for your goal."))}
          </strong>
          {actual && <button className="secondary" disabled={listening || busy} onClick={() => void readStep(actual, ++serial.current)}>Hear instruction</button>}
          {actual && (
            <small>
              {actual.provider === "ollama"
                ? "Local AI"
                : actual.provider === "policy"
                  ? "Safety check"
                  : actual.provider === "user"
                    ? "Your choice"
                    : "Keyless matcher"}{" "}
              · {actual.latency_ms} ms
              {actual.detail === "provider_fallback"
                ? " · model unavailable or unverified response"
                : ""}
            </small>
          )}
        </div>
        <div>
          <span>{event ? "Recorded result" : "Verifier"}</span>
          <strong>
            {event
              ? after?.title + " screen opened"
              : outcome || "Waiting for an observation."}
          </strong>
          {actual?.step.target && (
            <small>
              Try tapping the highlighted control or a different one.
            </small>
          )}
        </div>
      </div>
    </section>
  );
}
