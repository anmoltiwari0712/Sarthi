/**
 * Direct TypeScript port of Android's VoiceSimilarityMatrix.kt, FontSizeGuide.matches,
 * and VoiceAnswer.comfortAnswer so the web app recovers Whisper mis-hearings identically.
 */

export type ComfortAnswer = "FINISH" | "CONTINUE";
export type LiveVoiceCommand = "REPEAT" | "SLOWER" | "BACK" | "STOP" | "FONT_SHORTCUT";

const LATIN_ACOUSTIC_GROUPS: ReadonlyArray<ReadonlySet<string>> = [
  new Set(["t", "d", "r"]),
  new Set(["p", "b", "f", "v", "w"]),
  new Set(["k", "c", "g", "q"]),
  new Set(["s", "z"]),
  new Set(["m", "n"]),
  new Set(["a", "e", "i", "o", "u", "y"]),
];

const DEVANAGARI_ACOUSTIC_GROUPS: ReadonlyArray<ReadonlySet<string>> = [
  new Set(["त", "थ", "द", "ध", "ट", "ठ", "ड", "ढ"]),
  new Set(["प", "फ", "ब", "भ", "व"]),
  new Set(["क", "ख", "ग", "घ"]),
  new Set(["च", "छ", "ज", "झ"]),
  new Set(["स", "श", "ष"]),
  new Set(["न", "ण", "म", "ं"]),
  new Set(["र", "ल", "व"]),
  new Set(["ि", "ी", "इ", "ई", "े", "ै"]),
  new Set(["ु", "ू", "उ", "ऊ", "ो", "ौ"]),
  new Set(["अ", "आ", "ा", "ॉ"]),
];

const LIGHT_MODIFIERS = new Set([
  "्", "ं", "ँ", "ा", "ि", "ी", "ु", "ू", "े", "ै", "ो", "ौ", "ॉ", "h",
  "a", "e", "i", "o", "u",
]);

export function normalizeForSimilarity(input: string): string {
  let s = input
    .toLowerCase()
    .replace(/[\p{P}|।]+/gu, " ")
    .replace(/\s+/g, " ")
    .trim();

  // Remove Devanagari nukta and fold nasalizations
  s = s
    .replace(/\u093C/g, "")
    .replace(/ँ/g, "ं")
    .replace(/क्ष/g, "कश")
    .replace(/([क-ह])(?:न्|म्|ण्)(?=[क-ह])/g, "$1ं");

  // Fold common Latin phonetic digraphs and repeated letters
  s = s
    .replace(/ph/g, "f")
    .replace(/sh/g, "s")
    .replace(/th/g, "t")
    .replace(/dh/g, "d")
    .replace(/bh/g, "b")
    .replace(/kh/g, "k")
    .replace(/gh/g, "g")
    .replace(/([a-z])\1+/g, "$1");

  return s.trim();
}

function substitutionCost(a: string, b: string): number {
  if (a === b) return 0;
  for (const group of DEVANAGARI_ACOUSTIC_GROUPS) {
    if (group.has(a) && group.has(b)) return 0.25;
  }
  for (const group of LATIN_ACOUSTIC_GROUPS) {
    if (group.has(a) && group.has(b)) return 0.25;
  }
  return 1.0;
}

export function weightedSimilarity(rawA: string, rawB: string): number {
  const a = Array.from(normalizeForSimilarity(rawA).replace(/\s+/g, ""));
  const b = Array.from(normalizeForSimilarity(rawB).replace(/\s+/g, ""));
  if (a.length === 0 || b.length === 0) return 0;
  if (a.join("") === b.join("")) return 1;

  const n = a.length;
  const m = b.length;
  let prev = new Array<number>(m + 1).fill(0);
  for (let j = 1; j <= m; j++) {
    prev[j] = prev[j - 1] + (LIGHT_MODIFIERS.has(b[j - 1]) ? 0.45 : 1.0);
  }
  for (let i = 1; i <= n; i++) {
    const curr = new Array<number>(m + 1).fill(0);
    const ca = a[i - 1];
    curr[0] = prev[0] + (LIGHT_MODIFIERS.has(ca) ? 0.45 : 1.0);
    for (let j = 1; j <= m; j++) {
      const cb = b[j - 1];
      const del = prev[j] + (LIGHT_MODIFIERS.has(ca) ? 0.45 : 1.0);
      const ins = curr[j - 1] + (LIGHT_MODIFIERS.has(cb) ? 0.45 : 1.0);
      const sub = prev[j - 1] + substitutionCost(ca, cb);
      curr[j] = Math.min(del, ins, sub);
    }
    prev = curr;
  }
  const dist = prev[m];
  const maxLen = Math.max(n, m);
  return Math.max(0, Math.min(1, 1 - dist / maxLen));
}

