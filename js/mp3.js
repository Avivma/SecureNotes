// Turns a recording into an MP3 file, inside this tab: the browser decodes the
// sound (the phone records AAC in an .m4a file), and LAME encodes it again on a
// background thread (mp3-worker.js). Nothing is sent anywhere.

/** The phone records one channel at this rate; the MP3 keeps both. */
const SAMPLE_RATE = 44_100;
/** Enough for speech re-encoded from the phone's 64 kbps AAC. */
const KBPS = 96;
/** Sound handed to the encoder at a time; also how often progress is reported. */
const CHUNK_SAMPLES = SAMPLE_RATE * 5;

/** The sound in a format the browser cannot decode. */
export class UnreadableSoundError extends Error {
  constructor() {
    super("This browser cannot read the recording's sound format.");
    this.name = "UnreadableSoundError";
  }
}

/**
 * Resolves with the recording as an "audio/mpeg" blob.
 * `onProgress` gets the encoded share, from 0 to 1.
 */
export async function toMp3(blob, onProgress = () => {}) {
  const sound = await decode(blob);
  const worker = new Worker(new URL("./mp3-worker.js", import.meta.url));
  // One message out, one answer back: the next piece is cut only after the last one was encoded.
  const call = (message, transfer = []) => new Promise((resolve, reject) => {
    worker.onmessage = ({ data }) => (data.error ? reject(new Error(data.error)) : resolve(data));
    worker.onerror = (event) => reject(new Error(event.message || "The MP3 encoder could not start."));
    worker.postMessage(message, transfer);
  });
  try {
    await call({ type: "start", sampleRate: sound.sampleRate, kbps: KBPS });
    for (let from = 0; from < sound.length; from += CHUNK_SAMPLES) {
      const samples = monoSamples(sound, from, Math.min(CHUNK_SAMPLES, sound.length - from));
      await call({ type: "samples", samples }, [samples.buffer]);
      onProgress(Math.min(1, (from + CHUNK_SAMPLES) / sound.length));
    }
    const { parts } = await call({ type: "finish" });
    return new Blob(parts, { type: "audio/mpeg" });
  } finally {
    worker.terminate();
  }
}

async function decode(blob) {
  const bytes = await blob.arrayBuffer();
  try {
    // Decoding also resamples to the context's rate.
    return await new OfflineAudioContext(1, 1, SAMPLE_RATE).decodeAudioData(bytes);
  } catch {
    throw new UnreadableSoundError();
  }
}

/** `count` samples from `from`, with all channels mixed into one. */
function monoSamples(sound, from, count) {
  const mixed = new Float32Array(count);
  sound.copyFromChannel(mixed, 0, from);
  if (sound.numberOfChannels === 1) return mixed;
  const channel = new Float32Array(count);
  for (let c = 1; c < sound.numberOfChannels; c++) {
    sound.copyFromChannel(channel, c, from);
    for (let i = 0; i < count; i++) mixed[i] += channel[i];
  }
  for (let i = 0; i < count; i++) mixed[i] /= sound.numberOfChannels;
  return mixed;
}
