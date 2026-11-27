// The Notes screen: the list (All or Recent) beside the editor.

import { fileNameFor } from "../backup.js";
import { RichEditor } from "../editor.js";
import { argbOf, contentFromDoc, docFromContent, plainText } from "../richtext.js";
import { confirmDialog, formatAgo, formatDateTime, formatSavedAt, h, icon, saveFile, toast } from "../ui.js";

/** The phone's text colors, in its order. */
const COLORS = [["Lavender", "#cdbdff"], ["Cyan", "#00daf3"], ["Amber", "#ffd54f"], ["Orange", "#ffa94d"], ["Red", "#ff6b6b"], ["Green", "#51cf66"], ["White", "#ffffff"]];
const keepFocus = (event) => event.preventDefault(); // a toolbar press must not take the caret out of the note

export class NotesView {
  constructor(store, app) {
    this.store = store;
    this.app = app;
    this.mode = "all";
    this.selected = null;
    this.tools = {};
    this.#build();
  }

  // ── Building ──────────────────────────────────────────────────────

  #build() {
    this.heading = h("h2");
    this.count = h("span");
    this.groups = h("div.stack", { style: { gap: "14px" } });
    const list = h("section.note-list", { "aria-label": "Note list" },
      h("div.note-list-head", {}, this.heading, this.count),
      h("a.search-link", { href: "#/search" }, icon("search"), h("span", {}, "Search notes..."), h("kbd", {}, "Ctrl K")),
      this.groups,
    );

