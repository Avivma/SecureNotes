// Checks that need a real browser: typing into the editor and using the screens.
// Everything runs against the in-memory sample Drive; nothing leaves the tab.

import { createSampleDrive } from "../js/demo-drive.js";
import { RichEditor } from "../js/editor.js";
import { toMp3 } from "../js/mp3.js";
import { RTL_MARK } from "../js/richtext.js";
import { Store } from "../js/store.js";
import { h } from "../js/ui.js";
import { DriveView } from "../js/views/drive.js";
import { NotesView } from "../js/views/notes.js";
import { RecordingsView } from "../js/views/recordings.js";
import { RemindersView } from "../js/views/reminders.js";
import { SearchView } from "../js/views/search.js";

const report = document.getElementById("report");
const stage = document.getElementById("stage");
const results = [];
const tick = (ms = 0) => new Promise((resolve) => setTimeout(resolve, ms));

/** `body` may return a remark (for example why it had to skip), shown beside the name. */
async function check(name, body) {
  try {
    const remark = await body();
    results.push(`ok   ${name}${remark ? ` (${remark})` : ""}`);
  } catch (error) {
    results.push(`FAIL ${name}\n       ${error.message}`);
  }
}

function equal(actual, expected, what = "value") {
  const a = JSON.stringify(actual);
  const e = JSON.stringify(expected);
  if (a !== e) throw new Error(`${what}: expected ${e}, got ${a}`);
}

function truthy(value, what) {
  if (!value) throw new Error(`expected ${what}`);
}

// ── Catching downloads ──────────────────────────────────────────────
// The page hands a file to the browser by clicking a link to it. The checks
// take the file from that link instead of letting it land in Downloads.

const downloads = [];
document.addEventListener("click", (event) => {
  const link = event.target.closest?.("a[download]");
  if (!link) return;
  event.preventDefault();
  downloads.push({ name: link.download, file: fetch(link.href).then((response) => response.blob()) });
}, true);

/** The caught file whose name ends with `ending`. Waits for it, since making an MP3 takes a moment. */
async function downloaded(ending) {
  for (let waited = 0; waited < 10_000; waited += 50) {
    const at = downloads.findIndex((each) => each.name.endsWith(ending));
    if (at >= 0) {
      const [found] = downloads.splice(at, 1);
      return { name: found.name, file: await found.file };
    }
    await tick(50);
  }
  throw new Error(`no ${ending} file was downloaded`);
}

// ── Driving the editor like a keyboard ──────────────────────────────

/** Puts the caret (or a selection) on the first occurrence of `words`. */
function select(root, words, { caret = null } = {}) {
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  while (walker.nextNode()) {
    const at = walker.currentNode.data.indexOf(words);
    if (at < 0) continue;
    const start = caret === "start" ? at : caret === "end" ? at + words.length : at;
    const end = caret ? start : at + words.length;
    document.getSelection().setBaseAndExtent(walker.currentNode, start, walker.currentNode, end);
    return;
  }
  throw new Error(`"${words}" is not on screen in one piece`);
}

function caretAtEndOf(root, lineIndex) {
  const range = document.createRange();
  range.selectNodeContents(root.children[lineIndex]);
  range.collapse(false);
  document.getSelection().removeAllRanges();
  document.getSelection().addRange(range);
}

// A real key press reaches the editor as a "beforeinput" event, which is what these send.
// (document.execCommand skips that event in Chrome, so it cannot stand in for a keyboard.)
const press = (inputType, data = null) =>
  document.activeElement.dispatchEvent(new InputEvent("beforeinput", { inputType, data, bubbles: true, cancelable: true }));
const type = (text) => press("insertText", text);
const enter = () => press("insertParagraph");
const backspace = () => press("deleteContentBackward");

function newEditor(content) {
  const root = h("div.rich", { contenteditable: "true" });
  stage.replaceChildren(root);
  let changes = 0;
  const editor = new RichEditor(root, { onChange: () => changes++ });
  editor.setContent(content);
  root.focus();
  return { root, editor, changes: () => changes };
}

// ── Editor ──────────────────────────────────────────────────────────

await check("typing lands in the document and continues the format before it", async () => {
  const { root, editor } = newEditor({ text: "ab cd", spans: [{ type: "bold", start: 0, end: 2 }] });
  select(root, "ab", { caret: "end" });
  type("X");
  equal(editor.getContent(), { text: "abX cd", spans: [{ type: "bold", start: 0, end: 3 }] });
  type("Y");
  equal(editor.getText(), "abXY cd", "caret stays after the typed letter");
});

