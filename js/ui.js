// Small building blocks shared by every screen: elements, icons, dates,
// dialogs and the message bar. Text always goes in as text nodes, never as
// HTML, so a note's content can never inject markup.

const SVG = "http://www.w3.org/2000/svg";

/**
 * Creates an element. `tag` may carry classes ("button.primary.wide").
 * Props starting with "on" are listeners; `class`, `dataset` and `style` are
 * handled; everything else becomes an attribute (skipped when null or false).
 * Children may be nodes, strings, or arrays of them; null and false are skipped.
 */
export function h(tag, props = {}, ...children) {
  const [name, ...classes] = tag.split(".");
  const element = document.createElement(name);
  if (classes.length > 0) element.className = classes.join(" ");
  for (const [key, value] of Object.entries(props ?? {})) {
    if (value == null || value === false) continue;
    if (key.startsWith("on")) element.addEventListener(key.slice(2), value);
    else if (key === "class") element.classList.add(...String(value).split(" ").filter(Boolean));
    else if (key === "dataset") Object.assign(element.dataset, value);
    else if (key === "style") Object.assign(element.style, value);
    else if (key === "value") element.value = value;
    else element.setAttribute(key, value === true ? "" : value);
  }
  element.append(...children.flat(Infinity).filter((child) => child != null && child !== false));
  return element;
}

/** Replaces an element's children. Takes the same kinds of children as `h`, so `condition && node` is safe. */
export function fill(element, ...children) {
  element.replaceChildren(...children.flat(Infinity).filter((child) => child != null && child !== false));
}

// ── Icons ───────────────────────────────────────────────────────────
// Each icon is a list of shapes on a 24×24 grid, drawn with the current text color.

