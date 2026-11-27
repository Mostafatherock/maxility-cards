package com.maxility.cards.sync

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** HTTP error from Google Drive; [code] 401 means the access token expired, 404 that the file is gone. */
class DriveException(val code: Int, message: String) : IOException(message)

/**
 * Minimal Google Drive v3 client (REST). With the drive.file scope it only sees files and folders this
 * app created, never the rest of the user's Drive.
 */
class DriveClient(private val token: String) {
    private val api = "https://www.googleapis.com/drive/v3"
    private val upload = "https://www.googleapis.com/upload/drive/v3"

    /** Finds the app's folder [name] under [parentId] (root when null), creating it if needed. */
    fun folder(name: String, parentId: String?): String {
        val q = buildString {
            append("name = '").append(name.replace("\\", "\\\\").replace("'", "\\'")).append("'")
            append(" and mimeType = 'application/vnd.google-apps.folder' and trashed = false")
            if (parentId != null) append(" and '").append(parentId).append("' in parents")
        }
        val found = JSONObject(request("GET", "$api/files?q=${enc(q)}&fields=files(id)&spaces=drive", null, null))
            .optJSONArray("files")?.optJSONObject(0)?.optString("id")
        if (!found.isNullOrEmpty()) return found
        val meta = JSONObject().put("name", name).put("mimeType", "application/vnd.google-apps.folder")
        if (parentId != null) meta.put("parents", org.json.JSONArray().put(parentId))
        return JSONObject(request("POST", "$api/files?fields=id", "application/json; charset=UTF-8", meta.toString().toByteArray())).getString("id")
    }

    /** Uploads [bytes] as [name] in [parentId]; replaces the content of [existingId] when given (and still there). */
    fun put(name: String, mime: String, bytes: ByteArray, parentId: String, existingId: String?): String {
        if (existingId != null) {
            try {
                request("PATCH", "$upload/files/$existingId?uploadType=media&fields=id", mime, bytes)
                return existingId
            } catch (e: DriveException) {
                if (e.code != 404) throw e // deleted by the user in Drive: create it again
            }
        }
        val boundary = "maxility" + System.nanoTime()
        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put(parentId)).toString()
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n".toByteArray())
            write("--$boundary\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            write(bytes)
            write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()
        return JSONObject(request("POST", "$upload/files?uploadType=multipart&fields=id", "multipart/related; boundary=$boundary", body)).getString("id")
    }

    fun putFile(name: String, mime: String, file: File, parentId: String, existingId: String?): String =
        put(name, mime, file.readBytes(), parentId, existingId)

    private fun request(method: String, url: String, contentType: String?, body: ByteArray?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection has no PATCH: use the override header Google APIs accept.
            if (method == "PATCH") { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") }
            else c.requestMethod = method
            c.connectTimeout = 20_000; c.readTimeout = 60_000
            c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", contentType)
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            if (code !in 200..299) throw DriveException(code, "Drive $method failed: $code")
            return text.ifEmpty { "{}" }
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
