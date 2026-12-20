package com.example.jarvisai.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore backed AES-GCM wrapper for API credentials.
 * The ciphertext is safe to persist in DataStore; the key never leaves Keystore.
 * Plaintext or malformed stored entries are never returned as valid credentials.
 */
object SecureSecretStore {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "jarvis_api_keys_v1"
    private const val PREFIX = "enc:v1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    @VisibleForTesting
    internal var keyProvider: () -> SecretKey = ::loadOrCreateAndroidKeyStoreKey

    @VisibleForTesting
    internal fun resetKeyProviderForTesting() {
        keyProvider = ::loadOrCreateAndroidKeyStoreKey
    }

    private fun loadOrCreateAndroidKeyStoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(STORE).apply { load(null) }
        val existing = keyStore.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun isEncryptedFormat(value: String?): Boolean {
        return !value.isNullOrBlank() && value.startsWith(PREFIX)
    }

    fun encrypt(value: String): String {
        val normalized = value.trim()
        if (normalized.isEmpty()) return ""
        if (normalized.startsWith(PREFIX)) return normalized
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
            val encrypted = cipher.doFinal(normalized.toByteArray(Charsets.UTF_8))
            val payload = ByteArray(cipher.iv.size + encrypted.size)
            cipher.iv.copyInto(payload, 0)
            encrypted.copyInto(payload, cipher.iv.size)
            PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
        } catch (e: Throwable) {
            throw IllegalStateException("No se pudo proteger la credencial con almacenamiento cifrado.", e)
        }
    }

    private val _decryptionErrorOccurred = MutableStateFlow(false)
    val decryptionErrorOccurred: StateFlow<Boolean> = _decryptionErrorOccurred

    fun clearDecryptionError() {
        _decryptionErrorOccurred.value = false
    }

    fun setDecryptionError(occurred: Boolean) {
        _decryptionErrorOccurred.value = occurred
    }

    /**
     * Decrypts an encrypted secret value.
     * Unencrypted non-blank strings are treated as invalid/corrupted and never passed through in plaintext.
     */
    fun decrypt(value: String?): String? {
        if (value.isNullOrBlank()) return value
        if (!value.startsWith(PREFIX)) {
            _decryptionErrorOccurred.value = true
            return null
        }
        return try {
            val payload = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
            require(payload.size > GCM_IV_LENGTH_BYTES)
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Throwable) {
            _decryptionErrorOccurred.value = true
            null
        }
    }
}