export function candidateSpans(raw: string, minChars = 3): string[] {
  const words = normalizeForSimilarity(raw)
    .split(" ")
    .filter((w) => w.length > 0);
  const out = new Set<string>();
  for (let i = 0; i < words.length; i++) {
    if (Array.from(words[i]).length >= minChars) out.add(words[i]);
    if (i + 1 < words.length) {
      const spaced = `${words[i]} ${words[i + 1]}`;
      const joined = `${words[i]}${words[i + 1]}`;
      if (Array.from(joined).length >= minChars) {
        out.add(spaced);
        out.add(joined);
      }
    }
  }
  if (words.length >= 2 && words.length <= 3) {
    const full = words.join("");
    if (Array.from(full).length >= minChars) out.add(full);
  }
  return Array.from(out);
}

export function containsSimilarWord(
  raw: string,
  targets: readonly string[],
  minThreshold = 0.78,
  minChars = 3,
): string | null {
  const spans = candidateSpans(raw, minChars);
  for (const span of spans) {
    for (const target of targets) {
      if (weightedSimilarity(span, target) >= minThreshold) {
        return target;
      }
    }
  }
  return null;
}

export function bestMatch<T extends string>(
  raw: string,
  matrix: Record<T, readonly string[]>,
  minThreshold = 0.75,
  minChars = 3,
  ambiguityMargin = 0.05,
): T | null {
  const spans = candidateSpans(raw, minChars);
  if (spans.length === 0) return null;

  const ranked = (Object.entries(matrix) as Array<[T, readonly string[]]>)
    .map(([key, synonyms]) => {
      let best = 0;
      for (const span of spans) {
        for (const syn of synonyms) {
          const normSyn = normalizeForSimilarity(syn);
          if (Array.from(normSyn.replace(/\s+/g, "")).length < minChars) continue;
          const score = weightedSimilarity(span, normSyn);
          if (score > best) best = score;
        }
      }
      return { key, score: best };
    })
    .sort((a, b) => b.score - a.score);

  const top = ranked[0];
  if (!top || top.score < minThreshold) return null;
  const second = ranked[1];
  if (second && top.score - second.score < ambiguityMargin) return null;
  return top.key;
}

// ---- Curated Prototype Word Matrices (mirrored from VoiceSimilarityMatrix.kt) ----

export const FONT_SUBJECTS = [
  "font", "font size", "fun size", "phone size", "phont", "text", "text size",
  "letters", "lettering", "writing", "words", "reading", "lettuce",
  "फ़ॉन्ट", "फॉन्ट", "फोंट", "फांट", "फाउंट", "फवंट", "फोंड", "फ़ॉन", "फंट", "फाँन", "फांन",
  "फ़ॉन्ट साइज", "फांट साइज", "फोंट साइज", "फाँन साईज", "फार्ट साईस", "फार्ट साइज",
  "फोन साइज", "फ़ोन साइज", "फोंन साईज", "फ़ॉन साइज", "टेएक्स ट साईज",
  "अक्षर", "अख्शर", "अक्शर", "अख्षर", "आख्षर", "अछर", "अच्छर",
  "लिखावट", "लिखावध", "लिखाई", "टेक्स्ट", "टेक्सट", "शब्द",
  "akshar", "likhawat", "likhai", "shabd", "எழுத்து",
];

export const FONT_INCREASES = [
  "increase", "increasing", "enlarge", "and large", "bigger", "larger", "zoom",
  "बढ़ाना", "बढ़ानी", "बढ़ाओ", "बड़ा", "बड़े", "बड़ी", "बड़ाना", "बदाना", "बदाओ",
  "बढाना", "बढाओ", "बड़वाओ", "ज़्यादा", "ज्यादा", "अधिक", "मोटा",
  "badhana", "badhao", "bada", "bade", "badi", "badao", "badana", "zyada", "jyada",
  "பெரிதாக்கு",
];

export const FONT_CONFLICTS = [
  "smaller", "decrease", "reduce", "shrink", "color", "colour", "volume", "brightness",
  "कम करना", "घटाना", "छोटा करना", "छोटे करने", "रंग", "कलर",
  "वॉल्यूम", "वाल्यूम", "वालिम", "आवाज", "आवाज़", "ब्राइटनेस", "चमक", "குறை",
];