    this.status = h("span.save-status");
    this.undoButton = this.#iconButton("undo", "Undo", () => this.editor.exec("undo"));
    this.redoButton = this.#iconButton("redo", "Redo", () => this.editor.exec("redo"));
    this.saveButton = h("button.button.primary", { type: "button", onclick: () => this.save() }, "Save");
    this.menuButton = h("button.icon-button", { type: "button", "aria-label": "More options", "aria-expanded": "false", onclick: () => this.#toggleMenu() }, icon("more", 20));
    this.menu = h("div.menu", { role: "menu", hidden: true },
      this.#menuItem("search", "Search in note", () => this.#openFind("")),
      this.#menuItem("mic", "Voice recordings", () => this.app.go(`#/recordings?note=${this.selected}`)),
      this.#menuItem("edit", "Rename", () => { this.title.focus(); this.title.select(); }),
      this.#menuItem("copy", "Duplicate", () => this.#duplicate()),
      this.#menuItem("download", "Download as text", () => this.#downloadText()),
      h("hr"),
      this.#menuItem("trash", "Delete note", () => this.#delete(), "danger"),
    );
    const bar = h("div.editor-bar", {}, this.status, this.undoButton, this.redoButton, this.saveButton, this.menuButton, this.menu);

    this.findInput = h("input.field", { type: "text", id: "find-in-note", placeholder: "Search in note...", dir: "auto",
      oninput: () => this.#showFindResult(this.editor.find(this.findInput.value)),
      onkeydown: (event) => {
        if (event.key === "Enter") this.#showFindResult(this.editor.findStep(event.shiftKey ? -1 : 1));
        if (event.key === "Escape") this.#closeFind();
      } });
    this.findCount = h("span.find-count", { role: "status" });
    this.findBar = h("div.find-bar", { hidden: true },
      h("label", { for: "find-in-note", "aria-label": "Search in note" }, icon("search")),
      this.findInput, this.findCount,
      this.#iconButton("up", "Previous match", () => this.#showFindResult(this.editor.findStep(-1))),
      this.#iconButton("down", "Next match", () => this.#showFindResult(this.editor.findStep(1))),
      h("button.button.text", { type: "button", onclick: () => this.#closeFind() }, "Cancel"),
    );

    this.title = h("textarea.title-input", { rows: 1, placeholder: "Title", dir: "auto", "aria-label": "Title",
      oninput: () => { this.#fitTitle(); this.#capture(); this.#drawList(); },
      onkeydown: (event) => {
        if (event.key !== "Enter") return;
        event.preventDefault();
        this.editor.focus();
      } });
    this.chips = h("div.chips");
    this.rich = h("div.rich", { contenteditable: "true", role: "textbox", "aria-multiline": "true", "aria-label": "Note text", spellcheck: "true", dataset: { placeholder: "Write here" } });
    this.foot = h("p.sheet-foot");
    this.editor = new RichEditor(this.rich, { onChange: () => this.#capture(), onState: (state) => this.#showToolState(state) });

    this.noNote = h("p.empty", { hidden: true }, "No notes yet. Press New note to add one.");
    this.pane = h("main.editor-pane", {}, bar, this.#buildToolbar(), this.findBar,
      h("article.sheet", {}, this.title, this.chips, this.rich, this.foot));
    this.el = h("div.notes", {}, list, this.pane, this.noNote);

    document.addEventListener("click", (event) => {
      if (!this.menu.hidden && !this.menu.contains(event.target) && !this.menuButton.contains(event.target)) this.#toggleMenu(false);
    });
    this.el.addEventListener("keydown", (event) => {
      if (event.key === "Escape") this.#toggleMenu(false);
    });
  }

  #buildToolbar() {
    const tool = (key, label, content, action, value = null, classes = "") => {
      const button = h(`button.tool${classes}`, { type: "button", "aria-label": label, title: label, "aria-pressed": "false", onmousedown: keepFocus, onclick: () => this.editor.exec(action, value) }, content);
      this.tools[key] = button;
      return button;
    };
    const level = (key, label, value) => {
      const button = h("button", { type: "button", "aria-pressed": "false", onmousedown: keepFocus, onclick: () => this.editor.exec("heading", value) }, label);
      this.tools[key] = button;
      return button;
    };
    const swatch = (label, css) => {
      const argb = css ? argbOf(css) : null;
      const button = h("button.swatch", { type: "button", "aria-label": label, title: label, "aria-pressed": "false", onmousedown: keepFocus, onclick: () => this.editor.exec("color", argb) },
        css ? h("i", { style: { "--swatch": css } }) : icon("noColor", 20));
      if (css) button.firstChild.style.setProperty("--swatch", css);
      this.tools[`color:${argb}`] = button;
      return button;
    };
    return h("div.toolbar", { role: "toolbar", "aria-label": "Formatting" },
      h("div.segmented", { role: "group", "aria-label": "Text style" }, level("normal", "Normal", null), level("h1", "H1", "h1"), level("h2", "H2", "h2")),
      h("div.toolbar-group", {},
        tool("bold", "Bold", "B", "bold", null, ".bold"), tool("italic", "Italic", "I", "italic", null, ".italic"),
        tool("underline", "Underline", "U", "underline", null, ".underline"), tool("strike", "Strikethrough", "S", "strike", null, ".strike")),
      h("div.toolbar-group", {}, tool("bullet", "Bullet list", icon("bullets", 20), "bullet"), tool("ordered", "Numbered list", icon("numbers", 20), "ordered")),
      h("div.toolbar-group", { role: "group", "aria-label": "Text color" }, swatch("Default color", null), COLORS.map(([label, css]) => swatch(label, css))),
      tool("clear", "Clear bold, italic, underline and strikethrough", icon("clearFormat", 20), "clear"),
    );
  }

  #iconButton(name, label, onclick) {
    return h("button.icon-button", { type: "button", "aria-label": label, title: label, onclick }, icon(name, 20));
  }

  #menuItem(name, label, action, classes = "") {
    return h("button", { type: "button", role: "menuitem", class: classes, onclick: () => { this.#toggleMenu(false); action(); } }, icon(name), label);
  }

  // ── Showing ───────────────────────────────────────────────────────

  /** `mode` is "all" or "recent"; `note` opens that note; `find` opens it with the search bar on that word. */
  show({ mode = "all", note = null, find = null } = {}) {
    this.mode = mode;
    if (note && this.store.note(note)) this.#select(note, find);
    this.refresh();
  }

  hide() {
    this.#toggleMenu(false);
  }

  /** Called when anything in the store changed. */
  refresh() {
    const listed = this.#listed();
    if (!this.store.note(this.selected)) {
      const first = listed[0] ?? this.store.notes[0];
      this.selected = null;
      if (first) this.#select(first.uuid);
    }
    const note = this.store.note(this.selected);
    // After a reload from Drive the saved copy may differ from what the editor shows.
    if (note && !this.store.drafts.has(note.uuid) && this.#differsFromEditor(note)) this.#fill(note);
    this.pane.hidden = !note;
    this.noNote.hidden = Boolean(note);
    this.#drawList();
    this.#drawDetails();
  }

  #listed() {
    return this.mode === "recent" ? this.store.recentNotes() : [...this.store.section(true), ...this.store.section(false)];
  }

  #select(uuid, find = null) {
    if (this.selected && this.selected !== uuid) this.store.discardIfUntouched(this.selected);
    const note = this.store.note(uuid);
    if (!note) return;
    this.selected = uuid;
    this.store.markOpened(uuid);
    this.#fill(note);
    if (find) this.#openFind(find);
    else this.#closeFind();
  }

  #fill(note) {
    const shown = this.store.current(note);
    this.title.value = shown.title;
    this.#fitTitle();
    this.editor.setContent(shown.content);
  }

  #differsFromEditor(note) {
    const saved = JSON.stringify(contentFromDoc(docFromContent(note.content)));
    return note.title !== this.title.value || saved !== JSON.stringify(this.editor.getContent());
  }

  #drawList() {
    const isRecent = this.mode === "recent";
    this.heading.textContent = isRecent ? "Recent" : "All notes";
    const total = this.store.notes.length;
    this.count.textContent = total === 1 ? "1 note" : `${total} notes`;
    const groups = isRecent
      ? [["Recently opened", this.store.recentNotes()]]
      : [["Favorites", this.store.section(true)], ["Others", this.store.section(false)]];
    const filled = groups.filter(([, notes]) => notes.length > 0);
    this.groups.replaceChildren(...filled.map(([label, notes]) =>
      h("div.note-group", {}, h("h3.eyebrow", {}, label), notes.map((note) => this.#card(note, notes, !isRecent)))));
    if (filled.length === 0) this.groups.append(h("p.empty", {}, isRecent ? "Notes you open show up here." : "No notes yet."));
  }

  #card(note, section, canReorder) {
    const shown = this.store.current(note);
    const isFavorite = note.isFavorite;
    const card = h("div.card", { class: note.uuid === this.selected ? "selected" : "", dataset: { uuid: note.uuid } },
      canReorder && h("button.card-grip", { type: "button", "aria-label": "Reorder. Drag, or press Alt with the up or down arrow.", title: "Drag to reorder",
        onmousedown: () => { card.draggable = true; },
        onkeydown: (event) => {
          if (!event.altKey || (event.key !== "ArrowUp" && event.key !== "ArrowDown")) return;
          event.preventDefault();
          this.#move(note, section, section.indexOf(note) + (event.key === "ArrowUp" ? -1 : 1));
        } }, icon("grip", 16)),
      h("button.card-open", { type: "button", onclick: () => { this.#select(note.uuid); this.refresh(); } },
        h(`span.card-title${shown.title ? "" : ".untitled"}`, { dir: "auto" }, shown.title || "(untitled)"),
        h("span.card-meta", {},
          this.store.isDirty(note.uuid) && h("span.unsaved-dot", { title: "Not saved yet" }),
          note.fileId ? formatAgo(note.lastModified) : "Not saved yet")),
      h("button.icon-button.star", { type: "button", "aria-label": isFavorite ? "Remove from favorites" : "Add to favorites", "aria-pressed": String(isFavorite),
        onclick: () => this.app.guard(() => this.store.toggleFavorite(note.uuid)) }, icon("star")),
    );
    if (canReorder) this.#makeDraggable(card, note, section);
    return card;
  }

  // ── Reordering ────────────────────────────────────────────────────

  #makeDraggable(card, note, section) {
    card.addEventListener("dragstart", (event) => {
      this.dragged = { note, section };
      event.dataTransfer.effectAllowed = "move";
      event.dataTransfer.setData("text/plain", "");
      card.classList.add("dragging");
    });
    card.addEventListener("dragend", () => {
      this.dragged = null;
      card.draggable = false;
      this.#drawList();
    });
    card.addEventListener("dragover", (event) => {
      if (!this.dragged || this.dragged.section !== section || this.dragged.note === note) return;
      event.preventDefault();
      const box = card.getBoundingClientRect();
      const isAfter = event.clientY > box.top + box.height / 2;
      card.classList.toggle("drop-before", !isAfter);
      card.classList.toggle("drop-after", isAfter);
    });
    card.addEventListener("dragleave", () => card.classList.remove("drop-before", "drop-after"));
    card.addEventListener("drop", (event) => {
      if (!this.dragged || this.dragged.section !== section) return;
      event.preventDefault();
      const isAfter = card.classList.contains("drop-after");
      const without = section.filter((each) => each !== this.dragged.note);
      without.splice(without.indexOf(note) + (isAfter ? 1 : 0), 0, this.dragged.note);
      this.app.guard(() => this.store.reorder(without));
    });
  }

  #move(note, section, to) {
    if (to < 0 || to >= section.length) return;
    const ordered = section.filter((each) => each !== note);
    ordered.splice(to, 0, note);
    this.app.guard(() => this.store.reorder(ordered)).then(() => {
      this.groups.querySelector(`[data-uuid="${CSS.escape(note.uuid)}"] .card-grip`)?.focus();
    });
  }

  // ── The open note ─────────────────────────────────────────────────

  #capture() {
    if (!this.selected) return;
    this.store.setDraft(this.selected, this.title.value, this.editor.getContent());
    this.#drawDetails();
  }

  #drawDetails() {
    const note = this.store.note(this.selected);
    if (!note) return;
    const isDirty = this.store.isDirty(note.uuid);
    const isSaving = this.store.isSaving(note.uuid);
    const state = isSaving ? "saving" : isDirty ? "unsaved" : "saved";
    this.status.className = `save-status ${state}`;
    this.status.replaceChildren(
      icon(state === "saved" ? "cloudCheck" : "cloud", 18, state === "saved" ? { class: "icon tertiary" } : {}),
      isSaving ? "Saving..." : !note.fileId ? "Not saved to Drive yet" : isDirty ? "Unsaved changes" : `Saved to Drive, ${formatSavedAt(note.lastModified)}`,
    );
    this.saveButton.disabled = !isDirty || isSaving;

    const recordings = this.store.recordingsOf(note.uuid).length;
    this.chips.replaceChildren(...(recordings > 0
      ? [h("a.chip", { href: `#/recordings?note=${note.uuid}` }, icon("mic", 16), recordings === 1 ? "1 recording" : `${recordings} recordings`)]
      : []));
    this.foot.textContent = note.fileId
      ? `Created: ${formatDateTime(note.createdAt)} · Modified: ${formatDateTime(note.lastModified)}`
      : "A new note. It is saved to Drive when you press Save.";
  }

  #showToolState(state) {
    const press = (key, on) => this.tools[key]?.setAttribute("aria-pressed", String(Boolean(on)));
    press("bold", state.bold);
    press("italic", state.italic);
    press("underline", state.underline);
    press("strike", state.strike);
    press("bullet", state.list === "bullet");
    press("ordered", state.list === "ordered");
    press("normal", !state.heading);
    press("h1", state.heading === "h1");
    press("h2", state.heading === "h2");
    for (const key of Object.keys(this.tools)) if (key.startsWith("color:")) press(key, key === `color:${state.color}`);
    this.undoButton.disabled = !state.canUndo;
    this.redoButton.disabled = !state.canRedo;
  }

  #fitTitle() {
    this.title.style.height = "auto";
    this.title.style.height = `${this.title.scrollHeight}px`;
  }

  #toggleMenu(open = this.menu.hidden) {
    this.menu.hidden = !open;
    this.menuButton.setAttribute("aria-expanded", String(open));
  }

