package com.example.securenotes.backup.drive

import com.example.securenotes.backup.model.BackupException
import com.example.securenotes.backup.model.BackupException.Reason
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest

/** A file in the backup folder. [appId] is the id the app attached to it (a note's uuid). */
internal data class DriveFile(val id: String, val name: String, val appId: String?)

internal data class DriveFolder(val id: String, val name: String)

/**
 * The few Google Drive v3 REST calls the backup needs. Every call is blocking,
 * takes the access token, and throws [BackupException] on failure.
 */
internal class DriveRestClient(private val http: OkHttpClient = OkHttpClient()) {

    /**
     * Every folder the app can see that is not in the trash, newest first. The
     * app's Drive access covers only what it created itself, so these are the
     * folders it made, whatever the user renamed them to.
     */
    fun listFolders(token: String): List<DriveFolder> {
        val url = FILES_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", "mimeType = '$FOLDER_MIME' and trashed = false")
            .addQueryParameter("fields", "files(id,name)")
            .addQueryParameter("orderBy", "createdTime desc")
            .addQueryParameter("pageSize", "100")
            .build()
        val files = execute(Request.Builder().url(url).authorized(token).build()).getJSONArray("files")
        return (0 until files.length()).map {
            val folder = files.getJSONObject(it)
            DriveFolder(folder.getString("id"), folder.optString("name"))
        }
    }

    /** The folder's current name, or `null` if it no longer exists or is in the trash. */
    fun folderName(token: String, folderId: String): String? {
        val url = "$FILES_URL/$folderId".toHttpUrl().newBuilder()
            .addQueryParameter("fields", "id,name,trashed")
            .build()
        return try {
            val folder = execute(Request.Builder().url(url).authorized(token).build())
            if (folder.optBoolean("trashed")) null else folder.optString("name")
        } catch (e: BackupException) {
            if (e.httpCode == 404) null else throw e
        }
    }

    fun createFolder(token: String, name: String): String {
        val metadata = JSONObject().put("name", name).put("mimeType", FOLDER_MIME)
        val request = Request.Builder().url(FILES_URL).authorized(token).post(metadata.toJsonBody()).build()
        return execute(request).getString("id")
    }

    fun rename(token: String, fileId: String, name: String) {
        val request = Request.Builder().url("$FILES_URL/$fileId").authorized(token)
            .patch(JSONObject().put("name", name).toJsonBody())
            .build()
        execute(request)
    }

    /** Every file in the folder that is not in the trash. */
    fun listFiles(token: String, folderId: String): List<DriveFile> {
        val result = mutableListOf<DriveFile>()
        var pageToken: String? = null
        do {
            val url = FILES_URL.toHttpUrl().newBuilder()
                .addQueryParameter("q", "'$folderId' in parents and trashed = false")
                .addQueryParameter("fields", "nextPageToken,files(id,name,appProperties)")
                .addQueryParameter("pageSize", "1000")
                .apply { if (pageToken != null) addQueryParameter("pageToken", pageToken) }
                .build()
            val page = execute(Request.Builder().url(url).authorized(token).build())
            val files = page.getJSONArray("files")
            for (i in 0 until files.length()) {
                val file = files.getJSONObject(i)
                val appId = file.optJSONObject("appProperties")?.optString(APP_ID_PROPERTY)?.takeIf { it.isNotEmpty() }
                result += DriveFile(file.getString("id"), file.optString("name"), appId)
            }
            pageToken = page.optString("nextPageToken").takeIf { it.isNotEmpty() }
        } while (pageToken != null)
        return result
    }

    fun createFile(token: String, folderId: String, name: String, appId: String, content: ByteArray): String {
        val metadata = JSONObject()
            .put("name", name)
            .put("parents", org.json.JSONArray().put(folderId))
            .put("appProperties", JSONObject().put(APP_ID_PROPERTY, appId))
        val request = Request.Builder().url("$UPLOAD_URL?uploadType=multipart&$UPLOAD_FIELDS").authorized(token)
            .post(multipart(metadata, content))
            .build()
        val stored = execute(request)
        verifyStored(stored, content)
        return stored.getString("id")
    }