export const COMFORT_MATRIX: Record<ComfortAnswer, readonly string[]> = {
  FINISH: [
    "yes", "yeah", "yep", "yass", "ok", "okay", "ok fine", "fine", "sure", "comfortable",
    "finish", "finished", "finnish", "yes finish", "yes finished", "yeah finish", "ye finish",
    "is finish", "just finish", "perfect", "done", "good", "better", "much better", "looks good",
    "hi", "he", "ho", "hey", "hay", "hm", "hmm", "ah", "uh", "huh",
    // Devanagari phonetic transcriptions of English confirmation words ("yes", "yeah", "ok", "done", "finish")
    "यस", "येस", "येज़", "येज", "येष", "यास", "या", "येह", "येप", "ओके", "ओ के", "डन",
    "फिनिश", "फ़िनिश", "फाइन", "फ़ाइन", "गुड", "कंफर्टेबल", "कम्फर्टेबल", "परफेक्ट",
    "हाँ", "हां", "हा", "ह", "हं", "हँ", "हूँ", "हूं", "हैं", "है", "हाय", "हाई", "ही", "हे", "हो",
    "आ", "आँ", "आं", "अहा", "आहा", "हाँ जी", "हां जी", "जी", "जी हाँ", "जी हां",
    "ठीक है", "टीक है", "तीक है", "तीके", "ठीक", "हाँ ठीक है", "अब ठीक है",
    "बढ़िया", "बढ़िया है", "आरामदायक", "हो गया", "अच्छा", "अच्छा है", "सही", "सही है",
    "बिलकुल", "बिल्कुल", "काफी है", "काफ़ी है", "चलता है", "चलेगा",
    "ha", "haa", "haaa", "haan", "han", "hun", "hoon", "hain", "hai", "haan ji", "haa ji", "haanji",
    "haaji", "hanji", "ji", "jee ha", "ji haan", "theek", "thik", "theek hai", "thik hai", "badhiya",
    "badiya", "accha", "achha", "sahi", "sahi hai", "bilkul", "chalega", "ho gaya", "ho gya", "hoge ha",
    "ஆமாம்", "ஆம்", "சரி", "ஆமா",
  ],
  CONTINUE: [
    "no", "nope", "na", "naa", "nah", "nahi", "nahin", "nhi", "mat", "continue",
    "larger", "bigger", "still small",
    "नो", "नोप", "नहीं", "नहि", "नही", "नइ", "नई", "ना", "नाही",
    "मत", "अभी नहीं", "जारी रखें", "और बड़ा", "और बढ़ा", "और बढ़ाओ", "थोड़ा और",
    "अभी छोटा", "छोटा है", "छोटा", "aur bada", "aar bada", "aur badha", "aur badhao",
    "thoda aur", "thona aur", "abhi nahi", "chota", "chhota", "chhota hai", "இல்லை", "தொடரவும்",
  ],
};

export const LIVE_COMMAND_MATRIX: Record<LiveVoiceCommand, readonly string[]> = {
  REPEAT: [
    "repeat", "again", "say again", "say that again", "pardon",
    "दोहराएं", "दोहराओ", "do harai", "फिर से", "फिर से बताओ", "phirse", "phrise",
    "दोबारा", "दुबारा", "dobara", "dubara", "phir se", "மீண்டும்",
  ],
  SLOWER: [
    "slower", "slow", "slor", "slora", "slow down",
    "धीरे", "धीमे", "आराम से", "आहिस्ता", "dhire", "dhi re", "dheere", "dheeme", "மெதுவாக",
  ],
  BACK: [
    "back", "go back", "previous", "पीछे", "पीछे जाओ", "पीछे चलो",
    "वापस", "वापस जाओ", "लौटो", "piche", "wapas", "vapas", "பின்செல்",
  ],
  STOP: [
    "stop", "cancel", "close", "रोकें", "रोको", "रोक दो", "रुक जाओ",
    "बंद करो", "बस करो", "खत्म करो", "roko", "ruko", "band karo", "rok do", "நிறுத்து",
  ],
  FONT_SHORTCUT: [
    "text settings", "font settings", "टेक्स्ट सेटिंग्स", "फ़ॉन्ट सेटिंग्स", "फॉन्ट सेटिंग्स", "सीधे खोलो",
  ],
};

const FONT_SUBJECT_RE =
  /\b(font|text|letters|lettering|writing|akshar|likhawat|likhai|shabd)\b|फ़ॉन्ट|फॉन्ट|फोंट|फांट|फाउंट|फवंट|फोंड|फ़ॉन|(?:फ़ोन|फोन|फोंन)\s*(?:साइज|साईज|साईज़|size)|अक्षर|अख्शर|अक्शर|लिखावट|लिखावध|लिखाई|टेक्स्ट|टेक्सट|शब्द|எழுத்த/i;
const FONT_INCREASE_RE =
  /\b(increase|increasing|enlarge|bigger|larger|bada|bade|badi|badha|badhana|badhao|zyada|jyada)\b|बड़ा|बड़े|बड़ी|बड़ाना|बढ़ा|बढ़ाओ|बड़ाओ|बडा|बडे|बडी|बदाना|बढ़ा|ज्यादा|ज़्यादा|अधिक|பெரி/i;
