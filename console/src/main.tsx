import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import "./styles.css";
import { BrainConsole } from "./BrainConsole";

import { FontSizeDemo } from "./FontSizeDemo";

type Control = { id: string; label: string };
type Turn = {
  utterance: string;
  screen: { elements: Control[] };
  step: { caption: string; say: string; target: string };
  observation: { screen: { elements: Control[]; ime_visible: boolean } };
};
export type Status = {
  brain: string;
  protocol: string;
  planner: string;
  ollama: { state: string; model: string | null };
};
const stages = ["Read the screen", "Point to a control", "Check the result"];
export function Mark() {
  return (
    <span className="mark" aria-hidden="true">
      {[0, 1, 2, 3, 4].map((n) => (
        <i key={n} />
      ))}
    </span>
  );
}
function Console() {
  const [view, setView] = useState<"demo" | "brain" | "sample">("demo");
  const [status, setStatus] = useState<Status>();
  const [turn, setTurn] = useState<Turn>();
  const [error, setError] = useState(false);
  const [stage, setStage] = useState(0);
  const [details, setDetails] = useState(false);
  const [sessions, setSessions] = useState<number>();
  useEffect(() => {
    if (!details) return;
    const controller = new AbortController();
    async function refresh() {
      try {
        const response = await fetch("/v1/connections", { signal: controller.signal, cache: "no-store" });
        if (!response.ok) throw Error();
        const data = await response.json();
        if (!controller.signal.aborted) setSessions(data.active_sessions);
      } catch {
        if (!controller.signal.aborted) setSessions(undefined);
      }
    }
    void refresh();
    const timer = window.setInterval(refresh, 3000);
    return () => { controller.abort(); window.clearInterval(timer); };
  }, [details]);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    async function get(path: string) {
      const response = await fetch(path, { signal: controller.signal });
      if (!response.ok) throw Error(path);
      return response.json();
    }
    setError(false);
    Promise.all([get("/v1/status"), get("/v1/examples/turn")])
      .then(([ready, sample]) => {
        setStatus(ready);
        setTurn(sample);
      })
      .catch(() => {
        if (!controller.signal.aborted) setError(true);
      });
    return () => controller.abort();
  }, [attempt]);
  const labels =
    (stage === 2 ? turn?.observation.screen : turn?.screen)?.elements || [];
  const instruction =
    stage === 0
      ? turn?.utterance
      : stage === 1
        ? turn?.step.say
        : "The search field is open.";
  return (
    <>
      <header>
        <div className="wrap nav">
          <a className="brand" href="./" aria-label="Sarthi home">
            <Mark />
            Sarthi
          </a>
          <span className="navlabel">Guide console</span>
          <button
            className="status"
            onClick={() => setDetails(!details)}
            aria-expanded={details}
          >
            <span className={status && !error ? "dot online" : "dot"} />
            {error
              ? "Connection error"
              : status
                ? "Brain online"
                : "Connecting"}{" "}
            <span aria-hidden="true">⌄</span>
          </button>
        </div>
      </header>
      <main className="wrap">
        {details && (
          <aside className="notice">
            <strong>Live Android guidance</strong>
            <span role="status">{sessions === undefined ? "Checking paired sessions…" : sessions ? `${sessions} active guidance session${sessions === 1 ? "" : "s"}` : "No active guidance session. Start live guidance on the paired phone."}</span>
            <span>
              Protocol {status?.protocol ?? "—"} · {providerLabel(status)} ·
              Local model ·{" "}
              {status?.ollama?.state.replaceAll("_", " ") ?? "unavailable"}.
            </span>
          </aside>
        )}
        {error && (
          <aside role="alert" className="notice">
            Couldn’t load the Brain preview.{" "}
            <button onClick={() => setAttempt((x) => x + 1)}>
              Retry connection
            </button>
          </aside>
        )}
        <nav className="surfaces" aria-label="Console views">
          <button aria-pressed={view === "demo"} onClick={() => setView("demo")}>
            Guided demo
          </button>
          <button
            aria-pressed={view === "brain"}
            onClick={() => setView("brain")}
          >
            Test the Brain
          </button>
          <button
            aria-pressed={view === "sample"}
            onClick={() => setView("sample")}
          >
            Sample walkthrough
          </button>
        </nav>
        {view === "demo" ? <FontSizeDemo /> : view === "brain" ? (
          <BrainConsole status={status} />
        ) : (
          <>
            <section className="hero">
              <div className="intro">
                <div className="kicker">
                  <span /> GUIDANCE PREVIEW
                </div>
                <h1>
                  One step at
                  <br />
                  <em>your pace.</em>
                </h1>
                <p>
                  See how Sarthi reads a screen, points to a control and checks
                  what changed after your tap.
                </p>
                <button
                  className="primary"
                  disabled={!turn}
                  onClick={() => setStage((stage + 1) % 3)}
                >
                  {
                    ["Show the guidance", "See the result", "Restart preview"][
                      stage
                    ]
                  }{" "}
                  <span aria-hidden="true">→</span>
                </button>
                <div className="smallnote">
                  Sample screen · No microphone required
                </div>
              </div>
              <div className="scene">
                <div className="orbits" aria-hidden="true" />
                <section className="phone" aria-label="Example Android screen">
                  <div className="speaker" />
                  <div className="phonehead">Practice screen</div>
                  <h2>{stage === 2 ? "Search" : "Settings"}</h2>
                  {labels.map((e) => (
                    <div
                      key={e.id}
                      className={
                        "control " +
                        (stage === 1 && e.id === turn?.step.target
                          ? "selected"
                          : "")
                      }
                    >
                      {e.label}
                      <span aria-hidden="true">›</span>
                    </div>
                  ))}
                  {stage === 2 && (
                    <div className="keyboard" aria-label="Keyboard visible">
                      {Array.from({ length: 18 }, (_, i) => (
                        <i key={i} />
                      ))}
                    </div>
                  )}
                  <div className="homebar" />
                </section>
                <div className="bubble" aria-live="polite">
                  <Mark />
                  <div>
                    <small>
                      {
                        ["Spoken goal", "Sarthi guidance", "Observed result"][
                          stage
                        ]
                      }
                    </small>
                    <strong>{instruction || "Loading example…"}</strong>
                  </div>
                </div>
              </div>
            </section>
            <section className="flow">
              <div className="sectionhead">
                <h2>Inside this turn</h2>
                <span>Protocol {status?.protocol ?? "—"}</span>
              </div>
              <div className="steps">
                {stages.map((label, i) => (
                  <button
                    key={label}
                    aria-pressed={i === stage}
                    onClick={() => setStage(i)}
                    disabled={!turn}
                  >
                    <span className="index">0{i + 1}</span>
                    <span>
                      <b>{label}</b>
                      <small>
                        {
                          [
                            "Available buttons and fields",
                            "One instruction for the person",
                            "The next screen after the tap",
                          ][i]
                        }
                      </small>
                    </span>
                  </button>
                ))}
              </div>
            </section>
          </>
        )}
        <footer>
          <span>Sarthi · Android guidance</span>
          <span>Planner · {providerLabel(status)}</span>
        </footer>
      </main>
    </>
  );
}
function providerLabel(status?: Status) {
  if (!status) return "Status unavailable";
  if (status.ollama?.state === "ready") return "Local model available";
  return "Keyless label matching available";
}
createRoot(document.getElementById("root")!).render(<Console />);
