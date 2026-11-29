import { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import { BrainPlayground } from "./BrainPlayground";
import { SarthiPhoneApp } from "./SarthiPhoneApp";
import "./styles.css";

export type Status = {
  brain: string;
  protocol: string;
  planner: string;
  ollama: { state: string; model: string | null };
};

export function Mark() {
  return (
    <span className="mark" aria-hidden="true">
      {[0, 1, 2, 3, 4].map((n) => (
        <i key={n} />
      ))}
    </span>
  );
}

function App() {
  const [tab, setTab] = useState<"app" | "playground">("app");
  const [playgroundGoal, setPlaygroundGoal] = useState<string>();
  const [status, setStatus] = useState<Status>();
  const [error, setError] = useState(false);
  const [details, setDetails] = useState(false);
  const [sessions, setSessions] = useState<number>();
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    async function refresh() {
      try {
        const res = await fetch("/v1/connections", {
          signal: controller.signal,
          cache: "no-store",
        });
        if (!res.ok) throw Error();
        const data = await res.json();
        if (!controller.signal.aborted) setSessions(data.active_sessions);
      } catch {
        if (!controller.signal.aborted) setSessions(undefined);
      }
    }
    void refresh();
    const timer = window.setInterval(refresh, 4000);
    return () => {
      controller.abort();
      window.clearInterval(timer);
    };
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    setError(false);
    fetch("/v1/status", { signal: controller.signal })
      .then((res) => {
        if (!res.ok) throw Error();
        return res.json();
      })
      .then((ready) => {
        if (!controller.signal.aborted) setStatus(ready);
      })
      .catch(() => {
        if (!controller.signal.aborted) setError(true);
      });
    return () => controller.abort();
  }, [attempt]);

  return (
    <>
      <header>
        <div className="wrap nav">
          <a className="brand" href="./" aria-label="SARTHI home">
            <Mark />
            Sarthi
          </a>
          <nav className="mode-tabs" aria-label="App views">
            <button
              className={tab === "app" ? "tab active" : "tab"}
              onClick={() => setTab("app")}
            >
              Interactive App
            </button>
            <button
              className={tab === "playground" ? "tab active" : "tab"}
              onClick={() => setTab("playground")}
            >
              Brain Playground
            </button>
          </nav>
          <button
            className="status"
            onClick={() => setDetails(!details)}
            aria-expanded={details}
          >
            <span className={status && !error ? "dot online" : "dot"} />
            {error ? "Connection error" : status ? "Brain online" : "Connecting"}
            <span aria-hidden="true">⌄</span>
          </button>
        </div>
      </header>

      <main className="wrap">
        {details && (
          <aside className="notice">
            <div>
              <strong>Live Android Companion</strong>
              <p>
                {sessions === undefined
                  ? "Checking paired Android sessions…"
                  : sessions
                    ? `${sessions} active Android guidance session${sessions === 1 ? "" : "s"}`
                    : "Ready to pair with Android via adb reverse tcp:8080 tcp:8080"}
              </p>
            </div>
            <span className="notice-meta">
              Protocol {status?.protocol ?? "—"} ·{" "}
              {status?.ollama?.state === "ready"
                ? `Local AI (${status.ollama.model})`
                : "Keyless + Whisper + Edge-TTS/Piper"}
            </span>
          </aside>
        )}

        {error && (
          <aside role="alert" className="notice">
            Couldn’t reach the Brain backend.{" "}
            <button
              className="ghost-btn"
              onClick={() => setAttempt((x) => x + 1)}
            >
              Retry connection
            </button>
          </aside>
        )}

        {tab === "app" ? (
          <SarthiPhoneApp
            onOpenPlayground={(goal) => {
              setPlaygroundGoal(goal);
              setTab("playground");
            }}
          />
        ) : (
          <BrainPlayground status={status} initialGoal={playgroundGoal} />
        )}

        <footer>
          <span>SARTHI · Voice-first Android accessibility guide</span>
          <span>
            {status?.ollama?.state === "ready"
              ? `Local AI (${status.ollama.model})`
              : "Whisper STT + Edge-TTS/Piper · Zero keys"}
          </span>
        </footer>
      </main>
    </>
  );
}

createRoot(document.getElementById("root")!).render(<App />);
