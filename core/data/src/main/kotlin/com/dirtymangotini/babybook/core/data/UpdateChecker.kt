package com.dirtymangotini.babybook.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseUrl: String,
)

@Serializable
private data class ReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
)

/**
 * Reads the latest public release from github. It sends only a standard app user agent:
 * no child data, no install id and no advertising id. Offline or failed checks are ignored.
 */
class UpdateChecker(
    private val endpoint: String = "https://api.github.com/repos/dirtymangotini-byte/baby-red-book/releases/latest",
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val versionCodePattern = Regex("(?im)^versionCode:\\s*(\\d+)\\s*$")

    suspend fun check(currentVersionCode: Int, currentVersionName: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 7000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "baby-book/$currentVersionName")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("github returned $code")
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val release = json.decodeFromString(ReleaseDto.serializer(), text)
            if (release.draft || release.prerelease) return@withContext null
            val latestCode = versionCodePattern.find(release.body)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: return@withContext null
            if (latestCode <= currentVersionCode) return@withContext null
            val versionName = release.tagName.removePrefix("v").ifBlank { release.name.ifBlank { latestCode.toString() } }
            UpdateInfo(latestCode, versionName, release.htmlUrl)
        } finally {
            connection.disconnect()
        }
    }
}
