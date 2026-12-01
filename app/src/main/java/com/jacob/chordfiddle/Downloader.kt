package com.jacob.chordfiddle

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Download audio from a URL into internal storage ("download your own stuff").
 * Follows redirects, enforces a size cap, and reports progress.
 * Must be called off the main thread.
 */
object Downloader {

    private const val MAX_BYTES = 50 * 1024 * 1024 // 50 MB
    private const val TIMEOUT_MS = 30_000

    /**
     * Download [url] to filesDir/downloads/. Returns the downloaded file.
     * Throws IllegalStateException with a user-friendly message on failure.
     */
    fun downloadToInternal(
        context: Context,
        url: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): File {
        val trimmed = url.trim()
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Enter a link starting with http:// or https://"
        }
        val connection = URL(trimmed).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "ChordFiddle/2.0")
        connection.setRequestProperty("Accept", "audio/*, application/octet-stream")
        try {
            connection.connect()
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed (HTTP $code). Check the link and try again.")
            }
            val contentType = (connection.contentType ?: "").lowercase()
            // Be lenient: many hosts serve audio as octet-stream. Reject obvious non-audio.
            if (contentType.isNotBlank() && contentType.startsWith("text/html")) {
                throw IllegalStateException("That link is a web page, not an audio file. Find the direct MP3/M4A/WAV link.")
            }
            val total = connection.contentLengthLong
            if (total > MAX_BYTES) {
                throw IllegalStateException("File is too large (max 50 MB).")
            }
            val fileName = guessFileName(trimmed, connection)
            val downloadsDir = File(context.filesDir, "downloads")
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val dest = File(downloadsDir, SongLibrary.sanitizeFileName(fileName))
            var downloaded = 0L
            connection.inputStream.use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_BYTES) {
                            dest.delete()
                            throw IllegalStateException("File is too large (max 50 MB).")
                        }
                        output.write(buffer, 0, read)
                        onProgress(downloaded, total)
                    }
                }
            }
            if (dest.length() == 0L) {
                dest.delete()
                throw IllegalStateException("Downloaded file is empty.")
            }
            return dest
        } finally {
            connection.disconnect()
        }
    }

    private fun guessFileName(url: String, connection: HttpURLConnection): String {
        // Prefer Content-Disposition filename.
        val disposition = connection.getHeaderField("Content-Disposition") ?: ""
        val match = Regex("filename\\*?=\"?([^\";]+)\"?").find(disposition)
        if (match != null) {
            val name = match.groupValues[1].trim()
            if (name.isNotBlank()) return name
        }
        // Fall back to the last path segment of the URL.
        val path = url.substringBefore('?').substringBefore('#')
        val last = path.substringAfterLast('/').trim()
        if (last.isNotBlank() && last.contains('.')) return last
        // Guess extension from content type.
        val ext = when {
            (connection.contentType ?: "").contains("mpeg") -> ".mp3"
            (connection.contentType ?: "").contains("wav") -> ".wav"
            (connection.contentType ?: "").contains("ogg") -> ".ogg"
            (connection.contentType ?: "").contains("mp4") || (connection.contentType ?: "").contains("m4a") -> ".m4a"
            else -> ".mp3"
        }
        return "downloaded-song$ext"
    }
}
