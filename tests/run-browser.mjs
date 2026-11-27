// Runs the browser checks in headless Chrome and prints what failed.
//
//   node tests/run-browser.mjs            (the local server must be running on port 8765)
//   node tests/run-browser.mjs --all      also lists the checks that passed
//
// Two parts:
//   1. tests/browser-check.html: the editor and the screens, on sample notes.
//   2. The real page (index.html?sample), with its Content Security Policy:
//      a note is downloaded as .txt and a recording as .mp3, and the files
//      that land on disk are examined.
//
// Chrome is driven over its debugging port. Set CHROME to its path if it is
// not in the usual place.

import { spawn } from "node:child_process";
import { mkdtemp, readFile, readdir, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";

const CHROME = process.env.CHROME ?? "C:/Program Files/Google/Chrome/Application/chrome.exe";
const SITE = "http://localhost:8765";
const DEBUG_PORT = 9377;
const showAll = process.argv.includes("--all");
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** Calls `probe` until it returns something truthy; gives up after `timeoutMs`. */
async function until(probe, what, timeoutMs = 30_000) {
  for (const startedAt = Date.now(); Date.now() - startedAt < timeoutMs; await sleep(100)) {
    const found = await probe();
    if (found) return found;
  }
  throw new Error(`Timed out waiting for ${what}`);
}

// ── Chrome ──────────────────────────────────────────────────────────

/** A fresh profile each run: Chrome otherwise keeps old copies of the page's modules. */
const workDir = await mkdtemp(join(tmpdir(), "portal-check-"));
const downloadDir = join(workDir, "downloads");
const chrome = spawn(CHROME, [
  "--headless=new", "--disable-gpu", "--no-first-run", `--user-data-dir=${join(workDir, "profile")}`,
  `--remote-debugging-port=${DEBUG_PORT}`, "--window-size=1440,900",
  "--autoplay-policy=no-user-gesture-required", // one check records a tone, and nobody is there to click first
  "about:blank",
], { stdio: "ignore" });

/** A page in that Chrome: `evaluate` runs an expression in it and returns the value. */
async function openPage() {
  const targets = await until(async () => {
    try {
      return await (await fetch(`http://127.0.0.1:${DEBUG_PORT}/json/list`)).json();
    } catch {
      return null; // Chrome is still starting
    }
  }, "Chrome to start");
  const socket = new WebSocket(targets.find((target) => target.type === "page").webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    socket.onopen = resolve;
    socket.onerror = () => reject(new Error("Could not connect to Chrome"));
  });
  const waiting = new Map();
  const problems = [];
  let lastId = 0;
  socket.onmessage = ({ data }) => {
    const message = JSON.parse(data);
    if (message.id) {
      const { resolve, reject } = waiting.get(message.id);
      waiting.delete(message.id);
      if (message.error) reject(new Error(message.error.message));
      else resolve(message.result);
    } else if (message.method === "Runtime.exceptionThrown") {
      const details = message.params.exceptionDetails;
      problems.push(`${details.text} ${details.exception?.description ?? ""}`.trim());
    } else if (message.method === "Log.entryAdded" && message.params.entry.level === "error") {
      problems.push(`${message.params.entry.text} ${message.params.entry.url ?? ""}`.trim());
    }
  };
  const send = (method, params = {}) => new Promise((resolve, reject) => {
    waiting.set(++lastId, { resolve, reject });
    socket.send(JSON.stringify({ id: lastId, method, params }));
  });
  await send("Runtime.enable");
  await send("Log.enable");
  await send("Page.enable");
  await send("Browser.setDownloadBehavior", { behavior: "allow", downloadPath: downloadDir });
  return {
    problems,
    goTo: (url) => send("Page.navigate", { url }),
    async evaluate(expression) {
      const { result, exceptionDetails } = await send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
      if (exceptionDetails) throw new Error(exceptionDetails.exception?.description ?? exceptionDetails.text);
      return result.value;
    },
  };
}

