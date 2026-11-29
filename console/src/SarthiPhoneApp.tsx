import { useEffect, useRef, useState } from "react";
import { VoiceTurn } from "./voice";
import {
  matchComfortAnswer,
  matchFontSizeGoal,
  matchLiveCommand,
} from "./voiceSimilarityMatrix";

export type Lang = "en-IN" | "hi-IN" | "ta-IN";
type PhoneScreen =
  | "sarthi_home"
  | "ask_goal"
  | "app_drawer"
  | "clock_detour"
  | "settings"
  | "sound_detour"
  | "display"
  | "font_size"
  | "comfort"
  | "done";

const LANG_LABEL: Record<Lang, string> = {
  "en-IN": "English",
  "hi-IN": "हिन्दी",
  "ta-IN": "தமிழ்",
};

const FONT_SIZES = [14, 16, 19, 23, 27];
const FONT_SCALES = ["0.85×", "1.00×", "1.15×", "1.30×", "1.45×"];

type CopySet = {
  heroKicker: string;
  heroTitle: string;
  heroLead: string;
  tryOutTitle: string;
  tryOutSub: string;
  tryOutBtn: string;
  sampleGoal: string;
  askTitle: string;
  askPrompt: string;
  speakBtn: string;
  listeningHint: string;
  checking: string;
  typeToggle: string;
  typeHide: string;
  unsupportedGoal: string;
  conflictGoal: string;
  appDrawer: string;
  clockDetour: string;
  settings: string;
  soundDetour: string;
  display: string;
  fontSize: string;
  fontSmallerWarn: string;
  fontMore: string;
  comfort: string;
  comfortRetry: string;
  done: string;
  yesFinish: string;
  keepGuiding: string;
  tryAgain: string;
  backBtn: string;
  repeatBtn: string;
  slowerBtn: string;
  stopBtn: string;
  commandBtn: string;
  samplePreview: string;
};

