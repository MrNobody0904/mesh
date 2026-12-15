package com.example

import com.example.security.MeshCryptoEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class MeshCryptoEngineTest {

    @Test
    fun `ecdh pairwise secret derives matching AES-256-GCM keys and rejects tampered AAD`() {
        val alice = MeshCryptoEngine.generateIdentityKeyPair()
        val bob = MeshCryptoEngine.generateIdentityKeyPair()

        val aliceShared = MeshCryptoEngine.derivePairwiseAesKey(alice.privateKeyPkcs8, bob.publicKeyX509)
        val bobShared = MeshCryptoEngine.derivePairwiseAesKey(bob.privateKeyPkcs8, alice.publicKeyX509)

        assertArrayEquals(aliceShared, bobShared)

        val plaintext = "Trail cache at Mile 14 is stocked.".toByteArray(StandardCharsets.UTF_8)
        val aad = "msg-1001".toByteArray(StandardCharsets.UTF_8)
        val ciphertext = MeshCryptoEngine.encryptAesGcm(aliceShared, plaintext, aad)
        val decrypted = MeshCryptoEngine.decryptAesGcm(bobShared, ciphertext, aad)

        assertArrayEquals(plaintext, decrypted)

        val tamperedResult = runCatching {
            MeshCryptoEngine.decryptAesGcm(bobShared, ciphertext, "wrong-aad".toByteArray())
        }
        assertTrue(tamperedResult.isFailure)
    }

    @Test
    fun `ecdsa signature verifies valid bytes and rejects modified payload`() {
        val keys = MeshCryptoEngine.generateIdentityKeyPair()
        val data = "Envelope payload".toByteArray(StandardCharsets.UTF_8)
        val sig = MeshCryptoEngine.sign(keys.privateKeyPkcs8, data)

        assertTrue(MeshCryptoEngine.verify(keys.publicKeyX509, data, sig))
        assertFalse(MeshCryptoEngine.verify(keys.publicKeyX509, "Tampered".toByteArray(), sig))
    }

    @Test
    fun `qr identity uri roundtrips and rejects tampered fingerprint`() {
        val keys = MeshCryptoEngine.generateIdentityKeyPair()
        val uri = MeshCryptoEngine.encodeIdentityQr("Elena Rostova", keys.publicKeyBase64, keys.fingerprint)
        val parsed = MeshCryptoEngine.decodeIdentityQr(uri)

        assertNotNull(parsed)
        assertEquals("Elena Rostova", parsed?.displayName)
        assertEquals(keys.fingerprint, parsed?.fingerprint)

        val encodedFp = java.net.URLEncoder.encode(keys.fingerprint, "UTF-8")
        val tamperedUri = uri.replace(encodedFp, "0000")
        assertNull(MeshCryptoEngine.decodeIdentityQr(tamperedUri))
    }
}
