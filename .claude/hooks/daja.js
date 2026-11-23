// "daja"  = don't act, just answer.
// "udaja" = do you understand? don't act, just answer.
//
// Usage (from .claude/settings.json):
//   node daja.js prompt  -> UserPromptSubmit: set/clear the per-session flag, inject reminder
//   node daja.js tool    -> PreToolUse: deny state-changing tools while the flag is set
//
// The flag lives until the next prompt that does not contain the keyword.

const fs = require("fs");
const path = require("path");

const STATE_DIR = path.join(__dirname, "state");
const KEYWORD = /(^|[^a-z0-9_])(u?daja)(?![a-z0-9_])/i;

function readStdin() {
  try {
    return JSON.parse(fs.readFileSync(0, "utf8") || "{}");
  } catch {
    return {};
  }
}

function flagPath(sessionId) {
  const safe = String(sessionId || "default").replace(/[^A-Za-z0-9_-]/g, "_");
  return path.join(STATE_DIR, `daja-${safe}.flag`);
}

function onPrompt(input) {
  const match = KEYWORD.exec(String(input.prompt || ""));
  const flag = flagPath(input.session_id);

  if (!match) {
    try { fs.unlinkSync(flag); } catch {}
    return;
  }

  const mode = match[2].toLowerCase();
  fs.mkdirSync(STATE_DIR, { recursive: true });
  fs.writeFileSync(flag, mode);

  const base =
    "DAJA MODE (enforced by a harness hook): the user wrote \"" + mode + "\" = \"don't act, just answer\". " +
    "Reply with a text answer only. Do NOT edit, write, create, move or delete files, do NOT run builds, " +
    "commits or any state-changing command, and do NOT start agents or workflows. " +
    "Read-only lookups (Read, Grep, Glob) are allowed if you need them to answer. " +
    "File-changing tools, shell commands and agents are blocked for this turn.";
  const extra = mode === "udaja"
    ? " UDAJA: the user is asking \"do you understand?\". Restate in your own words what you understood " +
      "they want, point out anything ambiguous, and stop. Do not start the work."
    : "";

  process.stdout.write(JSON.stringify({
    hookSpecificOutput: {
      hookEventName: "UserPromptSubmit",
      additionalContext: base + extra,
    },
  }));
}

function onTool(input) {
  let mode;
  try { mode = fs.readFileSync(flagPath(input.session_id), "utf8").trim(); } catch { return; }

  process.stdout.write(JSON.stringify({
    hookSpecificOutput: {
      hookEventName: "PreToolUse",
      permissionDecision: "deny",
      permissionDecisionReason:
        `Blocked by the "${mode}" hook: the user asked for an answer only (don't act). ` +
        `Answer in text without using ${input.tool_name || "this tool"}.`,
    },
  }));
}

const input = readStdin();
if (process.argv[2] === "prompt") onPrompt(input);
else if (process.argv[2] === "tool") onTool(input);
