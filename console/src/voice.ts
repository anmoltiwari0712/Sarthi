/**
 * Browser microphone capture producing mono 16 kHz PCM16 audio for /v1/voice/transcribe.
 * Handles arbitrary hardware AudioContext sample rates by resampling to 16 kHz,
 * mutes destination output to avoid feedback, and supports hands-free auto-stop.
 */
export class VoiceTurn {
  private stream?: MediaStream;
  private context?: AudioContext;
  private node?: ScriptProcessorNode;
  private muteGain?: GainNode;
  private chunks: Float32Array[] = [];
  private totalSamples = 0;
  private timer?: number;
  private closed = false;
  private sourceSampleRate = 16000;
  public hasSpoken = false;

  async start(
    onTimeout: () => void,
    onLevel?: (level: number) => void,
    onSpeechDone?: () => void,
    maxMs = 15000,
  ) {
    if (!navigator.mediaDevices?.getUserMedia) {
      throw new Error("Microphone API requires localhost or HTTPS.");
    }
    const stream = await navigator.mediaDevices.getUserMedia({
      audio: {
        channelCount: 1,
        echoCancellation: true,
        noiseSuppression: true,
        autoGainControl: true,
      },
    });
    if (this.closed) {
      stream.getTracks().forEach((t) => t.stop());
      return;
    }
    this.stream = stream;

    let context: AudioContext;
    try {
      context = new AudioContext({ sampleRate: 16000 });
    } catch {
      context = new AudioContext();
    }
    this.context = context;
    await context.resume();
    if (this.closed) return;

    this.sourceSampleRate = context.sampleRate || 16000;
    const maxSourceSamples = Math.round((this.sourceSampleRate * maxMs) / 1000);
    const input = context.createMediaStreamSource(stream);
    const node = context.createScriptProcessor(2048, 1, 1);
    const muteGain = context.createGain();
    muteGain.gain.value = 0;

    let silentSince = 0;

    node.onaudioprocess = (event) => {
      if (this.closed) return;
      const raw = event.inputBuffer.getChannelData(0);
      const copy = new Float32Array(raw.length);
      copy.set(raw);

      let peak = 0;
      let sumSq = 0;
      for (let i = 0; i < copy.length; i++) {
        const v = Math.abs(copy[i]);
        if (v > peak) peak = v;
        sumSq += copy[i] * copy[i];
      }
      const rms = Math.sqrt(sumSq / Math.max(1, copy.length));
      if (onLevel) onLevel(Math.min(1, peak * 3.2));

      this.chunks.push(copy);
      this.totalSamples += copy.length;

      if (rms > 0.011 || peak > 0.038) {
        this.hasSpoken = true;
        silentSince = 0;
      } else if (this.hasSpoken && onSpeechDone) {
        silentSince += copy.length / this.sourceSampleRate;
        if (silentSince >= 1.05) {
          onSpeechDone();
          return;
        }
      }

      if (this.totalSamples >= maxSourceSamples) {
        onTimeout();
      }
    };

    input.connect(node);
    node.connect(muteGain);
    muteGain.connect(context.destination);

    this.node = node;
    this.muteGain = muteGain;
    this.timer = window.setTimeout(onTimeout, maxMs);
  }

  finish(): ArrayBuffer {
    const merged = new Float32Array(this.totalSamples);
    let offset = 0;
    for (const chunk of this.chunks) {
      merged.set(chunk, offset);
      offset += chunk.length;
    }
    const srcRate = this.sourceSampleRate;
    this.abort();

    const targetRate = 16000;
    let resampled: Float32Array;
    if (srcRate === targetRate || merged.length === 0) {
      resampled = merged;
    } else {
      const ratio = srcRate / targetRate;
      const outLen = Math.max(1, Math.floor(merged.length / ratio));
      resampled = new Float32Array(outLen);
      for (let i = 0; i < outLen; i++) {
        const srcPos = i * ratio;
        const idx0 = Math.floor(srcPos);
        const idx1 = Math.min(merged.length - 1, idx0 + 1);
        const frac = srcPos - idx0;
        resampled[i] = merged[idx0] * (1 - frac) + merged[idx1] * frac;
      }
    }

    const maxOut = Math.min(resampled.length, 320000);
    const pcm = new Int16Array(maxOut);
    for (let i = 0; i < maxOut; i++) {
      const clamped = Math.max(-1, Math.min(1, resampled[i]));
      pcm[i] = Math.round(clamped * 32767);
    }
    return pcm.buffer;
  }

  abort() {
    this.closed = true;
    clearTimeout(this.timer);
    this.stream?.getTracks().forEach((t) => t.stop());
    this.node?.disconnect();
    this.muteGain?.disconnect();
    if (this.context && this.context.state !== "closed") {
      void this.context.close().catch(() => {});
    }
    this.chunks = [];
    this.totalSamples = 0;
  }
}
