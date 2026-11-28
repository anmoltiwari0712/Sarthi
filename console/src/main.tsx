import { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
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
function Console() {
  const [status, setStatus] = useState<Status>();
  const [error, setError] = useState(false);
  const [details, setDetails] = useState(false);
  const [sessions, setSessions] = useState<number>();
  useEffect(() => {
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
  }, []);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    async function get(path: string) {
      const response = await fetch(path, { signal: controller.signal });
      if (!response.ok) throw Error(path);
      return response.json();
    }
    setError(false);
    get("/v1/status").then(ready => { if (!controller.signal.aborted) setStatus(ready); })
      .catch(() => {
        if (!controller.signal.aborted) setError(true);
      });
    return () => controller.abort();
  }, [attempt]);
  return (
    <>
      <header>
        <div className="wrap nav">
          <a className="brand" href="./" aria-label="Sarthi home">
            <Mark />
            Sarthi
          </a>
          <span className="navlabel">Brain console</span>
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
            Couldn’t reach the Brain.{" "}
            <button onClick={() => setAttempt((x) => x + 1)}>
              Retry connection
            </button>
          </aside>
        )}
        <section className="workspace">
          <div className="workhead">
            <h1>
              Sarthi <em>Brain</em> is ready.
            </h1>
          </div>
          <div className="receipts" aria-live="polite">
            <div>
              <span>Android connection</span>
              <strong>
                {sessions === undefined
                  ? "Checking paired sessions…"
                  : sessions
                    ? `${sessions} active guidance session${sessions === 1 ? "" : "s"}`
                    : "Ready for Android app"}
              </strong>
              <small>Open the Sarthi app on your Android phone or emulator to run the live voice-guided walkthrough.</small>
            </div>
            <div>
              <span>Speech &amp; guidance</span>
              <strong>{status && !error ? "Whisper STT + Edge-TTS online" : "Waiting for Brain"}</strong>
              <small>Protocol {status?.protocol ?? "—"} · {providerLabel(status)}</small>
            </div>
          </div>
        </section>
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
