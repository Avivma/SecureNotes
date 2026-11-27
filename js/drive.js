// Google Drive REST v3 from the browser. Every call carries the access token
// Google gave this tab; nothing passes through a server of ours.

const API = "https://www.googleapis.com/drive/v3";
const UPLOAD = "https://www.googleapis.com/upload/drive/v3";
export const FOLDER_MIME = "application/vnd.google-apps.folder";
const FILE_FIELDS = "id,name,mimeType,modifiedTime,createdTime,size,md5Checksum,parents,appProperties,trashed";
/** Google's limit for an upload sent in one multipart request. */
const MULTIPART_LIMIT = 5 * 1024 * 1024;

export class DriveError extends Error {
  constructor(status, message) {
    super(message);
    this.name = "DriveError";
    this.status = status;
  }
}

/** The access token ran out (it lasts about an hour) or was withdrawn. */
export class AuthExpiredError extends DriveError {
  constructor() {
    super(401, "The sign-in expired.");
    this.name = "AuthExpiredError";
  }
}

export class DriveClient {
  /** `getToken` returns the current access token, or null when signed out. */
  constructor(getToken) {
    this.getToken = getToken;
  }

  async accountEmail() {
    const about = await this.#json(`${API}/about?fields=user(emailAddress)`);
    return about.user?.emailAddress ?? "";
  }

  /** Every folder this site may see. With the drive.file scope those are only the app's own. */
  listFolders() {
    return this.#list(`mimeType = '${FOLDER_MIME}' and trashed = false`);
  }

  listChildren(folderId) {
    return this.#list(`'${folderId}' in parents and trashed = false`);
  }

  meta(fileId) {
    return this.#json(`${API}/files/${encodeURIComponent(fileId)}?fields=${FILE_FIELDS}`);
  }

  async downloadText(fileId) {
    return (await this.#call(`${API}/files/${encodeURIComponent(fileId)}?alt=media`)).text();
  }

  async downloadBlob(fileId) {
    return (await this.#call(`${API}/files/${encodeURIComponent(fileId)}?alt=media`)).blob();
  }

  createFolder(name, parentId = null) {
    const metadata = { name, mimeType: FOLDER_MIME, ...(parentId ? { parents: [parentId] } : {}) };
    return this.#json(`${API}/files?fields=${FILE_FIELDS}`, jsonRequest("POST", metadata));
  }

  /** `body` is a string (a note) or a Blob (a recording). */
  createFile({ name, parentId, mimeType, appProperties }, body) {
    const metadata = { name, mimeType, parents: [parentId], appProperties };
    const size = typeof body === "string" ? body.length : body.size;
    if (typeof body !== "string" && size > MULTIPART_LIMIT) return this.#uploadInSession(metadata, body);
    return this.#json(`${UPLOAD}/files?uploadType=multipart&fields=${FILE_FIELDS}`, multipartRequest("POST", metadata, body, mimeType));
  }

  /** Replaces a file's content and, with it, its name. */
  updateFile(fileId, { name }, body, mimeType) {
    const url = `${UPLOAD}/files/${encodeURIComponent(fileId)}?uploadType=multipart&fields=${FILE_FIELDS}`;
    return this.#json(url, multipartRequest("PATCH", { name }, body, mimeType));
  }

  rename(fileId, name) {
    return this.#json(`${API}/files/${encodeURIComponent(fileId)}?fields=${FILE_FIELDS}`, jsonRequest("PATCH", { name }));
  }

  /** Moves the file to the Drive trash, where it can still be restored. */
  trash(fileId) {
    return this.#json(`${API}/files/${encodeURIComponent(fileId)}?fields=id`, jsonRequest("PATCH", { trashed: true }));
  }

  copy(fileId, { name, parentId, appProperties }) {
    const url = `${API}/files/${encodeURIComponent(fileId)}/copy?fields=${FILE_FIELDS}`;
    return this.#json(url, jsonRequest("POST", { name, parents: [parentId], appProperties }));
  }

  // ── Internals ─────────────────────────────────────────────────────

  async #list(query) {
    const files = [];
    let pageToken = "";
    do {
      const params = new URLSearchParams({ q: query, fields: `nextPageToken,files(${FILE_FIELDS})`, pageSize: "1000" });
      if (pageToken) params.set("pageToken", pageToken);
      const page = await this.#json(`${API}/files?${params}`);
      files.push(...(page.files ?? []));
      pageToken = page.nextPageToken ?? "";
    } while (pageToken);
    return files;
  }

  /** A large file: Google first hands out an upload address, then takes the bytes there. */
  async #uploadInSession(metadata, blob) {
    const start = await this.#call(`${UPLOAD}/files?uploadType=resumable&fields=${FILE_FIELDS}`, {
      ...jsonRequest("POST", metadata),
      headers: { "Content-Type": "application/json; charset=UTF-8", "X-Upload-Content-Type": metadata.mimeType },
    });
    const session = start.headers.get("Location");
    if (!session) throw new DriveError(0, "Google did not give an upload address for the recording.");
    const done = await this.#call(session, { method: "PUT", headers: { "Content-Type": metadata.mimeType }, body: blob });
    return done.json();
  }

  async #json(url, options) {
    return (await this.#call(url, options)).json();
  }

  async #call(url, options = {}) {
    const token = this.getToken();
    if (!token) throw new AuthExpiredError();
    let response;
    try {
      response = await fetch(url, { ...options, headers: { Authorization: `Bearer ${token}`, ...options.headers } });
    } catch {
      throw new DriveError(0, "No connection to Google Drive. Check the internet connection and try again.");
    }
    if (response.status === 401) throw new AuthExpiredError();
    if (!response.ok) {
      const body = await response.json().catch(() => null);
      throw new DriveError(response.status, body?.error?.message ?? `Google Drive answered ${response.status}.`);
    }
    return response;
  }
}

function jsonRequest(method, body) {
  return { method, headers: { "Content-Type": "application/json; charset=UTF-8" }, body: JSON.stringify(body) };
}

/** Metadata and content in one request, in the multipart/related form Drive asks for. */
function multipartRequest(method, metadata, content, contentType) {
  const boundary = "securenotes-" + crypto.randomUUID();
  const body = new Blob([
    `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n`,
    JSON.stringify(metadata),
    `\r\n--${boundary}\r\nContent-Type: ${contentType}\r\n\r\n`,
    content,
    `\r\n--${boundary}--`,
  ]);
  return { method, headers: { "Content-Type": `multipart/related; boundary=${boundary}` }, body };
}
