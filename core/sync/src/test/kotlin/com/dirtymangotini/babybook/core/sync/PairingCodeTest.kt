package com.dirtymangotini.babybook.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class PairingCodeTest {
    @Test
    fun codeIsAlwaysSixDigits() {
        val random = SecureRandom()
        repeat(500) {
            val code = PairingCode.generate(random)
            assertEquals(6, code.length)
            assertTrue(code.all { it.isDigit() })
        }
    }

    @Test
    fun normalizeKeepsOnlySixDigits() {
        assertEquals("123456", PairingCode.normalize("123 456"))
        assertEquals("123456", PairingCode.normalize("123-456"))
        assertNull(PairingCode.normalize("12345"))
        assertNull(PairingCode.normalize("1234567"))
        assertNull(PairingCode.normalize(""))
    }

    @Test
    fun sessionIdMatchesOnlyWhenCodePortAndNonceAgree() {
        val nonce = PairingCode.randomNonce()
        val session = PairingCode.sessionId("123456", 51000, nonce)
        assertEquals(16, session.length)
        assertEquals(session, PairingCode.sessionId("123456", 51000, nonce))
        assertNotEquals(session, PairingCode.sessionId("654321", 51000, nonce))
        assertNotEquals(session, PairingCode.sessionId("123456", 51001, nonce))
        assertNotEquals(session, PairingCode.sessionId("123456", 51000, PairingCode.randomNonce()))
    }

    @Test
    fun sessionIdAndProofDoNotContainTheCode() {
        val nonce = PairingCode.randomNonce()
        val session = PairingCode.sessionId("123456", 51000, nonce)
        val proof = PairingCode.proof("123456", nonce)
        assertFalse(session.contains("123456"))
        assertFalse(proof.contains("123456"))
        assertEquals(32, proof.length)
        assertEquals(proof, PairingCode.proof("123456", nonce))
        assertNotEquals(proof, PairingCode.proof("654321", nonce))
    }
}
