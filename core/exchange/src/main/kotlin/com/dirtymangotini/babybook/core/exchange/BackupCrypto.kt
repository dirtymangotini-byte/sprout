package com.dirtymangotini.babybook.core.exchange

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Encrypted backup container.
 *
 * Layout: magic "BBK1" (4), version (1), salt (16), nonce (12), argon2 memory KiB (4),
 * argon2 iterations (4), argon2 parallelism (4), ciphertext length (4), ciphertext.
 * The first 45 header bytes are authenticated as additional data for aes-256-gcm.
 */
object BackupCrypto {
    private val MAGIC = byteArrayOf('B'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte(), '1'.code.toByte())
    private const val VERSION: Byte = 1
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val KEY_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val HEADER_BYTES = 4 + 1 + SALT_BYTES + NONCE_BYTES + 4 + 4 + 4
    private const val DEFAULT_MEMORY_KIB = 64 * 1024
    private const val DEFAULT_ITERATIONS = 3
    private const val DEFAULT_PARALLELISM = 1
    private const val MIN_PASSPHRASE_CHARS = 8

    private val random = SecureRandom()

    fun encrypt(plainText: ByteArray, passphrase: CharArray): ByteArray {
        if (passphrase.size < MIN_PASSPHRASE_CHARS) throw BackupCryptoException("passphrase is too short")
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val nonce = ByteArray(NONCE_BYTES).also { random.nextBytes(it) }
        val header = buildHeader(salt, nonce, DEFAULT_MEMORY_KIB, DEFAULT_ITERATIONS, DEFAULT_PARALLELISM)
        val key = deriveKey(passphrase, salt, DEFAULT_MEMORY_KIB, DEFAULT_ITERATIONS, DEFAULT_PARALLELISM)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(header)
        val cipherText = cipher.doFinal(plainText)
        key.fill(0)
        val out = ByteBuffer.allocate(header.size + 4 + cipherText.size).order(ByteOrder.BIG_ENDIAN)
        out.put(header)
        out.putInt(cipherText.size)
        out.put(cipherText)
        return out.array()
    }

    fun decrypt(container: ByteArray, passphrase: CharArray): ByteArray {
        if (container.size < HEADER_BYTES + 4 + 16) throw BackupCryptoException("backup file is damaged")
        val buffer = ByteBuffer.wrap(container).order(ByteOrder.BIG_ENDIAN)
        val header = container.copyOfRange(0, HEADER_BYTES)
        val magic = ByteArray(4).also { buffer.get(it) }
        if (!magic.contentEquals(MAGIC)) throw BackupCryptoException("not a baby book backup")
        val version = buffer.get()
        if (version != VERSION) throw BackupCryptoException("unsupported backup version")
        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val nonce = ByteArray(NONCE_BYTES).also { buffer.get(it) }
        val memoryKiB = buffer.int
        val iterations = buffer.int
        val parallelism = buffer.int
        if (memoryKiB !in 8 * 1024..256 * 1024 || iterations !in 1..20 || parallelism !in 1..4) {
            throw BackupCryptoException("backup settings are outside safe limits")
        }
        val cipherLength = buffer.int
        if (cipherLength <= 0 || cipherLength != buffer.remaining()) throw BackupCryptoException("backup file is damaged")
        val cipherText = ByteArray(cipherLength).also { buffer.get(it) }
        val key = deriveKey(passphrase, salt, memoryKiB, iterations, parallelism)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.updateAAD(header)
            cipher.doFinal(cipherText)
        } catch (error: AEADBadTagException) {
            throw BackupCryptoException("wrong passphrase or damaged backup", error)
        } catch (error: Exception) {
            throw BackupCryptoException("could not open backup", error)
        } finally {
            key.fill(0)
        }
    }

    private fun buildHeader(salt: ByteArray, nonce: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
        val out = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.BIG_ENDIAN)
        out.put(MAGIC)
        out.put(VERSION)
        out.put(salt)
        out.put(nonce)
        out.putInt(memoryKiB)
        out.putInt(iterations)
        out.putInt(parallelism)
        return out.array()
    }

    private fun deriveKey(
        passphrase: CharArray,
        salt: ByteArray,
        memoryKiB: Int,
        iterations: Int,
        parallelism: Int,
    ): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withSalt(salt)
            .withIterations(iterations)
            .withMemoryAsKB(memoryKiB)
            .withParallelism(parallelism)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val key = ByteArray(KEY_BYTES)
        generator.generateBytes(passphrase, key)
        return key
    }
}