const ICONS = {
  moon: [["path", { d: "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z" }]],
  plus: [["path", { d: "M12 5v14M5 12h14" }]],
  note: [["path", { d: "M6 3h8l4 4v14H6z" }], ["path", { d: "M9 12h6M9 16h6" }]],
  clock: [["circle", { cx: 12, cy: 12, r: 9 }], ["path", { d: "M12 7v5l3 2" }]],
  bell: [["path", { d: "M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z" }], ["path", { d: "M10 21h4" }]],
  bellOff: [["path", { d: "M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z" }], ["path", { d: "M10 21h4" }], ["path", { d: "M4 4l16 16" }]],
  mic: [["rect", { x: 9, y: 3, width: 6, height: 11, rx: 3 }], ["path", { d: "M5 11a7 7 0 0 0 14 0M12 18v3" }]],
  cloud: [["path", { d: "M7 18a4 4 0 0 1-.5-7.97A6 6 0 0 1 18 9.5a4.25 4.25 0 0 1 0 8.5z" }]],
  cloudCheck: [["path", { d: "M7 18a4 4 0 0 1-.5-7.97A6 6 0 0 1 18 9.5a4.25 4.25 0 0 1 0 8.5z" }], ["path", { d: "M9.5 13.5l2 2 3.5-4" }]],
  lock: [["rect", { x: 5, y: 11, width: 14, height: 9, rx: 2 }], ["path", { d: "M8 11V8a4 4 0 0 1 8 0v3" }]],
  search: [["circle", { cx: 11, cy: 11, r: 6.5 }], ["path", { d: "M16 16l4.5 4.5" }]],
  star: [["path", { d: "M12 3.5l2.6 5.3 5.9.9-4.25 4.1 1 5.8L12 16.9l-5.25 2.7 1-5.8L3.5 9.7l5.9-.9z" }]],
  grip: [["path", { d: "M9 6h.01M15 6h.01M9 12h.01M15 12h.01M9 18h.01M15 18h.01", "stroke-width": 3 }]],
  more: [["path", { d: "M12 5h.01M12 12h.01M12 19h.01", "stroke-width": 3.4 }]],
  undo: [["path", { d: "M8 5L4 9l4 4" }], ["path", { d: "M4 9h10a5.5 5.5 0 0 1 0 11h-4" }]],
  redo: [["path", { d: "M16 5l4 4-4 4" }], ["path", { d: "M20 9H10a5.5 5.5 0 0 0 0 11h4" }]],
  bullets: [["path", { d: "M9 7h11M9 12h11M9 17h11" }], ["path", { d: "M4.5 7h.01M4.5 12h.01M4.5 17h.01", "stroke-width": 3 }]],
  numbers: [["path", { d: "M10 7h10M10 12h10M10 17h10" }], ["path", { d: "M4 5.5l1.5-1v5M3.8 14.3c.3-1.1 2.5-1 2.5.2 0 1-2.5 1.8-2.5 3.2h2.7", "stroke-width": 1.4 }]],
  clearFormat: [["path", { d: "M7 5h11M12.5 5l-2.5 14M7.5 19h5" }], ["path", { d: "M4 21L20 3" }]],
  noColor: [["circle", { cx: 12, cy: 12, r: 8.5 }], ["path", { d: "M6 18L18 6" }]],
  trash: [["path", { d: "M4 7h16M9 7V4h6v3M6.5 7l1 13h9l1-13" }]],
  edit: [["path", { d: "M4 20l1-4L16.5 4.5l3 3L8 19z" }]],
  copy: [["rect", { x: 8, y: 8, width: 12, height: 12, rx: 2 }], ["path", { d: "M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2" }]],
  close: [["path", { d: "M6 6l12 12M18 6L6 18" }]],
  up: [["path", { d: "M6 15l6-6 6 6" }]],
  down: [["path", { d: "M6 9l6 6 6-6" }]],
  arrow: [["path", { d: "M5 12h14M13 6l6 6-6 6" }]],
  folder: [["path", { d: "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" }]],
  calendar: [["rect", { x: 4, y: 5, width: 16, height: 15, rx: 2 }], ["path", { d: "M4 10h16M8 3v4M16 3v4" }]],
  calendarPlus: [["rect", { x: 4, y: 5, width: 16, height: 15, rx: 2 }], ["path", { d: "M4 10h16M12 13v4M10 15h4" }]],
  play: [["path", { d: "M8.5 5.5v13l10-6.5z", fill: "currentColor", stroke: "none" }]],
  stop: [["rect", { x: 6.5, y: 6.5, width: 11, height: 11, rx: 2, fill: "currentColor", stroke: "none" }]],
  check: [["circle", { cx: 12, cy: 12, r: 9 }], ["path", { d: "M8 12.5l2.7 2.7L16 9.5" }]],
  info: [["circle", { cx: 12, cy: 12, r: 9 }], ["path", { d: "M12 11v6M12 7.5v.5" }]],
  warning: [["path", { d: "M12 4l9 16H3z" }], ["path", { d: "M12 10v5M12 17.5v.5" }]],
  reload: [["path", { d: "M20 12a8 8 0 1 1-2.4-5.7" }], ["path", { d: "M20 4v5h-5" }]],
  download: [["path", { d: "M12 4v11M7.5 10.5L12 15l4.5-4.5" }], ["path", { d: "M5 19.5h14" }]],
};

