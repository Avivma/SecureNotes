// The note's rich text as a document the editor can change, and the rules the
// phone's editor follows (lists, headings, right-to-left lines), so a note
// edited here reads the same there. No DOM in this file.
//
// Stored form (what the phone writes): { text, spans: [{ type, start, end, argb? }] }.
// Working form: one entry per line, with one format key per character.

export const RTL_MARK = "‏";
export const PLAIN = "";
export const BULLET_MARKER = "- ";

const FLAGS = ["b", "i", "u", "s"];
const FLAG_OF_TYPE = { bold: "b", italic: "i", underline: "u", strike: "s" };
const TYPE_OF_FLAG = { b: "bold", i: "italic", u: "underline", s: "strike" };
/** The phone sorts equal ranges by class name; this is that order. */
const TYPE_ORDER = ["bold", "color", "h1", "h2", "italic", "strike", "underline"];

const RTL_CHAR = /[֐-ࣿיִ-﷿ﹰ-ﻼ‏]/;
const LETTER = /\p{L}/u;

// ── Format keys ─────────────────────────────────────────────────────
// A character's format is a short string such as "bi#-11415706": its flags,
// then "#" and the color (a signed ARGB number, as the phone stores it).

export function fmtKey({ b, i, u, s, c }) {
  return (b ? "b" : "") + (i ? "i" : "") + (u ? "u" : "") + (s ? "s" : "") + (c == null ? "" : "#" + c);
}

export function fmtOf(key) {
  const hash = key.indexOf("#");
  const flags = hash < 0 ? key : key.slice(0, hash);
  return {
    b: flags.includes("b"),
    i: flags.includes("i"),
    u: flags.includes("u"),
    s: flags.includes("s"),
    c: hash < 0 ? null : Number(key.slice(hash + 1)),
  };
}

function withFlag(key, flag, on) {
  const format = fmtOf(key);
  format[flag] = on;
  return fmtKey(format);
}

function withColor(key, argb) {
  return fmtKey({ ...fmtOf(key), c: argb });
}

/** "#RRGGBB" for a stored ARGB number. */
export function cssColor(argb) {
  return "#" + ((argb >>> 0) & 0xffffff).toString(16).padStart(6, "0");
}

/** The stored ARGB number (opaque) for "#RRGGBB". */
export function argbOf(css) {
  return (0xff000000 | parseInt(css.slice(1), 16)) | 0;
}

// ── Stored form ↔ working form ──────────────────────────────────────

const line = (h, text, f) => ({ h, text, f });
const fill = (text, key) => new Array(text.length).fill(key);

export function docFromContent(content) {
  const text = typeof content?.text === "string" ? content.text : "";
  const spans = Array.isArray(content?.spans) ? content.spans : [];
  const formats = Array.from({ length: text.length }, () => ({ b: false, i: false, u: false, s: false, c: null }));
  const headingAt = new Map(); // line start → level

  for (const span of spans) {
    const start = clamp(span.start, 0, text.length);
    const end = clamp(span.end, 0, text.length);
    if (span.type === "h1" || span.type === "h2") {
      headingAt.set(lineStartOf(text, start), span.type);
    } else if (FLAG_OF_TYPE[span.type]) {
      for (let i = start; i < end; i++) formats[i][FLAG_OF_TYPE[span.type]] = true;
    } else if (span.type === "color" && Number.isInteger(span.argb)) {
      for (let i = start; i < end; i++) formats[i].c = span.argb;
    }
  }

  const lines = [];
  let start = 0;
  for (const lineText of text.split("\n")) {
    const keys = [];
    for (let i = 0; i < lineText.length; i++) keys.push(fmtKey(formats[start + i]));
    lines.push(line(headingAt.get(start) ?? null, lineText, keys));
    start += lineText.length + 1;
  }
  return { lines };
}

export function docText(doc) {
  return doc.lines.map((l) => l.text).join("\n");
}

