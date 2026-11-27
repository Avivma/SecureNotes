// The Reminders screen: upcoming and passed reminders, and a form to add or
// change one. The phone is what shows the notification; this site only edits.

import { confirmDialog, fill, formatReminderTime, h, icon, toLocalInput, toast } from "../ui.js";

const HOUR = 3_600_000;
const CALENDAR_EVENT_MINUTES = 30;

export class RemindersView {
  constructor(store, app) {
    this.store = store;
    this.app = app;
    /** The reminder in the form; null while adding a new one. */
    this.editing = null;
    this.isFormOpen = false;

    this.lists = h("div.wide.stack", { style: { gap: "24px" } });
    this.formTitle = h("h2");
    this.text = h("input.field", { id: "reminder-text", type: "text", dir: "auto", maxlength: 500 });
    this.time = h("input.field", { id: "reminder-time", type: "datetime-local" });
    this.hint = h("p.field-hint", { role: "alert", hidden: true });
    this.calendarButton = h("button.button.text.start", { type: "button", onclick: () => this.#addToCalendar() }, icon("calendarPlus"), "Add to calendar");
    this.deleteButton = h("button.button.text.danger.start", { type: "button", onclick: () => this.#delete() }, icon("trash"), "Delete reminder");
    this.form = h("form.panel.narrow", { "aria-label": "Reminder", hidden: true, onsubmit: (event) => { event.preventDefault(); this.#save(); } },
      this.formTitle,
      h("div.field-group", {}, h("label", { for: "reminder-text" }, "Remind me to..."), this.text),
      h("div.field-group", {}, h("label", { for: "reminder-time" }, "Date and time"), this.time),
      this.hint,
      h("div.stack", { style: { gap: "2px" } }, this.calendarButton, this.deleteButton),
      h("div.panel-actions", {},
        h("button.button.ghost", { type: "button", onclick: () => this.#close() }, "Cancel"),
        h("button.button.primary", { type: "submit" }, "Save")),
    );
    this.el = h("div.page", {},
      h("div.row.spread", {},
        h("h1.page-title", {}, "Reminders"),
        h("button.button.violet", { type: "button", onclick: () => this.#open(null) }, icon("plus"), "New reminder")),
      h("p.callout", {}, icon("info"), "Reminders ring on your phone. Changes you make here reach it the next time it restores from Drive."),
      h("div.columns", {}, this.lists, this.form),
    );
  }

  show() {
    this.refresh();
  }

  refresh() {
    if (this.editing && !this.store.reminders.includes(this.editing)) this.#close();
    const now = Date.now();
    const upcoming = this.store.reminders.filter((r) => r.remindAt >= now).sort((a, b) => a.remindAt - b.remindAt);
    const passed = this.store.reminders.filter((r) => r.remindAt < now).sort((a, b) => b.remindAt - a.remindAt);
    fill(this.lists,
      upcoming.length > 0 && this.#list("Upcoming", upcoming, false),
      passed.length > 0 && this.#list("Passed", passed, true),
      this.store.reminders.length === 0 && h("p.empty", {}, "No reminders yet. Press New reminder to add one."),
    );
  }

  #list(label, reminders, isPassed) {
    return h("section.stack", {}, h("h2.eyebrow", {}, label), reminders.map((reminder) =>
      h(`button.reminder${isPassed ? ".passed" : ""}`, { type: "button", "aria-pressed": String(this.isFormOpen && reminder === this.editing), onclick: () => this.#open(reminder) },
        icon(isPassed ? "bellOff" : "bell", 20),
        h("span", {}, h("strong", { dir: "auto" }, reminder.text), h("small", {}, formatReminderTime(reminder.remindAt))))));
  }

  #open(reminder) {
    this.editing = reminder;
    this.isFormOpen = true;
    this.form.hidden = false;
    this.formTitle.textContent = reminder ? "Reminder" : "New reminder";
    this.text.value = reminder?.text ?? "";
    // A new reminder, or one whose time has passed, starts an hour from now (as on the phone).
    const isPassed = reminder && reminder.remindAt < Date.now();
    this.time.value = toLocalInput(reminder && !isPassed ? reminder.remindAt : Date.now() + HOUR);
    this.#showHint(isPassed ? "This time has passed. Pick a new time to be reminded again." : "");
    this.calendarButton.hidden = !reminder;
    this.deleteButton.hidden = !reminder;
    this.refresh();
    this.text.focus();
  }

  #close() {
    this.editing = null;
    this.isFormOpen = false;
    this.form.hidden = true;
    this.refresh();
  }

  #showHint(message) {
    this.hint.textContent = message;
    this.hint.hidden = message === "";
  }

  async #save() {
    const text = this.text.value.trim();
    const remindAt = new Date(this.time.value).getTime();
    if (text === "") return this.#showHint("Write what to be reminded of.");
    if (!Number.isFinite(remindAt)) return this.#showHint("Pick a date and a time.");
    if (remindAt <= Date.now()) return this.#showHint("Pick a time in the future.");
    const saved = await this.app.guard(() => this.store.saveReminder(this.editing, { text, remindAt }));
    if (!saved) return;
    this.#close();
    toast("Reminder saved. Your phone gets it on its next restore from Drive.");
  }

  async #delete() {
    const reminder = this.editing;
    const confirmed = await confirmDialog({ title: "Delete reminder?", body: "It goes to the Drive trash. Your phone keeps its copy until you delete it there too.", confirm: "Delete", danger: true });
    if (confirmed) await this.app.guard(() => this.store.deleteReminder(reminder));
  }

  /** Opens Google Calendar on a new event with the reminder's text and time; it is saved there, by you. */
  #addToCalendar() {
    const stamp = (time) => new Date(time).toISOString().replace(/[-:]|\.\d{3}/g, "");
    const start = this.editing.remindAt;
    const params = new URLSearchParams({
      action: "TEMPLATE",
      text: this.editing.text,
      dates: `${stamp(start)}/${stamp(start + CALENDAR_EVENT_MINUTES * 60_000)}`,
    });
    window.open(`https://calendar.google.com/calendar/render?${params}`, "_blank", "noopener");
  }
}
