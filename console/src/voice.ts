/** Capture mono 16 kHz PCM16 audio for the Brain's /v1/voice/transcribe endpoint. */
export class VoiceTurn {
  private stream?: MediaStream;
  private context?: AudioContext;
  private node?: ScriptProcessorNode;
  private samples: Int16Array[] = [];
  private length = 0;
  private timer?: number;
  private closed = false;

  async start(onLimit: () => void, onLevel?: (level: number) => void) {
    const stream = await navigator.mediaDevices.getUserMedia({
      audio: { channelCount: 1, echoCancellation: true, noiseSuppression: true },
    });
    if (this.closed) {
      stream.getTracks().forEach((track) => track.stop());
      return;
    }
    this.stream = stream;
    const context = new AudioContext({ sampleRate: 16000 });
    this.context = context;
    await context.resume();
    if (this.closed) return;

    const input = context.createMediaStreamSource(stream);
    const node = context.createScriptProcessor(2048, 1, 1);
    node.onaudioprocess = (event) => {
      const raw = event.inputBuffer.getChannelData(0);
      const remaining = 320000 - this.length;
      if (remaining <= 0) return;

      let peak = 0;
      const slice = raw.subarray(0, remaining);
      const block = new Int16Array(slice.length);
      for (let i = 0; i < slice.length; i++) {
        const clamped = Math.max(-1, Math.min(1, slice[i]));
        const abs = Math.abs(clamped);
        if (abs > peak) peak = abs;
        block[i] = Math.round(clamped * 32767);
      }
      if (onLevel) onLevel(Math.min(1, peak * 2.2));
      this.samples.push(block);
      this.length += block.length;
      if (this.length >= 320000) onLimit();
    };
    input.connect(node);
    node.connect(context.destination);
    this.node = node;
    this.timer = window.setTimeout(onLimit, 15000);
  }

  finish(): ArrayBuffer {
    const pcm = new Int16Array(this.length);
    let offset = 0;
    for (const block of this.samples) {
      pcm.set(block, offset);
      offset += block.length;
    }
    this.abort();
    return pcm.buffer;
  }

  abort() {
    this.closed = true;
    clearTimeout(this.timer);
    this.stream?.getTracks().forEach((track) => track.stop());
    this.node?.disconnect();
    if (this.context && this.context.state !== "closed") {
      void this.context.close().catch(() => {});
    }
    this.samples = [];
  }
}
