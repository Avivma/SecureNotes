import test from "node:test";
import assert from "node:assert/strict";
import {
  RTL_MARK, argbOf, clearInline, contentFromDoc, cssColor, deleteRange, docFromContent, docText,
  findMatches, insertParagraph, insertText, lineDirection, markerOf, migrateLegacyLists, plainText, rangeState,
  setColor, setHeading, toggleInline, toggleList,
} from "../js/richtext.js";

const doc = (text, spans = []) => docFromContent({ text, spans });
const roundTrip = (content) => contentFromDoc(docFromContent(content));

test("round trip keeps the phone's content exactly", () => {
  const content = {
    text: "Groceries\n- milk\nplain",
    spans: [
      { type: "h1", start: 0, end: 10 },
      { type: "color", start: 12, end: 16, argb: -11415706 },
      { type: "bold", start: 17, end: 22 },
    ],
  };
  assert.deepEqual(roundTrip(content), content);
});

test("content without formatting has no spans key, like the phone writes it", () => {
  assert.deepEqual(roundTrip({ text: "hello" }), { text: "hello" });
});

test("a style over several lines is stored as one range", () => {
  const content = { text: "ab\ncd", spans: [{ type: "bold", start: 0, end: 5 }] };
  assert.deepEqual(roundTrip(content), content);
});

test("equal ranges are ordered like the phone orders them", () => {
  const spans = roundTrip({
    text: "abcd",
    spans: [{ type: "strike", start: 0, end: 2 }, { type: "color", start: 0, end: 2, argb: -1 }, { type: "bold", start: 0, end: 2 }],
  }).spans;
  assert.deepEqual(spans.map((s) => s.type), ["bold", "color", "strike"]);
});

test("a heading on the last line ends at the end of the text", () => {
  assert.deepEqual(contentFromDoc(setHeading(doc("a\nb"), 2, 2, "h2")).spans, [{ type: "h2", start: 2, end: 3 }]);
});

test("typing continues the format of the letter before it", () => {
  const { doc: next, caret } = insertText(doc("ab cd", [{ type: "bold", start: 0, end: 2 }]), 2, 2, "X");
  assert.equal(caret, 3);
  assert.deepEqual(contentFromDoc(next), { text: "abX cd", spans: [{ type: "bold", start: 0, end: 3 }] });
});

test("typing before a bold word is not bold", () => {
  const next = insertText(doc("ab", [{ type: "bold", start: 1, end: 2 }]), 1, 1, "X").doc;
  assert.deepEqual(contentFromDoc(next).spans, [{ type: "bold", start: 2, end: 3 }]);
});

test("typing over a selection replaces it", () => {
  const { doc: next, caret } = insertText(doc("hello world"), 0, 5, "bye");
  assert.equal(docText(next), "bye world");
  assert.equal(caret, 3);
});

test("pasting several lines splits the line and keeps the heading on the first", () => {
  const next = insertText(doc("Title", [{ type: "h1", start: 0, end: 5 }]), 5, 5, "\r\nx\ny").doc;
  assert.deepEqual(contentFromDoc(next), { text: "Title\nx\ny", spans: [{ type: "h1", start: 0, end: 6 }] });
});

test("Enter at the end of a heading starts a normal line", () => {
  const { doc: next, caret } = insertParagraph(doc("Title", [{ type: "h1", start: 0, end: 5 }]), 5, 5);
  assert.equal(caret, 6);
  assert.deepEqual(contentFromDoc(next).spans, [{ type: "h1", start: 0, end: 6 }]);
});

test("Enter at the start of a heading pushes the heading down", () => {
  const next = insertParagraph(doc("Title", [{ type: "h1", start: 0, end: 5 }]), 0, 0).doc;
  assert.deepEqual(contentFromDoc(next), { text: "\nTitle", spans: [{ type: "h1", start: 1, end: 6 }] });
});

test("Enter continues a bullet list", () => {
  const { doc: next, caret } = insertParagraph(doc("- milk"), 6, 6);
  assert.equal(docText(next), "- milk\n- ");
  assert.equal(caret, 9);
});

