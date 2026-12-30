package com.dirtymangotini.babybook.core.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.concurrent.thread

class UpdateCheckerTest {
    private suspend fun withServer(handler: (String) -> ByteArray, block: suspend (String) -> Unit) {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    socket.use { client ->
                        val reader = client.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                        val requestLine = reader.readLine().orEmpty()
                        var line = reader.readLine()
                        while (!line.isNullOrEmpty()) line = reader.readLine()
                        val path = requestLine.split(" ").getOrNull(1).orEmpty()
                        val body = handler(path)
                        val out = client.getOutputStream()
                        out.write(
                            ("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n" +
                                "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.ISO_8859_1),
                        )
                        out.write(body)
                        out.flush()
                    }
                }
            }
        }
        try {
            block("http://127.0.0.1:${server.localPort}")
        } finally {
            server.close()
            worker.join(2000)
        }
    }

    @Test
    fun offersNewestReleaseEvenWhenItIsOptionalOrPrerelease() = runBlocking {
        val json = """
            [
              {"tag_name":"v0.1.99","draft":true,"body":"versionCode: 1001099","assets":[
                {"name":"sprout-0.1.99.apk","browser_download_url":"https://example.test/draft.apk"}]},
              {"tag_name":"v0.1.25","prerelease":true,"body":"Optional update.\n\nversionCode: 1001025","html_url":"https://example.test/r25","assets":[
                {"name":"sprout-0.1.25-debug.apk","browser_download_url":"https://example.test/debug.apk"},
                {"name":"sprout-0.1.25.apk","browser_download_url":"https://example.test/sprout-0.1.25.apk"},
                {"name":"sprout-0.1.25.apk.sha256","browser_download_url":"https://example.test/sprout-0.1.25.apk.sha256"}]},
              {"tag_name":"v0.1.24","prerelease":false,"body":"versionCode: 1001024","html_url":"https://example.test/r24","assets":[
                {"name":"sprout-0.1.24.apk","browser_download_url":"https://example.test/sprout-0.1.24.apk"}]}
            ]
        """.trimIndent()
        withServer({ json.toByteArray() }) { base ->
            val checker = UpdateChecker("$base/releases")
            val info = checker.check(1001024, "0.1.24")
            assertNotNull(info)
            assertEquals(1001025, info!!.versionCode)
            assertEquals("0.1.25", info.versionName)
            assertEquals("https://example.test/sprout-0.1.25.apk", info.downloadUrl)
            assertEquals("https://example.test/sprout-0.1.25.apk.sha256", info.sha256Url)
        }
    }

    @Test
    fun comparesBuildNumbersAndIgnoresReleasesWithoutApk() = runBlocking {
        val json = """
            [
              {"tag_name":"v0.1.24","body":"versionCode: 1001024","assets":[
                {"name":"sprout-0.1.24.apk","browser_download_url":"https://example.test/sprout-0.1.24.apk"}]},
              {"tag_name":"v0.1.26","body":"versionCode: 1001026","assets":[]}
            ]
        """.trimIndent()
        withServer({ json.toByteArray() }) { base ->
            val checker = UpdateChecker("$base/releases")
            assertNull(checker.check(1001024, "0.1.24"))
            val older = checker.check(1, "0.1.25-preview")
            assertEquals(1001024, older?.versionCode)
            assertEquals("", older?.sha256Url.orEmpty())
        }
    }

    @Test
    fun downloaderVerifiesChecksumAndReportsProgress() = runBlocking {
        val payload = ByteArray(96 * 1024) { index -> (index % 251).toByte() }
        val digest = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val good = digest.toByteArray()
        val bad = "0".repeat(64).toByteArray()
        withServer({ path ->
            when (path) {
                "/sprout.apk" -> payload
                "/good.sha256" -> "$digest  sprout.apk\n".toByteArray()
                "/bad.sha256" -> "$bad  sprout.apk\n".toByteArray()
                else -> ByteArray(0)
            }
        }) { base ->
            val dest = File(System.getProperty("java.io.tmpdir"), "sprout-update-test-${System.nanoTime()}")
            val info = UpdateInfo(1001025, "0.1.25", base, "$base/sprout.apk", "$base/good.sha256")
            val progress = mutableListOf<Int>()
            val file = UpdateDownloader().download(info, dest, "0.1.25-test") { progress += it }
            assertTrue(file.isFile)
            assertEquals(payload.size.toLong(), file.length())
            assertEquals(payload.toList(), file.readBytes().toList())
            assertTrue(progress.last() == 100)
            assertTrue(progress.size >= 2)
            dest.deleteRecursively()

            val tampered = UpdateInfo(1001025, "0.1.25", base, "$base/sprout.apk", "$base/bad.sha256")
            val failed = runCatching {
                UpdateDownloader().download(tampered, File(dest, "second"), "0.1.25-test")
            }
            assertTrue(failed.isFailure)
            dest.deleteRecursively()
        }
    }
}
