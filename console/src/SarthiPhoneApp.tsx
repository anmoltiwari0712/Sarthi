import { useEffect, useRef, useState } from "react";
import { AlwaysOnMic } from "./voice";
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
  | "app_detour"
  | "settings"
  | "settings_detour"
  | "display"
  | "display_detour"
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
  micAlwaysOn: string;
  micSpeaking: string;
  micChecking: string;
  micSpeakingTts: string;
  typeToggle: string;
  typeHide: string;
  unsupportedGoal: string;
  conflictGoal: string;
  appDrawer: string;
  appDetourMsg: (app: string) => string;
  settings: string;
  settingsDetourMsg: (row: string) => string;
  display: string;
  displayDetourMsg: (row: string) => string;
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
  samplePreview: string;
};

const COPY: Record<Lang, CopySet> = {
  "en-IN": {
    heroKicker: "VOICE-FIRST ANDROID GUIDE",
    heroTitle: "Points the way. You stay in control.",
    heroLead:
      "Once you start, Sarthi’s microphone stays continuously open—just speak naturally in your language. Sarthi rescues mis-heard words with VoiceSimilarityMatrix and catches every wrong tap.",
    tryOutTitle: "Try Sarthi right on your Home screen",
    tryOutSub:
      "Tap below to begin—your microphone stays on automatically so you never need to tap to speak.",
    tryOutBtn: "Try Out Voice Guide",
    sampleGoal: "I want to increase the font size",
    askTitle: "What would you like to do?",
    askPrompt: "Just speak aloud—for example: “I want to increase the font size”.",
    micAlwaysOn: "Mic always on · Just speak anytime",
    micSpeaking: "Hearing your voice…",
    micChecking: "Whisper is understanding…",
    micSpeakingTts: "Sarthi speaking…",
    typeToggle: "Can’t use mic? Type instead",
    typeHide: "Hide keyboard input",
    unsupportedGoal:
      "This live prototype guides increasing font size. Say “I want to increase the font size”.",
    conflictGoal:
      "I heard a decrease or other request. Say “increase font size” to start.",
    appDrawer: "Tap the highlighted Settings icon.",
    appDetourMsg: (app) =>
      `You opened ${app}. Tap Back to return to the App Drawer.`,
    settings: "Tap the highlighted Display & touch option.",
    settingsDetourMsg: (row) =>
      `You opened ${row}. Tap Back to return to Settings.`,
    display: "Tap the highlighted Display size and text option.",
    displayDetourMsg: (row) =>
      `You opened ${row}. Tap Back to return to Display & touch.`,
    fontSize: "Tap the plus button beside Font size to make the text larger.",
    fontSmallerWarn:
      "That made the text smaller. Tap the plus button to make it larger.",
    fontMore: "Let’s make it one step larger. Tap the plus button again.",
    comfort: "The text is larger. Is this comfortable to read?",
    comfortRetry: "Say “Yes” to finish, or “No, keep guiding” to make text larger.",
    done: "All done! Your text is now larger and easier to read.",
    yesFinish: "Yes, finish",
    keepGuiding: "Keep guiding",
    tryAgain: "Try walkthrough again",
    backBtn: "Back",
    repeatBtn: "Repeat",
    slowerBtn: "Slower",
    stopBtn: "Stop",
    samplePreview: "A message from family looks like this.",
  },
  "hi-IN": {
    heroKicker: "आवाज़-आधारित ANDROID गाइड",
    heroTitle: "रास्ता दिखाए। कंट्रोल आपका।",
    heroLead:
      "शुरू करते ही सारथी का माइक लगातार खुला रहता है—बिना कोई बटन दबाए बस बोलें। सारथी VoiceSimilarityMatrix से शब्दों को समझता है और हर गलत टैप से वापस लाता है।",
    tryOutTitle: "होम स्क्रीन पर सारथी आज़माएं",
    tryOutSub: "शुरू करने के बाद माइक हमेशा ऑन रहेगा—बस बोलकर अपनी मदद पाएं।",
    tryOutBtn: "Try Out Voice Guide",
    sampleGoal: "मुझे अपनी font size बढ़ाना है",
    askTitle: "आप क्या करना चाहते हैं?",
    askPrompt: "बस बोलें, जैसे: “मुझे अपनी font size बढ़ाना है” या “अक्षर बड़े करने हैं”।",
    micAlwaysOn: "माइक हमेशा चालू है · सीधे बोलें",
    micSpeaking: "आपकी आवाज़ सुन रहा हूँ…",
    micChecking: "Whisper समझ रहा है…",
    micSpeakingTts: "सारथी बोल रहा है…",
    typeToggle: "माइक उपलब्ध नहीं? लिखकर बताएं",
    typeHide: "कीबोर्ड छुपाएं",
    unsupportedGoal:
      "यह लाइव प्रोटोटाइप फ़ॉन्ट साइज़ बढ़ाने की गाइड दिखाता है। बोलें: “मुझे अपनी font size बढ़ाना है”।",
    conflictGoal:
      "लगता है आप कुछ कम करना चाहते हैं। फ़ॉन्ट बढ़ाने के लिए कहें: “अक्षर बड़े करने हैं”।",
    appDrawer: "चमकते हुए Settings आइकन को दबाएं।",
    appDetourMsg: (app) =>
      `आप ${app} में आ गए हैं। वापस जाने के लिए Back दबाएं।`,
    settings: "नीचे जाकर Display & touch दबाएं।",
    settingsDetourMsg: (row) =>
      `आप ${row} में आ गए हैं। वापस Settings में जाने के लिए Back दबाएं।`,
    display: "Display size and text दबाएं।",
    displayDetourMsg: (row) =>
      `आप ${row} में आ गए हैं। वापस जाने के लिए Back दबाएं।`,
    fontSize: "अक्षर बड़े करने के लिए Font size के पास plus button दबाएं।",
    fontSmallerWarn:
      "इससे अक्षर छोटे हो गए। बड़ा करने के लिए plus button दबाएं।",
    fontMore: "चलिए थोड़ा और बड़ा करते हैं। फिर से plus button दबाएं।",
    comfort:
      "देखिए, अक्षर अब बड़े हो गए हैं! क्या यह आकार पढ़ने में आरामदायक है?",
    comfortRetry: "पूरा करने के लिए “हाँ” बोलें, या और बड़ा करने के लिए “नहीं” बोलें।",
    done: "बहुत बढ़िया! अब आपके फ़ोन के अक्षर बड़े और पढ़ने में आसान हैं।",
    yesFinish: "हाँ, ठीक है",
    keepGuiding: "और बड़ा करें",
    tryAgain: "फिर से शुरू करें",
    backBtn: "वापस",
    repeatBtn: "दोहराएं",
    slowerBtn: "धीरे",
    stopBtn: "रोकें",
    samplePreview: "परिवार का संदेश अब इस आकार में दिखेगा।",
  },
  "ta-IN": {
    heroKicker: "குரல் வழி ANDROID வழிகாட்டி",
    heroTitle: "வழி காட்டும். கட்டுப்பாடு உங்களிடம்.",
    heroLead:
      "தொடங்கியதும் சாரதியின் மைக் எப்போதும் திறந்திருக்கும்—பொத்தானைத் தட்டாமல் நேரடியாகப் பேசுங்கள்.",
    tryOutTitle: "முகப்புத் திரையில் சாரதியை முயற்சிக்கவும்",
    tryOutSub: "தொடங்கியதும் மைக் தானாக எப்போதும் இயங்கும்—நேரடியாகப் பேசுங்கள்.",
    tryOutBtn: "Try Out Voice Guide",
    sampleGoal: "I want to increase the font size",
    askTitle: "நீங்கள் என்ன செய்ய விரும்புகிறீர்கள்?",
    askPrompt: "நேரடியாகப் பேசுங்கள்: “I want to increase the font size”.",
    micAlwaysOn: "மைக் எப்போதும் இயங்குகிறது · பேசுங்கள்",
    micSpeaking: "உங்கள் குரலைக் கேட்கிறது…",
    micChecking: "Whisper புரிந்துகொள்கிறது…",
    micSpeakingTts: "சாரதி பேசுகிறது…",
    typeToggle: "மைக் இல்லையா? தட்டச்சு செய்க",
    typeHide: "தட்டச்சை மறை",
    unsupportedGoal:
      "இந்த நேரடி மாதிரி எழுத்து அளவைப் பெரிதாக்குவதைக் காட்டுகிறது. “Increase font size” என்று சொல்லுங்கள்.",
    conflictGoal: "எழுத்து அளவைப் பெரிதாக்க “Increase font size” என்று சொல்லுங்கள்.",
    appDrawer: "ஒளிரும் Settings ஐகானைத் தட்டவும்.",
    appDetourMsg: (app) =>
      `நீங்கள் ${app}-ஐத் திறந்துள்ளீர்கள். திரும்ப Back-ஐத் தட்டவும்.`,
    settings: "Display & touch-ஐத் தட்டவும்.",
    settingsDetourMsg: (row) =>
      `நீங்கள் ${row}-இல் உள்ளீர்கள். Settings-க்குத் திரும்ப Back-ஐத் தட்டவும்.`,
    display: "Display size and text-ஐத் தட்டவும்.",
    displayDetourMsg: (row) =>
      `நீங்கள் ${row}-இல் உள்ளீர்கள். திரும்ப Back-ஐத் தட்டவும்.`,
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
    samplePreview: "குடும்பத்தினர் அனுப்பும் செய்தி இப்படித் தெரியும்.",
  },
};

