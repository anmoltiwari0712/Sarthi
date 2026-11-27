/** Capture only the user's explicit microphone turn. The Brain accepts mono PCM16. */
export class VoiceTurn {
  private stream?: MediaStream;
  private context?: AudioContext;
  private node?: ScriptProcessorNode;
  private samples: Int16Array[] = [];
  private length = 0;
  private timer?: number;
  private closed = false;

  async start(onLimit: () => void) {
    const stream = await navigator.mediaDevices.getUserMedia({audio: {channelCount: 1}});
    if (this.closed) { stream.getTracks().forEach(track => track.stop()); return; }
    this.stream = stream;
    const context = new AudioContext({sampleRate: 16000});
    this.context = context;
    await context.resume();
    if (this.closed) return;
    const input = context.createMediaStreamSource(stream);
    const node = context.createScriptProcessor(2048, 1, 1);
    node.onaudioprocess = event => {
      const raw = event.inputBuffer.getChannelData(0);
      const block = Int16Array.from(raw.subarray(0, 320000 - this.length),
        value => Math.round(Math.max(-1, Math.min(1, value)) * 32767));
      this.samples.push(block); this.length += block.length;
      if (this.length >= 320000) onLimit();
    };
    input.connect(node); node.connect(context.destination);
    this.node = node; this.timer = window.setTimeout(onLimit, 20000);
  }
  finish() {
    const pcm = new Int16Array(this.length);
    let at = 0;
    for (const block of this.samples) { pcm.set(block, at); at += block.length; }
    this.abort();
    return pcm.buffer;
  }
  abort() {
    this.closed = true; clearTimeout(this.timer);
    this.stream?.getTracks().forEach(track => track.stop());
    this.node?.disconnect();
    if (this.context && this.context.state !== "closed") void this.context.close().catch(() => {});
    this.samples = [];
  }
}