export function contentFromDoc(doc) {
  const text = docText(doc);
  // One format per character of the whole text; a line break takes a format
  // only when both its neighbours share it, so a style that runs over several
  // lines is stored as one range, the way the phone stores it.
  const keys = [];
  doc.lines.forEach((l, index) => {
    if (index > 0) keys.push(null);
    keys.push(...l.f);
  });
  const formats = keys.map((key) => (key === null ? null : fmtOf(key)));
  const has = (i, test) => {
    if (formats[i] !== null) return test(formats[i]);
    const before = formats[i - 1];
    const after = formats[i + 1];
    return Boolean(before && after && test(before) && test(after));
  };

  const spans = [];
  for (const flag of FLAGS) {
    collectRuns(formats.length, (i) => (has(i, (f) => f[flag]) ? 1 : null))
      .forEach(([start, end]) => spans.push({ type: TYPE_OF_FLAG[flag], start, end }));
  }
  collectRuns(formats.length, (i) => {
    if (formats[i] !== null) return formats[i].c;
    const before = formats[i - 1];
    const after = formats[i + 1];
    return before && after && before.c !== null && before.c === after.c ? before.c : null;
  }).forEach(([start, end, argb]) => spans.push({ type: "color", start, end, argb }));

  let start = 0;
  doc.lines.forEach((l, index) => {
    const isLast = index === doc.lines.length - 1;
    // A heading covers its line including the line break, as on the phone.
    if (l.h) spans.push({ type: l.h, start, end: start + l.text.length + (isLast ? 0 : 1) });
    start += l.text.length + 1;
  });

  spans.sort((a, b) => a.start - b.start || a.end - b.end || TYPE_ORDER.indexOf(a.type) - TYPE_ORDER.indexOf(b.type));
  return spans.length > 0 ? { text, spans } : { text };
}

/** Ranges [start, end, value) of consecutive positions with the same non-null value. */
function collectRuns(length, valueAt) {
  const runs = [];
  let runStart = 0;
  let current = null;
  for (let i = 0; i <= length; i++) {
    const value = i < length ? valueAt(i) : null;
    if (value !== current) {
      if (current !== null) runs.push([runStart, i, current]);
      runStart = i;
      current = value;
    }
  }
  return runs;
}

/**
 * Notes saved before lists became text markers hold "bullet" / "ordered"
 * ranges. The phone turns them into "- " / "N. " at the start of the line when
 * it opens the note; this does the same.
 */
export function migrateLegacyLists(content) {
  const spans = Array.isArray(content?.spans) ? content.spans : [];
  const legacy = spans.filter((span) => span.type === "bullet" || span.type === "ordered");
  if (legacy.length === 0) return content;

  const insertions = [];
  for (const span of legacy) {
    const at = lineStartOf(content.text, clamp(span.start, 0, content.text.length));
    if (span.type === "ordered") insertions.push({ at, marker: `${span.number}. ` });
    else if (!content.text.startsWith(BULLET_MARKER, at)) insertions.push({ at, marker: BULLET_MARKER });
  }
  insertions.sort((a, b) => b.at - a.at);

  let text = content.text;
  for (const { at, marker } of insertions) text = text.slice(0, at) + marker + text.slice(at);
  const shifted = (position) => position + insertions.reduce((sum, ins) => sum + (ins.at <= position ? ins.marker.length : 0), 0);
  const kept = spans
    .filter((span) => span.type !== "bullet" && span.type !== "ordered")
    .map((span) => ({ ...span, start: shifted(span.start), end: shifted(span.end) }));
  return { ...content, text, spans: kept };
}

// ── Positions ───────────────────────────────────────────────────────

export function docLength(doc) {
  return doc.lines.reduce((sum, l) => sum + l.text.length, 0) + doc.lines.length - 1;
}

/** The line and column of a text offset. */
export function locate(doc, offset) {
  let remaining = clamp(offset, 0, docLength(doc));
  for (let index = 0; index < doc.lines.length; index++) {
    const length = doc.lines[index].text.length;
    if (remaining <= length) return { line: index, col: remaining };
    remaining -= length + 1;
  }
  const last = doc.lines.length - 1;
  return { line: last, col: doc.lines[last].text.length };
}

export function offsetOf(doc, lineIndex, col) {
  let offset = 0;
  for (let index = 0; index < lineIndex; index++) offset += doc.lines[index].text.length + 1;
  return offset + col;
}

// ── Lines: list markers and direction ───────────────────────────────

/** The list marker at the start of a line: "- " or "N. ". Only a complete marker counts. */
export function markerOf(text) {
  if (text.startsWith(BULLET_MARKER)) return { type: "bullet", length: BULLET_MARKER.length };
  const match = /^(\d{1,9})\. /.exec(text);
  return match ? { type: "ordered", length: match[0].length, number: Number(match[1]) } : null;
}

