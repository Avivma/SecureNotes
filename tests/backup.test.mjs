import test from "node:test";
import assert from "node:assert/strict";
import { Backup, ConflictError, encodeNote, fileNameFor, laterThan, mp3NameOf, newNote, newReminder, titleOfCopy } from "../js/backup.js";
import { DemoDrive, createSampleDrive } from "../js/demo-drive.js";

const loaded = async (drive) => {
  const backup = new Backup(drive);
  return { backup, drive, ...(await backup.load()) };
};
const sample = async () => loaded(await createSampleDrive(Date.UTC(2026, 10, 26, 12)));
const fileOf = (drive, item) => drive.files.get(item.fileId);
const byTitle = (notes, title) => notes.find((note) => note.title === title);

test("reads notes, reminders and recordings from the phone's layout", async () => {
  const { backup, notes, reminders, recordings, unreadable } = await sample();
  assert.equal(backup.folder.name, "SecureNotes Backup");
  assert.equal(notes.length, 7);
  assert.equal(reminders.length, 3);
  assert.equal(recordings.length, 3);
  assert.equal(unreadable, 0);
  assert.ok(notes.every((note) => note.isTagged));
  const architect = byTitle(notes, "Meeting with the architect");
  assert.equal(recordings.filter((r) => r.noteUuid === architect.uuid).length, 2);
  assert.equal(recordings[0].durationMs, 4000);
});

test("the sample notes' formatting sits on the intended words", async () => {
  const { notes } = await sample();
  const covered = (title, type) => {
    const { text, spans } = byTitle(notes, title).content;
    return spans.filter((s) => s.type === type).map((s) => text.slice(s.start, s.end));
  };
  const manifesto = "Manifesto for Midnight Creativity";
  assert.deepEqual(covered(manifesto, "h1"), ["Work when the house is quiet\n"]);
  assert.deepEqual(covered(manifesto, "bold"), ["after midnight"]);
  assert.deepEqual(covered(manifesto, "h2"), ["Three rules\n"]);
  assert.deepEqual(covered(manifesto, "italic"), ["edit in the morning"]);
  assert.deepEqual(covered(manifesto, "strike"), ["Keep the phone in another room."]);
  assert.deepEqual(covered(manifesto, "color"), [" Keep the phone on silent."]);
  assert.deepEqual(covered(manifesto, "underline"), ["Review every Sunday."]);
  assert.deepEqual(covered("The Architecture of Midnight Silence", "h2"), ["Open questions\n"]);
  assert.deepEqual(covered("The Architecture of Midnight Silence", "bold"), ["the building"]);
  assert.deepEqual(covered("Weekly Sync Meeting Notes", "color"), ["Blockers"]);
  assert.deepEqual(covered("Groceries", "color"), ["milk"]);
  assert.deepEqual(covered("Groceries", "strike"), ["eggs"]);
  assert.deepEqual(covered("רעיונות לסוף השבוע", "bold"), ["המשפחה"]);
  assert.deepEqual(covered("רעיונות לסוף השבוע", "color"), ["לא לשכוח להזמין מקום מראש."]);
  assert.deepEqual(covered("Meeting with the architect", "underline"), ["the end of the month"]);
});

test("the backup folder is found whatever it is named, and the recordings folder is not mistaken for it", async () => {
  const drive = await createSampleDrive();
  const folder = (await drive.listFolders()).find((f) => f.parents.length === 0);
  await drive.rename(folder.id, "My Notes Vault");
  await drive.createFolder("Empty newer folder");
  assert.equal((await loaded(drive)).backup.folder.name, "My Notes Vault");
});

test("no folder at all reads as an empty backup", async () => {
  const { backup, notes } = await loaded(new DemoDrive());
  assert.equal(backup.folder, null);
  assert.deepEqual(notes, []);
});

test("a broken file is counted and does not stop the rest", async () => {
  const drive = await createSampleDrive();
  const { backup } = await loaded(drive);
  await drive.createFile({ name: "junk.note", parentId: backup.folder.id, mimeType: "application/json" }, "not json");
  await drive.createFile({ name: "no-text.note", parentId: backup.folder.id, mimeType: "application/json" }, '{"uuid":"x","content":{}}');
  const again = await loaded(drive);
  assert.equal(again.unreadable, 2);
  assert.equal(again.notes.length, 7);
});

