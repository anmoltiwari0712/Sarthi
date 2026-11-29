/**
 * Always-on continuous browser microphone stream with Voice Activity Detection (VAD).
 * Mirrors Android's SessionMicrophone + BrainVoice.Recording:
 * - Acquires one persistent mic stream for the entire guided session.
 * - Pauses capture cleanly while Sarthi TTS audio is playing so Sarthi never hears itself.
 * - Uses adaptive noise floor + pre-speech ring buffer, then slices utterances on ~850 ms silence,
 *   resamples from hardware sample rate to 16 kHz mono PCM16, and keeps listening continuously.
 */
export class AlwaysOnMic {
  private stream?: MediaStream;
  private context?: AudioContext;
  private node?: ScriptProcessorNode;
  private muteGain?: GainNode;
  private closed = false;
  private paused = false;
  private sourceSampleRate = 16000;

  private leadIn: Float32Array[] = [];
  private activeChunks: Float32Array[] = [];
  private activeSamples = 0;
  private isSpeaking = false;
  private voicedFrames = 0;
  private silentMs = 0;
  private noiseRms = 0.005;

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
    const maxLeadInFrames = Math.max(2, Math.round(280 / frameMs));
    const maxUtteranceSamples = Math.round(this.sourceSampleRate * 12);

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
      callbacks.onLevel(Math.min(1, peak * 3.2));

      const rmsThreshold = Math.max(0.011, this.noiseRms * 2.3);
      const peakThreshold = Math.max(0.04, this.noiseRms * 5.0);
      const isVoiceFrame = rms > rmsThreshold || peak > peakThreshold;

      if (!this.isSpeaking) {
        this.leadIn.push(copy);
        if (this.leadIn.length > maxLeadInFrames) this.leadIn.shift();

        if (isVoiceFrame) {
          this.voicedFrames++;
          if (this.voicedFrames >= 2) {
            this.isSpeaking = true;
            this.silentMs = 0;
            this.activeChunks = [...this.leadIn];
            this.activeSamples = this.activeChunks.reduce((acc, c) => acc + c.length, 0);
            this.leadIn = [];
            callbacks.onSpeechState(true);
          }
        } else {
          this.voicedFrames = 0;
          this.noiseRms = Math.min(0.035, Math.max(0.002, this.noiseRms * 0.94 + rms * 0.06));
        }
        return;
      }

      // Currently inside an utterance
      this.activeChunks.push(copy);
      this.activeSamples += copy.length;

      if (isVoiceFrame) {
        this.silentMs = 0;
      } else {
        this.silentMs += frameMs;
      }

      if (this.silentMs >= 850 || this.activeSamples >= maxUtteranceSamples) {
        const pcm = this.encodePcm16(this.activeChunks, this.activeSamples);
        this.resetUtterance();
        callbacks.onSpeechState(false);
        if (pcm.byteLength >= 3200) {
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
