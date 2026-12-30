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
    val downloadUrl: String,
    val sha256Url: String? = null,
)

@Serializable
private data class ReleaseAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
)

@Serializable
private data class ReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<ReleaseAssetDto> = emptyList(),
)

/**
 * Reads the public releases from github and offers the newest version whose build number is
 * higher than this build. It never hides a release because it is optional: pre-releases and
 * releases marked optional are offered too, only drafts are skipped. Every offered release
 * carries the APK asset that the app downloads and installs itself.
 *
 * It sends only a standard app user agent: no child data, no install id and no advertising
 * id. Offline or failed checks are ignored.
 */
class UpdateChecker(
    private val endpoint: String = "https://api.github.com/repos/dirtymangotini-byte/sprout/releases?per_page=30",
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val versionCodePattern = Regex("(?im)^versionCode:\\s*(\\d+)\\s*$")

    suspend fun check(currentVersionCode: Int, currentVersionName: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "sprout/$currentVersionName")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("github returned $code")
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val releases = json.decodeFromString(ListSerializerHolder.releases, text)
            val newer = releases
                .filter { !it.draft }
                .mapNotNull { release ->
                    val latestCode = versionCodePattern.find(release.body)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: return@mapNotNull null
                    if (latestCode <= currentVersionCode) return@mapNotNull null
                    val apk = release.assets.firstOrNull { asset ->
                        asset.name.endsWith(".apk", ignoreCase = true) &&
                            !asset.name.contains("debug", ignoreCase = true) &&
                            asset.browserDownloadUrl.isNotBlank()
                    } ?: return@mapNotNull null
                    val checksum = release.assets.firstOrNull { asset ->
                        asset.name.endsWith(".apk.sha256", ignoreCase = true) &&
                            asset.browserDownloadUrl.isNotBlank()
                    }
                    val versionName = release.tagName.removePrefix("v").ifBlank {
                        release.name.removePrefix("sprout ").removePrefix("v").ifBlank { latestCode.toString() }
                    }
                    UpdateInfo(
                        versionCode = latestCode,
                        versionName = versionName,
                        releaseUrl = release.htmlUrl,
                        downloadUrl = apk.browserDownloadUrl,
                        sha256Url = checksum?.browserDownloadUrl,
                    )
                }
            newer.maxByOrNull { it.versionCode }
        } finally {
            connection.disconnect()
        }
    }

    private object ListSerializerHolder {
        val releases = kotlinx.serialization.builtins.ListSerializer(ReleaseDto.serializer())
    }
}