const isRtlChar = (char) => RTL_CHAR.test(char);
const isLetter = (char) => char !== RTL_MARK && (isRtlChar(char) || LETTER.test(char));
const hasOwnLetters = (text) => [...text].some(isLetter);
const isBlank = (text) => [...text].every((char) => char === RTL_MARK);

/** The phone's rule: a line with any right-to-left character (or the mark) is right-to-left. */
export function lineDirection(text) {
  return RTL_CHAR.test(text) ? "rtl" : "ltr";
}

// ── Text changes ────────────────────────────────────────────────────

/** Replaces [start, end) with `insert`, whose characters get the format `key`. No editor rules applied. */
export function replaceRange(doc, start, end, insert = "", key = PLAIN) {
  const a = locate(doc, start);
  const b = locate(doc, end);
  const first = doc.lines[a.line];
  const last = doc.lines[b.line];
  const head = { text: first.text.slice(0, a.col), f: first.f.slice(0, a.col) };
  const tail = { text: last.text.slice(b.col), f: last.f.slice(b.col) };
  const parts = insert.split("\n");

  let replaced;
  if (parts.length === 1) {
    // Lines joined by a deletion: the heading of the line whose start survives stays.
    const h = head.text.length > 0 || a.line === b.line ? first.h : last.h;
    replaced = [line(h, head.text + parts[0] + tail.text, [...head.f, ...fill(parts[0], key), ...tail.f])];
  } else {
    const firstH = head.text.length + parts[0].length > 0 ? first.h : null;
    const lastPart = parts[parts.length - 1];
    // Text pushed down by a line break keeps the heading it had.
    const tailH = tail.text.length > 0 ? last.h : null;
    replaced = [
      line(firstH, head.text + parts[0], [...head.f, ...fill(parts[0], key)]),
      ...parts.slice(1, -1).map((part) => line(null, part, fill(part, key))),
      line(tailH, lastPart + tail.text, [...fill(lastPart, key), ...tail.f]),
    ];
  }
  const lines = [...doc.lines.slice(0, a.line), ...replaced, ...doc.lines.slice(b.line + 1)];
  return { doc: { lines }, caret: offsetOf(doc, a.line, a.col) + insert.length };
}

/** The format new text takes at `offset`: that of the character before it on the line. */
export function typingFormat(doc, offset) {
  const { line: index, col } = locate(doc, offset);
  const l = doc.lines[index];
  if (col > 0) return l.f[col - 1];
  return l.f.length > 0 ? l.f[0] : PLAIN;
}

/** Typing or pasting: replaces [start, end) with `text`, then applies the editor's rules. */
export function insertText(doc, start, end, text, key = typingFormat(doc, start)) {
  let { doc: next, caret } = replaceRange(doc, start, end, text.replace(/\r\n?/g, "\n"), key);
  if (text === " ") {
    const shortcut = applyHeadingShortcut(next, caret);
    if (shortcut) ({ doc: next, caret } = shortcut);
  }
  return removeMarksFromWrittenLines(next, start, caret, caret);
}

/** Enter: a new line that continues a list and keeps the direction of the line above. */
export function insertParagraph(doc, start, end) {
  let { doc: next, caret } = replaceRange(doc, start, end, "");
  const at = locate(next, caret);
  const current = next.lines[at.line];
  const marker = markerOf(current.text);

  if (marker && at.col >= marker.length && isBlank(current.text.slice(marker.length, at.col))) {
    // Enter on an empty list item ends the list: the marker goes, no new line.
    const lineStart = offsetOf(next, at.line, 0);
    ({ doc: next, caret } = replaceRange(next, lineStart, lineStart + at.col, ""));
  } else {
    ({ doc: next, caret } = replaceRange(next, caret, caret, "\n"));
    if (marker && at.col >= marker.length) {
      const nextMarker = marker.type === "bullet" ? BULLET_MARKER : `${marker.number + 1}. `;
      ({ doc: next, caret } = replaceRange(next, caret, caret, nextMarker));
    }
  }
  return continueDirectionFromLineAbove(next, caret);
}

/** Backspace, Delete, cut: removes [start, end), then applies the editor's rules. */
export function deleteRange(doc, start, end) {
  if (end <= start) return { doc, caret: start };
  const removed = docText(doc).slice(start, end);
  let { doc: next, caret } = replaceRange(doc, start, end, "");

  if (removed === RTL_MARK && caret > 0) {
    // The mark is invisible, so deleting only it would look like nothing happened.
    ({ doc: next, caret } = replaceRange(next, caret - 1, caret, ""));
  } else if (!removed.includes("\n") && [...removed].some(isRtlChar)) {
    ({ doc: next, caret } = keepDirectionOfEmptiedLine(next, caret));
  }
  return removeMarksFromWrittenLines(next, caret, caret, caret);
}