const COPY: Record<Lang, CopySet> = {
  "en-IN": {
    heroKicker: "VOICE-FIRST ANDROID GUIDE",
    heroTitle: "Points the way. You stay in control.",
    heroLead:
      "Speak in your own language. Sarthi listens through Whisper, rescues mis-heard words with VoiceSimilarityMatrix, highlights one button at a time, and guides every tap.",
    tryOutTitle: "Try Sarthi right on your Home screen",
    tryOutSub:
      "Tap below to minimize Sarthi and speak what you want to do.",
    tryOutBtn: "Try Out Voice Guide",
    sampleGoal: "I want to increase the font size",
    askTitle: "What would you like to do?",
    askPrompt: "Speak your request, for example: “I want to increase the font size”.",
    speakBtn: "Tap & Speak Goal",
    listeningHint: "Listening… Speak now (tap to finish)",
    checking: "Whisper is transcribing…",
    typeToggle: "Can’t use mic? Type instead",
    typeHide: "Hide keyboard input",
    unsupportedGoal:
      "This live prototype demonstrates increasing font size. Try saying “I want to increase the font size”.",
    conflictGoal:
      "I heard a request to decrease or change something else. Say “increase font size” to start the font guide.",
    appDrawer: "Tap the highlighted Settings icon.",
    clockDetour: "You opened Clock. Tap Back to return to the App Drawer.",
    settings: "Scroll down and tap Display & touch.",
    soundDetour:
      "You opened Sound & vibration. Tap Back to return to Settings.",
    display: "Tap Display size and text.",
    fontSize: "Tap the plus button beside Font size to make the text larger.",
    fontSmallerWarn:
      "That made the text smaller. Tap the plus button to make it larger.",
    fontMore: "Let’s make it one step larger. Tap the plus button again.",
    comfort: "The text is larger. Is this comfortable to read? Say Yes or No.",
    comfortRetry: "Say “Yes” to finish, or “No, keep guiding” to make text larger.",
    done: "All done! Your text is now larger and easier to read.",
    yesFinish: "Yes, finish",
    keepGuiding: "Keep guiding",
    tryAgain: "Try walkthrough again",
    backBtn: "Back",
    repeatBtn: "Repeat",
    slowerBtn: "Slower",
    stopBtn: "Stop",
    commandBtn: "🎙 Speak",
    samplePreview: "A message from family looks like this.",
  },
  "hi-IN": {
    heroKicker: "आवाज़-आधारित ANDROID गाइड",
    heroTitle: "रास्ता दिखाए। कंट्रोल आपका।",
    heroLead:
      "अपनी भाषा में बोलें। सारथी Whisper से सुनता है, VoiceSimilarityMatrix से गलत सुने शब्दों को सुधारता है, और हर बटन पर हरी रिंग दिखाता है।",
    tryOutTitle: "होम स्क्रीन पर सारथी आज़माएं",
    tryOutSub: "नीचे दबाएं और बोलकर बताएं कि आप क्या करना चाहते हैं।",
    tryOutBtn: "Try Out Voice Guide",
    sampleGoal: "मुझे अपनी font size बढ़ाना है",
    askTitle: "आप क्या करना चाहते हैं?",
    askPrompt: "बोलें, जैसे: “मुझे अपनी font size बढ़ाना है” या “अक्षर बड़े करने हैं”।",
    speakBtn: "बोलकर बताएं",
    listeningHint: "सुन रहा हूँ… बोलें (या रोकने के लिए दबाएं)",
    checking: "Whisper समझ रहा है…",
    typeToggle: "माइक उपलब्ध नहीं? लिखकर बताएं",
    typeHide: "कीबोर्ड छुपाएं",
    unsupportedGoal:
      "यह लाइव प्रोटोटाइप फ़ॉन्ट साइज़ बढ़ाने की गाइड दिखाता है। बोलें: “मुझे अपनी font size बढ़ाना है”।",
    conflictGoal:
      "लगता है आप कुछ कम करना या बदलना चाहते हैं। फ़ॉन्ट बढ़ाने के लिए कहें: “अक्षर बड़े करने हैं”।",
    appDrawer: "चमकते हुए Settings आइकन को दबाएं।",
    clockDetour: "आप Clock में आ गए हैं। वापस जाने के लिए Back दबाएं।",
    settings: "नीचे जाकर Display & touch दबाएं।",
    soundDetour:
      "आप Sound & vibration में आ गए हैं। वापस Settings में जाने के लिए Back दबाएं।",
    display: "Display size and text दबाएं।",
    fontSize: "अक्षर बड़े करने के लिए Font size के पास plus button दबाएं।",
    fontSmallerWarn:
      "इससे अक्षर छोटे हो गए। बड़ा करने के लिए plus button दबाएं।",
    fontMore: "चलिए थोड़ा और बड़ा करते हैं। फिर से plus button दबाएं।",
    comfort:
      "देखिए, अक्षर अब बड़े हो गए हैं! क्या यह आकार पढ़ने में आरामदायक है? हाँ या नहीं बोलें।",
    comfortRetry: "पूरा करने के लिए “हाँ” बोलें, या और बड़ा करने के लिए “नहीं” बोलें।",
    done: "बहुत बढ़िया! अब आपके फ़ोन के अक्षर बड़े और पढ़ने में आसान हैं।",
    yesFinish: "हाँ, ठीक है",
    keepGuiding: "और बड़ा करें",
    tryAgain: "फिर से शुरू करें",
    backBtn: "वापस",
    repeatBtn: "दोहराएं",
    slowerBtn: "धीरे",
    stopBtn: "रोकें",
    commandBtn: "🎙 बोलें",
    samplePreview: "परिवार का संदेश अब इस आकार में दिखेगा।",
  },
  "ta-IN": {
    heroKicker: "குரல் வழி ANDROID வழிகாட்டி",
    heroTitle: "வழி காட்டும். கட்டுப்பாடு உங்களிடம்.",
    heroLead:
      "உங்கள் மொழியில் பேசுங்கள். சாரதி Whisper மற்றும் VoiceSimilarityMatrix மூலம் கேட்டு ஒரு நேரத்தில் ஒரு பொத்தானை பச்சை வளையத்தால் காட்டும்.",
    tryOutTitle: "முகப்புத் திரையில் சாரதியை முயற்சிக்கவும்",
    tryOutSub: "கீழே தட்டி நீங்கள் செய்ய விரும்புவதைப் பேசுங்கள்.",
    tryOutBtn: "Try Out Voice Guide",
    sampleGoal: "I want to increase the font size",
    askTitle: "நீங்கள் என்ன செய்ய விரும்புகிறீர்கள்?",
    askPrompt: "எழுத்து அளவைப் பெரிதாக்க வேண்டும் என்று சொல்லுங்கள்.",
    speakBtn: "தட்டிப் பேசுங்கள்",
    listeningHint: "கேட்கிறது… பேசுங்கள் (முடிக்க தட்டவும்)",
    checking: "Whisper புரிந்துகொள்கிறது…",
    typeToggle: "மைக் இல்லையா? தட்டச்சு செய்க",
    typeHide: "தட்டச்சை மறை",
    unsupportedGoal:
      "இந்த நேரடி மாதிரி எழுத்து அளவைப் பெரிதாக்குவதைக் காட்டுகிறது. “Increase font size” என்று சொல்லுங்கள்.",
    conflictGoal: "எழுத்து அளவைப் பெரிதாக்க “Increase font size” என்று சொல்லுங்கள்.",
    appDrawer: "ஒளிரும் Settings ஐகானைத் தட்டவும்.",
    clockDetour: "நீங்கள் Clock-ஐத் திறந்துள்ளீர்கள். Back-ஐத் தட்டவும்.",
    settings: "கீழே சென்று Display & touch-ஐத் தட்டவும்.",
    soundDetour: "நீங்கள் Sound-இல் உள்ளீர்கள். Settings-க்குத் திரும்ப Back-ஐத் தட்டவும்.",
    display: "Display size and text-ஐத் தட்டவும்.",
    fontSize: "எழுத்தைப் பெரிதாக்க Font size அருகிலுள்ள plus button-ஐத் தட்டவும்.",
    fontSmallerWarn: "அது எழுத்தைச் சிறிதாக்கியது. பெரிதாக்க plus button-ஐத் தட்டவும்.",
    fontMore: "இன்னும் சற்று பெரிதாக்க மீண்டும் plus button-ஐத் தட்டவும்.",
    comfort: "எழுத்து இப்போது பெரிதாக உள்ளது. படிக்க வசதியாக உள்ளதா?",
    comfortRetry: "முடிக்க “Yes” அல்லது பெரிதாக்க “No” என்று சொல்லுங்கள்.",
    done: "முடிந்தது! இப்போது எழுத்துகள் பெரிதாகவும் தெளிவாகவும் உள்ளன.",
    yesFinish: "ஆம், போதும்",
    keepGuiding: "இன்னும் பெரிதாக்கு",
    tryAgain: "மீண்டும் முயற்சி செய்",
    backBtn: "பின்செல்",
    repeatBtn: "மீண்டும்",
    slowerBtn: "மெதுவாக",
    stopBtn: "நிறுத்து",
    commandBtn: "🎙 பேசு",
    samplePreview: "குடும்பத்தினர் அனுப்பும் செய்தி இப்படித் தெரியும்.",
  },
};

