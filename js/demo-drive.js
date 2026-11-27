// A stand-in for Google Drive that lives in this tab's memory, with a few
// sample notes. Used by "Try with sample notes" and by the tests: it answers
// the same calls as DriveClient, so everything above it runs unchanged.

import { FOLDER_MIME } from "./drive.js";

export class DemoDrive {
  constructor() {
    this.files = new Map();
    this.nextId = 1;
  }

  async accountEmail() {
    return "sample notes";
  }

  async listFolders() {
    return this.#visible().filter((f) => f.mimeType === FOLDER_MIME).map(metaOf);
  }

  async listChildren(folderId) {
    return this.#visible().filter((f) => f.parents.includes(folderId)).map(metaOf);
  }

  async meta(fileId) {
    return metaOf(this.#get(fileId));
  }

  async downloadText(fileId) {
    return this.#get(fileId).body;
  }

  async downloadBlob(fileId) {
    return this.#get(fileId).body;
  }

  async createFolder(name, parentId = null) {
    return metaOf(this.#add({ name, mimeType: FOLDER_MIME, parents: parentId ? [parentId] : [] }));
  }

  async createFile({ name, parentId, mimeType, appProperties }, body) {
    return metaOf(this.#add({ name, mimeType, parents: [parentId], appProperties, body }));
  }

  async updateFile(fileId, { name }, body) {
    const file = this.#get(fileId);
    Object.assign(file, { name, body, revision: file.revision + 1, modifiedTime: new Date().toISOString() });
    return metaOf(file);
  }

  async rename(fileId, name) {
    const file = this.#get(fileId);
    file.name = name;
    return metaOf(file);
  }

  async trash(fileId) {
    this.#get(fileId).trashed = true;
    return { id: fileId };
  }

  async copy(fileId, { name, parentId, appProperties }) {
    const source = this.#get(fileId);
    return metaOf(this.#add({ name, mimeType: source.mimeType, parents: [parentId], appProperties, body: source.body }));
  }

  #visible() {
    return [...this.files.values()].filter((f) => !f.trashed);
  }

  #get(fileId) {
    const file = this.files.get(fileId);
    if (!file) throw new Error(`No file ${fileId}`);
    return file;
  }

  #add({ name, mimeType, parents, appProperties = undefined, body = "" }) {
    const now = new Date().toISOString();
    const file = { id: `demo-${this.nextId++}`, name, mimeType, parents, appProperties, body, revision: 1, trashed: false, createdTime: now, modifiedTime: now };
    this.files.set(file.id, file);
    return file;
  }
}

function metaOf(file) {
  const size = typeof file.body === "string" ? file.body.length : file.body.size;
  return {
    id: file.id, name: file.name, mimeType: file.mimeType, parents: file.parents, appProperties: file.appProperties,
    createdTime: file.createdTime, modifiedTime: file.modifiedTime, trashed: file.trashed,
    size: String(size), md5Checksum: `${file.id}-r${file.revision}`,
  };
}

// ── Sample content ──────────────────────────────────────────────────

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

/** A Drive holding a backup like the phone writes it. */
export async function createSampleDrive(now = Date.now()) {
  const drive = new DemoDrive();
  const folder = await drive.createFolder("SecureNotes Backup");
  const recordings = await drive.createFolder("Recordings", folder.id);

  const note = (uuid, title, content, age, extra = {}) => drive.createFile(
    { name: `${title}.note`, parentId: folder.id, mimeType: "application/json", appProperties: { uuid } },
    JSON.stringify({
      formatVersion: 1, uuid, title, content,
      lastModified: now - age, createdAt: now - age - 3 * DAY, isFavorite: false, sortOrder: 0, lastOpenedAt: now - age, ...extra,
    }, null, 4),
  );

  await note("sample-1", "Manifesto for Midnight Creativity", styled(
    "Work when the house is quiet\nThe best ideas arrive after midnight, when nothing else is asking for attention.\nThree rules\n1. Write first, edit in the morning.\n2. One idea per note.\n3. Keep the phone in another room. Keep the phone on silent.\nReview every Sunday.",
    ["h1", "Work when the house is quiet"], ["bold", "after midnight"], ["h2", "Three rules"], ["italic", "edit in the morning"],
    ["strike", "Keep the phone in another room."], ["color", " Keep the phone on silent.", CYAN], ["underline", "Review every Sunday."],
  ), 2 * HOUR, { isFavorite: true, sortOrder: 0 });
  await note("sample-2", "The Architecture of Midnight Silence", styled(
    "In the deep hours of the night...\nOpen questions\n- Where does the first chapter start?\n- Who is the narrator: the building or the people in it?",
    ["h2", "Open questions"], ["bold", "the building"],
  ), DAY, { isFavorite: true, sortOrder: 1 });
  await note("sample-3", "Weekly Sync Meeting Notes", styled(
    "Agenda\n1. What shipped last week\n2. Blockers\n3. Plan for next week",
    ["h2", "Agenda"], ["color", "Blockers", RED],
  ), 33 * DAY, { sortOrder: 0 });
  await note("sample-4", "Groceries", styled(
    "Groceries\n- milk\n- bread\n- eggs",
    ["h1", "Groceries"], ["color", "milk", GREEN], ["strike", "eggs"],
  ), 3 * DAY, { sortOrder: 1 });
  await note("sample-5", "רעיונות לסוף השבוע", styled(
    "מה עושים\n- טיול בוקר בכרמל\n- ארוחת ערב עם המשפחה\nלא לשכוח להזמין מקום מראש.",
    ["h2", "מה עושים"], ["bold", "המשפחה"], ["color", "לא לשכוח להזמין מקום מראש.", AMBER],
  ), 5 * DAY, { sortOrder: 2 });
  await note("sample-6", "Meeting with the architect", styled(
    "Recorded the whole meeting. Main points:\n- Move the staircase to the north wall\n- New drawings by the end of the month",
    ["underline", "the end of the month"],
  ), 9 * DAY, { sortOrder: 3 });
  await note("sample-7", "Violet Tower project", { text: "Midnight thoughts" }, 17 * DAY, { sortOrder: 4, lastOpenedAt: 0 });

  const reminder = (uuid, text, remindAt) => drive.createFile(
    { name: `Reminder - ${text}.note`, parentId: folder.id, mimeType: "application/json", appProperties: { uuid } },
    JSON.stringify({ formatVersion: 1, type: "reminder", uuid, text, remindAt, createdAt: now - DAY, lastModified: now - DAY }, null, 4),
  );
  await reminder("sample-r1", "Call the dentist", now + 19 * HOUR);
  await reminder("sample-r2", "Renew the car insurance before it runs out", now + 4 * DAY);
  await reminder("sample-r3", "Send the meeting notes to the architect", now - 2 * DAY);

  const recording = (blobId, noteUuid, title, age, seconds) => drive.createFile(
    {
      name: `${title} - sample.wav`, parentId: recordings.id, mimeType: "audio/wav",
      appProperties: { blobId, noteUuid, durationMs: String(seconds * 1000), createdAt: String(now - age) },
    },
    toneBlob(seconds),
  );
  await recording("sample-a1", "sample-6", "Meeting with the architect", 9 * DAY, 4);
  await recording("sample-a2", "sample-6", "Meeting with the architect", 9 * DAY - 26 * MINUTE, 2);
  await recording("sample-a3", "sample-3", "Weekly Sync Meeting Notes", 33 * DAY, 3);
  return drive;
}

/** The phone's swatch colors, as it stores them. */
const CYAN = -16721165; // #00DAF3
const RED = -38037; // #FF6B6B
const GREEN = -11415706; // #51CF66
const AMBER = -10929; // #FFD54F

/** Content with each mark placed on the first occurrence of its words. A heading takes its line break too. */
function styled(text, ...marks) {
  const spans = marks.map(([type, words, argb]) => {
    const start = text.indexOf(words);
    const isHeading = type === "h1" || type === "h2";
    const end = start + words.length + (isHeading && text[start + words.length] === "\n" ? 1 : 0);
    return argb === undefined ? { type, start, end } : { type, start, end, argb };
  });
  return { text, spans };
}

/** A soft tone as a WAV file, so the sample recordings can be played. */
function toneBlob(seconds) {
  const rate = 8000;
  const samples = rate * seconds;
  const buffer = new ArrayBuffer(44 + samples * 2);
  const view = new DataView(buffer);
  const ascii = (offset, text) => [...text].forEach((char, i) => view.setUint8(offset + i, char.charCodeAt(0)));
  ascii(0, "RIFF");
  view.setUint32(4, 36 + samples * 2, true);
  ascii(8, "WAVEfmt ");
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 1, true);
  view.setUint32(24, rate, true);
  view.setUint32(28, rate * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  ascii(36, "data");
  view.setUint32(40, samples * 2, true);
  for (let i = 0; i < samples; i++) {
    const fade = Math.min(1, i / 400, (samples - i) / 400);
    view.setInt16(44 + i * 2, Math.sin((i / rate) * 2 * Math.PI * 330) * 6000 * fade, true);
  }
  return new Blob([buffer], { type: "audio/wav" });
}
