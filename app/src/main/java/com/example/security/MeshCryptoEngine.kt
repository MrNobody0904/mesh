package com.example.security

import java.io.InputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class GeneratedIdentityKeys(
    val privateKeyPkcs8: ByteArray,
    val publicKeyX509: ByteArray,
    val publicKeyBase64: String,
    val fingerprint: String,
    val deviceId: String
)

data class ParsedIdentityQr(
    val displayName: String,
    val publicKeyBase64: String,
    val fingerprint: String
)

/**
 * Cryptographic engine providing EC P-256 key generation, ECDSA signatures,
 * ECDH + RFC 5869 HKDF-SHA256 shared secrets, AES-256-GCM AEAD encryption,
 * SHA-256 attachment integrity verification, and QR identity URI encoding.
 */
object MeshCryptoEngine {

    private const val EC_CURVE = "secp256r1"
    private const val SIGN_ALGO = "SHA256withECDSA"
    private const val AES_GCM_ALGO = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private val secureRandom = SecureRandom()

    fun generateIdentityKeyPair(): GeneratedIdentityKeys {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
        val pair = generator.generateKeyPair()
        val privBytes = pair.private.encoded
        val pubBytes = pair.public.encoded
        return GeneratedIdentityKeys(
            privateKeyPkcs8 = privBytes,
            publicKeyX509 = pubBytes,
            publicKeyBase64 = encodeBase64(pubBytes),
            fingerprint = formatFingerprint(pubBytes),
            deviceId = formatDeviceId(pubBytes)
        )
    }

    fun generateRandomKey32(): ByteArray {
        return ByteArray(32).also { secureRandom.nextBytes(it) }
    }

    fun formatFingerprint(publicKeyX509: ByteArray): String {
        val digest = sha256(publicKeyX509)
        val blocks = (0 until 4).map { idx ->
            val offset = idx * 2
            "%02X%02X".format(digest[offset], digest[offset + 1])
        }
        return blocks.joinToString("·")
    }

    fun formatDeviceId(publicKeyX509: ByteArray): String {
        val digest = sha256(publicKeyX509)
        val blocks = (4 until 8).map { idx ->
            val offset = idx * 2
            "%02X%02X".format(digest[offset], digest[offset + 1])
        }
        return blocks.joinToString(" ")
    }

    fun sign(privateKeyPkcs8: ByteArray, data: ByteArray): ByteArray {
        val key = decodePrivateKey(privateKeyPkcs8)
        val signer = Signature.getInstance(SIGN_ALGO)
        signer.initSign(key, secureRandom)
        signer.update(data)
        return signer.sign()
    }

    fun verify(publicKeyX509: ByteArray, data: ByteArray, signatureBytes: ByteArray): Boolean {
        return runCatching {
            val key = decodePublicKey(publicKeyX509)
            val verifier = Signature.getInstance(SIGN_ALGO)
            verifier.initVerify(key)
            verifier.update(data)
            verifier.verify(signatureBytes)
        }.getOrDefault(false)
    }

    fun derivePairwiseAesKey(
        myPrivateKeyPkcs8: ByteArray,
        theirPublicKeyX509: ByteArray,
        info: ByteArray = "MeshConnect-E2EE-v1".toByteArray(StandardCharsets.UTF_8)
    ): ByteArray {
        val myPriv = decodePrivateKey(myPrivateKeyPkcs8)
        val theirPub = decodePublicKey(theirPublicKeyX509)
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPriv)
        agreement.doPhase(theirPub, true)
        val rawShared = agreement.generateSecret()
        return hkdfSha256(
            ikm = rawShared,
            salt = ByteArray(32),
            info = info,
            length = 32
        )
    }

    fun encryptAesGcm(
        key32: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray = ByteArray(0)
    ): ByteArray {
        require(key32.size == 32) { "AES-256-GCM requires a 32-byte key." }
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_ALGO)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key32, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(iv.size + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decryptAesGcm(
        key32: ByteArray,
        ivPlusCiphertext: ByteArray,
        aad: ByteArray = ByteArray(0)
    ): ByteArray {
        require(key32.size == 32) { "AES-256-GCM requires a 32-byte key." }
        require(ivPlusCiphertext.size > GCM_IV_BYTES) { "Ciphertext frame too short." }
        val iv = ivPlusCiphertext.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = ivPlusCiphertext.copyOfRange(GCM_IV_BYTES, ivPlusCiphertext.size)
        val cipher = Cipher.getInstance(AES_GCM_ALGO)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key32, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(ciphertext)
    }

    fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        length: Int
    ): ByteArray {
        val actualSalt = if (salt.isEmpty()) ByteArray(32) else salt
        val prk = hmacSha256(actualSalt, ikm)
        val output = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val input = ByteBuffer.allocate(t.size + info.size + 1)
                .put(t)
                .put(info)
                .put(counter.toByte())
                .array()
            t = hmacSha256(prk, input)
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, output, offset, copyLen)
            offset += copyLen
            counter++
        }
        return output
    }

    fun sha256(bytes: ByteArray): ByteArray {
        return MessageDigest.getInstance("SHA-256").digest(bytes)
    }

    fun sha256Hex(bytes: ByteArray): String {
        return sha256(bytes).joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun encodeBase64(bytes: ByteArray): String =
        Base64.getEncoder().withoutPadding().encodeToString(bytes)

    fun decodeBase64(value: String): ByteArray =
        Base64.getDecoder().decode(value)

    fun encodeIdentityQr(
        displayName: String,
        publicKeyBase64: String,
        fingerprint: String
    ): String {
        val nameEnc = URLEncoder.encode(displayName, "UTF-8")
        val pkEnc = URLEncoder.encode(publicKeyBase64, "UTF-8")
        val fpEnc = URLEncoder.encode(fingerprint, "UTF-8")
        return "meshconnect://id/v1?name=$nameEnc&pk=$pkEnc&fp=$fpEnc"
    }

    fun decodeIdentityQr(raw: String): ParsedIdentityQr? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("meshconnect://id/v1?")) return null
        val query = trimmed.substringAfter("?")
        val params = query.split("&").mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null
            else {
                val k = URLDecoder.decode(part.substring(0, eq), "UTF-8")
                val v = URLDecoder.decode(part.substring(eq + 1), "UTF-8")
                k to v
            }
        }.toMap()

        val pk = params["pk"]?.takeIf { it.isNotBlank() } ?: return null
        val pubBytes = runCatching { decodeBase64(pk) }.getOrNull() ?: return null
        if (runCatching { decodePublicKey(pubBytes) }.isFailure) return null

        val computedFingerprint = formatFingerprint(pubBytes)
        val providedFp = params["fp"]
        if (providedFp != null && providedFp != computedFingerprint) {
            return null
        }

        return ParsedIdentityQr(
            displayName = params["name"]?.takeIf { it.isNotBlank() } ?: "Mesh Peer",
            publicKeyBase64 = pk,
            fingerprint = computedFingerprint
        )
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun decodePrivateKey(pkcs8: ByteArray): PrivateKey {
        val kf = KeyFactory.getInstance("EC")
        return kf.generatePrivate(PKCS8EncodedKeySpec(pkcs8))
    }

    private fun decodePublicKey(x509: ByteArray): PublicKey {
        val kf = KeyFactory.getInstance("EC")
        return kf.generatePublic(X509EncodedKeySpec(x509))
    }
}
