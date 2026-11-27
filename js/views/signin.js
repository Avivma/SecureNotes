// The first screen: sign in with Google. It takes the place of the phone's
// fingerprint check.

import { h, icon } from "../ui.js";

/** `onSignIn` and `onSample` return promises; a rejection's message is shown under the button. */
export function signInScreen({ onSignIn, onSample }) {
  const error = h("p.signin-error", { role: "alert", hidden: true });
  const run = (action) => async () => {
    error.hidden = true;
    try {
      await action();
    } catch (failure) {
      error.textContent = failure.message;
      error.hidden = false;
    }
  };
  const fact = (name, title, text) => h("li", {}, icon(name, 22), h("div", {}, h("strong", {}, title), h("span", {}, text)));

  return h("div.signin", {},
    h("main.signin-main", {},
      h("div.brand", {}, icon("moon", 24), "Nocturnal Notes"),
      h("h1.signin-title", {}, "Your notes, in your own Google Drive."),
      h("p.signin-lead", {}, "Sign in to read and edit the notes your phone backed up. This site has no server that keeps them."),
      h("div.row", {},
        h("button.button.primary", { type: "button", onclick: run(onSignIn) }, "Sign in with Google", icon("arrow")),
        h("span.signin-note", {}, "Use the same account as on your phone.")),
      error,
      h("p.signin-note", {}, h("button.button.text", { type: "button", onclick: run(onSample) }, "Look around with sample notes"), " Nothing is saved anywhere."),
    ),
    h("aside.signin-aside", {},
      h("div.crescent", { "aria-hidden": "true" }),
      h("ul.facts", {},
        fact("cloudCheck", "Notes stay in your Drive", "They are read from, and saved to, the backup folder your phone created."),
        fact("folder", "Only the app's own files", "Google lets this site open the files the app created. The rest of your Drive is out of reach."),
        fact("lock", "Locked when you leave", "Access lasts for this browser tab. Close it, or press Lock, and you sign in again."))),
  );
}
