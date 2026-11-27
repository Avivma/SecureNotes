// The Google Drive screen: which account and folder the notes live in, what
// is not saved yet, and how this site and the phone share the same files.

import { confirmDialog, formatBackupTime, h, icon, promptDialog, toast } from "../ui.js";

export class DriveView {
  constructor(store, app) {
    this.store = store;
    this.app = app;
    this.body = h("div.columns");
    this.el = h("div.page", {},
      h("div.stack", { style: { gap: "6px" } },
        h("h1.page-title", {}, "Google Drive"),
        h("p", { style: { maxWidth: "600px", color: "var(--text-soft)" } },
          "Your notes live in a folder in your own Google Drive. This site can only see the files the app creates there.")),
      this.body,
    );
  }

  show() {
    this.refresh();
  }

  refresh() {
    const { store } = this;
    const unsaved = store.unsavedCount;
    const setting = (label, ...value) => h("div.setting", {}, h("span", {}, label), ...value);

    this.body.replaceChildren(
      h("div.wide.stack", { style: { gap: "16px" } },
        h("section.account", { "aria-label": "Account" },
          icon("cloudCheck", 28, { class: "icon tertiary" }),
          h("div", {}, h("small", {}, store.isSample ? "Showing" : "Connected as"), h("strong", {}, store.email)),
          h("button.button.danger", { type: "button", onclick: () => this.#disconnect() }, store.isSample ? "Close the samples" : "Disconnect")),

        h("section.settings", { "aria-label": "Folder and saving" },
          setting("Folder in Drive",
            h("strong", {}, icon("folder"), store.folderName ?? "Not created yet"),
            store.folderName && h("button.button.text", { type: "button", onclick: () => this.#renameFolder() }, "Rename")),
          setting("Last saved from this site", h("strong", {}, store.lastSavedAt ? formatBackupTime(store.lastSavedAt) : "Nothing yet in this tab")),
          setting("Last change in Drive", h("strong", {}, store.lastChangeAt ? formatBackupTime(store.lastChangeAt) : "Never")),
          h("div.setting", {},
            h("span", { style: { color: "var(--text)", fontWeight: "600", display: "flex", alignItems: "center", gap: "10px" } },
              icon(unsaved === 0 ? "check" : "cloud", 20, unsaved === 0 ? { class: "icon tertiary" } : {}),
              unsaved === 0 ? "Everything is saved" : unsaved === 1 ? "1 note has changes not saved yet" : `${unsaved} notes have changes not saved yet`),
            h("button.button.primary", { type: "button", onclick: () => this.#reload() }, icon("reload"), "Reload from Drive"))),

        store.unreadable > 0 && h("p.callout.warn", {}, icon("warning"),
          `${store.unreadable} file${store.unreadable === 1 ? "" : "s"} in the folder could not be read as a note and ${store.unreadable === 1 ? "is" : "are"} not shown.`),
        store.untaggedCount > 0 && h("p.callout.warn", {}, icon("warning"),
          "Google hides the phone's file labels from this site. Editing existing notes works. " +
          "Notes, reminders and recordings created here may not appear on your phone, and recordings are matched to notes by name."),
      ),

      h("section.panel.outlined.narrow", { "aria-labelledby": "with-phone" },
        h("h2", { id: "with-phone" }, "Working with your phone"),
        h("ol.rules", {},
          h("li", {}, h("span", {}, "What you save here goes straight into the Drive folder.")),
          h("li", {}, h("span", {}, "Your phone picks it up when you press ", h("strong", {}, "Restore from Drive"), " there.")),
          h("li", {}, h("span", {}, "For a note changed in both places, the copy edited later is kept.")),
          h("li", {}, h("span", {}, "What you delete here goes to the Drive trash. Your phone keeps its own copy until you delete it there too.")))),
    );
  }

  async #renameFolder() {
    const name = await promptDialog({ title: "Backup folder name", label: "Folder name", value: this.store.folderName });
    if (!name || name === this.store.folderName) return;
    await this.app.guard(() => this.store.renameFolder(name));
    toast("Folder renamed. Your phone shows the new name after its next backup or restore.");
  }

  async #reload() {
    await this.app.guard(() => this.store.reload());
    toast("Read from Drive again.");
  }

  async #disconnect() {
    if (this.store.isSample) return this.app.lock();
    const confirmed = await confirmDialog({
      title: "Disconnect Google Drive?",
      body: "This tab forgets its access. Your notes stay in your Drive, and your phone stays connected.",
      confirm: "Disconnect",
      danger: true,
    });
    if (confirmed) this.app.lock();
  }
}