test("saving an edited note rewrites the file, renames it and keeps unknown fields", async () => {
  const { backup, drive, notes } = await sample();
  const note = byTitle(notes, "Groceries");
  const file = fileOf(drive, note);
  file.body = JSON.stringify({ ...JSON.parse(file.body), somethingNew: true });
  const reread = byTitle((await loaded(drive)).notes, "Groceries");

  reread.title = 'Shop: "weekly" / list';
  reread.content = { text: "- tea" };
  reread.lastModified = laterThan(reread.lastModified);
  await backup.saveNote(reread);

  const saved = JSON.parse(file.body);
  assert.equal(file.name, "Shop   weekly    list.note", "each run of unsafe characters becomes one space, as on the phone");
  assert.equal(saved.title, 'Shop: "weekly" / list');
  assert.deepEqual(saved.content, { text: "- tea" });
  assert.equal(saved.somethingNew, true);
  assert.equal(saved.uuid, "sample-4");
  assert.deepEqual(Object.keys(saved).slice(0, 4), ["formatVersion", "uuid", "title", "content"]);
  assert.ok(file.body.includes('\n    "uuid"'), "pretty-printed with four spaces, like the phone");
  assert.equal(file.appProperties.uuid, "sample-4", "the phone's hidden id stays on the file");
});

test("a new note gets a file tagged with its uuid", async () => {
  const { backup, drive } = await sample();
  const note = newNote(-1);
  note.title = "Fresh";
  await backup.saveNote(note);
  const file = fileOf(drive, note);
  assert.equal(file.name, "Fresh.note");
  assert.equal(file.appProperties.uuid, note.uuid);
  assert.equal(file.parents[0], backup.folder.id);
  assert.equal((await loaded(drive)).notes.length, 8);
});

test("the first save creates the backup folder when Drive has none", async () => {
  const { backup, drive } = await loaded(new DemoDrive());
  await backup.saveNote(newNote(0));
  assert.equal(backup.folder.name, "SecureNotes Backup");
  assert.equal((await loaded(drive)).notes.length, 1);
});

test("saving stops when Drive's copy changed or was deleted meanwhile", async () => {
  const { backup, drive, notes } = await sample();
  const [first, second] = notes;
  await drive.updateFile(first.fileId, { name: "x.note" }, "{}");
  await assert.rejects(backup.saveNote(first), (error) => error instanceof ConflictError && error.reason === "changed");
  await drive.trash(second.fileId);
  await assert.rejects(backup.saveNote(second), (error) => error instanceof ConflictError && error.reason === "deleted");
});

test("a note can be saved twice in a row", async () => {
  const { backup, notes } = await sample();
  await backup.saveNote(notes[0]);
  await backup.saveNote(notes[0]);
});

test("reminders are written in the phone's format", async () => {
  const { backup, drive } = await sample();
  const reminder = { ...newReminder(1000), text: "Water the plants", remindAt: 5000 };
  await backup.saveReminder(reminder);
  const file = fileOf(drive, reminder);
  assert.equal(file.name, "Reminder - Water the plants.note");
  assert.deepEqual(JSON.parse(file.body), {
    formatVersion: 1, type: "reminder", uuid: reminder.uuid, text: "Water the plants", remindAt: 5000, createdAt: 1000, lastModified: 1000,
  });
  const again = await loaded(drive);
  assert.equal(again.reminders.length, 4);
  assert.equal(again.notes.length, 7, "a reminder is not read as a note");
});

test("trashing removes a note from the next read", async () => {
  const { backup, drive, notes } = await sample();
  await backup.trash(notes[0]);
  assert.equal((await loaded(drive)).notes.length, 6);
});

