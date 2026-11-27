// The note editor: an editable area whose content is always drawn from the
// document in richtext.js. Typing, deleting and pasting are applied to the
// document first and the area is redrawn, so the stored text and what is on
// screen can never drift apart, and every character on screen is one
// character of the stored text (list markers included).

import {
  PLAIN, clearInline, contentFromDoc, cssColor, deleteRange, docFromContent, docLength, docText, findMatches,
  fmtKey, fmtOf, insertParagraph, insertText, lineDirection, markerOf, rangeState, setColor, setHeading,
  toggleInline, toggleList, typingFormat,
} from "./richtext.js";

const HISTORY_LIMIT = 200;
/** Typing or deleting within this time of the last such change is one undo step. */
const SAME_STEP_MS = 1000;
const FLAG_OF_ACTION = { bold: "b", italic: "i", underline: "u", strike: "s" };
const ACTION_OF_INPUT = { formatBold: "bold", formatItalic: "italic", formatUnderline: "underline", formatStrikeThrough: "strike" };
const ACTION_OF_KEY = { b: "bold", i: "italic", u: "underline" };

export class RichEditor {
  /**
   * `root` is a contenteditable element. `onChange()` is called after every
   * change to the content; `onState(state)` when what the toolbar shows changes.
   */
  constructor(root, { onChange = () => {}, onState = () => {} } = {}) {
    this.root = root;
    this.onChange = onChange;
    this.onState = onState;
    this.doc = docFromContent({ text: "" });
    this.sel = { start: 0, end: 0 };
    /** A format picked with nothing selected, for the text typed next. */
    this.pending = null;
    this.undoStack = [];
    this.redoStack = [];
    this.lastStep = { kind: "", at: 0 };
    this.search = { query: "", matches: [], index: -1 };
    this.isComposing = false;

    root.addEventListener("beforeinput", (event) => this.#onBeforeInput(event));
    root.addEventListener("input", () => { if (!this.isComposing) this.#takeFromScreen(); });
    root.addEventListener("compositionstart", () => { this.isComposing = true; });
    root.addEventListener("compositionend", () => { this.isComposing = false; this.#takeFromScreen(); });
    root.addEventListener("keydown", (event) => this.#onKeyDown(event));
    root.addEventListener("paste", (event) => this.#onPaste(event));
    root.addEventListener("cut", (event) => this.#onCopy(event, true));
    root.addEventListener("copy", (event) => this.#onCopy(event, false));
    root.addEventListener("drop", (event) => event.preventDefault());
    root.addEventListener("dragstart", (event) => event.preventDefault());
    document.addEventListener("selectionchange", () => this.#onSelectionChange());
    this.#draw();
  }

  /** Shows another note. The undo history starts over. */
  setContent(content) {
    this.doc = docFromContent(content);
    this.sel = { start: 0, end: 0 };
    this.pending = null;
    this.undoStack = [];
    this.redoStack = [];
    this.lastStep = { kind: "", at: 0 };
    this.#draw();
    this.#refreshSearch();
    this.onState(this.state());
  }

  getContent() {
    return contentFromDoc(this.doc);
  }

  getText() {
    return docText(this.doc);
  }

  focus() {
    this.root.focus();
    this.#placeSelection();
  }

  state() {
    return {
      ...rangeState(this.doc, this.sel.start, this.sel.end, this.pending),
      canUndo: this.undoStack.length > 0,
      canRedo: this.redoStack.length > 0,
    };
  }

  /**
   * A toolbar action: "bold", "italic", "underline", "strike", "clear",
   * "color" (value: ARGB number or null), "heading" (value: "h1", "h2" or
   * null), "bullet", "ordered", "undo", "redo".
   */
  exec(action, value = null) {
    this.#readSelection();
    const { start, end } = this.sel;
    const isCaret = start === end;
    if (action === "undo") return this.#travel(this.undoStack, this.redoStack);
    if (action === "redo") return this.#travel(this.redoStack, this.undoStack);
    if (action === "heading") return this.#commit(setHeading(this.doc, start, end, value), start, end);
    if (action === "bullet" || action === "ordered") {
      const result = toggleList(this.doc, start, end, action);
      return this.#commit(result.doc, result.start, result.end);
    }

    if (isCaret) {
      // Nothing is selected: the choice applies to what is typed next.
      const format = fmtOf(this.pending ?? typingFormat(this.doc, start));
      if (FLAG_OF_ACTION[action]) format[FLAG_OF_ACTION[action]] = !format[FLAG_OF_ACTION[action]];
      else if (action === "color") format.c = value;
      else if (action === "clear") Object.assign(format, { b: false, i: false, u: false, s: false });
      this.pending = fmtKey(format);
      return this.onState(this.state());
    }
    if (FLAG_OF_ACTION[action]) return this.#commit(toggleInline(this.doc, start, end, FLAG_OF_ACTION[action]), start, end);
    if (action === "color") return this.#commit(setColor(this.doc, start, end, value), start, end);
    if (action === "clear") return this.#commit(clearInline(this.doc, start, end), start, end);
  }

  // ── Search in the note ────────────────────────────────────────────

  /** Highlights every match of `query` and moves to the first one. Returns { index, count }. */
  find(query) {
    this.search.query = query;
    this.search.index = -1;
    this.#refreshSearch();
    return this.findStep(1);
  }

  /** Moves to the next (1) or previous (-1) match. */
  findStep(delta) {
    const { matches } = this.search;
    if (matches.length === 0) return { index: -1, count: 0 };
    this.search.index = (this.search.index + delta + matches.length) % matches.length;
    this.#paintSearch();
    const at = this.#domPosition(matches[this.search.index]);
    (at.node.nodeType === Node.TEXT_NODE ? at.node.parentElement : at.node).scrollIntoView({ block: "center", behavior: "smooth" });
    return { index: this.search.index, count: matches.length };
  }

  clearFind() {
    this.search = { query: "", matches: [], index: -1 };
    this.#paintSearch();
  }

  // ── Input ─────────────────────────────────────────────────────────

  #onBeforeInput(event) {
    const type = event.inputType;
    // Text being composed (some keyboards and languages) cannot be intercepted;
    // it is read back from the screen when the composition ends.
    if (type.includes("Composition")) return;
    event.preventDefault();

    const { start, end } = this.#targetRange(event);
    if (type === "insertText" || type === "insertReplacementText" || type.startsWith("insertFrom")) {
      const text = event.data ?? event.dataTransfer?.getData("text/plain") ?? "";
      if (text !== "") this.#type(start, end, text);
    } else if (type === "insertParagraph" || type === "insertLineBreak") {
      this.#apply(insertParagraph(this.doc, start, end), "");
    } else if (type.startsWith("delete")) {
      if (end > start) this.#apply(deleteRange(this.doc, start, end), "delete");
    } else if (type === "historyUndo") {
      this.exec("undo");
    } else if (type === "historyRedo") {
      this.exec("redo");
    } else if (ACTION_OF_INPUT[type]) {
      this.exec(ACTION_OF_INPUT[type]);
    }
  }

  /** The stretch of text an input event is about to replace or delete. */
  #targetRange(event) {
    const target = event.getTargetRanges?.()[0];
    if (target) {
      const a = this.#offsetOf(target.startContainer, target.startOffset);
      const b = this.#offsetOf(target.endContainer, target.endOffset);
      return { start: Math.min(a, b), end: Math.max(a, b) };
    }
    this.#readSelection();
    const { start, end } = this.sel;
    if (start !== end) return { start, end };
    const text = docText(this.doc);
    // No range given: one character before or after the caret, never half of a pair.
    if (event.inputType === "deleteContentBackward") {
      const size = start >= 2 && isPair(text, start - 2) ? 2 : 1;
      return { start: Math.max(0, start - size), end: start };
    }
    if (event.inputType === "deleteContentForward") {
      const size = isPair(text, start) ? 2 : 1;
      return { start, end: Math.min(text.length, start + size) };
    }
    return { start, end };
  }

  #onKeyDown(event) {
    if (!(event.ctrlKey || event.metaKey) || event.altKey) return;
    const key = event.key.toLowerCase();
    const action = key === "z" ? (event.shiftKey ? "redo" : "undo") : key === "y" ? "redo" : ACTION_OF_KEY[key];
    if (!action) return;
    event.preventDefault();
    this.#readSelection();
    this.exec(action);
  }

  #onPaste(event) {
    event.preventDefault();
    const text = event.clipboardData?.getData("text/plain") ?? "";
    this.#readSelection();
    if (text !== "") this.#type(this.sel.start, this.sel.end, text);
  }

  /** Copies plain text only, so nothing but the note's own characters leaves the editor. */
  #onCopy(event, isCut) {
    event.preventDefault();
    this.#readSelection();
    const { start, end } = this.sel;
    if (start === end) return;
    event.clipboardData.setData("text/plain", docText(this.doc).slice(start, end));
    if (isCut) this.#apply(deleteRange(this.doc, start, end), "");
  }

  #type(start, end, text) {
    const key = this.pending ?? typingFormat(this.doc, start);
    this.#apply(insertText(this.doc, start, end, text, key), text.length === 1 && text !== " " ? "type" : "");
  }

  #apply({ doc, caret }, kind) {
    this.#commit(doc, caret, caret, kind);
  }

  /** Makes `doc` the content, as one undo step (or part of the running one for typing). */
  #commit(doc, start, end, kind = "") {
    const now = Date.now();
    const continues = kind !== "" && kind === this.lastStep.kind && now - this.lastStep.at < SAME_STEP_MS;
    if (!continues) {
      this.undoStack.push({ doc: this.doc, ...this.sel });
      if (this.undoStack.length > HISTORY_LIMIT) this.undoStack.shift();
    }
    this.redoStack = [];
    this.lastStep = { kind, at: now };
    this.#show(doc, start, end);
    this.onChange();
  }

  #travel(from, to) {
    const step = from.pop();
    if (!step) return;
    to.push({ doc: this.doc, ...this.sel });
    this.lastStep = { kind: "", at: 0 };
    this.#show(step.doc, step.start, step.end);
    this.onChange();
  }

  #show(doc, start, end) {
    this.doc = doc;
    this.sel = { start, end };
    this.pending = null;
    this.#draw();
    this.#placeSelection();
    this.#refreshSearch();
    this.onState(this.state());
  }

