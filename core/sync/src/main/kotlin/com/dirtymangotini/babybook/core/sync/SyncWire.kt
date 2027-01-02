package com.dirtymangotini.babybook.core.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

enum class SyncErrorReason {
    NO_WIFI,
    DISCOVERY_TIMEOUT,
    CODE_MISMATCH,
    CONNECTION_LOST,
    BAD_DATA,
    TOO_MANY_ATTEMPTS,
    CANCELLED,
    PORT_IN_USE,
    FAILED,
}

/** A pairing or transfer failure with a plain reason the screen can explain. */
class SyncFailure(val reason: SyncErrorReason, val detail: String? = null) : Exception(reason.name)

@Serializable
data class WireMessage(
    val protocol: Int = SyncWire.PROTOCOL_VERSION,
    val type: String,
    val sessionId: String? = null,
    val port: Int? = null,
    val nonce: String? = null,
    val deviceId: String? = null,
    val carerName: String? = null,
    val proof: String? = null,
    val bundleJson: String? = null,
    val entries: Int = 0,
    val added: Int = 0,
    val updated: Int = 0,
    val conflicts: Int = 0,
    val message: String? = null,
)

/** What one phone changed after merging a bundle from the other phone. */
data class SyncApplyResult(
    val addedEntries: Int = 0,
    val updatedEntries: Int = 0,
    val conflicts: Int = 0,
    val totalEntries: Int = 0,
)

/** Result of a completed two-way pairing. */
data class SyncPeerResult(
    val peerName: String,
    val local: SyncApplyResult,
    val remoteAccepted: Int,
    val conflicts: Int,
    val sentEntries: Int,
)

/**
 * The app hands the sync engine two operations. Bundles are opaque JSON strings, so the
 * transport and merge rule stay pure Kotlin and can be tested without Android.
 */
interface SyncStore {
    fun exportBundle(): String
    fun mergeBundle(bundleJson: String): SyncApplyResult
}

object SyncWire {
    const val PROTOCOL_VERSION = 1
    const val DEFAULT_DISCOVERY_PORT = 47821
    const val MAX_FRAME_BYTES = 64 * 1024 * 1024
    const val MAX_DATAGRAM_BYTES = 16 * 1024

    const val TYPE_PROBE = "probe"
    const val TYPE_HERE = "here"
    const val TYPE_HELLO = "hello"
    const val TYPE_WELCOME = "welcome"
    const val TYPE_PUSH = "push"
    const val TYPE_ACK = "ack"
    const val TYPE_DONE = "done"
    const val TYPE_ERROR = "error"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeDatagram(message: WireMessage): ByteArray {
        val bytes = json.encodeToString(message).toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_DATAGRAM_BYTES) throw SyncFailure(SyncErrorReason.BAD_DATA, "datagram too large")
        return bytes
    }

    fun decodeDatagram(bytes: ByteArray): WireMessage? =
        if (bytes.isEmpty() || bytes.size > MAX_DATAGRAM_BYTES) null
        else runCatching { json.decodeFromString<WireMessage>(String(bytes, Charsets.UTF_8)) }.getOrNull()

    fun writeFrame(output: OutputStream, message: WireMessage) {
        val bytes = json.encodeToString(message).toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_FRAME_BYTES) throw SyncFailure(SyncErrorReason.BAD_DATA, "frame too large")
        val out = DataOutputStream(output)
        out.writeInt(bytes.size)
        out.write(bytes)
        out.flush()
    }

    /** Read one length-prefixed frame. Returns null on a clean end of stream. */
    fun readFrame(input: InputStream): WireMessage? {
        val stream = DataInputStream(input)
        val length = try {
            stream.readInt()
        } catch (_: java.io.EOFException) {
            return null
        }
        if (length < 0 || length > MAX_FRAME_BYTES) throw SyncFailure(SyncErrorReason.BAD_DATA, "bad frame length")
        val bytes = ByteArray(length)
        try {
            stream.readFully(bytes)
        } catch (_: java.io.EOFException) {
            throw SyncFailure(SyncErrorReason.CONNECTION_LOST, "frame ended early")
        }
        return try {
            json.decodeFromString<WireMessage>(String(bytes, Charsets.UTF_8))
        } catch (_: Exception) {
            throw SyncFailure(SyncErrorReason.BAD_DATA, "bad frame")
        }
    }
}