  // ── Search in the note ────────────────────────────────────────────

  #openFind(query) {
    this.findBar.hidden = false;
    this.findInput.value = query;
    this.#showFindResult(this.editor.find(query));
    this.findInput.focus();
  }

  #closeFind() {
    this.findBar.hidden = true;
    this.findInput.value = "";
    this.findCount.textContent = "";
    this.editor.clearFind();
  }

  #showFindResult({ index, count }) {
    this.findCount.textContent = this.findInput.value === "" ? "" : count === 0 ? "No matches found" : `${index + 1} of ${count}`;
  }

  // ── Actions ───────────────────────────────────────────────────────

  /** Saves the open note. Also reached by Ctrl+S. */
  save() {
    if (!this.selected || !this.store.isDirty(this.selected)) return;
    this.app.guard(() => this.store.saveNote(this.selected));
  }

  newNote() {
    const note = this.store.createNote();
    this.mode = "all";
    this.#select(note.uuid);
    this.refresh();
    this.title.focus();
  }

  async #duplicate() {
    const copy = await this.app.guard(() => this.store.duplicateNote(this.selected));
    if (!copy) return;
    this.#select(copy.uuid);
    this.refresh();
    toast("Duplicated.");
  }

  /** A .txt file of the open note as it is on screen, unsaved edits included: the words only, named by the title. */
  #downloadText() {
    if (!this.store.note(this.selected)) return;
    const text = plainText(this.editor.getContent());
    saveFile(new Blob([text], { type: "text/plain;charset=utf-8" }), `${fileNameFor(this.title.value)}.txt`);
  }

  async #delete() {
    const note = this.store.note(this.selected);
    if (!note) return;
    const confirmed = await confirmDialog({
      title: "Delete note?",
      body: note.fileId
        ? "It goes to the Drive trash, with its voice recordings. Your phone keeps its own copy until you delete it there too."
        : "This note was never saved.",
      confirm: "Delete",
      danger: true,
    });
    if (confirmed) await this.app.guard(() => this.store.deleteNote(note.uuid));
  }
}