  /**
   * The fallback for input that could not be intercepted: reads the text and
   * formats back from the screen, then redraws so the screen is canonical again.
   */
  #takeFromScreen() {
    const lines = [...this.root.childNodes].map((node) => {
      const texts = [];
      const walker = document.createTreeWalker(node, NodeFilter.SHOW_TEXT);
      if (node.nodeType === Node.TEXT_NODE) texts.push(node);
      while (walker.nextNode()) texts.push(walker.currentNode);
      let text = "";
      const f = [];
      for (const textNode of texts) {
        const key = textNode.parentElement?.closest("[data-f]")?.dataset.f ?? PLAIN;
        text += textNode.data;
        for (let i = 0; i < textNode.data.length; i++) f.push(key);
      }
      return { h: node.dataset?.h || null, text, f };
    });
    this.#readSelection();
    this.#commit({ lines: lines.length > 0 ? lines : [{ h: null, text: "", f: [] }] }, this.sel.start, this.sel.end);
  }

  // ── Drawing ───────────────────────────────────────────────────────

  #draw() {
    this.root.replaceChildren(...this.doc.lines.map(drawLine));
    this.root.classList.toggle("is-empty", docLength(this.doc) === 0 && !this.doc.lines[0].h);
  }

  // ── Selection ─────────────────────────────────────────────────────

  #onSelectionChange() {
    const selection = document.getSelection();
    if (!selection.anchorNode || !this.root.contains(selection.anchorNode)) return;
    const before = this.sel;
    this.#readSelection();
    if (before.start === this.sel.start && before.end === this.sel.end) return;
    this.pending = null; // the caret moved away from where the format was picked
    this.onState(this.state());
  }

  #readSelection() {
    const selection = document.getSelection();
    if (!selection.anchorNode || !this.root.contains(selection.anchorNode) || !this.root.contains(selection.focusNode)) return;
    const a = this.#offsetOf(selection.anchorNode, selection.anchorOffset);
    const b = this.#offsetOf(selection.focusNode, selection.focusOffset);
    this.sel = { start: Math.min(a, b), end: Math.max(a, b) };
  }

  #placeSelection() {
    if (document.activeElement !== this.root) return;
    const a = this.#domPosition(this.sel.start);
    const b = this.#domPosition(this.sel.end);
    document.getSelection().setBaseAndExtent(a.node, a.offset, b.node, b.offset);
  }

  /** The text offset of a position on screen. Works from the screen alone, so it is right even mid-edit. */
  #offsetOf(node, offset) {
    if (node === this.root) {
      return [...this.root.childNodes].slice(0, offset).reduce((sum, child) => sum + child.textContent.length + 1, 0)
        - (offset >= this.root.childNodes.length && offset > 0 ? 1 : 0);
    }
    let lineNode = node;
    while (lineNode.parentNode !== this.root) lineNode = lineNode.parentNode;
    let before = 0;
    for (let sibling = lineNode.previousSibling; sibling; sibling = sibling.previousSibling) before += sibling.textContent.length + 1;
    const range = document.createRange();
    range.setStart(lineNode, 0);
    range.setEnd(node, offset);
    return before + range.toString().length;
  }

  /** The place on screen of a text offset: a text node and an offset in it, or an empty line. */
  #domPosition(offset) {
    let remaining = Math.max(0, offset);
    const lineNodes = this.root.children;
    for (let index = 0; index < lineNodes.length; index++) {
      const lineNode = lineNodes[index];
      const length = lineNode.textContent.length;
      if (remaining <= length || index === lineNodes.length - 1) {
        const walker = document.createTreeWalker(lineNode, NodeFilter.SHOW_TEXT);
        let last = null;
        while (walker.nextNode()) {
          last = walker.currentNode;
          if (remaining <= last.data.length) return { node: last, offset: remaining };
          remaining -= last.data.length;
        }
        return last ? { node: last, offset: last.data.length } : { node: lineNode, offset: 0 };
      }
      remaining -= length + 1;
    }
    return { node: this.root, offset: 0 };
  }

  // ── Search highlights ─────────────────────────────────────────────

  #refreshSearch() {
    const matches = findMatches(docText(this.doc), this.search.query);
    this.search.matches = matches;
    if (this.search.index >= matches.length) this.search.index = matches.length - 1;
    this.#paintSearch();
  }

  /** Highlights are painted over the text without changing it (CSS Custom Highlight API). */
  #paintSearch() {
    if (!globalThis.CSS?.highlights || !globalThis.Highlight) return;
    const { matches, query, index } = this.search;
    const rangeAt = (start) => {
      const a = this.#domPosition(start);
      const b = this.#domPosition(start + query.length);
      const range = document.createRange();
      range.setStart(a.node, a.offset);
      range.setEnd(b.node, b.offset);
      return range;
    };
    CSS.highlights.set("find", new Highlight(...matches.filter((_, i) => i !== index).map(rangeAt)));
    CSS.highlights.set("find-current", new Highlight(...(index >= 0 ? [rangeAt(matches[index])] : [])));
  }
}

