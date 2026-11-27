// Step 1 of the web portal plan: sign in with Google and list every file this
// page is allowed to see in Drive. With the drive.file scope that is only what
// "the app" created, so if the phone's folder and notes show up here, a web
// client can reach the files the Android client made.

// The Web application client ID from the same Google Cloud project as the
// Android client (it starts with the same project number, 439110959426-).
// A client ID is not a secret. Never put a client secret in this file.
const CLIENT_ID = "439110959426-jbad4nbi320t2bd0q6t7j6dgatj6khj3.apps.googleusercontent.com";

const SCOPE = "https://www.googleapis.com/auth/drive.file";
const DRIVE = "https://www.googleapis.com/drive/v3";
const UPLOAD = "https://www.googleapis.com/upload/drive/v3";
const FOLDER_TYPE = "application/vnd.google-apps.folder";
const TEST_FILE_NAME = "web-portal-test.txt";

const signInButton = document.getElementById("signIn");
const createTestButton = document.getElementById("createTest");
const statusBox = document.getElementById("status");
const table = document.getElementById("files");

/** Kept in memory only; gone when the tab closes. */
let accessToken = null;
let tokenClient = null;

signInButton.addEventListener("click", signIn);
createTestButton.addEventListener("click", createTestFile);

// ── Sign in ─────────────────────────────────────────────────────────

/** Must run from a click: Google opens a popup, which browsers block otherwise. */
function signIn() {
  if (CLIENT_ID.startsWith("PASTE_")) {
    return show("error", "Set CLIENT_ID at the top of app.js to your Web application client ID.");
  }
  if (!window.google?.accounts?.oauth2) {
    return show("error", "Google's sign-in script did not load. Check the network or an ad blocker.");
  }
  tokenClient ??= google.accounts.oauth2.initTokenClient({
    client_id: CLIENT_ID,
    scope: SCOPE,
    callback: onToken,
    error_callback: (error) => show("error", `Sign-in did not finish: ${error.type}`),
  });
  tokenClient.requestAccessToken();
}

async function onToken(response) {
  if (response.error) {
    return show("error", `Google refused: ${response.error} ${response.error_description ?? ""}`);
  }
  if (!google.accounts.oauth2.hasGrantedAllScopes(response, SCOPE)) {
    return show("error", "Drive access was not granted. Sign in again and tick the Drive checkbox.");
  }
  accessToken = response.access_token;
  createTestButton.disabled = false;
  await listFiles();
}

// ── Drive calls ─────────────────────────────────────────────────────

async function drive(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    headers: { Authorization: `Bearer ${accessToken}`, ...options.headers },
  });
  if (response.status === 401) {
    accessToken = null;
    throw new Error("The sign-in expired. Press \"Sign in and list files\" again.");
  }
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    throw new Error(`Drive error ${response.status}: ${body?.error?.message ?? response.statusText}`);
  }
  return response.json();
}

/** Every file and folder this page can see, following pages until the end. */
async function fetchVisibleFiles() {
  const files = [];
  let pageToken = "";
  do {
    const params = new URLSearchParams({
      q: "trashed = false",
      fields: "nextPageToken,files(id,name,mimeType,modifiedTime,parents,appProperties)",
      pageSize: "1000",
      orderBy: "folder,name",
    });
    if (pageToken) params.set("pageToken", pageToken);
    const page = await drive(`${DRIVE}/files?${params}`);
    files.push(...page.files);
    pageToken = page.nextPageToken ?? "";
  } while (pageToken);
  return files;
}

/** The signed-in account, so a wrong-account sign-in is obvious. */
async function fetchAccountEmail() {
  try {
    const about = await drive(`${DRIVE}/about?fields=user(emailAddress)`);
    return about.user.emailAddress;
  } catch {
    return "unknown account";
  }
}

async function listFiles() {
  show("", "Listing files…");
  try {
    const [email, files] = await Promise.all([fetchAccountEmail(), fetchVisibleFiles()]);
    renderFiles(files);
    const firstNote = files.find(isNoteFile);
    const readCheck = firstNote ? await readNote(firstNote) : null;
    show(...verdict(email, files, readCheck));
  } catch (error) {
    show("error", error.message);
  }
}

function isNoteFile(file) {
  return file.name.endsWith(".note");
}

/**
 * Seeing a file in the list is not the same as being allowed to open it, so
 * one note is downloaded and parsed. Returns a one-line result for the verdict.
 */
