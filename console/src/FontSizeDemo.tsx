import { useEffect, useRef, useState } from "react";
import { VoiceTurn } from "./voice";
import "./font-demo.css";

type Screen = "intro" | "settings" | "sound" | "display" | "font" | "comfort" | "done";
const instructions: Record<Screen, string> = {
  intro: "Follow Sarthi through a simulated Android Settings screen. Only the text in this preview will change.",
  settings: "In Settings, tap Display.",
  sound: "You opened Sound & vibration. Tap Back to return to Settings.",
  display: "Tap Display size and text.",
  font: "Tap the plus beside Font size to make the text larger.",
  comfort: "The text is larger. Is this comfortable to read?",
  done: "All done. You found a text size that works for you.",
};
const sizes = [14, 16, 19, 23, 27];

export function FontSizeDemo() {
  const [screen, setScreen] = useState<Screen>("intro");
  const [size, setSize] = useState(1);
  const [baseline, setBaseline] = useState(1);
  const [caption, setCaption] = useState(instructions.intro);
  const [micState, setMicState] = useState<"idle" | "listening" | "processing">("idle");
  const [audioHint, setAudioHint] = useState("");
  const playback = useRef<HTMLAudioElement | null>(null);
  const speech = useRef<AbortController | null>(null);
  const recording = useRef<VoiceTurn | null>(null);
  const transcription = useRef<AbortController | null>(null);
  const atLimit = size === sizes.length - 1;

  function stopSpeech() {
    speech.current?.abort();
    speech.current = null;
    if (playback.current) {
      playback.current.pause();
      URL.revokeObjectURL(playback.current.src);
      playback.current = null;
    }
  }

  function stopMic() {
    recording.current?.abort();
    recording.current = null;
    transcription.current?.abort();
    transcription.current = null;
  }

  useEffect(() => () => { stopSpeech(); stopMic(); }, []);

  async function say(message: string) {
    stopSpeech();
    setAudioHint("");
    const request = new AbortController();
    speech.current = request;
    try {
      const response = await fetch("/v1/voice/speak", {
        method: "POST", signal: request.signal, headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text: message, language: "en-IN" }),
      });
      if (!response.ok) throw Error();
      const blob = await response.blob();
      if (request.signal.aborted) return;
      const player = new Audio(URL.createObjectURL(blob));
      playback.current = player;
      player.onended = () => { if (playback.current === player) stopSpeech(); };
      await player.play();
    } catch {
      if (!request.signal.aborted) setAudioHint("Audio unavailable. Follow the written instruction or select Hear again.");
    }
  }

  function guide(next: Screen, message = instructions[next]) {
    stopMic();
    setMicState("idle");
    setScreen(next);
    setCaption(message);
    void say(message);
  }

  function start() {
    setSize(1);
    setBaseline(1);
    guide("settings");
  }

  function adjust(delta: number) {
    const next = Math.max(0, Math.min(sizes.length - 1, size + delta));
    setSize(next);
    if (delta < 0) guide("font", "That made the text smaller. Tap the plus to make it larger.");
    else if (next <= baseline) guide("font", "Tap the plus again to go larger than your starting size.");
    else guide("comfort");
  }

  function keepGuiding() {
    if (atLimit) guide("comfort", "This preview is at its largest size. Choose Finish when you’re ready.");
    else {
      setBaseline(size);
      guide("font", "Let’s try one size larger. Tap the plus again.");
    }
  }

  async function finishReply(turn: VoiceTurn) {
    if (recording.current !== turn) return;
    recording.current = null;
    const pcm = turn.finish();
    const request = new AbortController();
    transcription.current = request;
    setMicState("processing");
    try {
      const res = await fetch("/v1/voice/transcribe?language=en-IN", {
        method: "POST", headers: { "Content-Type": "application/octet-stream" },
        body: pcm, signal: request.signal,
      });
      if (!res.ok) throw Error();
      const { text } = await res.json();
      if (request.signal.aborted) return;
      const answer = String(text).trim().toLowerCase().replace(/[.,!?]/g, "");
      if (/^(no|nope|keep guiding|larger|bigger)\b/.test(answer)) keepGuiding();
      else if (/^(yes|yeah|yep|finish|comfortable)\b/.test(answer)) guide("done");
      else guide("comfort", "Say yes to finish, or say keep guiding. You can also use the buttons.");
    } catch {
      if (!request.signal.aborted) guide("comfort", "I couldn’t hear a clear reply. Try again or choose a button.");
    }
  }

  async function reply() {
    if (recording.current) { await finishReply(recording.current); return; }
    stopSpeech();
    setAudioHint("");
    const turn = new VoiceTurn();
    recording.current = turn;
    setMicState("listening");
    try {
      await turn.start(() => void finishReply(turn));
    } catch {
      if (recording.current === turn) guide("comfort", "Microphone unavailable. Choose Yes, finish or Keep guiding below.");
    }
  }

  const showSettings = screen === "intro" || screen === "settings";
  const showSample = screen === "font" || screen === "comfort" || screen === "done";
  const title = showSettings ? "Settings" : screen === "sound" ? "Sound & vibration" :
    screen === "display" ? "Display" : "Display size and text";

  function row(label: string, action: () => void, target = false) {
    return <button className={"demo-row" + (target ? " target" : "")} disabled={screen === "intro"} onClick={action}>
      {label}<span aria-hidden="true">›</span>
    </button>;
  }

  return <section className="font-demo" aria-label="Guided font-size simulation">
    <div className="demo-copy">
      <p className="kicker"><span />ANDROID SIMULATION</p>
      <h1>Make text <em>easier to read.</em></h1>
      <p className="demo-caption" aria-live="polite">{caption}</p>
      {screen === "intro" && <button className="primary" onClick={start}>Try now <span aria-hidden="true">→</span></button>}
      {screen === "done" && <button className="primary" onClick={start}>Try again</button>}
      {screen === "comfort" && <div className="demo-actions">
        <button className="primary" onClick={() => guide("done")}>Yes, finish</button>
        {!atLimit && <button className="secondary" onClick={keepGuiding}>Keep guiding</button>}
        <button className="secondary" disabled={micState === "processing"} onClick={() => void reply()}>
          {micState === "listening" ? "Finish recording" : micState === "processing" ? "Checking reply…" : "Reply by voice"}
        </button>
      </div>}
      {screen !== "intro" && screen !== "done" && <div className="demo-tools">
        <button disabled={micState !== "idle"} onClick={() => void say(caption)}>Hear again</button>
        <button onClick={start}>Start over</button>
      </div>}
      {audioHint && <p className="smallnote" role="status">{audioHint}</p>}
    </div>
    <div className="labscene demo-scene">
      <div className="orbits" aria-hidden="true" />
      <section className="livephone demo-phone" aria-label="Simulated phone">
        <div className="speaker" aria-hidden="true" />
        <small>Phone preview</small>
        <h2>{title}</h2>
        {showSettings && <>
          {row("Sound & vibration", () => guide("sound"))}
          {row("Display", () => guide("display"), screen === "settings")}
        </>}
        {screen === "sound" && row("Back to Settings", () => guide("settings"), true)}
        {screen === "display" && row("Display size and text", () => guide("font"), true)}
        {showSample && <>
          <div className="demo-sample" style={{fontSize: sizes[size]}}>A message from a friend.</div>
          <strong className="demo-slider-label">Font size</strong>
          <div className="demo-scale">
            <button aria-label="Decrease font size" disabled={screen !== "font" || size === 0} onClick={() => adjust(-1)}>−</button>
            <meter aria-label="Preview font size" min="0" max={sizes.length - 1} value={size} />
            <button aria-label="Increase font size" className={screen === "font" ? "target" : ""} disabled={screen !== "font" || atLimit} onClick={() => adjust(1)}>+</button>
          </div>
        </>}
        <div className="homebar" aria-hidden="true" />
      </section>
    </div>
  </section>;
}
