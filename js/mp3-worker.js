// Encodes sound to MP3 on a background thread, so the page stays responsive.
// A classic worker (not a module), because the encoder is a plain script.
//
// Messages in, each answered with one message out:
//   { type: "start", sampleRate, kbps }      → {}
//   { type: "samples", samples }             → {}        samples: Float32Array, one channel, -1..1
//   { type: "finish" }                       → { parts } parts: the MP3 file's bytes, in order
// A failure is answered with { error }.

importScripts("../vendor/lamejs/lame.min.js");

const CHANNELS = 1;
const INT16_MAX = 32767;

let encoder = null;
let parts = [];

self.onmessage = ({ data }) => {
  try {
    const reply = handle(data);
    self.postMessage(reply, (reply.parts ?? []).map((part) => part.buffer));
  } catch (error) {
    self.postMessage({ error: String(error?.message ?? error) });
  }
};

function handle(message) {
  if (message.type === "start") {
    encoder = new lamejs.Mp3Encoder(CHANNELS, message.sampleRate, message.kbps);
    parts = [];
    return {};
  }
  if (message.type === "samples") {
    keep(encoder.encodeBuffer(toInt16(message.samples)));
    return {};
  }
  keep(encoder.flush());
  const done = parts;
  parts = [];
  return { parts: done };
}

function keep(bytes) {
  if (bytes.length > 0) parts.push(bytes);
}

/** The encoder takes whole numbers; anything louder than full scale is clipped. */
function toInt16(samples) {
  const pcm = new Int16Array(samples.length);
  for (let i = 0; i < samples.length; i++) pcm[i] = Math.max(-1, Math.min(1, samples[i])) * INT16_MAX;
  return pcm;
}
