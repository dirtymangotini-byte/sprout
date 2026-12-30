package com.dirtymangotini.babybook.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads a release APK inside the app and checks its SHA-256 checksum before it can be
 * installed. The download goes to app-private storage, so no other app can change it.
 */
class UpdateDownloader {
    private val checksumPattern = Regex("[0-9a-f]{64}")

    suspend fun download(
        info: UpdateInfo,
        destDir: File,
        versionName: String,
        onProgress: (Int) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        val shaUrl = info.sha256Url
        if (shaUrl.isNullOrBlank()) throw IOException("release has no checksum")
        val expected = fetchText(shaUrl, versionName).trim().split(Regex("\\s+")).firstOrNull()?.lowercase()
        if (expected == null || !checksumPattern.matches(expected)) throw IOException("bad checksum file")

        destDir.mkdirs()
        val safeName = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(destDir, "sprout-$safeName.apk")
        val temp = File(destDir, "sprout-$safeName.apk.part")
        temp.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        val connection = open(info.downloadUrl, versionName, "application/octet-stream")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("download returned $code")
            val total = connection.contentLengthLong
            var done = 0L
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress(((done * 100L) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, ignoreCase = true)) {
                temp.delete()
                throw IOException("checksum mismatch")
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("could not save update")
            }
            onProgress(100)
            target
        } catch (error: Exception) {
            temp.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchText(url: String, versionName: String): String {
        val connection = open(url, versionName, "text/plain")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("checksum returned $code")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, versionName: String, accept: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "sprout/$versionName")
        }
}