/** A right-to-left line that lost its last letters gets the mark, so it stays on the right. */
function keepDirectionOfEmptiedLine(doc, caret) {
  const at = locate(doc, caret);
  const text = doc.lines[at.line].text;
  if (hasOwnLetters(text) || text.includes(RTL_MARK)) return { doc, caret };
  return insertMark(doc, at.line, caret);
}

/** A new empty line under a right-to-left line starts with the mark. */
function continueDirectionFromLineAbove(doc, caret) {
  const at = locate(doc, caret);
  const text = doc.lines[at.line].text;
  if (at.line === 0 || hasOwnLetters(text) || text.includes(RTL_MARK)) return { doc, caret };
  if (lineDirection(doc.lines[at.line - 1].text) !== "rtl") return { doc, caret };
  return insertMark(doc, at.line, caret);
}

function insertMark(doc, lineIndex, caret) {
  const contentStart = markerOf(doc.lines[lineIndex].text)?.length ?? 0;
  const at = offsetOf(doc, lineIndex, contentStart);
  const result = replaceRange(doc, at, at, RTL_MARK);
  return { doc: result.doc, caret: caret >= at ? caret + 1 : caret };
}

/** Once a line has letters of its own they decide its direction, so the mark is removed. */
function removeMarksFromWrittenLines(doc, start, end, caret) {
  const from = locate(doc, start).line;
  const to = locate(doc, end).line;
  const caretAt = locate(doc, caret);
  let newCaret = caret;
  const lines = doc.lines.map((l, index) => {
    if (index < from || index > to || !l.text.includes(RTL_MARK) || !hasOwnLetters(l.text)) return l;
    const units = l.text.split(""); // UTF-16 units, the same positions as l.f
    const keep = units.map((unit) => unit !== RTL_MARK);
    if (index === caretAt.line) newCaret -= keep.slice(0, caretAt.col).filter((kept) => !kept).length;
    return line(l.h, units.filter((_, i) => keep[i]).join(""), l.f.filter((_, i) => keep[i]));
  });
  return { doc: { lines }, caret: newCaret };
}

/** "# " or "## " typed at the start of a line makes it a heading. `caret` is right after the space. */
function applyHeadingShortcut(doc, caret) {
  const at = locate(doc, caret);
  const l = doc.lines[at.line];
  const typedStart = l.text.startsWith(RTL_MARK) ? 1 : 0;
  const typed = l.text.slice(typedStart, at.col);
  const level = typed === "# " ? "h1" : typed === "## " ? "h2" : null;
  if (!level) return null;
  const lineStart = offsetOf(doc, at.line, 0);
  const result = replaceRange(doc, lineStart + typedStart, lineStart + at.col, "");
  const lines = result.doc.lines.map((each, index) => (index === at.line ? { ...each, h: level } : each));
  return { doc: { lines }, caret: result.caret };
}

// ── Formatting ──────────────────────────────────────────────────────

function mapFormats(doc, start, end, change) {
  const a = locate(doc, start);
  const b = locate(doc, end);
  const lines = doc.lines.map((l, index) => {
    if (index < a.line || index > b.line) return l;
    const from = index === a.line ? a.col : 0;
    const to = index === b.line ? b.col : l.text.length;
    if (to <= from) return l;
    return line(l.h, l.text, l.f.map((key, i) => (i >= from && i < to ? change(key) : key)));
  });
  return { lines };
}

function formatsIn(doc, start, end) {
  const a = locate(doc, start);
  const b = locate(doc, end);
  const keys = [];
  for (let index = a.line; index <= b.line; index++) {
    const l = doc.lines[index];
    keys.push(...l.f.slice(index === a.line ? a.col : 0, index === b.line ? b.col : l.text.length));
  }
  return keys;
}

/** Removes the style if it already covers the whole range, otherwise applies it to all of it. */
export function toggleInline(doc, start, end, flag) {
  const keys = formatsIn(doc, start, end);
  const isActive = keys.length > 0 && keys.every((key) => fmtOf(key)[flag]);
  return mapFormats(doc, start, end, (key) => withFlag(key, flag, !isActive));
}

