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

    /**
     * Identifies a stored non-blank value that uses an older pre-encryption format
     * (does not carry any `enc:` envelope). Never treat as valid plaintext without migration.
     */
    fun isLegacyUnencryptedFormat(value: String?): Boolean {
        return !value.isNullOrBlank() && !value.trim().startsWith("enc:")
    }

    /**
     * Identifies an unknown/future encrypted envelope version (e.g., `enc:v0:` or `enc:v2:`).
     */
    fun isUnsupportedEncryptedVersion(value: String?): Boolean {
        val trimmed = value?.trim().orEmpty()
        return trimmed.startsWith("enc:") && !trimmed.startsWith(PREFIX)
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

    fun encryptOrNull(value: String): String? {
        return try {
            val encrypted = encrypt(value)
            encrypted.ifBlank { null }
        } catch (_: Throwable) {
            null
        }
    }

    sealed interface SecretDecryptResult {
        data object Empty : SecretDecryptResult
        data class Success(val plaintext: String) : SecretDecryptResult
        data class CorruptedCiphertext(val reason: String) : SecretDecryptResult
        data class UnsupportedFormat(val reason: String) : SecretDecryptResult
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
     * Decrypts a stored credential and reports an explicit outcome without leaking secret contents.
     * Unencrypted plaintext or unknown envelope versions are never returned as valid credentials.
     */
    fun decryptWithResult(value: String?): SecretDecryptResult {
        if (value.isNullOrBlank()) return SecretDecryptResult.Empty
        if (!value.startsWith(PREFIX)) {
            _decryptionErrorOccurred.value = true
            return if (isUnsupportedEncryptedVersion(value)) {
                SecretDecryptResult.UnsupportedFormat("Versión de cifrado no compatible.")
            } else {
                SecretDecryptResult.UnsupportedFormat("Formato antiguo o no cifrado no recuperable automáticamente.")
            }
        }
        return try {
            val payload = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
            if (payload.size <= GCM_IV_LENGTH_BYTES) {
                _decryptionErrorOccurred.value = true
                return SecretDecryptResult.CorruptedCiphertext("Carga cifrada incompleta.")
            }
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            if (plaintext.isBlank()) {
                SecretDecryptResult.Empty
            } else {
                SecretDecryptResult.Success(plaintext)
            }
        } catch (_: Throwable) {
            _decryptionErrorOccurred.value = true
            SecretDecryptResult.CorruptedCiphertext("No se pudo descifrar con la clave del sistema.")
        }
    }

    /**
     * Decrypts an encrypted secret value.
     * Unencrypted non-blank strings are treated as invalid/corrupted and never passed through in plaintext.
     */
    fun decrypt(value: String?): String? {
        return when (val res = decryptWithResult(value)) {
            is SecretDecryptResult.Empty -> value
            is SecretDecryptResult.Success -> res.plaintext
            is SecretDecryptResult.CorruptedCiphertext,
            is SecretDecryptResult.UnsupportedFormat -> null
        }
    }
}