await check("the screen shows exactly the document's characters", async () => {
  const { root } = newEditor({ text: "Title\n- one\n\n2. two", spans: [{ type: "h1", start: 0, end: 6 }] });
  equal([...root.children].map((line) => line.textContent), ["Title", "- one", "", "2. two"]);
  truthy(root.children[0].classList.contains("h1"), "the heading class on the first line");
  truthy(root.children[1].querySelector(".marker.bullet"), "a bullet marker");
  truthy(root.children[3].querySelector(".marker.ordered"), "a number marker");
});

await check("Enter continues a list, and Enter on an empty item ends it", async () => {
  const { root, editor } = newEditor({ text: "- milk" });
  caretAtEndOf(root, 0);
  enter();
  equal(editor.getText(), "- milk\n- ");
  type("tea");
  equal(editor.getText(), "- milk\n- tea");
  enter();
  enter();
  equal(editor.getText(), "- milk\n- tea\n");
});

await check("Backspace deletes one character and joins lines", async () => {
  const { root, editor } = newEditor({ text: "ab\ncd" });
  select(root, "cd", { caret: "start" });
  backspace();
  equal(editor.getText(), "abcd");
  backspace();
  equal(editor.getText(), "acd");
});

await check("typing over a selection across lines replaces it", async () => {
  const { root, editor } = newEditor({ text: "one\ntwo\nthree" });
  const first = root.children[0].querySelector("span").firstChild;
  const last = root.children[2].querySelector("span").firstChild;
  document.getSelection().setBaseAndExtent(first, 1, last, 2);
  type("-");
  equal(editor.getText(), "o-ree");
});

await check("Hebrew: a new line keeps the side, and the mark goes once letters are typed", async () => {
  const { root, editor } = newEditor({ text: "- שלום" });
  caretAtEndOf(root, 0);
  enter();
  equal(editor.getText(), "- שלום\n- " + RTL_MARK);
  equal(root.children[1].dir, "rtl", "direction of the new empty item");
  type("ע");
  equal(editor.getText(), "- שלום\n- ע");
  backspace();
  equal(editor.getText(), "- שלום\n- " + RTL_MARK, "the mark comes back when the letters are erased");
});

await check("toolbar actions format the selection and can be undone", async () => {
  const { root, editor } = newEditor({ text: "hello world" });
  select(root, "world");
  editor.exec("bold");
  equal(editor.getContent().spans, [{ type: "bold", start: 6, end: 11 }]);
  equal(editor.state().bold, true, "bold shown as active");
  editor.exec("color", -11415706);
  equal(editor.getContent().spans.length, 2);
  editor.exec("undo");
  editor.exec("undo");
  equal(editor.getContent(), { text: "hello world" });
  editor.exec("redo");
  equal(editor.getContent().spans, [{ type: "bold", start: 6, end: 11 }]);
});

await check("a style picked with nothing selected applies to what is typed next", async () => {
  const { root, editor } = newEditor({ text: "ab" });
  caretAtEndOf(root, 0);
  await tick();
  editor.exec("italic");
  equal(editor.state().italic, true);
  type("c");
  equal(editor.getContent(), { text: "abc", spans: [{ type: "italic", start: 2, end: 3 }] });
});

await check("headings and lists apply to the caret's line", async () => {
  const { root, editor } = newEditor({ text: "one\ntwo" });
  select(root, "two", { caret: "end" });
  await tick();
  editor.exec("heading", "h2");
  editor.exec("bullet");
  equal(editor.getContent(), { text: "one\n- two", spans: [{ type: "h2", start: 4, end: 9 }] });
  type("!");
  equal(editor.getText(), "one\n- two!", "the caret moved with the marker");
});

await check("pasting inserts plain text, and cutting removes the selection", async () => {
  const { root, editor } = newEditor({ text: "ab" });
  caretAtEndOf(root, 0);
  const pasted = new DataTransfer();
  pasted.setData("text/plain", "1\r\n2");
  pasted.setData("text/html", "<b>1</b><script>x</script>");
  root.dispatchEvent(new ClipboardEvent("paste", { clipboardData: pasted, bubbles: true, cancelable: true }));
  equal(editor.getText(), "ab1\n2");
  select(root, "ab1");
  const cut = new DataTransfer();
  root.dispatchEvent(new ClipboardEvent("cut", { clipboardData: cut, bubbles: true, cancelable: true }));
  equal(editor.getText(), "\n2");
  equal(cut.getData("text/plain"), "ab1");
});