test("Enter continues a numbered list with the next number", () => {
  assert.equal(docText(insertParagraph(doc("9. nine"), 7, 7).doc), "9. nine\n10. ");
});

test("Enter on an empty list item ends the list", () => {
  const { doc: next, caret } = insertParagraph(doc("- milk\n- "), 9, 9);
  assert.equal(docText(next), "- milk\n");
  assert.equal(caret, 7);
});

test("Enter under a right-to-left line starts the new line with the mark", () => {
  const { doc: next, caret } = insertParagraph(doc("- שלום"), 6, 6);
  assert.equal(docText(next), "- שלום\n- " + RTL_MARK);
  assert.equal(caret, 10);
});

test("Enter on an empty right-to-left item ends the list and keeps the side", () => {
  const { doc: next, caret } = insertParagraph(doc("- שלום\n- " + RTL_MARK), 10, 10);
  assert.equal(docText(next), "- שלום\n" + RTL_MARK);
  assert.equal(caret, 8);
});

test("the mark is removed once the line has letters of its own", () => {
  const { doc: next, caret } = insertText(doc("- " + RTL_MARK), 3, 3, "ש");
  assert.equal(docText(next), "- ש");
  assert.equal(caret, 3);
});

test("erasing the last letters of a right-to-left line puts the mark back", () => {
  const { doc: next, caret } = deleteRange(doc("- ש"), 2, 3);
  assert.equal(docText(next), "- " + RTL_MARK);
  assert.equal(caret, 3);
});

test("backspace on the mark alone also deletes the character before it", () => {
  const { doc: next, caret } = deleteRange(doc("ab\n" + RTL_MARK), 3, 4);
  assert.equal(docText(next), "ab");
  assert.equal(caret, 2);
});

test("deleting a line break joins the lines and keeps the first line's heading", () => {
  const next = deleteRange(doc("Title\nrest", [{ type: "h1", start: 0, end: 6 }]), 5, 6).doc;
  assert.deepEqual(contentFromDoc(next), { text: "Titlerest", spans: [{ type: "h1", start: 0, end: 9 }] });
});

test("backspace at the start of a heading under an empty line keeps the heading", () => {
  const next = deleteRange(doc("\nTitle", [{ type: "h2", start: 1, end: 6 }]), 0, 1).doc;
  assert.deepEqual(contentFromDoc(next), { text: "Title", spans: [{ type: "h2", start: 0, end: 5 }] });
});

test("'# ' and '## ' at the start of a line make a heading", () => {
  const h1 = insertText(doc("#"), 1, 1, " ");
  assert.equal(docText(h1.doc), "");
  assert.equal(h1.caret, 0);
  assert.equal(h1.doc.lines[0].h, "h1");
  assert.equal(insertText(doc(RTL_MARK + "##"), 3, 3, " ").doc.lines[0].h, "h2");
  assert.equal(insertText(doc("a #"), 3, 3, " ").doc.lines[0].h, null);
});

test("toggling a style applies it, and removes it when it covers the whole range", () => {
  const bold = toggleInline(doc("hello"), 0, 5, "b");
  assert.deepEqual(contentFromDoc(bold).spans, [{ type: "bold", start: 0, end: 5 }]);
  assert.equal(contentFromDoc(toggleInline(bold, 1, 3, "b")).spans.length, 2);
  const partly = toggleInline(doc("hello", [{ type: "bold", start: 0, end: 2 }]), 0, 5, "b");
  assert.deepEqual(contentFromDoc(partly).spans, [{ type: "bold", start: 0, end: 5 }]);
});

test("clear formatting removes the styles and keeps the color", () => {
  const styled = doc("abcd", [{ type: "strike", start: 0, end: 2 }, { type: "color", start: 0, end: 4, argb: -16711936 }]);
  assert.deepEqual(contentFromDoc(clearInline(styled, 0, 4)).spans, [{ type: "color", start: 0, end: 4, argb: -16711936 }]);
});