async function readNote(file) {
  try {
    const note = await drive(`${DRIVE}/files/${encodeURIComponent(file.id)}?alt=media`);
    const text = note.content?.text;
    if (typeof note.uuid !== "string" || typeof text !== "string") {
      return { ok: false, message: `Opened "${file.name}", but it is not in the expected note format.` };
    }
    const spans = note.content.spans?.length ?? 0; // the phone leaves out an empty list
    return {
      ok: true,
      message: `Opened "${file.name}": format ${note.formatVersion}, ${text.length} characters, ${spans} formatting range(s).`,
    };
  } catch (error) {
    return { ok: false, message: `Could not open "${file.name}": ${error.message}` };
  }
}

/**
 * Creates a small text file from this page. If the page lists its own test
 * file but nothing from the phone, the page works and the phone's files are
 * simply not visible to a web client.
 */
async function createTestFile() {
  createTestButton.disabled = true;
  try {
    const metadata = { name: TEST_FILE_NAME, mimeType: "text/plain" };
    const body = new FormData();
    body.append("metadata", new Blob([JSON.stringify(metadata)], { type: "application/json" }));
    body.append("file", new Blob([`Created by the web portal test page at ${new Date().toISOString()}`], { type: "text/plain" }));
    await drive(`${UPLOAD}/files?uploadType=multipart`, { method: "POST", body });
    await listFiles();
  } catch (error) {
    show("error", error.message);
  } finally {
    createTestButton.disabled = accessToken === null;
  }
}

// ── Display ─────────────────────────────────────────────────────────

/** [readCheck] is the result of opening one note, or null if there was none to open. */
function verdict(email, files, readCheck) {
  const fromThisPage = files.filter((file) => file.name === TEST_FILE_NAME);
  const fromElsewhere = files.filter((file) => file.name !== TEST_FILE_NAME);
  const folders = fromElsewhere.filter((file) => file.mimeType === FOLDER_TYPE).length;
  const notes = fromElsewhere.filter(isNoteFile);
  const tagged = notes.filter((file) => file.appProperties?.uuid).length;
  const header = `Signed in as ${email}.\n`;

  if (fromElsewhere.length > 0) {
    const lines = [
      `${header}1. Listing: this page sees ${fromElsewhere.length} item(s) it did not create: ` +
        `${folders} folder(s), ${notes.length} .note file(s).`,
      `2. Tags: ${tagged} of ${notes.length} note file(s) show the phone's hidden note ID` +
        (notes.length > 0 && tagged === 0 ? " (tags are NOT visible to a web client; the page must read the ID from inside the file)." : "."),
      `3. Reading: ${readCheck ? readCheck.message : "no .note file to open."}`,
      "",
      readCheck?.ok
        ? "If these are the phone's backup, a web client CAN list and read the Android client's files."
        : readCheck
          ? "Files are listed, but reading one did not work. See line 3."
          : "Something is visible, but no note file. Back up at least one note from the phone and try again.",
    ];
    return [readCheck?.ok ? "ok" : "warn", lines.join("\n")];
  }
  if (fromThisPage.length > 0) {
    return ["warn", `${header}This page sees only its own test file.\n` +
      "If the phone has already backed up to this account, a web client can NOT see the Android client's files."];
  }
  return ["warn", `${header}This page sees nothing in Drive.\n` +
    "Either the phone has not backed up to this account yet, or its files are not visible to a web client. " +
    "Press \"Create a test file\" to confirm the page itself works."];
}

function renderFiles(files) {
  const namesById = new Map(files.map((file) => [file.id, file.name]));
  const rows = files.map((file) => {
    const parent = file.parents?.[0];
    return [
      file.name,
      file.mimeType === FOLDER_TYPE ? "folder" : "file",
      new Date(file.modifiedTime).toLocaleString(),
      parent ? (namesById.get(parent) ?? "(My Drive or not visible)") : "",
      file.appProperties?.uuid ?? "",
      file.id,
    ];
  });

  const body = table.tBodies[0];
  body.replaceChildren(...rows.map((cells) => {
    const row = document.createElement("tr");
    cells.forEach((text, index) => {
      const cell = document.createElement("td");
      cell.textContent = text; // textContent: file names can never inject HTML
      if (index === 0) cell.dir = "auto";
      if (index === cells.length - 1) cell.className = "id";
      row.append(cell);
    });
    return row;
  }));
  table.hidden = files.length === 0;
}

function show(kind, message) {
  statusBox.className = kind;
  statusBox.textContent = message;
}
