/**
 * Always-on continuous browser microphone stream with Voice Activity Detection (VAD).
 * - Acquires one persistent mic stream for the entire guided session.
 * - Uses adaptive noise floor + 380 ms pre-speech leadIn, plus minimum peak gating so clicks don't fire 422s.
 * - Uses longer trailing silence (~1050 ms) on full-sentence screens ("ask_goal") and shorter (~650 ms) on Yes/No screens.
 */
export class AlwaysOnMic {
  private stream?: MediaStream;
  private context?: AudioContext;
  private node?: ScriptProcessorNode;
  private muteGain?: GainNode;
  private closed = false;
  private paused = false;
  private sourceSampleRate = 16000;
  private silenceCutoffMs = 1050;

  private leadIn: Float32Array[] = [];
  private activeChunks: Float32Array[] = [];
  private activeSamples = 0;
  private activeMaxPeak = 0;
  private isSpeaking = false;
  private voicedFrames = 0;
  private silentMs = 0;
  private noiseRms = 0.005;

  setSilenceCutoffMs(ms: number) {
    this.silenceCutoffMs = ms;
  }

  async start(callbacks: {
    onUtterance: (pcm16Buffer: ArrayBuffer) => void;
    onLevel: (level: number) => void;
    onSpeechState: (speaking: boolean) => void;
  }) {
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
    const frameMs = (2048 / this.sourceSampleRate) * 1000;
    const maxLeadInFrames = Math.max(2, Math.round(380 / frameMs));
    const maxUtteranceSamples = Math.round(this.sourceSampleRate * 14);

    const input = context.createMediaStreamSource(stream);
    const node = context.createScriptProcessor(2048, 1, 1);
    const muteGain = context.createGain();
    muteGain.gain.value = 0;

    node.onaudioprocess = (event) => {
      if (this.closed || this.paused) {
        callbacks.onLevel(0);
        return;
      }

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
      callbacks.onLevel(Math.min(1, peak * 3.5));

      const rmsThreshold = Math.max(0.01, this.noiseRms * 2.2);
      const peakThreshold = Math.max(0.035, this.noiseRms * 4.5);
      const isVoiceFrame = rms > rmsThreshold || peak > peakThreshold;

      if (!this.isSpeaking) {
        this.leadIn.push(copy);
        if (this.leadIn.length > maxLeadInFrames) this.leadIn.shift();

        if (isVoiceFrame) {
          this.voicedFrames++;
          if (this.voicedFrames >= 2 || rms > rmsThreshold * 2.2) {
            this.isSpeaking = true;
            this.silentMs = 0;
            this.activeChunks = [...this.leadIn];
            this.activeSamples = this.activeChunks.reduce((acc, c) => acc + c.length, 0);
            this.activeMaxPeak = peak;
            this.leadIn = [];
            callbacks.onSpeechState(true);
          }
        } else {
          this.voicedFrames = 0;
          this.noiseRms = Math.min(0.025, Math.max(0.002, this.noiseRms * 0.94 + rms * 0.06));
        }
        return;
      }

      this.activeChunks.push(copy);
      this.activeSamples += copy.length;
      if (peak > this.activeMaxPeak) this.activeMaxPeak = peak;

      if (isVoiceFrame) {
        this.silentMs = 0;
      } else {
        this.silentMs += frameMs;
      }

      if (this.silentMs >= this.silenceCutoffMs || this.activeSamples >= maxUtteranceSamples) {
        const maxPeak = this.activeMaxPeak;
        const pcm = this.encodePcm16(this.activeChunks, this.activeSamples);
        this.resetUtterance();
        callbacks.onSpeechState(false);
        // Drop quiet ambient clicks (< ~1100 Int16) before calling Whisper
        if (maxPeak >= 0.035 && pcm.byteLength >= 4800) {
          callbacks.onUtterance(pcm);
        }
      }
    };

    input.connect(node);
    node.connect(muteGain);
    muteGain.connect(context.destination);

    this.node = node;
    this.muteGain = muteGain;
  }

  setPaused(paused: boolean) {
    if (this.paused === paused) return;
    this.paused = paused;
    this.resetUtterance();
  }

  private resetUtterance() {
    this.isSpeaking = false;
    this.voicedFrames = 0;
    this.silentMs = 0;
    this.activeMaxPeak = 0;
    this.activeChunks = [];
    this.activeSamples = 0;
    this.leadIn = [];
  }

  private encodePcm16(chunks: Float32Array[], totalSamples: number): ArrayBuffer {
    const merged = new Float32Array(totalSamples);
    let offset = 0;
    for (const chunk of chunks) {
      merged.set(chunk, offset);
      offset += chunk.length;
    }

    const targetRate = 16000;
    let resampled: Float32Array;
    if (this.sourceSampleRate === targetRate || merged.length === 0) {
      resampled = merged;
    } else {
      const ratio = this.sourceSampleRate / targetRate;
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

  stop() {
    this.closed = true;
    this.resetUtterance();
    this.stream?.getTracks().forEach((t) => t.stop());
    this.node?.disconnect();
    this.muteGain?.disconnect();
    if (this.context && this.context.state !== "closed") {
      void this.context.close().catch(() => {});
    }
  }
}
