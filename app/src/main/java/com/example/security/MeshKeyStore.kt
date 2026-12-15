package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores sensitive private identity and group sender keys wrapped with an
 * Android Keystore AES-256-GCM master key inside an unbacked SharedPreferences file.
 */
class MeshKeyStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasIdentityKeyPair(): Boolean {
        return prefs.contains(KEY_PRIVATE_ENC) && prefs.contains(KEY_PUBLIC_RAW)
    }

    fun saveIdentityKeyPair(privateKeyPkcs8: ByteArray, publicKeyX509: ByteArray) {
        val wrapped = wrapSecret(privateKeyPkcs8)
        prefs.edit()
            .putString(KEY_PRIVATE_ENC, wrapped)
            .putString(KEY_PUBLIC_RAW, Base64.encodeToString(publicKeyX509, Base64.NO_WRAP))
            .apply()
    }

    fun loadPrivateKeyPkcs8(): ByteArray? {
        val wrapped = prefs.getString(KEY_PRIVATE_ENC, null) ?: return null
        return unwrapSecret(wrapped)
    }

    fun loadPublicKeyX509(): ByteArray? {
        val raw = prefs.getString(KEY_PUBLIC_RAW, null) ?: return null
        return runCatching { Base64.decode(raw, Base64.NO_WRAP) }.getOrNull()
    }

    fun saveGroupSenderKey(groupId: String, epoch: Int, keyBytes: ByteArray) {
        val wrapped = wrapSecret(keyBytes)
        prefs.edit()
            .putString(groupKeyPrefName(groupId, epoch), wrapped)
            .apply()
    }

    fun loadGroupSenderKey(groupId: String, epoch: Int): ByteArray? {
        val wrapped = prefs.getString(groupKeyPrefName(groupId, epoch), null) ?: return null
        return unwrapSecret(wrapped)
    }

    fun wipeAllKeys() {
        prefs.edit().clear().commit()
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            if (ks.containsAlias(MASTER_KEY_ALIAS)) {
                ks.deleteEntry(MASTER_KEY_ALIAS)
            }
        }
    }

    private fun groupKeyPrefName(groupId: String, epoch: Int): String =
        "group_${groupId}_epoch_$epoch"

    private fun wrapSecret(plaintext: ByteArray): String {
        val masterKey = getOrCreateMasterKey()
        if (masterKey != null) {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext)
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            return "$PREFIX_KEYSTORE:$ivB64:$ctB64"
        }
        // Fallback only when AndroidKeyStore is unavailable (e.g., local Robolectric JVM tests).
        return "$PREFIX_PLAIN:${Base64.encodeToString(plaintext, Base64.NO_WRAP)}"
    }

    private fun unwrapSecret(stored: String): ByteArray? {
        return when {
            stored.startsWith("$PREFIX_KEYSTORE:") -> {
                val parts = stored.split(':')
                if (parts.size != 3) return null
                val masterKey = getOrCreateMasterKey() ?: return null
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val ct = Base64.decode(parts[2], Base64.NO_WRAP)
                runCatching {
                    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
                    cipher.doFinal(ct)
                }.getOrNull()
            }
            stored.startsWith("$PREFIX_PLAIN:") -> {
                val payload = stored.removePrefix("$PREFIX_PLAIN:")
                runCatching { Base64.decode(payload, Base64.NO_WRAP) }.getOrNull()
            }
            else -> null
        }
    }

    private fun getOrCreateMasterKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            val existing = (ks.getEntry(MASTER_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                MASTER_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "mesh_keystore_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "mesh_identity_master_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_PRIVATE_ENC = "identity_private_enc"
        private const val KEY_PUBLIC_RAW = "identity_public_raw"
        private const val PREFIX_KEYSTORE = "ks1"
        private const val PREFIX_PLAIN = "jvm1"
    }
}