const FONT_CONFLICT_RE =
  /\b(not|don't|never|smaller|decrease|reduce|color|colour|chhota|chota|kam)\b|नहीं|मत|कम कर|घटा|छोटा कर|छोटे कर|छोटी कर|रंग|कलर|குறை/i;

export type FontMatchResult = {
  matched: boolean;
  reason: "exact" | "similarity_matrix" | "conflict" | "no_match";
  rescuedTerms?: string[];
};

export function matchFontSizeGoal(goal: string): FontMatchResult {
  const clean = goal.trim();
  if (!clean) return { matched: false, reason: "no_match" };
  if (FONT_CONFLICT_RE.test(clean)) return { matched: false, reason: "conflict" };
  if (FONT_SUBJECT_RE.test(clean) && FONT_INCREASE_RE.test(clean)) {
    return { matched: true, reason: "exact" };
  }
  const conflictWord = containsSimilarWord(clean, FONT_CONFLICTS, 0.83, 3);
  if (conflictWord) {
    return { matched: false, reason: "conflict" };
  }
  const subjectHit = containsSimilarWord(clean, FONT_SUBJECTS, 0.68, 3);
  const increaseHit = containsSimilarWord(clean, FONT_INCREASES, 0.75, 3);
  if (subjectHit && increaseHit) {
    return {
      matched: true,
      reason: "similarity_matrix",
      rescuedTerms: [subjectHit, increaseHit],
    };
  }
  return { matched: false, reason: "no_match" };
}

export function matchComfortAnswer(reply: string): {
  answer: ComfortAnswer | null;
  viaSimilarity: boolean;
  matchedTerm?: string;
} {
  const words = reply
    .toLowerCase()
    .replace(/[\p{P}|।]+/gu, " ")
    .trim()
    .replace(/\s+/g, " ");
  if (!words) return { answer: null, viaSimilarity: false };

  const tokens = words.split(" ").filter(Boolean);
  const deduped = Array.from(new Set(tokens)).join(" ");

  if (COMFORT_MATRIX.FINISH.includes(words) || COMFORT_MATRIX.FINISH.includes(deduped)) {
    return { answer: "FINISH", viaSimilarity: false };
  }
  if (COMFORT_MATRIX.CONTINUE.includes(words) || COMFORT_MATRIX.CONTINUE.includes(deduped)) {
    return { answer: "CONTINUE", viaSimilarity: false };
  }

  const hasContinueCue =
    /\b(no|not|dont|don't|never|still small|too small|smaller|bigger|larger|more|keep|continue|nahi|nahin|nhi|chota|chhota|aur)\b|नहीं|अभी छोटा|और बड़ा|थोड़ा और|छोटा|जारी/.test(
      words,
    );
  const hasExplicitFinish =
    /\b(yes|yeah|yep|yass|finish|finished|finnish|done|comfortable|ok|okay|ha|haa|haan|hi|theek|thik|badhiya|sahi|ji)\b|हाँ|हां|हा|जी|ठीक|टीक|तीक|बढ़िया|हो गया|सही|ओके|ஆமாம்|ஆம்|சரி/.test(
      words,
    );
  const compoundHindiFinish =
    /^(हाँ|हां|हा|जी|jee|haan|haa|ha|hi|ठीक|theek|thik)\s+(हाँ|ha|haan|ठीक|टीक|तीक|बढ़िया|सही|अच्छा|आरामदायक|हो गया|theek|thik|hai|ap|ab|padh|ji|sahi|badhiya)/.test(
      words,
    );

  if (!hasContinueCue && (hasExplicitFinish || compoundHindiFinish)) {
    return { answer: "FINISH", viaSimilarity: false };
  }
  if (/^(नहीं|नहि|ना|nahi|na)?\s*(और\s*बड़ा|और\s*बढ़ा|थोड़ा\s*और|अभी\s*(भी\s*)?छोटा|aur\s*bada)/.test(words)) {
    return { answer: "CONTINUE", viaSimilarity: false };
  }
  if (hasContinueCue) {
    return { answer: "CONTINUE", viaSimilarity: false };
  }

  // Fallback to VoiceSimilarityMatrix across short phrases & individual tokens
  const minLen = Array.from(deduped.replace(/\s+/g, "")).length <= 2 ? 1 : 2;
  const simMatch = bestMatch(deduped, COMFORT_MATRIX, 0.72, minLen, 0.04);
  if (simMatch) {
    return { answer: simMatch, viaSimilarity: true, matchedTerm: deduped };
  }
  return { answer: null, viaSimilarity: false };
}

export function matchLiveCommand(reply: string): LiveVoiceCommand | null {
  return bestMatch(reply, LIVE_COMMAND_MATRIX, 0.76, 3, 0.05);
}
