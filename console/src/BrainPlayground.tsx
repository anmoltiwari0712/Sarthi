import { useEffect, useState } from "react";
import type { Status } from "./main";

type Control = { id: string; label: string; role: string; clickable: boolean };
type Screen = { snapshot_id: string; package: string; elements: Control[] };
type Capture = {
  key: string;
  title: string;
  screen: Screen;
  destinations: Record<string, string>;
};
type Library = { screens: Capture[] };
type Step = {
  kind: string;
  target: string | null;
  choices: string[];
  say: string;
  caption: string;
  snapshot_id: string;
  step_id: string;
};
type PlanResponse = {
  step: Step;
  provider: string;
  attempts: number;
  latency_ms: number;
  detail: string;
};

export function BrainPlayground({
  status,
  initialGoal,
}: {
  status?: Status;
  initialGoal?: string;
}) {
  const [library, setLibrary] = useState<Library>();
  const [screenKey, setScreenKey] = useState("clock");
  const [goal, setGoal] = useState(initialGoal || "Open Timer");
  const [mode, setMode] = useState<"keyless" | "ollama">("keyless");
  const [language, setLanguage] = useState("en-IN");
  const [result, setResult] = useState<PlanResponse>();
  const [verdict, setVerdict] = useState<string>("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (initialGoal) setGoal(initialGoal);
  }, [initialGoal]);

  useEffect(() => {
    let active = true;
    fetch("/v1/demo")
      .then((r) => {
        if (!r.ok) throw new Error();
        return r.json();
      })
      .then((data: Library) => {
        if (active && data.screens?.length) {
          setLibrary(data);
          setScreenKey(data.screens[0].key);
        }
      })
      .catch(() => {
        if (active) setError("Could not load captured Android screens from /v1/demo.");
      });
    return () => {
      active = false;
    };
  }, []);

  const current = library?.screens.find((s) => s.key === screenKey);

  async function runPlan(nextScreen = current?.screen) {
    if (!nextScreen || !goal.trim()) return;
    setBusy(true);
    setError("");
    setVerdict("");
    try {
      const res = await fetch("/v1/plan", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          goal: goal.trim(),
          language,
          mode,
          screen: nextScreen,
        }),
      });
      if (!res.ok) throw new Error();
      const data: PlanResponse = await res.json();
      setResult(data);
    } catch {
      setError("Brain planner request failed. Check /v1/status.");
    } finally {
      setBusy(false);
    }
  }

  async function simulateTap(elementId: string) {
    if (!current || !result) return;
    const destKey = current.destinations?.[elementId];
    const nextCapture =
      (destKey && library?.screens.find((s) => s.key === destKey)) || current;
    setBusy(true);
    try {
      const res = await fetch("/v1/verify", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          step: result.step,
          before: current.screen,
          after: nextCapture.screen,
        }),
      });
      if (!res.ok) throw new Error();
      const data = await res.json();
      setVerdict(data.verdict || "UNKNOWN");
      if (destKey && destKey !== screenKey) setScreenKey(destKey);
    } catch {
      setError("Verification request failed.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="playground" aria-label="Brain Planner Playground">
      <div className="play-controls">
        <div className="kicker">
          <span />
          LIVE BRAIN API PLAYGROUND
        </div>
        <h2>Test the Brain on Captured Android Screens</h2>
        <p className="hero-lead">
          Send a goal and redacted UI elements to <code>POST /v1/plan</code>, then tap the highlighted control (or a wrong control) to test <code>POST /v1/verify</code>.
        </p>

        <div className="field-group">
          <label htmlFor="screen-select">Captured screen</label>
          <select
            id="screen-select"
            value={screenKey}
            onChange={(e) => {
              setScreenKey(e.target.value);
              setResult(undefined);
              setVerdict("");
            }}
          >
            {library?.screens.map((s) => (
              <option key={s.key} value={s.key}>
                {s.title} ({s.screen.package})
              </option>
            ))}
          </select>
        </div>

        <div className="field-group">
          <label htmlFor="goal-input">User goal</label>
          <div className="goal-form">
            <input
              id="goal-input"
              type="text"
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              placeholder="e.g. Open Timer, Open Display"
            />
            <button
              className="primary-btn compact"
              disabled={busy || !current}
              onClick={() => void runPlan()}
            >
              {busy ? "Planning…" : "Find next step"}
            </button>
          </div>
        </div>

        <div className="lang-row">
          <button
            className={mode === "keyless" ? "chip active" : "chip"}
            onClick={() => setMode("keyless")}
          >
            Keyless Matcher
          </button>
          <button
            className={mode === "ollama" ? "chip active" : "chip"}
            disabled={status?.ollama?.state !== "ready"}
            onClick={() => setMode("ollama")}
            title={
              status?.ollama?.state === "ready"
                ? "Use local Ollama model"
                : "Set SARTHI_OLLAMA_MODEL to enable local AI"
            }
          >
            Local AI ({status?.ollama?.model || "not set"})
          </button>
          <select
            aria-label="Language"
            value={language}
            onChange={(e) => setLanguage(e.target.value)}
            className="chip"
          >
            <option value="en-IN">en-IN</option>
            <option value="hi-IN">hi-IN</option>
            <option value="ta-IN">ta-IN</option>
          </select>
        </div>

        {error && <p className="audio-note">{error}</p>}

        {result && (
          <div className="caption-card">
            <div className="caption-head">
              <span className="pill-badge">{result.step.kind}</span>
              <span className="goal-tag">
                Provider: {result.provider} · {result.latency_ms} ms
              </span>
            </div>
            <p className="caption-text">{result.step.say}</p>
            {verdict && (
              <p className="transcript-note">
                Verifier verdict: <b>{verdict}</b>
              </p>
            )}
          </div>
        )}
      </div>

      <div className="play-screen">
        <div className="screen-card">
          <div className="screen-card-head">
            <strong>{current?.title || "Loading screens…"}</strong>
            <code>{current?.screen.package}</code>
          </div>
          <div className="element-list">
            {current?.screen.elements.map((el) => {
              const isTarget = result?.step.target === el.id;
              return (
                <button
                  key={el.id}
                  disabled={!el.clickable || busy}
                  className={isTarget ? "element-btn target-ring" : "element-btn"}
                  onClick={() => void simulateTap(el.id)}
                >
                  <span>{el.label || el.id}</span>
                  <small>{el.role}</small>
                </button>
              );
            })}
          </div>
        </div>
      </div>
    </section>
  );
}
