package com.dirtymangotini.babybook.core.sync

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom

/** Steps the joiner screen shows while it looks for the host and merges. */
enum class JoinPhase { SEARCHING, CONNECTING, MERGING }

private const val MAX_ATTEMPTS = 5
private const val PROBE_INTERVAL_MS = 500L

/** Broadcast addresses used by the joiner to find the host on the same Wi-Fi. */
fun defaultBroadcastAddresses(): List<InetAddress> {
    val addresses = LinkedHashSet<InetAddress>()
    runCatching { addresses += InetAddress.getByName("255.255.255.255") }
    runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.interfaceAddresses }
            .mapNotNull { it.broadcast }
            .forEach { addresses += it }
    }
    return addresses.toList()
}

/**
 * The phone that shows the six-digit code. It answers local UDP probes and accepts one
 * TCP connection on the same Wi-Fi. No data leaves the local network and no server is used.
 *
 * Merge order:
 * 1. The joiner sends its bundle. The host merges it into its own database in one transaction.
 * 2. The host sends its merged bundle back. The joiner merges it in one transaction.
 * 3. If the link drops at any point, each phone has either applied a full bundle or none.
 *    Pairing again repeats the same idempotent merge, so no entry is lost or duplicated.
 */
class LanSyncHost(
    private val store: SyncStore,
    val code: String = PairingCode.generate(),
    private val deviceId: String,
    private val localName: String,
    private val discoveryPort: Int = SyncWire.DEFAULT_DISCOVERY_PORT,
    private val discoveryTimeoutMs: Long = 180_000L,
    private val socketTimeoutMs: Int = 30_000,
    private val random: SecureRandom = SecureRandom(),
) {
    @Volatile
    private var cancelled = false

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var discoverySocket: DatagramSocket? = null

    @Volatile
    private var clientSocket: Socket? = null

    fun cancel() {
        cancelled = true
        runCatching { serverSocket?.close() }
        runCatching { discoverySocket?.close() }
        runCatching { clientSocket?.close() }
    }

    fun run(
        onCodeReady: (String) -> Unit = {},
        onWaiting: () -> Unit = {},
        onPeerConnected: (String) -> Unit = {},
    ): SyncPeerResult {
        if (PairingCode.normalize(code) != code) throw SyncFailure(SyncErrorReason.CODE_MISMATCH)
        val deadline = System.currentTimeMillis() + discoveryTimeoutMs
        val server = try {
            ServerSocket(0)
        } catch (e: IOException) {
            throw SyncFailure(SyncErrorReason.PORT_IN_USE, e.message)
        }
        serverSocket = server
        val tcpPort = server.localPort
        val nonce = PairingCode.randomNonce(random)
        val sessionId = PairingCode.sessionId(code, tcpPort, nonce)
        val discovery = try {
            DatagramSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(discoveryPort))
                soTimeout = 400
            }
        } catch (e: Exception) {
            runCatching { server.close() }
            throw SyncFailure(SyncErrorReason.PORT_IN_USE, e.message)
        }
        discoverySocket = discovery

        val responder = Thread {
            while (!cancelled && System.currentTimeMillis() < deadline) {
                try {
                    val buffer = ByteArray(SyncWire.MAX_DATAGRAM_BYTES)
                    val packet = DatagramPacket(buffer, buffer.size)
                    discovery.receive(packet)
                    val message = SyncWire.decodeDatagram(packet.data.copyOf(packet.length)) ?: continue
                    if (message.type != SyncWire.TYPE_PROBE || message.protocol != SyncWire.PROTOCOL_VERSION) continue
                    val reply = WireMessage(
                        type = SyncWire.TYPE_HERE,
                        sessionId = sessionId,
                        port = tcpPort,
                        nonce = nonce,
                        deviceId = deviceId,
                    )
                    val bytes = SyncWire.encodeDatagram(reply)
                    discovery.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
                } catch (_: SocketTimeoutException) {
                } catch (_: Exception) {
                    if (cancelled) break
                }
            }
        }.apply {
            isDaemon = true
            name = "sprout-sync-discovery"
            start()
        }

        try {
            onCodeReady(code)
            onWaiting()
            server.soTimeout = 400
            var attempts = 0
            while (!cancelled && System.currentTimeMillis() < deadline) {
                val candidate = try {
                    server.accept()
                } catch (_: SocketTimeoutException) {
                    null
                } catch (e: IOException) {
                    if (cancelled) throw SyncFailure(SyncErrorReason.CANCELLED) else null
                } ?: continue
                candidate.soTimeout = socketTimeoutMs
                candidate.tcpNoDelay = true
                clientSocket = candidate
                try {
                    val result = handleConnection(candidate, sessionId, nonce, onPeerConnected)
                    if (result != null) return result
                    attempts++
                    if (attempts >= MAX_ATTEMPTS) throw SyncFailure(SyncErrorReason.TOO_MANY_ATTEMPTS)
                } finally {
                    runCatching { candidate.close() }
                    clientSocket = null
                }
            }
            throw SyncFailure(if (cancelled) SyncErrorReason.CANCELLED else SyncErrorReason.DISCOVERY_TIMEOUT)
        } catch (failure: SyncFailure) {
            throw failure
        } catch (e: IOException) {
            throw SyncFailure(if (cancelled) SyncErrorReason.CANCELLED else SyncErrorReason.CONNECTION_LOST, e.message)
        } catch (e: Exception) {
            throw SyncFailure(SyncErrorReason.FAILED, e.message)
        } finally {
            runCatching { responder.interrupt() }
            runCatching { discovery.close() }
            runCatching { server.close() }
            discoverySocket = null
            serverSocket = null
        }
    }

    /** Returns the result on success, or null when the hello was rejected and we can wait again. */
    private fun handleConnection(
        socket: Socket,
        sessionId: String,
        nonce: String,
        onPeerConnected: (String) -> Unit,
    ): SyncPeerResult? {
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
        val hello = SyncWire.readFrame(input) ?: throw SyncFailure(SyncErrorReason.CONNECTION_LOST)
        val valid = hello.type == SyncWire.TYPE_HELLO &&
            hello.protocol == SyncWire.PROTOCOL_VERSION &&
            hello.deviceId != null &&
            hello.deviceId != deviceId &&
            hello.sessionId == sessionId &&
            hello.proof == PairingCode.proof(code, nonce)
        if (!valid) {
            runCatching {
                SyncWire.writeFrame(output, WireMessage(type = SyncWire.TYPE_ERROR, message = "code_mismatch"))
            }
            return null
        }
        val peerName = hello.carerName?.trim().orEmpty().ifBlank { hello.deviceId.orEmpty() }
        onPeerConnected(peerName)
        SyncWire.writeFrame(output, WireMessage(type = SyncWire.TYPE_WELCOME, deviceId = deviceId, carerName = localName))

        val push = SyncWire.readFrame(input) ?: throw SyncFailure(SyncErrorReason.CONNECTION_LOST)
        if (push.type != SyncWire.TYPE_PUSH || push.bundleJson.isNullOrBlank()) {
            throw SyncFailure(SyncErrorReason.BAD_DATA, "missing remote bundle")
        }
        val localResult = guarded { store.mergeBundle(push.bundleJson!!) }
        SyncWire.writeFrame(
            output,
            WireMessage(
                type = SyncWire.TYPE_ACK,
                added = localResult.addedEntries,
                updated = localResult.updatedEntries,
                conflicts = localResult.conflicts,
                entries = localResult.totalEntries,
            ),
        )

        val mergedBundle = guarded { store.exportBundle() }
        SyncWire.writeFrame(
            output,
            WireMessage(type = SyncWire.TYPE_PUSH, bundleJson = mergedBundle, entries = localResult.totalEntries),
        )
        val ack = SyncWire.readFrame(input) ?: throw SyncFailure(SyncErrorReason.CONNECTION_LOST)
        if (ack.type != SyncWire.TYPE_ACK) throw SyncFailure(SyncErrorReason.BAD_DATA, "missing ack")
        runCatching { SyncWire.writeFrame(output, WireMessage(type = SyncWire.TYPE_DONE)) }
        runCatching { output.flush() }
        return SyncPeerResult(
            peerName = peerName,
            local = localResult,
            remoteAccepted = ack.entries,
            conflicts = maxOf(localResult.conflicts, ack.conflicts),
            sentEntries = localResult.totalEntries,
        )
    }

    private inline fun <T> guarded(block: () -> T): T = try {
        block()
    } catch (failure: SyncFailure) {
        throw failure
    } catch (e: Exception) {
        throw SyncFailure(SyncErrorReason.FAILED, e.message)
    }
}