test("a recording made here is stored with the details the phone needs", async () => {
  const { backup, drive, notes } = await sample();
  const note = byTitle(notes, "Groceries");
  const created = new Date(2026, 10, 26, 8, 41).getTime();
  const recording = await backup.addRecording(note, new Blob(["abc"], { type: "audio/mp4;codecs=mp4a.40.2" }), 1234.6, created);
  const file = fileOf(drive, recording);
  assert.equal(file.name, "Groceries - 2026-11-26 08.41.m4a");
  assert.equal(file.mimeType, "audio/mp4");
  assert.deepEqual(file.appProperties, { blobId: recording.uuid, noteUuid: "sample-4", durationMs: "1235", createdAt: String(created) });
  assert.equal(file.parents[0], backup.recordingsFolderId);
});

test("the recordings folder is created for the first recording", async () => {
  const drive = new DemoDrive();
  const backup = new Backup(drive);
  await backup.load();
  const note = newNote(0);
  await backup.saveNote(note);
  await backup.addRecording(note, new Blob(["abc"], { type: "audio/webm" }), 1000);
  const again = await loaded(drive);
  assert.equal(again.recordings.length, 1);
  assert.equal(again.recordings[0].noteUuid, note.uuid);
});

test("without visible properties a recording is matched to its note by name", async () => {
  const drive = await createSampleDrive();
  const { backup, notes } = await loaded(drive);
  await drive.createFile(
    { name: "Groceries - 2026-11-20 09.05.m4a", parentId: backup.recordingsFolderId, mimeType: "audio/mp4" },
    new Blob(["abc"]),
  );
  const found = (await loaded(drive)).recordings.find((r) => r.uuid === null);
  assert.equal(found.noteUuid, byTitle(notes, "Groceries").uuid);
  assert.equal(found.createdAt, new Date(2026, 10, 20, 9, 5).getTime());
  assert.equal(found.durationMs, 0);
});

test("copying recordings gives the copy its own files", async () => {
  const { backup, drive, notes, recordings } = await sample();
  const original = byTitle(notes, "Meeting with the architect");
  const copy = { ...newNote(0), title: titleOfCopy(original.title) };
  const copies = await backup.copyRecordings(recordings.filter((r) => r.noteUuid === original.uuid), copy);
  assert.equal(copies.length, 2);
  assert.equal(fileOf(drive, copies[0]).appProperties.noteUuid, copy.uuid);
  assert.notEqual(copies[0].uuid, recordings[0].uuid);
  assert.equal((await loaded(drive)).recordings.length, 5);
});

test("renaming the folder renames it in Drive", async () => {
  const { backup, drive } = await sample();
  await backup.renameFolder("Vault");
  assert.equal(drive.files.get(backup.folder.id).name, "Vault");
});

test("small rules", () => {
  assert.equal(fileNameFor('a/b:c*?"<>|d'), "a b c d");
  assert.equal(fileNameFor("   "), "Untitled");
  assert.equal(fileNameFor("x".repeat(100)).length, 80);
  assert.equal(laterThan(1000, 500), 1001);
  assert.equal(laterThan(1000, 2000), 2000);
  assert.equal(titleOfCopy("Plan"), "Plan (copy)");
  assert.equal(titleOfCopy(""), "");
  const note = { ...newNote(3, 42), title: "t" };
  assert.deepEqual(JSON.parse(encodeNote(note)), {
    formatVersion: 1, uuid: note.uuid, title: "t", content: { text: "" }, lastModified: 42, createdAt: 42, isFavorite: false, sortOrder: 3, lastOpenedAt: 42,
  });
});

test("a recording keeps its Drive file name, and the MP3 download is named after it", async () => {
  const { backup, notes, recordings } = await sample();
  assert.equal(recordings[0].name, "Meeting with the architect - sample.wav");
  const madeAt = new Date(2026, 10, 26, 8, 41).getTime();
  const made = await backup.addRecording(byTitle(notes, "Groceries"), new Blob(["x"], { type: "audio/mp4" }), 1000, madeAt);
  assert.equal(made.name, "Groceries - 2026-11-26 08.41.m4a");
  assert.equal(mp3NameOf(made.name), "Groceries - 2026-11-26 08.41.mp3");
  assert.equal(mp3NameOf("v1.2 notes - 2026-11-26 08.41.webm"), "v1.2 notes - 2026-11-26 08.41.mp3");
});