/** One line of the document as an element. Its text nodes hold exactly the line's characters. */
function drawLine(line) {
  const element = document.createElement("div");
  element.className = "line";
  element.dir = lineDirection(line.text);
  if (line.h) {
    element.dataset.h = line.h;
    element.classList.add(line.h);
  }
  const marker = markerOf(line.text);
  if (marker) {
    // The marker is real text ("- " or "1. "); the bullet shape is drawn over it by the stylesheet.
    const span = drawRun(line.text.slice(0, marker.length), line.f[0]);
    span.classList.add("marker", marker.type);
    element.append(span);
  }
  let runStart = marker?.length ?? 0;
  for (let i = runStart + 1; i <= line.text.length; i++) {
    if (i === line.text.length || line.f[i] !== line.f[runStart]) {
      element.append(drawRun(line.text.slice(runStart, i), line.f[runStart]));
      runStart = i;
    }
  }
  if (line.text.length === 0) element.append(document.createElement("br"));
  return element;
}

function drawRun(text, key) {
  const span = document.createElement("span");
  span.dataset.f = key;
  span.textContent = text;
  const format = fmtOf(key);
  if (format.b) span.style.fontWeight = "700";
  if (format.i) span.style.fontStyle = "italic";
  const lines = [format.u && "underline", format.s && "line-through"].filter(Boolean);
  if (lines.length > 0) span.style.textDecoration = lines.join(" ");
  if (format.c !== null) span.style.color = cssColor(format.c);
  return span;
}

/** True if the two UTF-16 units at `index` are one character (an emoji, for example). */
function isPair(text, index) {
  const high = text.charCodeAt(index);
  const low = text.charCodeAt(index + 1);
  return high >= 0xd800 && high <= 0xdbff && low >= 0xdc00 && low <= 0xdfff;
}