await check("search in the note counts and steps through matches", async () => {
  const { editor } = newEditor({ text: "Midnight at midnight\nmidnight" });
  equal(editor.find("midnight"), { index: 0, count: 3 });
  equal(editor.findStep(1), { index: 1, count: 3 });
  equal(editor.findStep(-1), { index: 0, count: 3 });
  equal(editor.find("zzz"), { index: -1, count: 0 });
});

await check("input that cannot be intercepted is read back from the screen", async () => {
  const { root, editor } = newEditor({ text: "ab cd", spans: [{ type: "bold", start: 0, end: 2 }] });
  select(root, "ab", { caret: "end" });
  document.execCommand("insertText", false, "X"); // changes the screen directly, like composed text does
  equal(editor.getContent(), { text: "abX cd", spans: [{ type: "bold", start: 0, end: 3 }] });
  type("Y");
  equal(editor.getText(), "abXY cd", "the caret is still in place");
});

await check("text that looks like markup stays text", async () => {
  const { root, editor } = newEditor({ text: "<img src=x onerror=alert(1)>" });
  equal(root.querySelector("img"), null, "no element was created from the note's text");
  equal(editor.getText(), "<img src=x onerror=alert(1)>");
});

// ── Screens ─────────────────────────────────────────────────────────

const drive = await createSampleDrive();
const store = new Store();
await store.start(drive, { isSample: true });
const failures = [];
const visited = [];
const app = {
  guard: async (action) => {
    try {
      return await action();
    } catch (error) {
      failures.push(error.message);
      return undefined;
    }
  },
  go: (hash) => visited.push(hash),
  lock: () => {},
};
const fileOf = (note) => drive.files.get(note.fileId);
const byTitle = (title) => store.notes.find((note) => note.title === title);
const clickDialog = async (label) => {
  await tick(20);
  const button = [...document.querySelectorAll("dialog button")].find((each) => each.textContent === label);
  truthy(button, `a dialog button "${label}"`);
  button.click();
  await tick(20);
};

const notes = new NotesView(store, app);
store.addEventListener("change", () => notes.refresh());
stage.replaceChildren(notes.el);
notes.show({ mode: "all" });
const cardTitles = () => [...notes.el.querySelectorAll(".card-title")].map((each) => each.textContent);
const card = (title) => [...notes.el.querySelectorAll(".card")].find((each) => each.querySelector(".card-title").textContent === title);
const statusText = () => notes.el.querySelector(".save-status").textContent;

await check("the list shows favorites first, in the phone's order", async () => {
  equal(cardTitles(), [
    "Manifesto for Midnight Creativity", "The Architecture of Midnight Silence", "Weekly Sync Meeting Notes", "Groceries",
    "רעיונות לסוף השבוע", "Meeting with the architect", "Violet Tower project",
  ]);
  equal(notes.el.querySelector(".title-input").value, "Manifesto for Midnight Creativity", "the first note is open");
});

await check("editing marks the note unsaved, and Save writes the phone's format to Drive", async () => {
  card("Groceries").querySelector(".card-open").click();
  const rich = notes.el.querySelector(".rich");
  rich.focus();
  caretAtEndOf(rich, 3);
  enter();
  type("tea");
  truthy(statusText().includes("Unsaved changes"), `"Unsaved changes", got "${statusText()}"`);
  truthy(card("Groceries").querySelector(".unsaved-dot"), "the unsaved dot on the card");
  const before = byTitle("Groceries").lastModified;
  notes.save();
  await tick(50);
  const saved = JSON.parse(fileOf(byTitle("Groceries")).body);
  equal(saved.content.text, "Groceries\n- milk\n- bread\n- eggs\n- tea");
  equal(saved.content.spans.map((span) => span.type), ["h1", "color", "strike"]);
  truthy(saved.lastModified > before, "a later lastModified");
  truthy(statusText().startsWith("Saved to Drive"), `"Saved to Drive", got "${statusText()}"`);
  equal(notes.el.querySelector(".rich").children.length, 5, "the editor kept its content after saving");
});

await check("renaming through the title renames the file", async () => {
  const title = notes.el.querySelector(".title-input");
  title.value = "Shopping";
  title.dispatchEvent(new Event("input"));
  truthy(card("Shopping"), "the list follows the title while typing");
  notes.save();
  await tick(50);
  equal(fileOf(byTitle("Shopping")).name, "Shopping.note");
});