test("color is set and reset", () => {
  const red = setColor(doc("abc"), 0, 2, argbOf("#ff6b6b"));
  assert.deepEqual(contentFromDoc(red).spans, [{ type: "color", start: 0, end: 2, argb: argbOf("#ff6b6b") }]);
  assert.equal(contentFromDoc(setColor(red, 0, 3, null)).spans, undefined);
  assert.equal(cssColor(-11415706), "#51cf66");
  assert.equal(argbOf("#51cf66"), -11415706);
});

test("list toggle adds markers to every touched line and moves the selection", () => {
  const { doc: next, start, end } = toggleList(doc("a\nb"), 0, 3, "bullet");
  assert.equal(docText(next), "- a\n- b");
  assert.deepEqual([start, end], [2, 7]);
});

test("list toggle removes markers when every line already has them", () => {
  assert.equal(docText(toggleList(doc("- a\n- b"), 0, 7, "bullet").doc), "a\nb");
});

test("numbering continues from the numbered line above, and replaces bullets", () => {
  assert.equal(docText(toggleList(doc("3. x\n- a\n- b"), 5, 11, "ordered").doc), "3. x\n4. a\n5. b");
});

test("markers are recognised only when complete", () => {
  assert.deepEqual(markerOf("- a"), { type: "bullet", length: 2 });
  assert.deepEqual(markerOf("12. a"), { type: "ordered", length: 4, number: 12 });
  assert.equal(markerOf("-a"), null);
  assert.equal(markerOf("1.a"), null);
});

test("the toolbar state reflects the selection", () => {
  const state = rangeState(doc("- hello", [{ type: "bold", start: 2, end: 7 }, { type: "h2", start: 0, end: 7 }]), 2, 7);
  assert.deepEqual(state, { bold: true, italic: false, underline: false, strike: false, color: null, heading: "h2", list: "bullet" });
  assert.equal(rangeState(doc("ab", [{ type: "bold", start: 0, end: 1 }]), 0, 2).bold, false);
  assert.equal(rangeState(doc("ab", [{ type: "bold", start: 0, end: 1 }]), 1, 1).bold, true);
  assert.equal(rangeState(doc("ab"), 1, 1, "i").italic, true);
});

test("direction follows the phone's rule", () => {
  assert.equal(lineDirection("abc"), "ltr");
  assert.equal(lineDirection("abc ש"), "rtl");
  assert.equal(lineDirection(RTL_MARK), "rtl");
});

test("old notes with list ranges get text markers", () => {
  const migrated = migrateLegacyLists({
    text: "a\nb",
    spans: [{ type: "bullet", start: 0, end: 1 }, { type: "ordered", start: 2, end: 3, number: 1 }, { type: "bold", start: 2, end: 3 }],
  });
  assert.deepEqual(migrated, { text: "- a\n1. b", spans: [{ type: "bold", start: 7, end: 8 }] });
});

test("unknown content shapes do not crash", () => {
  assert.equal(docText(docFromContent(undefined)), "");
  assert.equal(docText(docFromContent({ text: "a", spans: [{ type: "bold", start: -5, end: 99 }] })), "a");
});

test("find is case-insensitive and returns every match", () => {
  assert.deepEqual(findMatches("Midnight at midnight", "MIDNIGHT"), [0, 12]);
  assert.deepEqual(findMatches("abc", ""), []);
});

test("plain text keeps the words, line breaks and list markers, and nothing else", () => {
  const content = {
    text: `Title\n- one\n\n${RTL_MARK}- \nשלום  עולם\n`,
    spans: [{ type: "h1", start: 0, end: 6 }, { type: "bold", start: 8, end: 11 }, { type: "color", start: 16, end: 20, argb: -38037 }],
  };
  assert.equal(plainText(content), "Title\n- one\n\n- \nשלום  עולם\n");
});

test("plain text of an old note shows its lists as markers, like the phone does on opening", () => {
  const old = { text: "milk\nbread", spans: [{ type: "bullet", start: 0, end: 4 }, { type: "bullet", start: 5, end: 10 }] };
  assert.equal(plainText(old), "- milk\n- bread");
});

test("plain text of a note without text is empty", () => {
  assert.equal(plainText({}), "");
  assert.equal(plainText(undefined), "");
});