export function SarthiPhoneApp() {
  const [lang, setLang] = useState<Lang>("en-IN");
  const [slow, setSlow] = useState(false);
  const [screen, setScreen] = useState<PhoneScreen>("sarthi_home");
  const [detourName, setDetourName] = useState("");
  const [caption, setCaption] = useState(COPY["en-IN"].tryOutSub);
  const [goalInput, setGoalInput] = useState("");
  const [showTypeFallback, setShowTypeFallback] = useState(false);
  const [activeGoal, setActiveGoal] = useState("");
  const [fontIdx, setFontIdx] = useState(1);
  const [baselineIdx, setBaselineIdx] = useState(1);

  const [micActive, setMicActive] = useState(false);
  const [voicePhase, setVoicePhase] = useState<
    "idle" | "tts" | "listening" | "hearing" | "transcribing"
  >("idle");
  const [micLevel, setMicLevel] = useState(0);
  const [audioNote, setAudioNote] = useState("");
  const [transcript, setTranscript] = useState("");
  const [matrixNote, setMatrixNote] = useState("");

  const micRef = useRef<AlwaysOnMic | null>(null);
  const playback = useRef<HTMLAudioElement | null>(null);
  const speechAbort = useRef<AbortController | null>(null);
  const transcribeAbort = useRef<AbortController | null>(null);
  const resumeTimer = useRef<number | null>(null);
  const ttsWatchdog = useRef<number | null>(null);
  const ttsCache = useRef<Map<string, Blob>>(new Map());

  const screenRef = useRef<PhoneScreen>("sarthi_home");
  const langRef = useRef<Lang>("en-IN");
  const slowRef = useRef(false);
  const fontIdxRef = useRef(1);
  const baselineIdxRef = useRef(1);
  const captionRef = useRef(COPY["en-IN"].tryOutSub);

  screenRef.current = screen;
  langRef.current = lang;
  slowRef.current = slow;
  fontIdxRef.current = fontIdx;
  baselineIdxRef.current = baselineIdx;
  captionRef.current = caption;

  const c = COPY[lang];
  const atMax = fontIdx >= FONT_SIZES.length - 1;

  function clearResumeTimer() {
    if (resumeTimer.current !== null) {
      window.clearTimeout(resumeTimer.current);
      resumeTimer.current = null;
    }
    if (ttsWatchdog.current !== null) {
      window.clearTimeout(ttsWatchdog.current);
      ttsWatchdog.current = null;
    }
  }

  function stopAudio() {
    clearResumeTimer();
    speechAbort.current?.abort();
    speechAbort.current = null;
    if (playback.current) {
      playback.current.pause();
      URL.revokeObjectURL(playback.current.src);
      playback.current = null;
    }
  }

  function teardownAlwaysOnMic() {
    clearResumeTimer();
    transcribeAbort.current?.abort();
    transcribeAbort.current = null;
    micRef.current?.stop();
    micRef.current = null;
    setMicActive(false);
    setMicLevel(0);
    setVoicePhase("idle");
  }

  useEffect(() => {
    return () => {
      stopAudio();
      teardownAlwaysOnMic();
    };
  }, []);

  async function ensureAlwaysOnMic() {
    if (micRef.current) return;
    const mic = new AlwaysOnMic();
    micRef.current = mic;
    try {
      await mic.start({
        onLevel: (lvl) => setMicLevel(lvl),
        onSpeechState: (speaking) => {
          if (micRef.current !== mic) return;
          setVoicePhase(speaking ? "hearing" : "listening");
        },
        onUtterance: (pcm) => {
          if (micRef.current !== mic) return;
          void handleSpokenPcm(pcm);
        },
      });
      if (micRef.current === mic) {
        setMicActive(true);
      }
    } catch (err) {
      if (micRef.current === mic) {
        micRef.current = null;
        setMicActive(false);
        setAudioNote(
          err instanceof Error && err.message.includes("HTTPS")
            ? "Microphone requires localhost or HTTPS in this browser."
            : "Allow microphone permission in browser for always-on voice, or use secondary typing below.",
        );
      }
    }
  }

  async function handleSpokenPcm(pcm: ArrayBuffer) {
    transcribeAbort.current?.abort();
    const ctrl = new AbortController();
    transcribeAbort.current = ctrl;
    setVoicePhase("transcribing");

    try {
      const res = await fetch(`/v1/voice/transcribe?language=${langRef.current}`, {
        method: "POST",
        headers: { "Content-Type": "application/octet-stream" },
        body: pcm,
        signal: ctrl.signal,
      });
      if (!res.ok) {
        if (res.status === 422) {
          setVoicePhase(micRef.current ? "listening" : "idle");
          if (screenRef.current === "comfort" || screenRef.current === "ask_goal") {
            setMatrixNote("Didn’t catch clear words — please speak clearly again");
          }
          return;
        }
        throw new Error(`Speech service (${res.status})`);
      }
      const data = await res.json();
      if (ctrl.signal.aborted) return;
      const recognized = String(data.text || "").trim();
      if (!recognized) {
        setVoicePhase(micRef.current ? "listening" : "idle");
        return;
      }

      setTranscript(recognized);
      setAudioNote("");
      setVoicePhase(micRef.current ? "listening" : "idle");

      const curScreen = screenRef.current;
      const curCopy = COPY[langRef.current];

      if (curScreen === "ask_goal") {
        processGoalText(recognized);
      } else if (curScreen === "comfort") {
        const { answer, viaSimilarity, matchedTerm } = matchComfortAnswer(recognized);
        if (answer === "FINISH") {
          setMatrixNote(
            viaSimilarity
              ? `VoiceSimilarityMatrix rescued “${matchedTerm ?? recognized}” → FINISH`
              : "Confirmed FINISH",
          );
          go("done", curCopy.done);
        } else if (answer === "CONTINUE") {
          setMatrixNote(
            viaSimilarity
              ? `VoiceSimilarityMatrix rescued “${matchedTerm ?? recognized}” → CONTINUE`
              : "Confirmed CONTINUE",
          );
          keepGuidingLarger();
        } else {
          // Check live command (Repeat/Slower/Stop/Back), otherwise keep listening without looping TTS!
          const cmd = matchLiveCommand(recognized);
          if (cmd) {
            handleLiveCommand(cmd);
          } else {
            setMatrixNote(`Heard “${recognized}” — say Yes/हाँ to finish or No/नहीं to enlarge`);
          }
        }
      } else if (curScreen !== "sarthi_home" && curScreen !== "done") {
        const cmd = matchLiveCommand(recognized);
        if (cmd) {
          handleLiveCommand(cmd);
        } else {
          setMatrixNote(`Heard “${recognized}” (waiting for tap or Repeat / Slower / Back / Stop)`);
        }
      }
    } catch (err) {
      if (!ctrl.signal.aborted) {
        setVoicePhase(micRef.current ? "listening" : "idle");
        setAudioNote(err instanceof Error ? err.message : "Transcription failed");
      }
    }
  }

  async function fetchTtsBlob(
    text: string,
    l: Lang,
    isSlow: boolean,
    signal?: AbortSignal,
  ): Promise<Blob> {
    const key = `${l}|${isSlow ? 1 : 0}|${text}`;
    const cached = ttsCache.current.get(key);
    if (cached) return cached;
    const res = await fetch("/v1/voice/speak", {
      method: "POST",
      signal,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ text, language: l, slow: isSlow }),
    });
    if (!res.ok) throw new Error();
    const blob = await res.blob();
    if (ttsCache.current.size > 40) ttsCache.current.clear();
    ttsCache.current.set(key, blob);
    return blob;
  }

  async function prefetchWalkthroughTts(l: Lang, isSlow: boolean) {
    const set = COPY[l];
    const items = [
      set.askPrompt,
      set.appDrawer,
      set.settings,
      set.display,
      set.fontSize,
      set.comfort,
      set.done,
    ];
    // Prefetch sequentially so Edge-TTS is never hit by a parallel burst that triggers fallback
    for (const msg of items) {
      if (langRef.current !== l) break;
      try {
        await fetchTtsBlob(msg, l, isSlow);
      } catch {
        // ignore prefetch errors
      }
    }
  }

  async function speakMessage(
    message: string,
    targetScreen: PhoneScreen,
    overrideSlow = slowRef.current,
  ) {
    stopAudio();
    setAudioNote("");
    micRef.current?.setPaused(true);
    setVoicePhase("tts");

    const ctrl = new AbortController();
    speechAbort.current = ctrl;
    let resumed = false;

    const resumeListening = () => {
      if (resumed || ctrl.signal.aborted) return;
      resumed = true;
      clearResumeTimer();
      resumeTimer.current = window.setTimeout(() => {
        if (ctrl.signal.aborted) return;
        const shouldListen =
          screenRef.current !== "sarthi_home" && screenRef.current !== "done";
        if (shouldListen && micRef.current) {
          micRef.current.setPaused(false);
          setVoicePhase("listening");
        } else {
          setVoicePhase("idle");
        }
      }, 180);
    };

    // Safety watchdog: never leave mic paused in "tts" state even if audio playback stalls
    ttsWatchdog.current = window.setTimeout(() => {
      if (!ctrl.signal.aborted && targetScreen !== "done") {
        resumeListening();
      }
    }, 6500);

    try {
      const blob = await fetchTtsBlob(
        message,
        langRef.current,
        overrideSlow,
        ctrl.signal,
      );
      if (ctrl.signal.aborted) return;

      const audio = new Audio(URL.createObjectURL(blob));
      playback.current = audio;
      audio.onloadedmetadata = () => {
        if (Number.isFinite(audio.duration) && audio.duration > 0) {
          if (ttsWatchdog.current !== null) window.clearTimeout(ttsWatchdog.current);
          ttsWatchdog.current = window.setTimeout(() => {
            if (!ctrl.signal.aborted) resumeListening();
          }, Math.ceil(audio.duration * 1000) + 450);
        }
      };
      audio.onended = () => {
        if (playback.current === audio) {
          URL.revokeObjectURL(audio.src);
          playback.current = null;
        }
        resumeListening();
      };
      audio.onerror = () => resumeListening();
      await audio.play();
    } catch {
      if (!ctrl.signal.aborted) {
        if (targetScreen !== "done") resumeListening();
      }
    }
  }

  function go(next: PhoneScreen, msg: string, detour = "") {
    screenRef.current = next;
    setScreen(next);
    setDetourName(detour);
    setCaption(msg);
    micRef.current?.setSilenceCutoffMs(next === "ask_goal" ? 1050 : 650);
    if (next === "done" || next === "sarthi_home") {
      micRef.current?.setPaused(true);
    }
    void speakMessage(msg, next, slowRef.current);
  }

  function resetHome(nextLang = lang) {
    stopAudio();
    teardownAlwaysOnMic();
    langRef.current = nextLang;
    screenRef.current = "sarthi_home";
    setLang(nextLang);
    setScreen("sarthi_home");
    setDetourName("");
    setCaption(COPY[nextLang].tryOutSub);
    setTranscript("");
    setMatrixNote("");
    setActiveGoal("");
    setShowTypeFallback(false);
    setAudioNote("");
  }

  async function startTryOut() {
    fontIdxRef.current = 1;
    baselineIdxRef.current = 1;
    setFontIdx(1);
    setBaselineIdx(1);
    setTranscript("");
    setMatrixNote("");
    setGoalInput("");
    setShowTypeFallback(false);
    // Start persistent always-on mic immediately inside the user click gesture!
    void prefetchWalkthroughTts(langRef.current, slowRef.current);
    await ensureAlwaysOnMic();
    go("ask_goal", COPY[langRef.current].askPrompt);
  }

  function processGoalText(rawText: string) {
    const clean = rawText.trim();
    const curCopy = COPY[langRef.current];
    if (!clean) return;
    setActiveGoal(clean);
    const result = matchFontSizeGoal(clean);
    if (result.matched) {
      setMatrixNote(
        result.reason === "similarity_matrix"
          ? `VoiceSimilarityMatrix rescued mis-hearing (${result.rescuedTerms?.join(" + ")})`
          : "Matched font-size goal directly",
      );
      go("app_drawer", curCopy.appDrawer);
    } else if (result.reason === "conflict") {
      setMatrixNote("Conflict guard rejected decrease/other request");
      setCaption(curCopy.conflictGoal);
      void speakMessage(curCopy.conflictGoal, "ask_goal", slowRef.current);
    } else {
      setMatrixNote("Say “increase font size” to start the font guide");
      setCaption(curCopy.unsupportedGoal);
      void speakMessage(curCopy.unsupportedGoal, "ask_goal", slowRef.current);
    }
  }

  function adjustFont(delta: number) {
    const curCopy = COPY[langRef.current];
    const next = Math.max(
      0,
      Math.min(FONT_SIZES.length - 1, fontIdxRef.current + delta),
    );
    fontIdxRef.current = next;
    setFontIdx(next);
    if (delta < 0) {
      go("font_size", curCopy.fontSmallerWarn);
    } else if (next <= baselineIdxRef.current) {
      go("font_size", curCopy.fontSize);
    } else {
      go("comfort", curCopy.comfort);
    }
  }

  function keepGuidingLarger() {
    const curCopy = COPY[langRef.current];
    if (fontIdxRef.current >= FONT_SIZES.length - 1) {
      go("done", curCopy.done);
      return;
    }
    baselineIdxRef.current = fontIdxRef.current;
    setBaselineIdx(fontIdxRef.current);
    go("font_size", curCopy.fontMore);
  }

  function handleLiveCommand(cmd: NonNullable<ReturnType<typeof matchLiveCommand>>) {
    const curCopy = COPY[langRef.current];
    const curScreen = screenRef.current;
    setMatrixNote(`VoiceSimilarityMatrix matched live command: ${cmd}`);
    if (cmd === "REPEAT") {
      void speakMessage(captionRef.current, curScreen, slowRef.current);
    } else if (cmd === "SLOWER") {
      slowRef.current = true;
      setSlow(true);
      void speakMessage(captionRef.current, curScreen, true);
    } else if (cmd === "STOP") {
      resetHome(langRef.current);
    } else if (cmd === "FONT_SHORTCUT") {
      go("font_size", curCopy.fontSize);
    } else if (cmd === "BACK") {
      if (curScreen === "app_detour") go("app_drawer", curCopy.appDrawer);
      else if (curScreen === "settings_detour" || curScreen === "display")
        go("settings", curCopy.settings);
      else if (curScreen === "display_detour" || curScreen === "font_size")
        go("display", curCopy.display);
      else if (curScreen === "settings") go("app_drawer", curCopy.appDrawer);
      else void speakMessage(captionRef.current, curScreen, slowRef.current);
    }
  }

  const showOverlayPill =
    screen !== "sarthi_home" && screen !== "ask_goal" && screen !== "done";

  const micStatusLabel =
    voicePhase === "tts"
      ? c.micSpeakingTts
      : voicePhase === "hearing"
        ? c.micSpeaking
        : voicePhase === "transcribing"
          ? c.micChecking
          : micActive
            ? c.micAlwaysOn
            : "Enable microphone to speak hands-free";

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
            <span
              className={
                micActive && voicePhase !== "tts"
                  ? "pill-badge mic-on"
                  : "pill-badge"
              }
            >
              {voicePhase === "hearing"
                ? "● HEARING YOU"
                : voicePhase === "transcribing"
                  ? "WHISPER THINKING…"
                  : voicePhase === "tts"
                    ? "SARTHI SPEAKING"
                    : micActive
                      ? "● ALWAYS-ON MIC"
                      : screen === "done"
                        ? "VERIFIED"
                        : "READY"}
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
            <button className="primary-btn" onClick={() => void startTryOut()}>
              {c.tryOutBtn} <span aria-hidden="true">→</span>
            </button>
          )}
          {screen !== "sarthi_home" && !micActive && screen !== "done" && (
            <button
              className="primary-btn compact"
              onClick={() => void ensureAlwaysOnMic()}
            >
              Allow Always-On Mic
            </button>
          )}
          {screen !== "sarthi_home" && (
            <button
              className="ghost-btn"
              onClick={() => void speakMessage(caption, screen, slow)}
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
            <b>Always-on Voice-First:</b> No tap-to-speak needed—the mic stays open automatically throughout the walkthrough.
          </span>
          <span>
            <b>Every control works:</b> Tap any wrong app or setting to see Sarthi catch it and guide you back!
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
                  {voicePhase === "hearing"
                    ? "● Hearing you"
                    : voicePhase === "transcribing"
                      ? "Thinking…"
                      : voicePhase === "tts"
                        ? "Speaking…"
                        : micActive
                          ? "● Mic always on"
                          : "Mic off"}
                </span>
              </div>
              <div className="pill-say">{caption}</div>
              <div className="pill-actions">
                <button
                  onClick={() => void speakMessage(caption, screen, false)}
                >
                  {c.repeatBtn}
                </button>
                <button
                  onClick={() => void speakMessage(caption, screen, true)}
                >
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
                    onClick={() => void startTryOut()}
                    aria-label={c.tryOutBtn}
                  >
                    <span className="orb-bars">
                      <i /><i /><i /><i /><i />
                    </span>
                  </button>
                  <h2>{c.tryOutTitle}</h2>
                  <p>{c.tryOutSub}</p>
                  <div className="sample-quote">“{c.sampleGoal}”</div>
                  <button
                    className="phone-cta"
                    onClick={() => void startTryOut()}
                  >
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
                    <span className="pill-label">SARTHI ALWAYS-ON VOICE</span>
                    <span className="listening-dot">
                      {micActive ? "● Live" : ""}
                    </span>
                  </div>
                  <h3>{c.askTitle}</h3>
                  <p>{c.askPrompt}</p>

                  <div
                    className={
                      voicePhase === "hearing"
                        ? "voice-live-banner hearing"
                        : "voice-live-banner"
                    }
                    aria-live="polite"
                  >
                    <span
                      className="orb-bars small"
                      style={{
                        transform: `scale(${1 + micLevel * 0.25})`,
                      }}
                    >
                      <i /><i /><i /><i /><i />
                    </span>
                    <span>{micStatusLabel}</span>
                  </div>

                  <div className="mic-meter" aria-hidden="true">
                    <div
                      className="mic-meter-fill"
                      style={{
                        width: `${Math.max(
                          voicePhase === "tts" ? 12 : 6,
                          Math.round(micLevel * 100),
                        )}%`,
                      }}
                    />
                  </div>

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
                    { name: "Contacts", icon: "👤", target: false },
                    { name: "Files", icon: "📁", target: false },
                    { name: "Messages", icon: "💬", target: false },
                    { name: "Phone", icon: "📞", target: false },
                    { name: "Photos", icon: "🖼️", target: false },
                    { name: "Clock", icon: "⏰", target: false },
                    { name: "Settings", icon: "⚙️", target: true },
                    { name: "YouTube", icon: "▶️", target: false },
                  ].map((app) => (
                    <button
                      key={app.name}
                      className={app.target ? "app-icon target-ring" : "app-icon"}
                      onClick={() => {
                        if (app.target) {
                          go("settings", c.settings);
                        } else {
                          go("app_detour", c.appDetourMsg(app.name), app.name);
                        }
                      }}
                    >
                      <span className="icon-box">{app.icon}</span>
                      <span>{app.name}</span>
                    </button>
                  ))}
                </div>
              </div>
            )}

            {screen === "app_detour" && (
              <div className="screen-detour">
                <div className="settings-top">
                  <button
                    className="back-chip target-ring"
                    onClick={() => go("app_drawer", c.appDrawer)}
                  >
                    ← {c.backBtn}
                  </button>
                  <span>{detourName}</span>
                </div>
                <div className="detour-body">
                  <div className="big-clock">
                    {detourName === "Clock" ? "09:41" : detourName}
                  </div>
                  <p>
                    Wrong app opened — tap the highlighted <b>Back</b> button (or say “Back”) to return to the App Drawer.
                  </p>
                </div>
              </div>
            )}

            {screen === "settings" && (
              <div className="screen-settings">
                <div className="settings-header">Settings</div>
                {[
                  { label: "Network & internet", sub: "Mobile, Wi-Fi, hotspot", target: false },
                  { label: "Connected devices", sub: "Bluetooth, pairing", target: false },
                  { label: "Apps", sub: "Assistant, recent apps", target: false },
                  { label: "Sound & vibration", sub: "Volume, haptics", target: false },
                  { label: "Display & touch", sub: "Dark theme, font size, touch", target: true },
                  { label: "Wallpaper & style", sub: "Colors, themed icons", target: false },
                ].map((row) => (
                  <button
                    key={row.label}
                    className={row.target ? "settings-row target-ring" : "settings-row"}
                    onClick={() => {
                      if (row.target) {
                        go("display", c.display);
                      } else {
                        go("settings_detour", c.settingsDetourMsg(row.label), row.label);
                      }
                    }}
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

            {screen === "settings_detour" && (
              <div className="screen-settings">
                <div className="settings-top">
                  <button
                    className="back-chip target-ring"
                    onClick={() => go("settings", c.settings)}
                  >
                    ← {c.backBtn}
                  </button>
                  <span>{detourName}</span>
                </div>
                <div className="detour-body">
                  <p>
                    Wrong submenu opened (<b>{detourName}</b>). Tap the highlighted <b>Back</b> button (or say “Back”) to return to Settings.
                  </p>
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
                <button
                  className="settings-row"
                  onClick={() =>
                    go(
                      "display_detour",
                      c.displayDetourMsg("Brightness level"),
                      "Brightness level",
                    )
                  }
                >
                  <div>
                    <strong>Brightness level</strong>
                    <small>62%</small>
                  </div>
                  <span>›</span>
                </button>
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
                <button
                  className="settings-row"
                  onClick={() =>
                    go(
                      "display_detour",
                      c.displayDetourMsg("Screen timeout"),
                      "Screen timeout",
                    )
                  }
                >
                  <div>
                    <strong>Screen timeout</strong>
                    <small>1 minute</small>
                  </div>
                  <span>›</span>
                </button>
                <button
                  className="settings-row"
                  onClick={() =>
                    go(
                      "display_detour",
                      c.displayDetourMsg("Dark theme"),
                      "Dark theme",
                    )
                  }
                >
                  <div>
                    <strong>Dark theme</strong>
                    <small>Off</small>
                  </div>
                  <span>›</span>
                </button>
              </div>
            )}

            {screen === "display_detour" && (
              <div className="screen-settings">
                <div className="settings-top">
                  <button
                    className="back-chip target-ring"
                    onClick={() => go("display", c.display)}
                  >
                    ← {c.backBtn}
                  </button>
                  <span>{detourName}</span>
                </div>
                <div className="detour-body">
                  <p>
                    Wrong setting opened (<b>{detourName}</b>). Tap the highlighted <b>Back</b> button (or say “Back”) to return to Display &amp; touch.
                  </p>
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
                      disabled={fontIdx === 0}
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
                      disabled={atMax}
                      onClick={() => adjustFont(1)}
                    >
                      +
                    </button>
                  </div>
                </div>

                {screen === "comfort" && (
                  <div className="comfort-box">
                    <div
                      className={
                        voicePhase === "hearing"
                          ? "voice-live-banner compact hearing"
                          : "voice-live-banner compact"
                      }
                      onClick={() => {
                        if (voicePhase === "tts" && micRef.current) {
                          stopAudio();
                          micRef.current.setPaused(false);
                          setVoicePhase("listening");
                        }
                      }}
                      title={voicePhase === "tts" ? "Tap to interrupt audio and speak now" : undefined}
                    >
                      <span>{micStatusLabel}</span>
                    </div>
                    <div className="comfort-btns">
                      <button
                        className="secondary-btn"
                        onClick={() => go("done", c.done)}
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
                <button
                  className="phone-cta"
                  onClick={() => void startTryOut()}
                >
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