await check("a note downloads as a text file: the words on screen with their line breaks, nothing else", async () => {
  const rich = notes.el.querySelector(".rich");
  rich.focus();
  caretAtEndOf(rich, 4);
  type("!");
  notes.el.querySelector('[aria-label="More options"]').click();
  [...notes.el.querySelectorAll(".menu button")].find((each) => each.textContent === "Download as text").click();
  const download = await downloaded(".txt");
  equal(download.name, "Shopping.txt");
  equal(download.file.type, "text/plain;charset=utf-8");
  equal(await download.file.text(), "Groceries\n- milk\n- bread\n- eggs\n- tea!", "the unsaved edit is in the file");
  backspace();
  truthy(statusText().startsWith("Saved to Drive"), "downloading does not save or change the note");
});

await check("starring moves a note between sections and saves it", async () => {
  card("Shopping").querySelector(".star").click();
  await tick(50);
  equal(cardTitles().slice(0, 3), ["Manifesto for Midnight Creativity", "The Architecture of Midnight Silence", "Shopping"]);
  equal(JSON.parse(fileOf(byTitle("Shopping")).body).isFavorite, true);
  card("Shopping").querySelector(".star").click();
  await tick(50);
  equal(cardTitles()[2], "Shopping", "an unfavorited note goes to the top of Others");
  equal(JSON.parse(fileOf(byTitle("Shopping")).body).isFavorite, false);
});

await check("Alt+Down on the handle moves a note down and saves the new order", async () => {
  card("Shopping").querySelector(".card-grip").dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowDown", altKey: true, bubbles: true }));
  await tick(80);
  equal(cardTitles().slice(2, 4), ["Weekly Sync Meeting Notes", "Shopping"]);
  const orders = store.section(false).map((note) => JSON.parse(fileOf(note).body).sortOrder);
  equal(orders, [0, 1, 2, 3, 4], "sort orders written to Drive");
});

await check("a new note is created in Drive on its first save, and an untouched one is dropped", async () => {
  notes.newNote();
  equal(cardTitles().length, 8);
  card("Shopping").querySelector(".card-open").click();
  equal(cardTitles().length, 7, "the untouched new note is gone");
  notes.newNote();
  const title = notes.el.querySelector(".title-input");
  title.value = "From the web";
  title.dispatchEvent(new Event("input"));
  notes.save();
  await tick(50);
  const note = byTitle("From the web");
  equal(fileOf(note).appProperties, { uuid: note.uuid });
  equal(cardTitles()[2], "From the web", "a new note sits at the top of Others");
});

await check("duplicate puts a copy right beneath, with its own recordings", async () => {
  card("Meeting with the architect").querySelector(".card-open").click();
  notes.el.querySelector('[aria-label="More options"]').click();
  [...notes.el.querySelectorAll(".menu button")].find((each) => each.textContent === "Duplicate").click();
  await tick(150);
  const titles = cardTitles();
  equal(titles[titles.indexOf("Meeting with the architect") + 1], "Meeting with the architect (copy)");
  equal(store.recordingsOf(byTitle("Meeting with the architect (copy)").uuid).length, 2);
  equal(store.recordings.length, 5);
});

await check("delete asks first, then moves the note and its recordings to the trash", async () => {
  const copy = byTitle("Meeting with the architect (copy)");
  notes.el.querySelector('[aria-label="More options"]').click();
  [...notes.el.querySelectorAll(".menu button")].find((each) => each.textContent === "Delete note").click();
  await clickDialog("Delete");
  await tick(80);
  equal(byTitle("Meeting with the architect (copy)"), undefined);
  equal(drive.files.get(copy.fileId).trashed, true);
  equal(store.recordings.length, 3);
});

await check("a change made elsewhere is caught before saving, and the choice is respected", async () => {
  card("Violet Tower project").querySelector(".card-open").click();
  const note = byTitle("Violet Tower project");
  const phoneCopy = { ...JSON.parse(fileOf(note).body), content: { text: "Edited on the phone" } };
  await drive.updateFile(note.fileId, { name: "Violet Tower project.note" }, JSON.stringify(phoneCopy));
  const rich = notes.el.querySelector(".rich");
  rich.focus();
  caretAtEndOf(rich, 0);
  type("!");
  notes.save();
  await clickDialog("Keep the other version");
  await tick(80);
  equal(JSON.parse(fileOf(byTitle("Violet Tower project")).body).content.text, "Edited on the phone");
  equal(notes.el.querySelector(".rich").textContent, "Edited on the phone", "the editor shows the other version");
});

