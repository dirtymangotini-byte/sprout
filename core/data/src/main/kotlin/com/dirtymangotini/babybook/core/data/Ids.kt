package com.dirtymangotini.babybook.core.data

import java.security.SecureRandom

private val random = SecureRandom()

/**
 * Generates a uuid version 7 value: 48 bits of unix milliseconds, version and variant
 * bits, then random data. ids sort by creation time and do not need a server.
 */
fun uuidV7(now: Long = System.currentTimeMillis()): String {
    val bytes = ByteArray(16)
    val tail = ByteArray(10).also { random.nextBytes(it) }
    bytes[0] = (now ushr 40).toByte()
    bytes[1] = (now ushr 32).toByte()
    bytes[2] = (now ushr 24).toByte()
    bytes[3] = (now ushr 16).toByte()
    bytes[4] = (now ushr 8).toByte()
    bytes[5] = now.toByte()
    bytes[6] = (0x70 or (tail[0].toInt() and 0x0F)).toByte()
    bytes[7] = tail[1]
    bytes[8] = (0x80 or (tail[2].toInt() and 0x3F)).toByte()
    for (i in 9..15) bytes[i] = tail[i - 6]
    val hex = "0123456789abcdef"
    val out = StringBuilder(36)
    for (i in bytes.indices) {
        if (i == 4 || i == 6 || i == 8 || i == 10) out.append('-')
        val value = bytes[i].toInt() and 0xFF
        out.append(hex[value ushr 4]).append(hex[value and 0x0F])
    }
    return out.toString()
}