export function SarthiPhoneApp() {
  const [lang, setLang] = useState<Lang>("en-IN");
  const [slow, setSlow] = useState(false);
  const [screen, setScreen] = useState<PhoneScreen>("sarthi_home");
  const [caption, setCaption] = useState(COPY["en-IN"].tryOutSub);
  const [goalInput, setGoalInput] = useState("");
  const [showTypeFallback, setShowTypeFallback] = useState(false);
  const [activeGoal, setActiveGoal] = useState("");
  const [fontIdx, setFontIdx] = useState(1);
  const [baselineIdx, setBaselineIdx] = useState(1);
  const [micState, setMicState] = useState<"idle" | "listening" | "processing">("idle");
  const [micLevel, setMicLevel] = useState(0);
  const [audioNote, setAudioNote] = useState("");
  const [transcript, setTranscript] = useState("");
  const [matrixNote, setMatrixNote] = useState("");

  const playback = useRef<HTMLAudioElement | null>(null);
  const speechAbort = useRef<AbortController | null>(null);
  const recording = useRef<VoiceTurn | null>(null);
  const transcribeAbort = useRef<AbortController | null>(null);

  const c = COPY[lang];
  const atMax = fontIdx >= FONT_SIZES.length - 1;

  function stopAudio() {
    speechAbort.current?.abort();
    speechAbort.current = null;
    if (playback.current) {
      playback.current.pause();
      URL.revokeObjectURL(playback.current.src);
      playback.current = null;
    }
  }

  function stopMic() {
    recording.current?.abort();
    recording.current = null;
    transcribeAbort.current?.abort();
    transcribeAbort.current = null;
    setMicLevel(0);
  }

  useEffect(() => {
    return () => {
      stopAudio();
      stopMic();
    };
  }, []);

  async function speak(message: string, overrideSlow = slow) {
    stopAudio();
    setAudioNote("");
    const ctrl = new AbortController();
    speechAbort.current = ctrl;
    try {
      const res = await fetch("/v1/voice/speak", {
        method: "POST",
        signal: ctrl.signal,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text: message, language: lang, slow: overrideSlow }),
      });
      if (!res.ok) throw new Error();
      const blob = await res.blob();
      if (ctrl.signal.aborted) return;
      const audio = new Audio(URL.createObjectURL(blob));
      playback.current = audio;
      audio.onended = () => {
        if (playback.current === audio) stopAudio();
      };
      await audio.play();
    } catch {
      if (!ctrl.signal.aborted) {
        setAudioNote("Audio playback paused by browser — tap Repeat audio to hear.");
      }
    }
  }

  function go(next: PhoneScreen, msg: string, speakNow = true) {
    stopMic();
    setMicState("idle");
    setScreen(next);
    setCaption(msg);
    if (speakNow) void speak(msg);
  }

  function resetHome(nextLang = lang) {
    stopAudio();
    stopMic();
    setLang(nextLang);
    setMicState("idle");
    setScreen("sarthi_home");
    setCaption(COPY[nextLang].tryOutSub);
    setTranscript("");
    setMatrixNote("");
    setActiveGoal("");
    setShowTypeFallback(false);
    setAudioNote("");
  }

  function startTryOut() {
    setFontIdx(1);
    setBaselineIdx(1);
    setTranscript("");
    setMatrixNote("");
    setGoalInput("");
    setShowTypeFallback(false);
    go("ask_goal", c.askPrompt, true);
  }

  function processGoalText(rawText: string) {
    const clean = rawText.trim();
    if (!clean) {
      go("ask_goal", c.askPrompt, true);
      return;
    }
    setActiveGoal(clean);
    const result = matchFontSizeGoal(clean);
    if (result.matched) {
      setMatrixNote(
        result.reason === "similarity_matrix"
          ? `VoiceSimilarityMatrix rescued mis-hearing (${result.rescuedTerms?.join(" + ")})`
          : "Matched font-size goal directly",
      );
      go("app_drawer", c.appDrawer, true);
    } else if (result.reason === "conflict") {
      setMatrixNote("Conflict guard rejected decrease/other request");
      setCaption(c.conflictGoal);
      void speak(c.conflictGoal);
    } else {
      setMatrixNote("No font-size intent matched");
      setCaption(c.unsupportedGoal);
      void speak(c.unsupportedGoal);
    }
  }

  function adjustFont(delta: number) {
    const next = Math.max(0, Math.min(FONT_SIZES.length - 1, fontIdx + delta));
    setFontIdx(next);
    if (delta < 0) {
      go("font_size", c.fontSmallerWarn, true);
    } else if (next <= baselineIdx) {
      go("font_size", c.fontSize, true);
    } else {
      go("comfort", c.comfort, true);
    }
  }

  function keepGuidingLarger() {
    if (atMax) {
      go("done", c.done, true);
      return;
    }
    setBaselineIdx(fontIdx);
    go("font_size", c.fontMore, true);
  }

  function handleLiveCommand(recognized: string) {
    const cmd = matchLiveCommand(recognized);
    if (!cmd) {
      setMatrixNote("No live command matched — tap the highlighted control or say Repeat / Slower / Back / Stop");
      return;
    }
    setMatrixNote(`VoiceSimilarityMatrix matched live command: ${cmd}`);
    if (cmd === "REPEAT") {
      void speak(caption, slow);
    } else if (cmd === "SLOWER") {
      setSlow(true);
      void speak(caption, true);
    } else if (cmd === "STOP") {
      resetHome(lang);
    } else if (cmd === "FONT_SHORTCUT") {
      go("font_size", c.fontSize, true);
    } else if (cmd === "BACK") {
      if (screen === "clock_detour") go("app_drawer", c.appDrawer, true);
      else if (screen === "sound_detour" || screen === "display") go("settings", c.settings, true);
      else if (screen === "font_size") go("display", c.display, true);
      else if (screen === "settings") go("app_drawer", c.appDrawer, true);
      else void speak(caption, slow);
    }
  }

  async function finishVoice(
    turn: VoiceTurn,
    mode: "goal" | "comfort" | "command",
  ) {
    if (recording.current !== turn) return;
    recording.current = null;
    const pcm = turn.finish();
    if (pcm.byteLength < 3200) {
      setMicState("idle");
      setMicLevel(0);
      setAudioNote("Recording was too short — hold or speak for a full second before stopping.");
      return;
    }

    const ctrl = new AbortController();
    transcribeAbort.current = ctrl;
    setMicState("processing");
    setMicLevel(0);
    setAudioNote("");

    try {
      const res = await fetch(`/v1/voice/transcribe?language=${lang}`, {
        method: "POST",
        headers: { "Content-Type": "application/octet-stream" },
        body: pcm,
        signal: ctrl.signal,
      });
      if (!res.ok) {
        let detail = "Speech not recognized — please speak clearly and try again.";
        try {
          const errJson = await res.json();
          if (errJson?.detail) detail = `${errJson.detail} — try speaking louder or closer to the mic.`;
        } catch {
          // ignore
        }
        throw new Error(detail);
      }
      const data = await res.json();
      if (ctrl.signal.aborted) return;
      const recognized = String(data.text || "").trim();
      setTranscript(recognized);
      setMicState("idle");

      if (!recognized) {
        setAudioNote("No words detected — please tap Speak and try again.");
        return;
      }

      if (mode === "goal") {
        processGoalText(recognized);
      } else if (mode === "comfort") {
        const { answer, viaSimilarity } = matchComfortAnswer(recognized);
        if (answer === "FINISH") {
          setMatrixNote(
            viaSimilarity
              ? "VoiceSimilarityMatrix rescued confirmation → FINISH"
              : "Confirmed FINISH",
          );
          go("done", c.done, true);
        } else if (answer === "CONTINUE") {
          setMatrixNote(
            viaSimilarity
              ? "VoiceSimilarityMatrix rescued reply → CONTINUE"
              : "Confirmed CONTINUE",
          );
          keepGuidingLarger();
        } else {
          setMatrixNote("Could not classify Yes/No reply cleanly");
          setCaption(c.comfortRetry);
          void speak(c.comfortRetry);
        }
      } else {
        handleLiveCommand(recognized);
      }
    } catch (err) {
      if (!ctrl.signal.aborted) {
        setMicState("idle");
        setAudioNote(
          err instanceof Error
            ? err.message
            : "Voice transcription failed — check microphone permissions.",
        );
      }
    }
  }

  async function toggleVoice(mode: "goal" | "comfort" | "command") {
    if (recording.current) {
      await finishVoice(recording.current, mode);
      return;
    }
    stopAudio();
    setAudioNote("");
    const turn = new VoiceTurn();
    recording.current = turn;
    setMicState("listening");
    try {
      await turn.start(
        () => void finishVoice(turn, mode),
        (lvl) => setMicLevel(lvl),
        () => void finishVoice(turn, mode),
      );
    } catch (err) {
      if (recording.current === turn) {
        recording.current = null;
        setMicState("idle");
        setAudioNote(
          err instanceof Error && err.message.includes("HTTPS")
            ? "Microphone requires localhost or HTTPS in this browser."
            : "Microphone access was blocked — allow mic permission in browser or use secondary text fallback.",
        );
      }
    }
  }

  const showOverlayPill =
    screen !== "sarthi_home" && screen !== "ask_goal" && screen !== "done";

  return (
    <section className="phone-stage" aria-label="Interactive SARTHI App">
      <div className="stage-left">
        <div className="kicker">
          <span />
          {c.heroKicker}
        </div>
        <h1 className="hero-title">{c.heroTitle}</h1>
        <p className="hero-lead">{c.heroLead}</p>

        <div className="lang-row" role="group" aria-label="Language selector">
          {(["en-IN", "hi-IN", "ta-IN"] as Lang[]).map((code) => (
            <button
              key={code}
              className={lang === code ? "chip active" : "chip"}
              onClick={() => resetHome(code)}
            >
              {LANG_LABEL[code]}
            </button>
          ))}
          <button
            className={slow ? "chip active" : "chip"}
            onClick={() => setSlow((s) => !s)}
            title="Toggle slower speech pace"
          >
            {slow ? "Pace: Slow" : "Pace: Normal"}
          </button>
        </div>

        <div className="caption-card" aria-live="polite">
          <div className="caption-head">
            <span className="pill-badge">
              {screen === "sarthi_home"
                ? "READY"
                : screen === "done"
                  ? "VERIFIED"
                  : "LIVE VOICE GUIDE"}
            </span>
            {activeGoal && (
              <span className="goal-tag">Goal: “{activeGoal}”</span>
            )}
          </div>
          <p className="caption-text">{caption}</p>
          {transcript && (
            <p className="transcript-note">
              Whisper heard: <b>“{transcript}”</b>
            </p>
          )}
          {matrixNote && <p className="matrix-note">{matrixNote}</p>}
          {audioNote && <p className="audio-note">{audioNote}</p>}
        </div>

        <div className="quick-bar">
          {screen === "sarthi_home" && (
            <button className="primary-btn" onClick={startTryOut}>
              {c.tryOutBtn} <span aria-hidden="true">→</span>
            </button>
          )}
          {screen === "ask_goal" && (
            <button
              className="primary-btn"
              disabled={micState === "processing"}
              onClick={() => void toggleVoice("goal")}
            >
              {micState === "listening"
                ? c.listeningHint
                : micState === "processing"
                  ? c.checking
                  : `🎙️ ${c.speakBtn}`}
            </button>
          )}
          {screen !== "sarthi_home" && (
            <button
              className="ghost-btn"
              onClick={() => void speak(caption, slow)}
            >
              {c.repeatBtn} audio
            </button>
          )}
          {screen !== "sarthi_home" && (
            <button className="ghost-btn" onClick={() => resetHome(lang)}>
              Reset Home
            </button>
          )}
        </div>

        <div className="flow-hints">
          <span>
            <b>Voice commands during guidance:</b> say “Repeat”, “Slower”, “Back”, “Stop”, or “Text settings”.
          </span>
          <span>
            <b>Wrong-turn recovery:</b> tap Clock, Sound &amp; vibration, or <b>−</b> on Font size.
          </span>
        </div>
      </div>

      <div className="stage-right">
        <div className="phone-bezel" role="region" aria-label="SARTHI Phone Screen">
          <div className="phone-notch">
            <span>9:41</span>
            <span className="camera-dot" />
            <span>5G · 100%</span>
          </div>

          {showOverlayPill && (
            <div className="sarthi-overlay-pill">
              <div className="pill-top">
                <span className="pill-label">LIVE GUIDANCE</span>
                <span className="listening-dot">
                  {micState === "listening"
                    ? "Listening…"
                    : micState === "processing"
                      ? "Checking…"
                      : "Active"}
                </span>
              </div>
              <div className="pill-say">{caption}</div>
              <div className="pill-actions">
                <button
                  className={micState === "listening" ? "voice-cmd-active" : ""}
                  disabled={micState === "processing"}
                  onClick={() => void toggleVoice("command")}
                >
                  {micState === "listening" ? "Done" : c.commandBtn}
                </button>
                <button onClick={() => void speak(caption, false)}>
                  {c.repeatBtn}
                </button>
                <button onClick={() => void speak(caption, true)}>
                  {c.slowerBtn}
                </button>
                <button onClick={() => resetHome(lang)}>{c.stopBtn}</button>
              </div>
            </div>
          )}

          <div className="phone-body">
            {screen === "sarthi_home" && (
              <div className="screen-sarthi-home">
                <div className="app-header">
                  <span className="app-brand">
                    <span className="mini-mark">
                      <i /><i /><i /><i /><i />
                    </span>
                    Sarthi
                  </span>
                  <button
                    className="lang-pill"
                    onClick={() => {
                      const order: Lang[] = ["en-IN", "hi-IN", "ta-IN"];
                      resetHome(order[(order.indexOf(lang) + 1) % order.length]);
                    }}
                    title="Switch language"
                  >
                    {LANG_LABEL[lang]}
                  </button>
                </div>
                <div className="status-ok">
                  <span className="green-dot" /> Live guidance service is active
                </div>
                <div className="namaste-kicker">NAMASTE, FRIEND</div>
                <div className="hero-card">
                  <span className="proto-pill">LIVE PROTOTYPE TRY-OUT</span>
                  <button
                    className="orb-btn"
                    onClick={startTryOut}
                    aria-label={c.tryOutBtn}
                  >
                    <span className="orb-bars">
                      <i /><i /><i /><i /><i />
                    </span>
                  </button>
                  <h2>{c.tryOutTitle}</h2>
                  <p>{c.tryOutSub}</p>
                  <div className="sample-quote">“{c.sampleGoal}”</div>
                  <button className="phone-cta" onClick={startTryOut}>
                    {c.tryOutBtn}
                  </button>
                </div>
                <div className="phone-bottom-nav" aria-hidden="true">
                  <span className="nav-item active">🏠<small>Home</small></span>
                  <span className="nav-item">⚙️<small>Settings</small></span>
                  <span className="nav-item">👤<small>Profile</small></span>
                </div>
              </div>
            )}

            {screen === "ask_goal" && (
              <div className="screen-launcher">
                <div className="floating-ask">
                  <div className="pill-top">
                    <span className="pill-label">SARTHI VOICE INPUT</span>
                  </div>
                  <h3>{c.askTitle}</h3>
                  <p>{c.askPrompt}</p>

                  <button
                    className={
                      micState === "listening"
                        ? "voice-primary-btn live"
                        : "voice-primary-btn"
                    }
                    disabled={micState === "processing"}
                    style={{
                      boxShadow:
                        micState === "listening"
                          ? `0 0 0 ${6 + micLevel * 14}px rgba(211, 237, 149, 0.35)`
                          : undefined,
                    }}
                    onClick={() => void toggleVoice("goal")}
                  >
                    <span className="orb-bars small">
                      <i /><i /><i /><i /><i />
                    </span>
                    <span>
                      {micState === "listening"
                        ? c.listeningHint
                        : micState === "processing"
                          ? c.checking
                          : c.speakBtn}
                    </span>
                  </button>

                  {micState === "listening" && (
                    <div className="mic-meter" aria-hidden="true">
                      <div
                        className="mic-meter-fill"
                        style={{ width: `${Math.max(8, Math.round(micLevel * 100))}%` }}
                      />
                    </div>
                  )}

                  <button
                    type="button"
                    className="fallback-toggle"
                    onClick={() => setShowTypeFallback((v) => !v)}
                  >
                    {showTypeFallback ? c.typeHide : c.typeToggle}
                  </button>

                  {showTypeFallback && (
                    <form
                      className="goal-form"
                      onSubmit={(e) => {
                        e.preventDefault();
                        processGoalText(goalInput);
                      }}
                    >
                      <input
                        type="text"
                        value={goalInput}
                        onChange={(e) => setGoalInput(e.target.value)}
                        placeholder={c.sampleGoal}
                        aria-label="Secondary text input fallback"
                      />
                      <button type="submit">Go</button>
                    </form>
                  )}
                </div>
              </div>
            )}

            {screen === "app_drawer" && (
              <div className="screen-drawer">
                <div className="search-bar">Search apps</div>
                <div className="app-grid">
                  {[
                    { name: "Contacts", icon: "👤" },
                    { name: "Files", icon: "📁" },
                    { name: "Messages", icon: "💬" },
                    { name: "Phone", icon: "📞" },
                    { name: "Photos", icon: "🖼️" },
                    {
                      name: "Clock",
                      icon: "⏰",
                      action: () => go("clock_detour", c.clockDetour),
                    },
                    {
                      name: "Settings",
                      icon: "⚙️",
                      target: true,
                      action: () => go("settings", c.settings),
                    },
                    { name: "YouTube", icon: "▶️" },
                  ].map((app) => (
                    <button
                      key={app.name}
                      className={app.target ? "app-icon target-ring" : "app-icon"}
                      onClick={app.action}
                    >
                      <span className="icon-box">{app.icon}</span>
                      <span>{app.name}</span>
                    </button>
                  ))}
                </div>
              </div>
            )}

            {screen === "clock_detour" && (
              <div className="screen-detour">
                <div className="settings-top">
                  <button
                    className="back-chip target-ring"
                    onClick={() => go("app_drawer", c.appDrawer)}
                  >
                    ← {c.backBtn}
                  </button>
                  <span>Clock</span>
                </div>
                <div className="detour-body">
                  <div className="big-clock">09:41</div>
                  <p>Wrong app opened — tap the highlighted Back button.</p>
                </div>
              </div>
            )}

            {screen === "settings" && (
              <div className="screen-settings">
                <div className="settings-header">Settings</div>
                {[
                  { label: "Network & internet", sub: "Mobile, Wi-Fi, hotspot" },
                  { label: "Connected devices", sub: "Bluetooth, pairing" },
                  { label: "Apps", sub: "Assistant, recent apps" },
                  {
                    label: "Sound & vibration",
                    sub: "Volume, haptics",
                    action: () => go("sound_detour", c.soundDetour),
                  },
                  {
                    label: "Display & touch",
                    sub: "Dark theme, font size, touch",
                    target: true,
                    action: () => go("display", c.display),
                  },
                  { label: "Wallpaper & style", sub: "Colors, themed icons" },
                ].map((row) => (
                  <button
                    key={row.label}
                    className={row.target ? "settings-row target-ring" : "settings-row"}
                    onClick={row.action}
                  >
                    <div>
                      <strong>{row.label}</strong>
                      <small>{row.sub}</small>
                    </div>
                    <span>›</span>
                  </button>
                ))}
              </div>
            )}

            {screen === "sound_detour" && (
              <div className="screen-settings">
                <div className="settings-top">
                  <button
                    className="back-chip target-ring"
                    onClick={() => go("settings", c.settings)}
                  >
                    ← {c.backBtn}
                  </button>
                  <span>Sound &amp; vibration</span>
                </div>
                <div className="settings-row">
                  <div>
                    <strong>Media volume</strong>
                    <small>70%</small>
                  </div>
                </div>
                <div className="settings-row">
                  <div>
                    <strong>Ring volume</strong>
                    <small>85%</small>
                  </div>
                </div>
              </div>
            )}

            {screen === "display" && (
              <div className="screen-settings">
                <div className="settings-top">
                  <button
                    className="back-chip"
                    onClick={() => go("settings", c.settings)}
                  >
                    ←
                  </button>
                  <span>Display &amp; touch</span>
                </div>
                <div className="settings-row">
                  <div>
                    <strong>Brightness level</strong>
                    <small>62%</small>
                  </div>
                </div>
                <button
                  className="settings-row target-ring"
                  onClick={() => go("font_size", c.fontSize)}
                >
                  <div>
                    <strong>Display size and text</strong>
                    <small>Font size: {FONT_SCALES[fontIdx]}</small>
                  </div>
                  <span>›</span>
                </button>
                <div className="settings-row">
                  <div>
                    <strong>Screen timeout</strong>
                    <small>1 minute</small>
                  </div>
                </div>
              </div>
            )}

            {(screen === "font_size" || screen === "comfort") && (
              <div className="screen-settings">
                <div className="settings-top">
                  <button
                    className="back-chip"
                    onClick={() => go("display", c.display)}
                  >
                    ←
                  </button>
                  <span>Display size and text</span>
                </div>
                <div
                  className="preview-box"
                  style={{ fontSize: FONT_SIZES[fontIdx] }}
                >
                  {c.samplePreview}
                </div>
                <div className="slider-card">
                  <div className="slider-head">
                    <strong>Font size</strong>
                    <span>{FONT_SCALES[fontIdx]}</span>
                  </div>
                  <div className="slider-controls">
                    <button
                      aria-label="Decrease font size"
                      disabled={fontIdx === 0 || screen === "comfort"}
                      onClick={() => adjustFont(-1)}
                    >
                      −
                    </button>
                    <input
                      type="range"
                      min={0}
                      max={FONT_SIZES.length - 1}
                      value={fontIdx}
                      readOnly
                      aria-label="Font size level"
                    />
                    <button
                      aria-label="Increase font size"
                      className={
                        screen === "font_size" && !atMax ? "target-ring" : ""
                      }
                      disabled={atMax || screen === "comfort"}
                      onClick={() => adjustFont(1)}
                    >
                      +
                    </button>
                  </div>
                </div>

                {screen === "comfort" && (
                  <div className="comfort-box">
                    <button
                      className={
                        micState === "listening"
                          ? "voice-primary-btn live"
                          : "voice-primary-btn"
                      }
                      disabled={micState === "processing"}
                      onClick={() => void toggleVoice("comfort")}
                    >
                      <span>
                        {micState === "listening"
                          ? c.listeningHint
                          : micState === "processing"
                            ? c.checking
                            : `🎙️ ${c.speakBtn}`}
                      </span>
                    </button>
                    <div className="comfort-btns">
                      <button
                        className="secondary-btn"
                        onClick={() => go("done", c.done, true)}
                      >
                        {c.yesFinish}
                      </button>
                      {!atMax && (
                        <button
                          className="secondary-btn"
                          onClick={keepGuidingLarger}
                        >
                          {c.keepGuiding}
                        </button>
                      )}
                    </div>
                  </div>
                )}
              </div>
            )}

            {screen === "done" && (
              <div className="screen-done">
                <div className="done-badge">✓</div>
                <h3>{c.done}</h3>
                <p className="scale-summary">
                  Verified font scale: <b>1.00× → {FONT_SCALES[fontIdx]}</b>
                </p>
                <div
                  className="preview-box"
                  style={{ fontSize: FONT_SIZES[fontIdx] }}
                >
                  {c.samplePreview}
                </div>
                <button className="phone-cta" onClick={startTryOut}>
                  {c.tryAgain}
                </button>
              </div>
            )}
          </div>

          <div className="home-indicator" aria-hidden="true" />
        </div>
      </div>
    </section>
  );
}