// ── Part 1: the checks page ─────────────────────────────────────────

async function runChecksPage(page) {
  await page.goTo(`${SITE}/tests/browser-check.html`);
  const report = await until(
    () => page.evaluate(`document.getElementById("report")?.dataset.done ? document.getElementById("report").textContent : ""`),
    "the checks page to finish", 60_000);
  const lines = report.split("\n");
  console.log((showAll ? lines : lines.filter((line) => !line.startsWith("ok "))).join("\n").trim());
  return lines.filter((line) => line.startsWith("FAIL")).length;
}

// ── Part 2: downloads from the real page ────────────────────────────

const failures = [];
function expect(isTrue, what) {
  if (!isTrue) failures.push(what);
  if (showAll || !isTrue) console.log(`${isTrue ? "ok  " : "FAIL"} ${what}`);
}

/** Clicks the first element that matches; `text` narrows it to the one with that label. */
const click = (selector, text = null) => `(() => {
  const found = [...document.querySelectorAll(${JSON.stringify(selector)})].find((each) => ${text === null ? "true" : `each.textContent === ${JSON.stringify(text)}`});
  if (!found) throw new Error("Nothing on the page matches " + ${JSON.stringify(`${selector} ${text ?? ""}`)});
  found.click();
})()`;

async function downloadedFile(ending) {
  const name = await until(async () => {
    const names = await readdir(downloadDir).catch(() => []);
    return names.find((each) => each.endsWith(ending));
  }, `a ${ending} file in the downloads folder`);
  return { name, bytes: await readFile(join(downloadDir, name)) };
}

async function runRealPage(page) {
  await page.goTo(`${SITE}/?sample#/notes`);
  await until(() => page.evaluate(`document.querySelectorAll(".card").length > 0`), "the sample notes");

  await page.evaluate(click(".card-open .card-title", "Groceries"));
  await page.evaluate(click('[aria-label="More options"]'));
  await page.evaluate(click(".menu button", "Download as text"));
  const text = await downloadedFile(".txt");
  expect(text.name === "Groceries.txt", `the note's file is named Groceries.txt (got ${text.name})`);
  expect(text.bytes.toString("utf8") === "Groceries\n- milk\n- bread\n- eggs",
    `the file holds the note's words and line breaks only (got ${JSON.stringify(text.bytes.toString("utf8"))})`);

  await page.evaluate(`location.hash = "#/recordings"`);
  await until(() => page.evaluate(`document.querySelectorAll(".recording").length > 0`), "the recordings");
  await page.evaluate(click('[aria-label="Download as MP3"]'));
  const mp3 = await downloadedFile(".mp3");
  expect(mp3.name.endsWith(" - sample.mp3"), `the recording's file keeps its name, ending in .mp3 (got ${mp3.name})`);
  expect(mp3.bytes[0] === 0xff && (mp3.bytes[1] & 0xe0) === 0xe0, "the file starts with an MP3 frame");
  expect(mp3.bytes.length > 10_000, `the file has sound in it (${mp3.bytes.length} bytes)`);
}

// ── Run ─────────────────────────────────────────────────────────────

let failed = 1;
try {
  const page = await openPage();
  failed = await runChecksPage(page);
  await runRealPage(page);
  failed += failures.length;
  // The page's security policy reports what it blocks as an error; a clean run has none.
  for (const problem of page.problems) console.log(`PAGE ERROR ${problem}`);
  failed += page.problems.length;
  console.log(failed === 0 ? "Real page: downloads work." : `${failed} problem(s).`);
} catch (error) {
  console.log(`FAIL ${error.message}`);
} finally {
  chrome.kill();
  await sleep(500); // Chrome lets go of its files a moment after it stops
  await rm(workDir, { recursive: true, force: true, maxRetries: 5, retryDelay: 300 }).catch(() => {});
}
process.exit(failed === 0 ? 0 : 1);
