// Starts the portal: sign-in first, then the side menu and the screens.

import { forgetToken, getToken, signIn } from "./auth.js";
import { createSampleDrive } from "./demo-drive.js";
import { DriveClient } from "./drive.js";
import { Store } from "./store.js";
import { confirmDialog, h, icon, toast } from "./ui.js";
import { DriveView } from "./views/drive.js";
import { NotesView } from "./views/notes.js";
import { RecordingsView } from "./views/recordings.js";
import { RemindersView } from "./views/reminders.js";
import { SearchView } from "./views/search.js";
import { signInScreen } from "./views/signin.js";

const root = document.getElementById("app");
const store = new Store();
const app = { guard, go, lock };
/** The signed-in screens; null while the sign-in screen is up. */
let shell = null;

const ROUTES = {
  notes: { view: "notes", title: "All notes", params: (query) => ({ mode: "all", note: query.get("note"), find: query.get("find") }) },
  recent: { view: "notes", title: "Recent", params: () => ({ mode: "recent" }) },
  search: { view: "search", title: "Search" },
  reminders: { view: "reminders", title: "Reminders" },
  recordings: { view: "recordings", title: "Recordings", params: (query) => ({ note: query.get("note") }) },
  drive: { view: "drive", title: "Google Drive" },
};

// ── Signing in and out ──────────────────────────────────────────────

function showSignIn() {
  shell = null;
  document.title = "Nocturnal Notes";
  root.replaceChildren(signInScreen({
    onSignIn: async () => {
      await signIn();
      await open(new DriveClient(getToken), false);
    },
    onSample: async () => open(await createSampleDrive(), true),
  }));
}

async function open(drive, isSample) {
  const progress = h("p", { role: "status" }, "Reading your notes...");
  root.replaceChildren(h("div.loading", {}, h("div.brand", {}, icon("moon", 26), "Nocturnal Notes"), progress));
  try {
    await store.start(drive, {
      isSample,
      onProgress: (done, total) => { progress.textContent = total > 0 ? `Reading your notes... ${done} of ${total}` : "Reading your notes..."; },
    });
  } catch (error) {
    forgetToken();
    store.reset();
    showSignIn();
    toast(error.message || "Reading from Google Drive failed.", "error");
    return;
  }
  buildShell();
  route();
}

/** Forgets the access and everything read with it. Asks first if something is not saved. */
async function lock() {
  const unsaved = store.unsavedCount;
  if (unsaved > 0) {
    const confirmed = await confirmDialog({
      title: "Lock without saving?",
      body: unsaved === 1 ? "1 note has changes that are not saved to Drive. They will be lost." : `${unsaved} notes have changes that are not saved to Drive. They will be lost.`,
      confirm: "Lock anyway",
      danger: true,
    });
    if (!confirmed) return;
  }
  shell?.current?.hide?.();
  shell = null;
  forgetToken();
  store.reset();
  history.replaceState(null, "", location.pathname + location.search);
  showSignIn();
}

/**
 * Runs an action that talks to Drive. A failure is shown to the user and the
 * result is undefined; an expired sign-in shows the "sign in again" bar.
 */
async function guard(action) {
  try {
    return await action();
  } catch (error) {
    if (error.name === "AuthExpiredError") shell?.expired.removeAttribute("hidden");
    else toast(error.message || "Something went wrong.", "error");
    return undefined;
  }
}

// ── The signed-in screens ───────────────────────────────────────────

function buildShell() {
  const views = {
    notes: new NotesView(store, app),
    search: new SearchView(store, app),
    reminders: new RemindersView(store, app),
    recordings: new RecordingsView(store, app),
    drive: new DriveView(store, app),
  };
  const item = (route, iconName, label) => h("a.rail-item", { href: `#/${route}`, dataset: { route } }, icon(iconName), label);
  const driveStatus = h("small");
  const driveChip = h("a.drive-chip", { href: "#/drive", dataset: { route: "drive" } },
    icon("cloudCheck", 20, { class: "icon tertiary" }), h("span", {}, h("strong", {}, "Google Drive"), driveStatus));
  const expired = h("div.banner.error", { role: "alert", hidden: true },
    h("span", {}, "The sign-in ran out (it lasts about an hour). Your unsaved changes are still here."),
    h("button.button.primary", { type: "button", onclick: () => signIn().then(() => expired.setAttribute("hidden", "")).catch((error) => toast(error.message, "error")) }, "Sign in again"));
  const slot = h("div.view");

  const rail = h("nav.rail", { "aria-label": "Main" },
    h("div.brand", {}, icon("moon", 22), "Nocturnal Notes"),
    h("button.button.violet", { type: "button", onclick: newNote }, icon("plus"), "New note"),
    h("div.rail-items", {}, item("notes", "note", "All notes"), item("recent", "clock", "Recent"), item("reminders", "bell", "Reminders"), item("recordings", "mic", "Recordings")),
    h("div.rail-foot", {}, driveChip, h("button.rail-item", { type: "button", onclick: lock }, icon("lock"), "Lock")),
  );
  shell = { views, rail, slot, expired, driveStatus, current: null, route: null };
  root.replaceChildren(h("div.shell", {}, rail, slot));
  drawRail();
}

function drawRail() {
  if (!shell) return;
  const unsaved = store.unsavedCount;
  shell.driveStatus.textContent = unsaved > 0 ? `${unsaved} not saved` : store.isSample ? "Sample notes" : "Connected";
  for (const link of shell.rail.querySelectorAll("[data-route]")) {
    if (link.dataset.route === shell.route) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  }
}

/** Shows the screen the address names, for example "#/notes?note=…". */
function route() {
  if (!shell) return;
  const [path, queryText = ""] = location.hash.replace(/^#\/?/, "").split("?");
  const name = ROUTES[path] ? path : "notes";
  const { view, title, params } = ROUTES[name];
  const next = shell.views[view];
  if (shell.current !== next) {
    shell.current?.hide?.();
    shell.slot.replaceChildren(shell.expired, next.el);
    shell.current = next;
  }
  shell.route = name;
  document.title = `${title} · Nocturnal Notes`;
  drawRail();
  next.show(params ? params(new URLSearchParams(queryText)) : {});
}

function go(hash) {
  if (location.hash === hash) route();
  else location.hash = hash;
}

function newNote() {
  history.replaceState(null, "", "#/notes");
  route();
  shell.views.notes.newNote();
}

// ── Wiring ──────────────────────────────────────────────────────────

store.addEventListener("change", () => {
  if (!shell) return;
  shell.current?.refresh();
  drawRail();
});
window.addEventListener("hashchange", route);
window.addEventListener("beforeunload", (event) => {
  if (store.unsavedCount > 0) event.preventDefault();
});
document.addEventListener("keydown", (event) => {
  if (!shell || !(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return;
  const key = event.key.toLowerCase();
  if (key === "k") {
    event.preventDefault();
    go("#/search");
  } else if (key === "s" && shell.current === shell.views.notes) {
    event.preventDefault();
    shell.views.notes.save();
  }
});

showSignIn();
// "?sample" opens the sample notes right away; handy for trying the page out.
if (new URLSearchParams(location.search).has("sample")) open(await createSampleDrive(), true);
