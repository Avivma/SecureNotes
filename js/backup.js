// The phone's backup folder as notes, reminders and recordings. This file is
// the one place that knows the backup's layout and file formats, so it has to
// stay in step with the Android app (DriveRemoteBackupStore, BackupNoteDto,
// BackupReminderDto, GoogleDriveBackupService):
//
//   <backup folder>/            any name; found by what it holds
//     <title>.note              a note, as JSON
//     Reminder - <text>.note    a reminder, as JSON with "type": "reminder"
//     Recordings/
//       <title> - <time>.m4a    a voice recording; its details are file properties
//
// The phone matches files by the hidden property "uuid" (notes, reminders) or
// "blobId" (recordings), never by name.

import { FOLDER_MIME } from "./drive.js";
import { migrateLegacyLists } from "./richtext.js";

const NOTE_EXTENSION = ".note";
const NOTE_MIME = "application/json";
const DEFAULT_FOLDER_NAME = "SecureNotes Backup";
const RECORDINGS_FOLDER = "Recordings";
const REMINDER_PREFIX = "Reminder - ";
const REMINDER_TYPE = "reminder";
const COPY_SUFFIX = " (copy)";
const DOWNLOADS_AT_ONCE = 6;
/** The order the phone writes a note's fields in. */
const NOTE_KEYS = ["formatVersion", "uuid", "title", "content", "lastModified", "createdAt", "isFavorite", "sortOrder", "lastOpenedAt"];
const REMINDER_KEYS = ["formatVersion", "type", "uuid", "text", "remindAt", "createdAt", "lastModified"];

/** The file changed in Drive (or was deleted there) after this site read it. */
export class ConflictError extends Error {
  constructor(reason) {
    super(reason === "deleted" ? "This was deleted in Drive after it was opened here." : "This was changed somewhere else after it was opened here.");
    this.name = "ConflictError";
    this.reason = reason;
  }
}