/** A decorative icon; the button or text around it carries the meaning. */
export function icon(name, size = 18, props = {}) {
  const svg = document.createElementNS(SVG, "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("width", size);
  svg.setAttribute("height", size);
  svg.setAttribute("aria-hidden", "true");
  svg.classList.add("icon");
  for (const [key, value] of Object.entries(props)) svg.setAttribute(key, value);
  for (const [tag, attributes] of ICONS[name]) {
    const shape = document.createElementNS(SVG, tag);
    for (const [key, value] of Object.entries(attributes)) shape.setAttribute(key, value);
    svg.append(shape);
  }
  return svg;
}

// ── Dates ───────────────────────────────────────────────────────────

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;
const two = (n) => String(n).padStart(2, "0");
const dateTime = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23" });
const weekdayDateTime = new Intl.DateTimeFormat("en-GB", { weekday: "short", day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit", hourCycle: "h23" });
const monthDay = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric" });
const monthDayYear = new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric", year: "numeric" });

/** "2h ago", "Yesterday", "Oct 24": how long ago a note changed. */
export function formatAgo(time, now = Date.now()) {
  const ago = now - time;
  if (ago < MINUTE) return "Just now";
  if (ago < HOUR) return `${Math.floor(ago / MINUTE)}m ago`;
  if (ago < DAY) return `${Math.floor(ago / HOUR)}h ago`;
  if (ago < 2 * DAY) return "Yesterday";
  if (ago < 7 * DAY) return `${Math.floor(ago / DAY)}d ago`;
  const sameYear = new Date(time).getFullYear() === new Date(now).getFullYear();
  return (sameYear ? monthDay : monthDayYear).format(time);
}

/** "26 Nov 2026, 14:05" */
export function formatDateTime(time) {
  return dateTime.format(time);
}

/** "Fri, 27 Nov 2026, 09:00" */
export function formatReminderTime(time) {
  return weekdayDateTime.format(time);
}

/** "14:05" today, otherwise "26 Nov 2026, 14:05". */
export function formatSavedAt(time, now = Date.now()) {
  const d = new Date(time);
  const isToday = d.toDateString() === new Date(now).toDateString();
  return isToday ? `${two(d.getHours())}:${two(d.getMinutes())}` : formatDateTime(time);
}

/** "26/11/2026 14:05", as the phone shows its last backup. */
export function formatBackupTime(time) {
  const d = new Date(time);
  return `${d.getDate()}/${d.getMonth() + 1}/${d.getFullYear()} ${two(d.getHours())}:${two(d.getMinutes())}`;
}

/** Minutes and seconds, for example "1:05". */
export function formatDuration(ms) {
  const seconds = Math.max(0, Math.round(ms / 1000));
  return `${Math.floor(seconds / 60)}:${two(seconds % 60)}`;
}

/** The value a datetime-local input takes for a time, in this computer's time zone. */
export function toLocalInput(time) {
  const d = new Date(time);
  return `${d.getFullYear()}-${two(d.getMonth() + 1)}-${two(d.getDate())}T${two(d.getHours())}:${two(d.getMinutes())}`;
}

// ── Files ───────────────────────────────────────────────────────────

/** How long the browser gets to start reading a file before its memory is released. */
const RELEASE_FILE_AFTER_MS = 60_000;

/** Hands a file made in this tab to the browser, which puts it in the Downloads folder. */
export function saveFile(blob, fileName) {
  const url = URL.createObjectURL(blob);
  const link = h("a", { href: url, download: fileName, hidden: true });
  document.body.append(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), RELEASE_FILE_AFTER_MS);
}

// ── Messages ────────────────────────────────────────────────────────

let toastTimer = null;

/** A short message at the bottom of the screen. `kind` is "" or "error". */
export function toast(message, kind = "") {
  let bar = document.getElementById("toast");
  if (!bar) {
    bar = h("div", { id: "toast", role: "status", "aria-live": "polite" });
    document.body.append(bar);
  }
  bar.textContent = message;
  bar.className = `toast ${kind} visible`;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => bar.classList.remove("visible"), kind === "error" ? 8000 : 4000);
}

// ── Dialogs ─────────────────────────────────────────────────────────

/**
 * A question in the middle of the screen. `choices` are buttons:
 * { label, value, kind } with kind "primary", "danger" or "". Resolves with
 * the chosen value, or null if the dialog was dismissed.
 */
export function ask({ title, body = "", choices, content = null }) {
  return new Promise((resolve) => {
    const dialog = h("dialog.dialog", {},
      h("h2", {}, title),
      body && h("p", {}, body),
      content,
      h("div.dialog-actions", {}, choices.map((choice) =>
        h(`button.button.${choice.kind || "ghost"}`, { type: "button", onclick: () => close(choice.value) }, choice.label))),
    );
    const close = (value) => {
      resolve(typeof value === "function" ? value() : value);
      dialog.close();
      dialog.remove();
    };
    dialog.addEventListener("cancel", (event) => {
      event.preventDefault();
      close(null);
    });
    document.body.append(dialog);
    dialog.showModal();
  });
}

export function confirmDialog({ title, body, confirm, danger = false }) {
  return ask({
    title,
    body,
    choices: [{ label: "Cancel", value: false }, { label: confirm, value: true, kind: danger ? "danger" : "primary" }],
  }).then(Boolean);
}

/** Asks for one line of text. Opens with the current value selected. Resolves with the text, or null. */
export function promptDialog({ title, label, value, confirm = "Save" }) {
  const input = h("input.field", { type: "text", id: "prompt-input", value, dir: "auto" });
  const result = ask({
    title,
    content: h("div.field-group", {}, h("label", { for: "prompt-input" }, label), input),
    choices: [{ label: "Cancel", value: null }, { label: confirm, value: () => input.value.trim(), kind: "primary" }],
  });
  input.addEventListener("keydown", (event) => {
    if (event.key === "Enter") input.closest("dialog").querySelector(".button.primary").click();
  });
  requestAnimationFrame(() => input.select());
  return result;
}
