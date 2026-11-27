// The Search screen: looks through titles and text, like the phone's search.

import { formatDateTime, h, icon } from "../ui.js";

const SCOPES = [["both", "Title & Content"], ["title", "Title"], ["content", "Content"]];
const RECENT_KEY = "recentSearches";
const RECENT_LIMIT = 8;
/** Characters of the note's text shown before and after the match. */
const SNIPPET_BEFORE = 40;
const SNIPPET_LENGTH = 160;

export class SearchView {
  constructor(store, app) {
    this.store = store;
    this.app = app;
    this.scope = "both";
    this.input = h("input", { id: "search-notes", type: "text", placeholder: "Search notes...", dir: "auto", oninput: () => this.refresh() });
    this.scopeButtons = SCOPES.map(([value, label]) =>
      h("button", { type: "button", onclick: () => { this.scope = value; this.refresh(); } }, label));
    this.summary = h("span.result-meta", { role: "status" });
    this.results = h("section.wide.stack", { "aria-label": "Results", style: { gap: "10px" } });
    this.recent = h("aside.narrow.stack", { style: { gap: "6px" } });
    this.el = h("div.page", {},
      h("div.search-box", {},
        h("label", { for: "search-notes", "aria-label": "Search notes" }, icon("search", 22)),
        this.input,
        h("button.icon-button", { type: "button", "aria-label": "Clear", onclick: () => { this.input.value = ""; this.refresh(); this.input.focus(); } }, icon("close", 20))),
      h("div.row.spread", {}, h("div.segmented", { role: "group", "aria-label": "Search in" }, this.scopeButtons), this.summary),
      h("div.columns", {}, this.results, this.recent),
    );
    this.el.addEventListener("keydown", (event) => {
      if (event.key === "Escape") this.#stepBack();
    });
  }

  /** Esc: first clears what was typed; with nothing typed, goes back to the notes. */
  #stepBack() {
    if (this.input.value === "") return this.app.go("#/notes");
    this.input.value = "";
    this.refresh();
    this.input.focus();
  }

  show() {
    this.refresh();
    this.input.focus();
  }

  refresh() {
    this.scopeButtons.forEach((button, index) => button.setAttribute("aria-pressed", String(SCOPES[index][0] === this.scope)));
    const query = this.input.value.trim();
    const found = query === "" ? [] : this.#search(query);
    this.summary.textContent = query === "" ? "" : found.length === 1 ? "1 note" : `${found.length} notes`;
    this.results.replaceChildren(...found.map((hit) => this.#result(hit, query)));
    if (query !== "" && found.length === 0) this.results.append(h("p.empty", {}, "No results found."));
    this.#drawRecent();
  }

  /** Notes whose title or text holds the query, latest edit first (the phone's order). */
  #search(query) {
    const needle = query.toLowerCase();
    return this.store.notes
      .map((note) => {
        const { title, content } = this.store.current(note);
        const inTitle = this.scope !== "content" && title.toLowerCase().includes(needle);
        const at = this.scope !== "title" ? content.text.toLowerCase().indexOf(needle) : -1;
        return { note, title, text: content.text, inTitle, at };
      })
      .filter((hit) => hit.inTitle || hit.at >= 0)
      .sort((a, b) => b.note.lastModified - a.note.lastModified);
  }

  #result({ note, title, text, at }, query) {
    const start = at < 0 ? 0 : Math.max(0, at - SNIPPET_BEFORE);
    const snippet = (start > 0 ? "…" : "") + text.slice(start, start + SNIPPET_LENGTH).replace(/\s+/g, " ").replaceAll("‏", "");
    return h("a.result", { href: `#/notes?note=${note.uuid}&find=${encodeURIComponent(query)}`, onclick: () => this.#remember(query) },
      h("span.result-title", { dir: "auto" }, marked(title || "(untitled)", this.scope === "content" ? "" : query)),
      snippet.trim() !== "" && h("span.result-snippet", { dir: "auto" }, marked(snippet, this.scope === "title" ? "" : query)),
      h("span.result-meta", {}, `Modified ${formatDateTime(note.lastModified)}`),
    );
  }

  // ── Recent searches (kept for this tab only) ──────────────────────

  #recentSearches() {
    try {
      const stored = JSON.parse(sessionStorage.getItem(RECENT_KEY) ?? "[]");
      return Array.isArray(stored) ? stored.filter((each) => typeof each === "string") : [];
    } catch {
      return [];
    }
  }

  #remember(query) {
    const next = [query, ...this.#recentSearches().filter((each) => each !== query)].slice(0, RECENT_LIMIT);
    try {
      sessionStorage.setItem(RECENT_KEY, JSON.stringify(next));
    } catch {
      // Storage may be blocked; recent searches are a convenience only.
    }
  }

  #drawRecent() {
    const searches = this.#recentSearches();
    this.recent.replaceChildren();
    if (searches.length === 0) return;
    this.recent.append(
      h("div.row.spread", {},
        h("h2.eyebrow", {}, "Recent searches"),
        h("button.button.text", { type: "button", onclick: () => { sessionStorage.removeItem(RECENT_KEY); this.refresh(); } }, "Clear all")),
      ...searches.map((query) =>
        h("button.recent-search", { type: "button", dir: "auto", onclick: () => { this.input.value = query; this.refresh(); } }, icon("clock"), query)),
    );
  }
}

/** `text` as text nodes, with every match of `query` wrapped in <mark>. */
function marked(text, query) {
  if (query === "") return [text];
  const parts = [];
  const haystack = text.toLowerCase();
  const needle = query.toLowerCase();
  let from = 0;
  while (haystack.length === text.length) {
    const at = haystack.indexOf(needle, from);
    if (at < 0) break;
    parts.push(text.slice(from, at), h("mark", {}, text.slice(at, at + needle.length)));
    from = at + needle.length;
  }
  parts.push(text.slice(from));
  return parts;
}
