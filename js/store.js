// What this tab knows and what it can do with it: the notes, reminders and
// recordings read from Drive, the edits not saved yet, and every action that
// changes them. Screens read from here and listen for "change".

import { Backup, ConflictError, laterThan, newNote, newReminder, titleOfCopy } from "./backup.js";
import { contentFromDoc, docFromContent } from "./richtext.js";
import { ask, toast } from "./ui.js";

/** The phone's "Recent" tab shows this many notes. */
const RECENT_LIMIT = 5;

export class Store extends EventTarget {
  constructor() {
    super();
    this.#clear();
  }

  #clear() {
    this.backup = null;
    this.isSample = false;
    this.email = "";
    this.notes = [];
    this.reminders = [];
    this.recordings = [];
    this.unreadable = 0;
    this.lastChangeAt = null;
    /** Edits not saved yet: note uuid → { title, content }. */
    this.drafts = new Map();
    /** Notes opened in this tab: uuid → time. */
    this.opened = new Map();
    this.saving = new Set();
    this.lastSavedAt = null;
    /** Recordings' sound downloaded in this tab, by file id; and the address the player uses for each. */
    this.audioBlobs = new Map();
    this.audioUrls = new Map();
  }

  // ── Connecting and reading ────────────────────────────────────────

  async start(drive, { isSample = false, onProgress = () => {} } = {}) {
    this.backup = new Backup(drive);
    this.isSample = isSample;
    this.email = await drive.accountEmail();
    await this.reload(onProgress);
  }

  /** Reads everything from Drive again. Unsaved edits and never-saved notes are kept. */
  async reload(onProgress = () => {}) {
    const data = await this.backup.load(onProgress);
    const unsavedNew = this.notes.filter((note) => !note.fileId);
    this.notes = [...data.notes, ...unsavedNew];
    this.reminders = data.reminders;
    this.recordings = data.recordings;
    this.unreadable = data.unreadable;
    this.lastChangeAt = data.lastChangeAt;
    for (const uuid of this.drafts.keys()) if (!this.note(uuid)) this.drafts.delete(uuid);
    this.#changed();
  }

  /** Forgets everything; the next screen is the sign-in. */
  reset() {
    for (const url of this.audioUrls.values()) URL.revokeObjectURL(url);
    this.#clear();
    this.#changed();
  }

  get isConnected() {
    return this.backup !== null;
  }

  get folderName() {
    return this.backup?.folder?.name ?? null;
  }

  /** Files whose hidden id this site cannot see: the phone wrote them, and Google keeps that id from this site. */
  get untaggedCount() {
    return this.notes.filter((note) => note.fileId && !note.isTagged).length;
  }

  get unsavedCount() {
    return this.notes.filter((note) => this.isDirty(note.uuid) && !this.#isUntouchedNew(note)).length;
  }

  // ── Notes: reading ────────────────────────────────────────────────

  note(uuid) {
    return this.notes.find((note) => note.uuid === uuid) ?? null;
  }

  /** Favorites or the others, in the order the phone shows them. */
  section(isFavorite) {
    return this.notes
      .filter((note) => note.isFavorite === isFavorite)
      .sort((a, b) => a.sortOrder - b.sortOrder || b.lastModified - a.lastModified);
  }

  recentNotes() {
    return this.notes
      .filter((note) => this.openedAt(note) > 0)
      .sort((a, b) => this.openedAt(b) - this.openedAt(a))
      .slice(0, RECENT_LIMIT);
  }

  openedAt(note) {
    return Math.max(note.lastOpenedAt, this.opened.get(note.uuid) ?? 0);
  }

  markOpened(uuid) {
    this.opened.set(uuid, Date.now());
  }

  /** The note as it should be shown: the unsaved edit if there is one, else the saved copy. */
  current(note) {
    return this.drafts.get(note.uuid) ?? { title: note.title, content: note.content };
  }

  isDirty(uuid) {
    return this.drafts.has(uuid) || !this.note(uuid)?.fileId;
  }

  isSaving(uuid) {
    return this.saving.has(uuid);
  }

  recordingsOf(noteUuid) {
    return this.recordings.filter((r) => r.noteUuid === noteUuid).sort((a, b) => b.createdAt - a.createdAt);
  }

  // ── Notes: changing ───────────────────────────────────────────────

  /** Remembers an edit. An edit that brings the note back to its saved state is forgotten. */
  setDraft(uuid, title, content) {
    const note = this.note(uuid);
    if (!note) return;
    const wasDirty = this.drafts.has(uuid);
    if (title === note.title && sameContent(content, note.content)) this.drafts.delete(uuid);
    else this.drafts.set(uuid, { title, content });
    if (wasDirty !== this.drafts.has(uuid)) this.#changed();
  }

  /** A new, empty note at the top of "Others". It reaches Drive on its first save. */
  createNote() {
    const others = this.section(false);
    const note = newNote(others.length > 0 ? others[0].sortOrder - 1 : 0);
    this.notes.push(note);
    this.markOpened(note.uuid);
    this.#changed();
    return note;
  }

  /** A new note left without a word is not worth keeping. */
  discardIfUntouched(uuid) {
    const note = this.note(uuid);
    if (!note || !this.#isUntouchedNew(note)) return;
    this.notes = this.notes.filter((each) => each !== note);
    this.drafts.delete(uuid);
    this.#changed();
  }

  #isUntouchedNew(note) {
    const draft = this.drafts.get(note.uuid);
    return !note.fileId && (!draft || (draft.title === "" && draft.content.text === ""));
  }

  /** Saves the note's unsaved edit to Drive. Returns true if Drive now holds it. */
  async saveNote(uuid) {
    const note = this.note(uuid);
    if (!note || this.saving.has(uuid) || !this.isDirty(uuid)) return false;
    const draft = this.drafts.get(uuid);
    const before = { ...note };
    this.saving.add(uuid);
    this.#changed();
    try {
      if (draft) {
        note.title = draft.title;
        note.content = withVersion(draft.content, note.content);
      }
      note.lastModified = laterThan(note.lastModified);
      note.lastOpenedAt = this.openedAt(note);
      const outcome = await this.#writeNote(note);
      if (outcome !== "saved") {
        Object.assign(note, before);
        if (outcome === "theirs") {
          this.drafts.delete(uuid);
          await this.reload();
        }
        return false;
      }
      // Anything typed while the save was running is a newer edit; it stays unsaved.
      if (this.drafts.get(uuid) === draft) this.drafts.delete(uuid);
      this.lastSavedAt = Date.now();
      return true;
    } catch (error) {
      Object.assign(note, before);
      throw error;
    } finally {
      this.saving.delete(uuid);
      this.#changed();
    }
  }

  /** Writes the note; if Drive's copy changed meanwhile, asks which version to keep. */
  async #writeNote(note) {
    try {
      await this.backup.saveNote(note);
      return "saved";
    } catch (error) {
      if (!(error instanceof ConflictError)) throw error;
      const wasDeleted = error.reason === "deleted";
      const choice = await ask({
        title: wasDeleted ? "Deleted somewhere else" : "Changed somewhere else",
        body: wasDeleted
          ? "This note was deleted from Drive after you opened it here."
          : "This note was changed in Drive after you opened it here, probably by a backup from your phone.",
        choices: wasDeleted
          ? [{ label: "Discard my version", value: "theirs" }, { label: "Save it as a new note", value: "mine", kind: "primary" }]
          : [{ label: "Keep the other version", value: "theirs" }, { label: "Save mine over it", value: "mine", kind: "primary" }],
      });
      if (choice !== "mine") return choice ?? "cancelled";
      if (wasDeleted) Object.assign(note, { fileId: null, md5: null });
      else await this.backup.acceptRemote(note);
      await this.backup.saveNote(note);
      return "saved";
    }
  }

  /**
   * Saves a change that is not an edit of the text (favorite, order). The note's
   * "last modified" moves by one millisecond: enough for the phone to take the
   * change on its next restore, without the note looking freshly edited.
   */
  async #saveDetails(notes) {
    for (const note of notes) {
      if (!note.fileId) continue;
      note.lastModified += 1;
      try {
        await this.backup.saveNote(note);
        this.lastSavedAt = Date.now();
      } catch (error) {
        if (!(error instanceof ConflictError)) throw error;
        toast("A note was changed somewhere else. Reading everything from Drive again.");
        await this.reload();
        return;
      }
    }
  }

  async toggleFavorite(uuid) {
    const note = this.note(uuid);
    if (!note) return;
    const target = this.section(!note.isFavorite);
    // Like the phone: a new favorite goes to the end of Favorites, an unfavorited note to the top of Others.
    note.sortOrder = note.isFavorite
      ? (target.length > 0 ? target[0].sortOrder - 1 : 0)
      : (target.length > 0 ? target[target.length - 1].sortOrder + 1 : 0);
    note.isFavorite = !note.isFavorite;
    this.#changed();
    await this.#saveDetails([note]);
    this.#changed();
  }

  /** Gives one section's notes the order of `ordered` (a list of notes). */
  async reorder(ordered) {
    const moved = [];
    ordered.forEach((note, index) => {
      if (note.sortOrder === index) return;
      note.sortOrder = index;
      moved.push(note);
    });
    this.#changed();
    await this.#saveDetails(moved);
    this.#changed();
  }

  /** Moves the note and its recordings to the Drive trash. */
  async deleteNote(uuid) {
    const note = this.note(uuid);
    if (!note) return;
    if (note.fileId) {
      for (const recording of this.recordingsOf(uuid)) await this.backup.trashRecording(recording);
      await this.backup.trash(note);
    }
    this.notes = this.notes.filter((each) => each !== note);
    this.recordings = this.recordings.filter((r) => r.noteUuid !== uuid);
    this.drafts.delete(uuid);
    this.#changed();
  }

  /** A copy right beneath the original, with its own copies of the recordings. Returns the copy. */
  async duplicateNote(uuid) {
    const original = this.note(uuid);
    if (!original) return null;
    const shown = this.current(original);
    const copy = newNote(0);
    Object.assign(copy, { title: titleOfCopy(shown.title), content: withVersion(shown.content, original.content), isFavorite: original.isFavorite });

    const section = this.section(original.isFavorite);
    section.splice(section.indexOf(original) + 1, 0, copy);
    copy.sortOrder = section.indexOf(copy);
    await this.backup.saveNote(copy);
    this.notes.push(copy);
    this.lastSavedAt = Date.now();
    await this.reorder(section);

    const copies = await this.backup.copyRecordings(this.recordingsOf(uuid).filter((r) => r.fileId), copy);
    this.recordings.push(...copies);
    this.#changed();
    return copy;
  }

  // ── Reminders ─────────────────────────────────────────────────────

  /** Creates the reminder (`reminder` null) or changes it. Returns it. */
  async saveReminder(reminder, { text, remindAt }) {
    const target = reminder ?? newReminder();
    const before = { ...target };
    Object.assign(target, { text, remindAt, lastModified: reminder ? laterThan(target.lastModified) : target.lastModified });
    try {
      await this.backup.saveReminder(target);
    } catch (error) {
      Object.assign(target, before);
      if (!(error instanceof ConflictError)) throw error;
      toast("This reminder was changed somewhere else. Reading everything from Drive again.");
      await this.reload();
      return null;
    }
    if (!reminder) this.reminders.push(target);
    this.lastSavedAt = Date.now();
    this.#changed();
    return target;
  }

  async deleteReminder(reminder) {
    await this.backup.trash(reminder);
    this.reminders = this.reminders.filter((each) => each !== reminder);
    this.#changed();
  }

  // ── Recordings ────────────────────────────────────────────────────

  async addRecording(note, blob, durationMs) {
    const recording = await this.backup.addRecording(note, blob, durationMs);
    this.recordings.push(recording);
    this.audioBlobs.set(recording.fileId, blob);
    this.lastSavedAt = Date.now();
    this.#changed();
    return recording;
  }

  async deleteRecording(recording) {
    await this.backup.trashRecording(recording);
    this.recordings = this.recordings.filter((each) => each !== recording);
    const url = this.audioUrls.get(recording.fileId);
    if (url) URL.revokeObjectURL(url);
    this.audioUrls.delete(recording.fileId);
    this.audioBlobs.delete(recording.fileId);
    this.#changed();
  }

  /** The recording's sound, as stored in Drive. Downloaded once and kept for this tab. */
  async recordingBlob(recording) {
    if (!this.audioBlobs.has(recording.fileId)) {
      this.audioBlobs.set(recording.fileId, await this.backup.recordingBlob(recording));
    }
    return this.audioBlobs.get(recording.fileId);
  }

  /** An address the audio player can play. */
  async audioUrl(recording) {
    if (!this.audioUrls.has(recording.fileId)) {
      this.audioUrls.set(recording.fileId, URL.createObjectURL(await this.recordingBlob(recording)));
    }
    return this.audioUrls.get(recording.fileId);
  }

  // ── Folder ────────────────────────────────────────────────────────

  async renameFolder(name) {
    await this.backup.renameFolder(name);
    this.#changed();
  }

  #changed() {
    this.dispatchEvent(new Event("change"));
  }
}

/** The same text and formatting, whatever order or grouping the ranges are stored in. */
function sameContent(a, b) {
  const canonical = (content) => JSON.stringify(contentFromDoc(docFromContent(content)));
  return canonical(a) === canonical(b);
}

/** The phone may store a "version" beside the text; an edit keeps it. */
function withVersion(content, previous) {
  return previous?.version === undefined ? { ...content } : { ...content, version: previous.version };
}