    fun updateFile(token: String, fileId: String, name: String, content: ByteArray) {
        val request = Request.Builder().url("$UPLOAD_URL/$fileId?uploadType=multipart&$UPLOAD_FIELDS").authorized(token)
            .patch(multipart(JSONObject().put("name", name), content))
            .build()
        verifyStored(execute(request), content)
    }

    /** Moves the file to the Drive trash, where the user can still recover it for 30 days. */
    fun trash(token: String, fileId: String) {
        val request = Request.Builder().url("$FILES_URL/$fileId").authorized(token)
            .patch(JSONObject().put("trashed", true).toJsonBody())
            .build()
        execute(request)
    }

    fun download(token: String, fileId: String): ByteArray {
        val request = Request.Builder().url("$FILES_URL/$fileId?alt=media").authorized(token).build()
        return executeRaw(request)
    }

    // ── Internals ───────────────────────────────────────────────────────

    /**
     * Drive answers an upload with the MD5 of what it stored. Comparing it with
     * the MD5 of what was sent proves the file arrived complete and unchanged,
     * so "success" is not taken on trust.
     */
    private fun verifyStored(stored: JSONObject, sent: ByteArray) {
        val storedMd5 = stored.optString("md5Checksum")
        val sentMd5 = MessageDigest.getInstance("MD5").digest(sent).joinToString("") { "%02x".format(it) }
        if (!storedMd5.equals(sentMd5, ignoreCase = true)) {
            throw BackupException(
                Reason.UNKNOWN,
                "Google Drive stored different content than was sent (checksum $storedMd5, expected $sentMd5)",
            )
        }
    }

    private fun multipart(metadata: JSONObject, content: ByteArray): RequestBody =
        MultipartBody.Builder()
            .setType(MULTIPART_RELATED)
            .addPart(metadata.toJsonBody())
            .addPart(content.toRequestBody(CONTENT_TYPE))
            .build()

    private fun execute(request: Request): JSONObject {
        val body = executeRaw(request).toString(Charsets.UTF_8)
        return if (body.isBlank()) JSONObject() else JSONObject(body)
    }

    private fun executeRaw(request: Request): ByteArray {
        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw BackupException(Reason.NETWORK, "Could not reach Google Drive", e)
        }
        response.use {
            val bytes = try {
                it.body?.bytes() ?: ByteArray(0)
            } catch (e: IOException) {
                throw BackupException(Reason.NETWORK, "Connection to Google Drive was lost", e)
            }
            if (it.isSuccessful) return bytes
            throw failure(it.code, bytes.toString(Charsets.UTF_8))
        }
    }

    private fun failure(code: Int, body: String): BackupException {
        val reason = when {
            code == 401 -> Reason.NOT_CONNECTED
            code == 403 && body.contains("storageQuotaExceeded") -> Reason.STORAGE_FULL
            else -> Reason.UNKNOWN
        }
        return BackupException(reason, "Google Drive error $code: ${body.take(300)}", httpCode = code)
    }

    private fun Request.Builder.authorized(token: String) = header("Authorization", "Bearer $token")

    private fun JSONObject.toJsonBody(): RequestBody = toString().toRequestBody(JSON)

    private companion object {
        const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
        const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
        /** What an upload answers with: the file id and the checksum of the stored content. */
        const val UPLOAD_FIELDS = "fields=id,md5Checksum"
        const val FOLDER_MIME = "application/vnd.google-apps.folder"

        /** Name of the hidden per-file property holding the app's id for the file. */
        const val APP_ID_PROPERTY = "uuid"

        val JSON = "application/json; charset=UTF-8".toMediaType()
        val MULTIPART_RELATED = "multipart/related".toMediaType()

        /** Backup files are JSON today; Drive can preview them. Encrypted files will need another type. */
        val CONTENT_TYPE = "application/json".toMediaType()
    }
}