/** `argb` null restores the default color. */
export function setColor(doc, start, end, argb) {
  return mapFormats(doc, start, end, (key) => withColor(key, argb));
}

/** Removes bold, italic, underline and strikethrough. The color stays; it has its own reset. */
export function clearInline(doc, start, end) {
  return mapFormats(doc, start, end, (key) => fmtKey({ c: fmtOf(key).c }));
}

function touchedLines(doc, start, end) {
  return [locate(doc, start).line, locate(doc, end).line];
}

/** Headings are per line: every line the selection touches gets `level` (null = normal). */
export function setHeading(doc, start, end, level) {
  const [from, to] = touchedLines(doc, start, end);
  return { lines: doc.lines.map((l, index) => (index >= from && index <= to ? { ...l, h: level } : l)) };
}

/**
 * If every touched line is already a `type` item, removes the markers. Otherwise
 * makes every touched line a `type` item; numbering continues from a numbered
 * line just above. Returns the document and the selection moved with the text.
 */
export function toggleList(doc, start, end, type) {
  const [from, to] = touchedLines(doc, start, end);
  const touched = doc.lines.slice(from, to + 1);
  const removing = touched.every((l) => markerOf(l.text)?.type === type);
  const above = from > 0 ? markerOf(doc.lines[from - 1].text) : null;
  const firstNumber = (above?.type === "ordered" ? above.number : 0) + 1;

  const oldLengths = [];
  const newLengths = [];
  const lines = doc.lines.map((l, index) => {
    if (index < from || index > to) return l;
    const oldLength = markerOf(l.text)?.length ?? 0;
    const marker = removing ? "" : type === "bullet" ? BULLET_MARKER : `${firstNumber + index - from}. `;
    oldLengths[index] = oldLength;
    newLengths[index] = marker.length;
    return line(l.h, marker + l.text.slice(oldLength), [...fill(marker, PLAIN), ...l.f.slice(oldLength)]);
  });

  const next = { lines };
  const moved = (offset) => {
    const at = locate(doc, offset);
    const col = at.col <= oldLengths[at.line] ? newLengths[at.line] : at.col + newLengths[at.line] - oldLengths[at.line];
    return offsetOf(next, at.line, col);
  };
  return { doc: next, start: moved(start), end: moved(end) };
}

/** What the toolbar shows for a selection. `pending` is a format picked for the next typed text. */
export function rangeState(doc, start, end, pending = null) {
  const at = locate(doc, start);
  let format;
  if (start === end) {
    format = fmtOf(pending ?? typingFormat(doc, start));
  } else {
    const formats = formatsIn(doc, start, end).map(fmtOf);
    const all = (flag) => formats.length > 0 && formats.every((f) => f[flag]);
    const sameColor = formats.length > 0 && formats.every((f) => f.c === formats[0].c);
    format = { b: all("b"), i: all("i"), u: all("u"), s: all("s"), c: sameColor ? formats[0].c : null };
  }
  return {
    bold: format.b,
    italic: format.i,
    underline: format.u,
    strike: format.s,
    color: format.c,
    heading: doc.lines[at.line].h,
    list: markerOf(doc.lines[at.line].text)?.type ?? null,
  };
}

// ── Plain text ──────────────────────────────────────────────────────

/**
 * The note's words alone, for a .txt file: no formatting and no hidden
 * direction marks. Line breaks and the "- " / "1. " list markers stay.
 */
export function plainText(content) {
  const text = typeof content?.text === "string" ? content.text : "";
  return migrateLegacyLists({ ...content, text }).text.replaceAll(RTL_MARK, "");
}

// ── Search ──────────────────────────────────────────────────────────

/** Start offsets of every match of `query` in `text`, ignoring case. */
export function findMatches(text, query) {
  const matches = [];
  if (!query) return matches;
  const haystack = text.toLowerCase();
  const needle = query.toLowerCase();
  if (haystack.length !== text.length) return matches; // rare letters change length when lowercased
  let from = 0;
  while (true) {
    const at = haystack.indexOf(needle, from);
    if (at < 0) return matches;
    matches.push(at);
    from = at + Math.max(needle.length, 1);
  }
}

// ── Small helpers ───────────────────────────────────────────────────

function clamp(value, min, max) {
  return Math.min(Math.max(Number.isFinite(value) ? value : min, min), max);
}

function lineStartOf(text, position) {
  return position <= 0 ? 0 : text.lastIndexOf("\n", position - 1) + 1;
}