await check("Recent lists the notes opened, latest first", async () => {
  notes.show({ mode: "recent" });
  equal(cardTitles().length, 5);
  equal(cardTitles()[0], "Violet Tower project");
  equal(notes.el.querySelector(".card-grip"), null, "no reorder handle in Recent");
  notes.show({ mode: "all" });
});

await check("search finds titles and text, and respects the scope", async () => {
  const search = new SearchView(store, app);
  stage.replaceChildren(search.el);
  search.show();
  const input = search.el.querySelector("input");
  input.value = "midnight";
  input.dispatchEvent(new Event("input"));
  equal(search.el.querySelectorAll(".result").length, 2);
  truthy(search.el.querySelector(".result mark"), "the match highlighted");
  [...search.el.querySelectorAll(".segmented button")].find((each) => each.textContent === "Content").click();
  equal(search.el.querySelectorAll(".result").length, 1, "only the note with the word in its text");
  input.value = "nothing-like-this";
  input.dispatchEvent(new Event("input"));
  truthy(search.el.textContent.includes("No results found."), "the empty message");
});

await check("Esc on Search clears what was typed, and a second Esc returns to the notes", async () => {
  const search = new SearchView(store, app);
  stage.replaceChildren(search.el);
  search.show();
  const input = search.el.querySelector("input");
  const esc = (target) => target.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true }));
  input.value = "midnight";
  input.dispatchEvent(new Event("input"));
  esc(input);
  equal(input.value, "");
  equal(search.el.querySelectorAll(".result").length, 0, "the results are gone with the text");
  equal(visited, [], "still on Search after the first Esc");
  esc(search.el.querySelector(".segmented button"));
  equal(visited, ["#/notes"], "Esc with nothing typed goes to All notes, from anywhere on the screen");
});

await check("a reminder can be added, changed and deleted", async () => {
  const reminders = new RemindersView(store, app);
  store.addEventListener("change", () => reminders.refresh());
  stage.replaceChildren(reminders.el);
  reminders.show();
  equal(reminders.el.querySelectorAll(".reminder").length, 3);
  equal(reminders.el.querySelectorAll(".reminder.passed").length, 1);
  [...reminders.el.querySelectorAll("button")].find((each) => each.textContent === "New reminder").click();
  reminders.el.querySelector("#reminder-text").value = "Water the plants";
  reminders.el.querySelector("form").requestSubmit();
  await tick(50);
  const added = store.reminders.find((each) => each.text === "Water the plants");
  truthy(added, "the new reminder in the store");
  equal(JSON.parse(drive.files.get(added.fileId).body).type, "reminder");
  truthy(added.remindAt > Date.now(), "a time in the future");

  [...reminders.el.querySelectorAll(".reminder")].find((each) => each.textContent.includes("Water the plants")).click();
  [...reminders.el.querySelectorAll("button")].find((each) => each.textContent === "Delete reminder").click();
  await clickDialog("Delete");
  await tick(50);
  equal(store.reminders.length, 3);
  equal(drive.files.get(added.fileId).trashed, true);
});

await check("a reminder in the past is refused", async () => {
  const reminders = new RemindersView(store, app);
  stage.replaceChildren(reminders.el);
  reminders.show();
  [...reminders.el.querySelectorAll("button")].find((each) => each.textContent === "New reminder").click();
  reminders.el.querySelector("#reminder-text").value = "Too late";
  reminders.el.querySelector("#reminder-time").value = "2020-01-01T10:00";
  reminders.el.querySelector("form").requestSubmit();
  await tick(30);
  equal(reminders.el.querySelector(".field-hint").textContent, "Pick a time in the future.");
  equal(store.reminders.some((each) => each.text === "Too late"), false);
});

await check("recordings are grouped by note and can be deleted", async () => {
  const recordings = new RecordingsView(store, app);
  store.addEventListener("change", () => recordings.refresh());
  stage.replaceChildren(recordings.el);
  recordings.show({ note: byTitle("Shopping").uuid });
  const groups = [...recordings.el.querySelectorAll(".recording-group")];
  equal(groups.map((group) => group.querySelector("h2").textContent), ["Shopping", "Weekly Sync Meeting Notes", "Meeting with the architect"]);
  equal(groups.map((group) => group.querySelectorAll(".recording").length), [0, 1, 2]);
  groups[1].querySelector('[aria-label="Delete recording"]').click();
  await clickDialog("Delete");
  await tick(50);
  equal(store.recordings.length, 2);
});