/** The title as a file name people can recognise in Drive (same rule as the phone). */
export function fileNameFor(title) {
  return title.replace(/[\\/:*?"<>|\p{Cc}]+/gu, " ").trim().slice(0, 80) || "Untitled";
}

/** A change must look newer than the copy it replaces, even if this computer's clock is behind. */
export function laterThan(previous, now = Date.now()) {
  return Math.max(now, previous + 1);
}

export function titleOfCopy(title) {
  return title === "" ? "" : title + COPY_SUFFIX;
}

export function newNote(sortOrder, now = Date.now()) {
  return {
    fileId: null, md5: null, raw: {}, isTagged: true,
    uuid: crypto.randomUUID(), title: "", content: { text: "" },
    lastModified: now, createdAt: now, isFavorite: false, sortOrder, lastOpenedAt: now,
  };
}

export function newReminder(now = Date.now()) {
  return { fileId: null, md5: null, raw: {}, uuid: crypto.randomUUID(), text: "", remindAt: 0, createdAt: now, lastModified: now };
}

export class Backup {
  constructor(drive) {
    this.drive = drive;
    /** { id, name } of the backup folder, or null if Drive has none yet. */
    this.folder = null;
    this.recordingsFolderId = null;
  }

  /**
   * Reads everything in the backup folder. `onProgress(done, total)` is called
   * as the files arrive. Returns empty lists if there is no backup yet.
   */
  async load(onProgress = () => {}) {
    const found = await this.#findFolder();
    const empty = { notes: [], reminders: [], recordings: [], unreadable: 0, lastChangeAt: null };
    if (!found) {
      this.folder = null;
      this.recordingsFolderId = null;
      return empty;
    }
    this.folder = { id: found.folder.id, name: found.folder.name };
    const noteFiles = found.children.filter(isNoteFile);
    this.recordingsFolderId = found.children.find((f) => f.mimeType === FOLDER_MIME && f.name === RECORDINGS_FOLDER)?.id ?? null;

    let done = 0;
    onProgress(0, noteFiles.length);
    const texts = await inBatches(noteFiles, DOWNLOADS_AT_ONCE, async (file) => {
      const text = await this.drive.downloadText(file.id).catch((error) => {
        if (error.name === "AuthExpiredError") throw error;
        return null; // one unreadable file does not stop the rest
      });
      onProgress(++done, noteFiles.length);
      return text;
    });

    const notes = [];
    const reminders = [];
    let unreadable = 0;
    noteFiles.forEach((file, index) => {
      const item = decodeFile(file, texts[index]);
      if (!item) unreadable++;
      else if (item.kind === REMINDER_TYPE) reminders.push(item.value);
      else notes.push(item.value);
    });

    const recordingFiles = this.recordingsFolderId ? await this.drive.listChildren(this.recordingsFolderId) : [];
    const recordings = recordingFiles.filter((f) => f.mimeType !== FOLDER_MIME).map((file) => decodeRecording(file, notes));
    const times = [...noteFiles, ...recordingFiles].map((f) => Date.parse(f.modifiedTime)).filter(Number.isFinite);
    return { notes, reminders, recordings, unreadable, lastChangeAt: times.length > 0 ? Math.max(...times) : null };
  }

  /** Creates the note's file, or replaces it. Throws ConflictError if Drive's copy changed meanwhile. */
  async saveNote(note) {
    const meta = await this.#write(note, fileNameFor(note.title), encodeNote(note));
    note.raw = JSON.parse(encodeNote(note));
    return meta;
  }

  async saveReminder(reminder) {
    return this.#write(reminder, REMINDER_PREFIX + fileNameFor(reminder.text), encodeReminder(reminder));
  }

  /** Moves a note or reminder to the Drive trash. */
  async trash(item) {
    if (item.fileId) await this.drive.trash(item.fileId);
  }

  async recordingBlob(recording) {
    return this.drive.downloadBlob(recording.fileId);
  }

  /** Uploads a new recording made on this site. */
  async addRecording(note, blob, durationMs, createdAt = Date.now()) {
    const folderId = await this.#ensureRecordingsFolder();
    const mimeType = blob.type.split(";")[0] || "audio/mp4";
    const uuid = crypto.randomUUID();
    const name = recordingFileName(note.title, createdAt, mimeType);
    const file = await this.drive.createFile({
      name,
      parentId: folderId,
      mimeType,
      appProperties: { blobId: uuid, noteUuid: note.uuid, durationMs: String(Math.round(durationMs)), createdAt: String(createdAt) },
    }, blob);
    return { fileId: file.id, name, uuid, noteUuid: note.uuid, durationMs, createdAt, sizeBytes: blob.size, mimeType };
  }

  async trashRecording(recording) {
    await this.drive.trash(recording.fileId);
  }

  /** Gives the copy of a note its own copies of the note's recordings. */
  async copyRecordings(recordings, toNote) {
    const copies = [];
    for (const recording of recordings) {
      const uuid = crypto.randomUUID();
      const name = recordingFileName(toNote.title, recording.createdAt, recording.mimeType);
      const file = await this.drive.copy(recording.fileId, {
        name,
        parentId: this.recordingsFolderId,
        appProperties: { blobId: uuid, noteUuid: toNote.uuid, durationMs: String(recording.durationMs), createdAt: String(recording.createdAt) },
      });
      copies.push({ ...recording, fileId: file.id, name, uuid, noteUuid: toNote.uuid });
    }
    return copies;
  }

  /** Takes Drive's current copy as the one being replaced, for "save mine over it" after a conflict. */
  async acceptRemote(item) {
    item.md5 = (await this.drive.meta(item.fileId)).md5Checksum;
  }

  async renameFolder(name) {
    const folder = await this.#ensureFolder();
    await this.drive.rename(folder.id, name);
    this.folder = { ...folder, name };
  }

  // ── Internals ─────────────────────────────────────────────────────

  async #write(item, name, json) {
    let meta;
    if (item.fileId) {
      const current = await this.drive.meta(item.fileId);
      if (current.trashed) throw new ConflictError("deleted");
      if (current.md5Checksum !== item.md5) throw new ConflictError("changed");
      meta = await this.drive.updateFile(item.fileId, { name: name + NOTE_EXTENSION }, json, NOTE_MIME);
    } else {
      const folder = await this.#ensureFolder();
      // The hidden "uuid" property is how the phone recognises the file as part of the backup.
      meta = await this.drive.createFile(
        { name: name + NOTE_EXTENSION, parentId: folder.id, mimeType: NOTE_MIME, appProperties: { uuid: item.uuid } },
        json,
      );
    }
    item.fileId = meta.id;
    item.md5 = meta.md5Checksum;
    return meta;
  }

  /**
   * The backup folder, found the way the phone finds it after a reinstall: among
   * the app's top-level folders, the one holding backup files, or else the newest.
   */
  async #findFolder() {
    const all = await this.drive.listFolders();
    const ids = new Set(all.map((f) => f.id));
    // A folder inside another of the app's folders holds recordings; it is not a backup folder.
    const top = all
      .filter((folder) => !(folder.parents ?? []).some((parent) => ids.has(parent)))
      .sort((a, b) => Date.parse(b.createdTime) - Date.parse(a.createdTime));
    let newest = null;
    for (const folder of top) {
      const children = await this.drive.listChildren(folder.id);
      if (children.some(isNoteFile)) return { folder, children };
      newest ??= { folder, children };
    }
    return newest;
  }

  async #ensureFolder() {
    if (!this.folder) {
      const created = await this.drive.createFolder(DEFAULT_FOLDER_NAME);
      this.folder = { id: created.id, name: created.name };
    }
    return this.folder;
  }

  async #ensureRecordingsFolder() {
    if (!this.recordingsFolderId) {
      const folder = await this.#ensureFolder();
      this.recordingsFolderId = (await this.drive.createFolder(RECORDINGS_FOLDER, folder.id)).id;
    }
    return this.recordingsFolderId;
  }
}

// ── File formats ────────────────────────────────────────────────────

