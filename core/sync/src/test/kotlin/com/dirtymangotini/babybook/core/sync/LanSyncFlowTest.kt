package com.dirtymangotini.babybook.core.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** End-to-end sharing flow over real loopback sockets, without Android or a server. */
class LanSyncFlowTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Entry(val id: String, val author: String, val text: String)

    @Serializable
    private data class Bundle(val entries: List<Entry> = emptyList())

    private inner class FakeStore(initial: List<Entry> = emptyList()) : SyncStore {
        val entries = initial.toMutableList()

        override fun exportBundle(): String = json.encodeToString(Bundle(entries.sortedBy { it.id }))

        override fun mergeBundle(bundleJson: String): SyncApplyResult {
            val remote = json.decodeFromString<Bundle>(bundleJson).entries
            var added = 0
            var updated = 0
            remote.forEach { incoming ->
                val index = entries.indexOfFirst { it.id == incoming.id }
                when {
                    index < 0 -> {
                        entries += incoming
                        added++
                    }
                    entries[index] != incoming -> {
                        entries[index] = incoming
                        updated++
                    }
                }
            }
            return SyncApplyResult(
                addedEntries = added,
                updatedEntries = updated,
                conflicts = 0,
                totalEntries = entries.size,
            )
        }
    }

    private inner class FailExportOnceStore(initial: List<Entry> = emptyList()) : SyncStore {
        private val delegate = FakeStore(initial)
        private var failed = false
        val entries: List<Entry> get() = delegate.entries

        override fun exportBundle(): String {
            if (!failed) {
                failed = true
                throw SyncFailure(SyncErrorReason.CONNECTION_LOST, "phone went offline mid-merge")
            }
            return delegate.exportBundle()
        }

        override fun mergeBundle(bundleJson: String): SyncApplyResult = delegate.mergeBundle(bundleJson)
    }

    private fun freeUdpPort(): Int = DatagramSocket(0).use { it.localPort }

    private val loopback = listOf(InetAddress.getByName("127.0.0.1"))

    private fun host(
        store: SyncStore,
        code: String,
        deviceId: String,
        name: String,
        port: Int,
        timeoutMs: Long = 10_000,
    ) = LanSyncHost(
        store = store,
        code = code,
        deviceId = deviceId,
        localName = name,
        discoveryPort = port,
        discoveryTimeoutMs = timeoutMs,
        socketTimeoutMs = 5_000,
    )

    private fun joiner(
        store: SyncStore,
        code: String,
        deviceId: String,
        name: String,
        port: Int,
        timeoutMs: Long = 3_000,
    ) = LanSyncJoiner(
        store = store,
        typedCode = code,
        deviceId = deviceId,
        localName = name,
        discoveryPort = port,
        discoveryTimeoutMs = timeoutMs,
        connectTimeoutMs = 3_000,
        socketTimeoutMs = 5_000,
        broadcastAddresses = loopback,
    )

    private fun runHost(host: LanSyncHost): Pair<Thread, AtomicReference<Result<SyncPeerResult>>> {
        val result = AtomicReference<Result<SyncPeerResult>>()
        val thread = Thread { result.set(runCatching { host.run() }) }
        thread.start()
        return thread to result
    }

    @Test
    fun twoPhonesPairAndMergeEntriesBothWaysWithAuthors() {
        val port = freeUdpPort()
        val code = "482913"
        val hostStore = FakeStore(
            listOf(
                Entry("feed-1", "Mum", "breast feed"),
                Entry("nappy-1", "Mum", "wet nappy"),
            ),
        )
        val joinStore = FakeStore(listOf(Entry("sleep-1", "Dad", "sleep")))

        val hostSync = host(hostStore, code, "phone-a", "Mum", port)
        val (thread, hostResult) = runHost(hostSync)
        Thread.sleep(300)
        val joinResult = joiner(joinStore, code, "phone-b", "Dad", port).run()
        thread.join(10_000)

        val result = hostResult.get().getOrThrow()
        assertEquals("Mum", joinResult.peerName)
        assertEquals("Dad", result.peerName)
        assertEquals(3, hostStore.entries.size)
        assertEquals(3, joinStore.entries.size)
        assertEquals(setOf("feed-1", "nappy-1", "sleep-1"), hostStore.entries.map { it.id }.toSet())
        assertEquals(setOf("feed-1", "nappy-1", "sleep-1"), joinStore.entries.map { it.id }.toSet())
        assertEquals("Dad", hostStore.entries.first { it.id == "sleep-1" }.author)
        assertEquals("Mum", joinStore.entries.first { it.id == "feed-1" }.author)
        assertEquals(1, result.local.addedEntries)
        assertEquals(2, joinResult.local.addedEntries)
    }

    @Test
    fun pairingAgainDoesNotDuplicateEntries() {
        val port = freeUdpPort()
        val code = "111222"
        val hostStore = FakeStore(listOf(Entry("feed-1", "Mum", "feed")))
        val joinStore = FakeStore(listOf(Entry("nappy-1", "Dad", "nappy")))

        val firstHost = host(hostStore, code, "phone-a", "Mum", port)
        val (firstThread, firstResult) = runHost(firstHost)
        Thread.sleep(300)
        joiner(joinStore, code, "phone-b", "Dad", port).run()
        firstThread.join(10_000)
        firstResult.get().getOrThrow()

        val secondHost = host(hostStore, code, "phone-a", "Mum", port)
        val (secondThread, secondResult) = runHost(secondHost)
        Thread.sleep(300)
        val secondJoin = joiner(joinStore, code, "phone-b", "Dad", port).run()
        secondThread.join(10_000)
        val hostSecond = secondResult.get().getOrThrow()

        assertEquals(2, hostStore.entries.size)
        assertEquals(2, joinStore.entries.size)
        assertEquals(0, hostSecond.local.addedEntries)
        assertEquals(0, secondJoin.local.addedEntries)
        assertEquals(setOf("feed-1", "nappy-1"), hostStore.entries.map { it.id }.toSet())
    }

    @Test
    fun wrongCodeFindsNoHost() {
        val port = freeUdpPort()
        val code = "654321"
        val hostStore = FakeStore(listOf(Entry("feed-1", "Mum", "feed")))
        val joinStore = FakeStore()
        val hostSync = host(hostStore, code, "phone-a", "Mum", port, timeoutMs = 4_000)
        val (thread, hostResult) = runHost(hostSync)
        Thread.sleep(300)

        val failure = runCatching {
            joiner(joinStore, "123456", "phone-b", "Dad", port, timeoutMs = 900).run()
        }.exceptionOrNull()
        hostSync.cancel()
        thread.join(5_000)

        assertTrue(failure is SyncFailure)
        assertEquals(SyncErrorReason.DISCOVERY_TIMEOUT, (failure as SyncFailure).reason)
        assertTrue(joinStore.entries.isEmpty())
        assertEquals(1, hostStore.entries.size)
        assertTrue(hostResult.get().exceptionOrNull() is SyncFailure)
    }

    @Test
    fun phoneOfflineMidMergeKeepsEntriesAndRetryFinishesWithoutDuplicates() {
        val port = freeUdpPort()
        val code = "777888"
        val hostStore = FailExportOnceStore(listOf(Entry("feed-1", "Mum", "feed")))
        val joinStore = FakeStore(listOf(Entry("note-1", "Dad", "note")))

        val hostSync = host(hostStore, code, "phone-a", "Mum", port)
        val (thread, hostResult) = runHost(hostSync)
        Thread.sleep(300)
        val firstFailure = runCatching { joiner(joinStore, code, "phone-b", "Dad", port).run() }.exceptionOrNull()
        thread.join(10_000)

        assertTrue(firstFailure is SyncFailure)
        assertEquals(SyncErrorReason.CONNECTION_LOST, (firstFailure as SyncFailure).reason)
        assertTrue(hostResult.get().exceptionOrNull() is SyncFailure)
        // The host already merged the joiner's entry before the link dropped.
        assertEquals(setOf("feed-1", "note-1"), hostStore.entries.map { it.id }.toSet())
        // The joiner has not received the host bundle yet, and nothing of its own was lost.
        assertEquals(listOf("note-1"), joinStore.entries.map { it.id })

        val retryHost = host(hostStore, code, "phone-a", "Mum", port)
        val (retryThread, retryResult) = runHost(retryHost)
        Thread.sleep(300)
        val retryJoin = joiner(joinStore, code, "phone-b", "Dad", port).run()
        retryThread.join(10_000)
        retryResult.get().getOrThrow()

        assertEquals(setOf("feed-1", "note-1"), hostStore.entries.map { it.id }.toSet())
        assertEquals(setOf("feed-1", "note-1"), joinStore.entries.map { it.id }.toSet())
        assertEquals(2, joinStore.entries.size)
        assertEquals("Dad", joinStore.entries.first { it.id == "note-1" }.author)
        assertEquals("Mum", joinStore.entries.first { it.id == "feed-1" }.author)
        assertEquals(1, retryJoin.local.addedEntries)
    }

    @Test
    fun cancellingTheHostStopsWaiting() {
        val port = freeUdpPort()
        val hostStore = FakeStore(listOf(Entry("feed-1", "Mum", "feed")))
        val hostSync = host(hostStore, "123123", "phone-a", "Mum", port, timeoutMs = 30_000)
        val ready = CountDownLatch(1)
        val result = AtomicReference<Result<SyncPeerResult>>()
        val thread = Thread { result.set(runCatching { hostSync.run(onWaiting = { ready.countDown() }) }) }
        thread.start()
        assertTrue(ready.await(5, TimeUnit.SECONDS))
        hostSync.cancel()
        thread.join(5_000)
        val failure = result.get().exceptionOrNull()
        assertTrue(failure is SyncFailure)
        assertEquals(SyncErrorReason.CANCELLED, (failure as SyncFailure).reason)
    }

    @Test
    fun joinerWithWrongCodeNeverConnectsToTheHost() {
        val port = freeUdpPort()
        val code = "999000"
        val hostStore = FakeStore(listOf(Entry("feed-1", "Mum", "feed")))
        val hostSync = host(hostStore, code, "phone-a", "Mum", port, timeoutMs = 3_000)
        val (thread, hostResult) = runHost(hostSync)
        Thread.sleep(300)
        val joinFailure = runCatching {
            joiner(FakeStore(), "000999", "phone-b", "Dad", port, timeoutMs = 700).run()
        }.exceptionOrNull()
        hostSync.cancel()
        thread.join(5_000)
        assertTrue(joinFailure is SyncFailure)
        assertEquals(SyncErrorReason.DISCOVERY_TIMEOUT, (joinFailure as SyncFailure).reason)
        assertTrue(hostResult.get().exceptionOrNull() is SyncFailure)
    }
}
