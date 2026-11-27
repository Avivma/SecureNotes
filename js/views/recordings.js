// The Recordings screen: every note that has voice recordings, with them.
// A recording can be played, downloaded as an MP3 file and deleted; a new one
// is recorded onto a note.

import { mp3NameOf } from "../backup.js";
import { toMp3 } from "../mp3.js";
import { confirmDialog, fill, formatDateTime, formatDuration, h, icon, saveFile, toast } from "../ui.js";

/** Like the phone: a recording stops by itself after half an hour. */
const MAX_RECORDING_MS = 30 * 60_000;
/** Formats the phone can play back, best first. */
const RECORDING_TYPES = ["audio/mp4;codecs=mp4a.40.2", "audio/mp4", "audio/webm;codecs=opus", "audio/webm"];

export class RecordingsView {
  constructor(store, app) {
    this.store = store;
    this.app = app;
    /** The note asked for in the address, shown even if it has no recordings yet. */
    this.focusedNote = null;
    this.playing = null; // { recording, isLoading }
    this.recorder = null; // { note, media, stream, chunks, startedAt, timer }
    this.converting = null; // { recording, label }: the one being turned into an MP3
    this.audio = new Audio();
    this.audio.addEventListener("timeupdate", () => this.#drawProgress());
    this.audio.addEventListener("ended", () => this.#stopPlaying());
    this.groups = h("div.stack", { style: { gap: "24px" } });
    this.el = h("div.page", {},
      h("div.stack", { style: { gap: "6px" } },
        h("h1.page-title", {}, "Recordings"),
        h("p", { style: { color: "var(--text-soft)" } }, "Voice recordings, grouped by the note they belong to.")),
      this.groups,
    );
  }

  show({ note = null } = {}) {
    this.focusedNote = note;
    this.refresh();
    if (note) this.groups.querySelector(".focused")?.scrollIntoView({ block: "start" });
  }

  /** Leaving the screen stops the playback, and stops and keeps a running recording. */
  hide() {
    this.#stopPlaying();
    if (this.recorder) this.#stopRecording();
  }

  refresh() {
    const withRecordings = this.store.notes.filter((note) => this.store.recordingsOf(note.uuid).length > 0 || note.uuid === this.focusedNote);
    const focusedFirst = withRecordings.sort((a, b) => (b.uuid === this.focusedNote) - (a.uuid === this.focusedNote));
    const known = new Set(this.store.notes.map((note) => note.uuid));
    const unlinked = this.store.recordings.filter((r) => !known.has(r.noteUuid));
    fill(this.groups,
      focusedFirst.map((note) => this.#group(note, this.store.recordingsOf(note.uuid))),
      unlinked.length > 0 && this.#group(null, unlinked),
      focusedFirst.length + unlinked.length === 0 && h("p.empty", {}, "No recordings yet. Open a note and choose Voice recordings from its menu."),
    );
  }

  #group(note, recordings) {
    const isRecordingHere = this.recorder?.note === note;
    const title = note ? this.store.current(note).title || "(untitled)" : "Not linked to a note";
    return h("section.recording-group", { class: note && note.uuid === this.focusedNote ? "focused" : "" },
      h("div.row", {},
        h("h2", { dir: "auto" }, title),
        note && h("a.button.text", { href: `#/notes?note=${note.uuid}` }, "Open note"),
        note && (isRecordingHere
          ? h("button.button.recording-now", { type: "button", onclick: () => this.#stopRecording() }, icon("stop"), h("span", { id: "recording-clock" }, "Stop 0:00"))
          : h("button.button.violet", { type: "button", disabled: Boolean(this.recorder), onclick: () => this.#startRecording(note) }, icon("mic"), "Record"))),
      recordings.map((recording) => this.#row(recording)),
      recordings.length === 0 && h("p.result-meta", {}, "No recordings on this note yet."),
    );
  }

  #row(recording) {
    const isPlaying = this.playing?.recording === recording;
    const isConverting = this.converting?.recording === recording;
    const length = recording.durationMs > 0 ? formatDuration(recording.durationMs) : "";
    return h("div.recording", { class: isPlaying ? "playing" : "", dataset: { file: recording.fileId } },
      h("button.play", { type: "button", "aria-label": isPlaying ? "Stop" : "Play", onclick: () => (isPlaying ? this.#stopPlaying() : this.#play(recording)) },
        icon(isPlaying ? "stop" : "play")),
      h("div.recording-main", {},
        h("span", {}, formatDateTime(recording.createdAt)),
        isPlaying && h("div.progress", { role: "progressbar", "aria-label": "Playback" }, h("i"))),
      h("span.recording-time", { role: isConverting ? "status" : null },
        isConverting ? this.converting.label : isPlaying && this.playing.isLoading ? "Loading..." : length),
      h("button.icon-button", { type: "button", "aria-label": "Download as MP3", title: "Download as MP3", disabled: Boolean(this.converting), onclick: () => this.#download(recording) }, icon("download")),
      h("button.icon-button", { type: "button", "aria-label": "Delete recording", disabled: isConverting, onclick: () => this.#delete(recording) }, icon("trash")),
    );
  }

  // ── Playing ───────────────────────────────────────────────────────

  async #play(recording) {
    this.#stopPlaying();
    this.playing = { recording, isLoading: true };
    this.refresh();
    const url = await this.app.guard(() => this.store.audioUrl(recording));
    if (this.playing?.recording !== recording) return; // stopped while it was downloading
    if (!url) return this.#stopPlaying();
    this.playing.isLoading = false;
    this.audio.src = url;
    this.refresh();
    this.audio.play().catch(() => {
      toast("This browser cannot play the recording.", "error");
      this.#stopPlaying();
    });
  }

  #stopPlaying() {
    if (!this.playing) return;
    this.audio.pause();
    this.playing = null;
    this.refresh();
  }

  #drawProgress() {
    if (!this.playing) return;
    const row = this.groups.querySelector(`[data-file="${CSS.escape(this.playing.recording.fileId)}"]`);
    if (!row) return;
    const total = Number.isFinite(this.audio.duration) ? this.audio.duration * 1000 : this.playing.recording.durationMs;
    const played = this.audio.currentTime * 1000;
    row.querySelector(".progress i")?.style.setProperty("--played", `${total > 0 ? Math.min(100, (played / total) * 100) : 0}%`);
    if (this.converting?.recording !== this.playing.recording) {
      row.querySelector(".recording-time").textContent = `${formatDuration(played)} / ${formatDuration(total)}`;
    }
  }

  // ── Downloading ───────────────────────────────────────────────────

  /** Downloads the recording as an MP3 file. It is converted here in the tab, one recording at a time. */
  async #download(recording) {
    if (this.converting) return;
    this.converting = { recording, label: "Getting the sound..." };
    this.refresh();
    try {
      const sound = await this.app.guard(() => this.store.recordingBlob(recording));
      if (!sound) return;
      const mp3 = await toMp3(sound, (share) => this.#showConverting(`Making MP3 ${Math.round(share * 100)}%`));
      saveFile(mp3, mp3NameOf(recording.name));
    } catch (error) {
      toast(error.name === "UnreadableSoundError" ? error.message : "Making the MP3 file failed.", "error");
    } finally {
      this.converting = null;
      this.refresh();
    }
  }

  /** Updates the label alone: redrawing the whole list for every step would restart the playback bar. */
  #showConverting(label) {
    this.converting.label = label;
    const row = this.groups.querySelector(`[data-file="${CSS.escape(this.converting.recording.fileId)}"]`);
    if (row) row.querySelector(".recording-time").textContent = label;
  }

  // ── Recording ─────────────────────────────────────────────────────

  async #startRecording(note) {
    if (!note.fileId) return toast("Save the note first, then record.");
    const mimeType = RECORDING_TYPES.find((type) => globalThis.MediaRecorder?.isTypeSupported(type));
    if (!mimeType || !navigator.mediaDevices?.getUserMedia) return toast("This browser cannot record sound.", "error");
    let stream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    } catch {
      return toast("Recording needs the microphone permission.", "error");
    }
    this.#stopPlaying();
    const media = new MediaRecorder(stream, { mimeType, audioBitsPerSecond: 64_000 });
    const recorder = { note, media, stream, chunks: [], startedAt: Date.now(), timer: null };
    media.addEventListener("dataavailable", (event) => recorder.chunks.push(event.data));
    media.addEventListener("stop", () => this.#keepRecording(recorder, mimeType));
    recorder.timer = setInterval(() => {
      const elapsed = Date.now() - recorder.startedAt;
      const clock = document.getElementById("recording-clock");
      if (clock) clock.textContent = `Stop ${formatDuration(elapsed)}`;
      if (elapsed >= MAX_RECORDING_MS) this.#stopRecording();
    }, 500);
    this.recorder = recorder;
    media.start();
    this.refresh();
  }

  #stopRecording() {
    const recorder = this.recorder;
    if (!recorder) return;
    this.recorder = null;
    clearInterval(recorder.timer);
    recorder.durationMs = Date.now() - recorder.startedAt;
    recorder.media.stop(); // "stop" fires after the last sound arrives; the upload starts there
    recorder.stream.getTracks().forEach((track) => track.stop());
    this.refresh();
  }

  async #keepRecording(recorder, mimeType) {
    const blob = new Blob(recorder.chunks, { type: mimeType });
    if (blob.size === 0) return toast("Nothing was recorded.", "error");
    toast("Saving the recording to Drive...");
    const saved = await this.app.guard(() => this.store.addRecording(recorder.note, blob, recorder.durationMs));
    if (saved) toast("Recording saved.");
  }

  async #delete(recording) {
    const confirmed = await confirmDialog({ title: "Delete recording?", body: "It goes to the Drive trash.", confirm: "Delete", danger: true });
    if (!confirmed) return;
    if (this.playing?.recording === recording) this.#stopPlaying();
    await this.app.guard(() => this.store.deleteRecording(recording));
  }
}