function isNoteFile(file) {
  return file.mimeType !== FOLDER_MIME && file.name.endsWith(NOTE_EXTENSION);
}

/** A downloaded `.note` file as a note or a reminder, or null if it is neither. */
function decodeFile(file, text) {
  let raw;
  try {
    raw = JSON.parse(text);
  } catch {
    return null;
  }
  if (!raw || typeof raw !== "object" || typeof raw.uuid !== "string" || raw.uuid === "") return null;
  const stored = { fileId: file.id, md5: file.md5Checksum ?? null, raw, isTagged: Boolean(file.appProperties?.uuid) };

  if (raw.type === REMINDER_TYPE) {
    if (typeof raw.text !== "string" || !Number.isFinite(raw.remindAt)) return null;
    return {
      kind: REMINDER_TYPE,
      value: { ...stored, uuid: raw.uuid, text: raw.text, remindAt: raw.remindAt, createdAt: raw.createdAt ?? 0, lastModified: raw.lastModified ?? 0 },
    };
  }
  if (typeof raw.content?.text !== "string") return null;
  return {
    kind: "note",
    value: {
      ...stored,
      uuid: raw.uuid,
      title: typeof raw.title === "string" ? raw.title : "",
      content: migrateLegacyLists(raw.content),
      lastModified: raw.lastModified ?? 0,
      createdAt: raw.createdAt ?? 0,
      isFavorite: raw.isFavorite === true,
      sortOrder: Number.isFinite(raw.sortOrder) ? raw.sortOrder : 0,
      lastOpenedAt: raw.lastOpenedAt ?? 0,
    },
  };
}

/** The file's text: the phone's fields in the phone's order, then any field this site does not know. */
export function encodeNote(note) {
  const known = {
    formatVersion: note.raw.formatVersion ?? 1,
    uuid: note.uuid,
    title: note.title,
    content: { ...note.content },
    lastModified: note.lastModified,
    createdAt: note.createdAt,
    isFavorite: note.isFavorite,
    sortOrder: note.sortOrder,
    lastOpenedAt: note.lastOpenedAt,
  };
  return pretty(known, note.raw, NOTE_KEYS);
}

export function encodeReminder(reminder) {
  const known = {
    formatVersion: reminder.raw.formatVersion ?? 1,
    type: REMINDER_TYPE,
    uuid: reminder.uuid,
    text: reminder.text,
    remindAt: reminder.remindAt,
    createdAt: reminder.createdAt,
    lastModified: reminder.lastModified,
  };
  return pretty(known, reminder.raw, REMINDER_KEYS);
}

function pretty(known, raw, keys) {
  const unknown = Object.fromEntries(Object.entries(raw).filter(([key]) => !keys.includes(key)));
  return JSON.stringify({ ...known, ...unknown }, null, 4);
}

/**
 * A recording's details are file properties. If this site cannot see them
 * (they were written by the phone's sign-in), the name still tells the note's
 * title and the time.
 */
function decodeRecording(file, notes) {
  const properties = file.appProperties ?? {};
  const named = /^(.*) - (\d{4})-(\d{2})-(\d{2}) (\d{2})\.(\d{2})\.\w+$/.exec(file.name);
  const timeFromName = named ? new Date(+named[2], named[3] - 1, +named[4], +named[5], +named[6]).getTime() : null;
  const sameTitle = named ? notes.filter((note) => fileNameFor(note.title) === named[1]) : [];
  return {
    fileId: file.id,
    name: file.name,
    uuid: properties.blobId ?? null,
    noteUuid: properties.noteUuid ?? (sameTitle.length === 1 ? sameTitle[0].uuid : null),
    durationMs: Number(properties.durationMs) || 0,
    createdAt: Number(properties.createdAt) || timeFromName || Date.parse(file.createdTime) || 0,
    sizeBytes: Number(file.size) || 0,
    mimeType: file.mimeType,
  };
}

/** A recording's file name with ".mp3" in place of its own ending. */
export function mp3NameOf(recordingName) {
  return `${recordingName.replace(/\.\w+$/, "")}.mp3`;
}

/** For example "Shopping list - 2026-11-26 08.41.m4a". */
function recordingFileName(noteTitle, createdAt, mimeType) {
  const d = new Date(createdAt);
  const two = (n) => String(n).padStart(2, "0");
  const time = `${d.getFullYear()}-${two(d.getMonth() + 1)}-${two(d.getDate())} ${two(d.getHours())}.${two(d.getMinutes())}`;
  const extension = mimeType === "audio/webm" ? ".webm" : mimeType === "audio/wav" ? ".wav" : ".m4a";
  return `${fileNameFor(noteTitle)} - ${time}${extension}`;
}

/** Runs `task` over `items`, a few at a time, keeping the results in order. */
async function inBatches(items, size, task) {
  const results = new Array(items.length);
  let next = 0;
  const worker = async () => {
    while (next < items.length) {
      const index = next++;
      results[index] = await task(items[index]);
    }
  };
  await Promise.all(Array.from({ length: Math.min(size, items.length) }, worker));
  return results;
}