/**
 * The phone that types the code. It probes the local network over UDP, checks the host's
 * session hash against the typed code, then opens a TCP link on the same Wi-Fi.
 */
class LanSyncJoiner(
    private val store: SyncStore,
    typedCode: String,
    private val deviceId: String,
    private val localName: String,
    private val discoveryPort: Int = SyncWire.DEFAULT_DISCOVERY_PORT,
    private val discoveryTimeoutMs: Long = 15_000L,
    private val connectTimeoutMs: Int = 8_000,
    private val socketTimeoutMs: Int = 30_000,
    private val broadcastAddresses: List<InetAddress> = defaultBroadcastAddresses(),
) {
    private val code: String = PairingCode.normalize(typedCode) ?: throw SyncFailure(SyncErrorReason.CODE_MISMATCH)

    @Volatile
    private var cancelled = false

    @Volatile
    private var udpSocket: DatagramSocket? = null

    @Volatile
    private var tcpSocket: Socket? = null

    fun cancel() {
        cancelled = true
        runCatching { udpSocket?.close() }
        runCatching { tcpSocket?.close() }
    }

    private data class FoundHost(val address: InetAddress, val message: WireMessage)

    fun run(onStatus: (JoinPhase) -> Unit = {}): SyncPeerResult {
        try {
            onStatus(JoinPhase.SEARCHING)
            val found = discover()
            val port = found.message.port!!
            val hostNonce = found.message.nonce!!
            onStatus(JoinPhase.CONNECTING)
            val socket = Socket()
            tcpSocket = socket
            try {
                socket.connect(InetSocketAddress(found.address, port), connectTimeoutMs)
                socket.soTimeout = socketTimeoutMs
                socket.tcpNoDelay = true
                val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                SyncWire.writeFrame(
                    output,
                    WireMessage(
                        type = SyncWire.TYPE_HELLO,
                        sessionId = found.message.sessionId,
                        deviceId = deviceId,
                        carerName = localName,
                        proof = PairingCode.proof(code, hostNonce),
                    ),
                )
                val welcome = SyncWire.readFrame(input) ?: throw SyncFailure(SyncErrorReason.CONNECTION_LOST)
                if (welcome.type == SyncWire.TYPE_ERROR) throw SyncFailure(errorReason(welcome.message))
                if (welcome.type != SyncWire.TYPE_WELCOME) throw SyncFailure(SyncErrorReason.BAD_DATA, "missing welcome")
                val hostName = welcome.carerName?.trim().orEmpty()
                    .ifBlank { welcome.deviceId.orEmpty() }
                    .ifBlank { found.message.deviceId.orEmpty() }
                onStatus(JoinPhase.MERGING)
                val ownBundle = guarded { store.exportBundle() }
                SyncWire.writeFrame(output, WireMessage(type = SyncWire.TYPE_PUSH, bundleJson = ownBundle))
                val hostAck = SyncWire.readFrame(input) ?: throw SyncFailure(SyncErrorReason.CONNECTION_LOST)
                if (hostAck.type != SyncWire.TYPE_ACK) throw SyncFailure(SyncErrorReason.BAD_DATA, "missing ack")
                val push = SyncWire.readFrame(input) ?: throw SyncFailure(SyncErrorReason.CONNECTION_LOST)
                if (push.type != SyncWire.TYPE_PUSH || push.bundleJson.isNullOrBlank()) {
                    throw SyncFailure(SyncErrorReason.BAD_DATA, "missing host bundle")
                }
                val localResult = guarded { store.mergeBundle(push.bundleJson!!) }
                SyncWire.writeFrame(
                    output,
                    WireMessage(
                        type = SyncWire.TYPE_ACK,
                        added = localResult.addedEntries,
                        updated = localResult.updatedEntries,
                        conflicts = localResult.conflicts,
                        entries = localResult.totalEntries,
                    ),
                )
                runCatching { SyncWire.readFrame(input) }
                return SyncPeerResult(
                    peerName = hostName,
                    local = localResult,
                    remoteAccepted = hostAck.entries,
                    conflicts = maxOf(localResult.conflicts, hostAck.conflicts),
                    sentEntries = localResult.totalEntries,
                )
            } finally {
                runCatching { socket.close() }
                tcpSocket = null
            }
        } catch (failure: SyncFailure) {
            throw failure
        } catch (e: IOException) {
            throw SyncFailure(if (cancelled) SyncErrorReason.CANCELLED else SyncErrorReason.CONNECTION_LOST, e.message)
        } catch (e: Exception) {
            throw SyncFailure(SyncErrorReason.FAILED, e.message)
        }
    }

    private fun discover(): FoundHost {
        val socket = try {
            DatagramSocket()
        } catch (e: Exception) {
            throw SyncFailure(SyncErrorReason.NO_WIFI, e.message)
        }
        udpSocket = socket
        runCatching { socket.broadcast = true }
        socket.soTimeout = 250
        val probe = SyncWire.encodeDatagram(WireMessage(type = SyncWire.TYPE_PROBE, deviceId = deviceId))
        val deadline = System.currentTimeMillis() + discoveryTimeoutMs
        try {
            while (!cancelled && System.currentTimeMillis() < deadline) {
                broadcastAddresses.forEach { address ->
                    runCatching { socket.send(DatagramPacket(probe, probe.size, address, discoveryPort)) }
                }
                val listenUntil = minOf(deadline, System.currentTimeMillis() + PROBE_INTERVAL_MS)
                while (!cancelled && System.currentTimeMillis() < listenUntil) {
                    val buffer = ByteArray(SyncWire.MAX_DATAGRAM_BYTES)
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        break
                    }
                    val message = SyncWire.decodeDatagram(packet.data.copyOf(packet.length)) ?: continue
                    if (message.type != SyncWire.TYPE_HERE || message.protocol != SyncWire.PROTOCOL_VERSION) continue
                    val port = message.port ?: continue
                    val nonce = message.nonce ?: continue
                    val session = message.sessionId ?: continue
                    if (port !in 1..65535) continue
                    if (PairingCode.sessionId(code, port, nonce) != session) continue
                    return FoundHost(packet.address, message)
                }
            }
            throw SyncFailure(if (cancelled) SyncErrorReason.CANCELLED else SyncErrorReason.DISCOVERY_TIMEOUT)
        } catch (failure: SyncFailure) {
            throw failure
        } catch (e: IOException) {
            throw SyncFailure(if (cancelled) SyncErrorReason.CANCELLED else SyncErrorReason.CONNECTION_LOST, e.message)
        } finally {
            runCatching { socket.close() }
            udpSocket = null
        }
    }

    private fun errorReason(message: String?): SyncErrorReason = when (message) {
        "too_many_attempts" -> SyncErrorReason.TOO_MANY_ATTEMPTS
        "code_mismatch" -> SyncErrorReason.CODE_MISMATCH
        else -> SyncErrorReason.FAILED
    }

    private inline fun <T> guarded(block: () -> T): T = try {
        block()
    } catch (failure: SyncFailure) {
        throw failure
    } catch (e: Exception) {
        throw SyncFailure(SyncErrorReason.FAILED, e.message)
    }
}
