package com.dirtymangotini.babybook.core.sync

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/**
 * Short numeric pairing codes for local Wi-Fi pairing. The code never crosses the network:
 * the host advertises a session hash and the joiner proves it knows the code with a salted
 * hash. Nothing here needs a server or an internet connection.
 */
object PairingCode {
    const val LENGTH = 6

    private val random = SecureRandom()

    fun generate(source: SecureRandom = random): String =
        String.format(Locale.ROOT, "%06d", source.nextInt(1_000_000))

    /** Keep digits only and return the code when it has exactly six digits. */
    fun normalize(input: String): String? {
        val digits = input.filter { it.isDigit() }
        return if (digits.length == LENGTH) digits else null
    }

    fun randomNonce(source: SecureRandom = random): String {
        val bytes = ByteArray(8)
        source.nextBytes(bytes)
        return bytes.joinToString("") { String.format(Locale.ROOT, "%02x", it.toInt() and 0xFF) }
    }

    /** Short session id that only matches when the typed code, port and nonce all agree. */
    fun sessionId(code: String, port: Int, nonce: String): String =
        sha256Hex("sprout-sync-session|$code|$port|$nonce").take(16)

    /** Proof that the joiner knows the code for the host's current nonce. */
    fun proof(code: String, nonce: String): String =
        sha256Hex("sprout-sync-proof|$code|$nonce").take(32)

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.ROOT, "%02x", it.toInt() and 0xFF) }
    }
}
