package com.dirtymangotini.babybook.core.exchange

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    private val pass = "correct horse battery staple".toCharArray()

    @Test
    fun backupRoundTripsWithAPassphrase() {
        val plain = """{"children":[{"name":"Mango"}],"note":"café"}""".toByteArray()
        val encrypted = BackupCrypto.encrypt(plain, pass)
        assertFalse(encrypted.contentEquals(plain))
        assertArrayEquals(plain, BackupCrypto.decrypt(encrypted, pass))
    }

    @Test
    fun wrongPassphraseFails() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), pass)
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt(encrypted, "not the passphrase".toCharArray())
        }
    }

    @Test
    fun changingAnyHeaderByteFails() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), pass)
        val tampered = encrypted.copyOf()
        tampered[10] = (tampered[10].toInt() xor 1).toByte()
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt(tampered, pass)
        }
    }

    @Test
    fun changingTheCiphertextFails() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), pass)
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 1).toByte()
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt(tampered, pass)
        }
    }

    @Test
    fun shortPassphraseIsRejectedOnExport() {
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.encrypt("secret".toByteArray(), "short".toCharArray())
        }
    }

    @Test
    fun randomGarbageIsRejected() {
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt(ByteArray(200) { 7 }, pass)
        }
    }
}