await check("a recording downloads as an MP3 file with the same sound", async () => {
  const recordings = new RecordingsView(store, app);
  stage.replaceChildren(recordings.el);
  recordings.show();
  const mp3Button = () => recordings.el.querySelector('[aria-label="Download as MP3"]');
  const recording = store.recordings.find((each) => each.fileId === recordings.el.querySelector(".recording").dataset.file);
  mp3Button().click();
  truthy(mp3Button().disabled, "the buttons wait while one recording is converted");
  const download = await downloaded(".mp3");
  equal(download.name, "Meeting with the architect - sample.mp3");
  equal(download.file.type, "audio/mpeg");
  const bytes = new Uint8Array(await download.file.arrayBuffer());
  truthy(bytes[0] === 0xff && (bytes[1] & 0xe0) === 0xe0, "an MP3 frame at the start of the file");
  // Played back, it is as long and as loud as the sample tone it came from.
  const sound = await new OfflineAudioContext(1, 1, 44_100).decodeAudioData(bytes.buffer);
  const length = Math.round(sound.duration * 1000);
  truthy(Math.abs(length - recording.durationMs) < 200, `about ${recording.durationMs} ms of sound, got ${length}`);
  const samples = sound.getChannelData(0);
  const loudness = Math.sqrt(samples.reduce((sum, sample) => sum + sample * sample, 0) / samples.length);
  truthy(loudness > 0.08 && loudness < 0.2, `the tone's loudness (about 0.13), got ${loudness.toFixed(3)}`);
  await tick(20);
  equal(mp3Button().disabled, false, "the buttons are free again");
});

await check("a recording in the phone's format (AAC sound in an MP4 file) becomes an MP3 too", async () => {
  const seconds = 1.5;
  const clip = await toneInPhoneFormat(seconds);
  if (!clip) return "SKIPPED: this browser could not record a test clip in that format";
  const mp3 = await toMp3(clip);
  const sound = await new OfflineAudioContext(1, 1, 44_100).decodeAudioData(await mp3.arrayBuffer());
  truthy(Math.abs(sound.duration - seconds) < 0.4, `about ${seconds} s of sound, got ${sound.duration.toFixed(2)}`);
  const samples = sound.getChannelData(0);
  const loudness = Math.sqrt(samples.reduce((sum, sample) => sum + sample * sample, 0) / samples.length);
  truthy(loudness > 0.07, `the tone can be heard (loudness about 0.14), got ${loudness.toFixed(3)}`);
});

/**
 * A tone recorded by the browser as AAC in an MP4 file, which is what the
 * phone's recordings are. Null if this browser cannot record that, or will not
 * make sound before someone clicks on the page.
 */
async function toneInPhoneFormat(seconds) {
  const type = "audio/mp4;codecs=mp4a.40.2";
  if (!globalThis.MediaRecorder?.isTypeSupported(type)) return null;
  const context = new AudioContext();
  await Promise.race([context.resume(), tick(500)]);
  if (context.state !== "running") {
    context.close();
    return null;
  }
  const tone = new OscillatorNode(context, { frequency: 330 });
  const output = new MediaStreamAudioDestinationNode(context);
  tone.connect(new GainNode(context, { gain: 0.2 })).connect(output);
  tone.start();
  const recorder = new MediaRecorder(output.stream, { mimeType: type });
  const pieces = [];
  recorder.addEventListener("dataavailable", (event) => pieces.push(event.data));
  const stopped = new Promise((resolve) => recorder.addEventListener("stop", resolve));
  recorder.start();
  await tick(seconds * 1000);
  recorder.stop();
  await stopped;
  await context.close();
  return new Blob(pieces, { type: "audio/mp4" });
}

await check("the Drive screen shows the folder and what is not saved", async () => {
  const driveView = new DriveView(store, app);
  stage.replaceChildren(driveView.el);
  driveView.show();
  truthy(driveView.el.textContent.includes("SecureNotes Backup"), "the folder name");
  truthy(driveView.el.textContent.includes("Everything is saved"), "the saved state");
  equal(driveView.el.querySelector(".callout.warn"), null, "no warning when every file's label is visible");
});

await check("no action failed along the way", async () => {
  equal(failures, []);
});

const failed = results.filter((line) => line.startsWith("FAIL")).length;
report.textContent = `${results.join("\n")}\n\n${results.length - failed} passed, ${failed} failed`;
report.dataset.done = "true";
