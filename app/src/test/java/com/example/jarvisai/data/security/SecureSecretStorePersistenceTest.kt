package com.example.jarvisai.data.security

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.jarvisai.data.local.datastore.AppPreferences
import com.example.jarvisai.data.local.datastore.jarvisDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecureSecretStorePersistenceTest {

    @Before
    fun setUp() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        SecureSecretStore.keyProvider = { key }
        SecureSecretStore.clearDecryptionError()
    }

    @After
    fun tearDown() {
        SecureSecretStore.resetKeyProviderForTesting()
        SecureSecretStore.clearDecryptionError()
    }

    @Test
    fun encryptDecryptRoundtrip_producesUniqueCiphertextsAndRejectsPlaintext() {
        val secret = "nvapi-unit-test-credential-abcdef"
        val enc1 = SecureSecretStore.encrypt(secret)
        val enc2 = SecureSecretStore.encrypt(secret)

        assertTrue(enc1.startsWith("enc:v1:"))
        assertTrue(enc2.startsWith("enc:v1:"))
        assertNotEquals("Randomized IV must produce distinct ciphertexts", enc1, enc2)
        assertFalse(enc1.contains(secret))

        assertEquals(secret, SecureSecretStore.decrypt(enc1))
        assertEquals(secret, SecureSecretStore.decrypt(enc2))

        // Unencrypted plaintext must be rejected
        assertNull(SecureSecretStore.decrypt("plain-unencrypted-key"))
        assertTrue(SecureSecretStore.decryptionErrorOccurred.value)
    }

    @Test
    fun appPreferences_persistsEncryptedKeys_allowsModifyAndDelete_andFlagsCorruption() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(context)

        val secretOpenAi = "sk-test-persist-openai-99999"
        val secretNvidia = "nvapi-test-persist-nvidia-88888"

        // Save keys
        prefs.updateProviderApiKey("openai", secretOpenAi)
        prefs.updateProviderApiKey("nvidia", secretNvidia)

        // Verify raw DataStore never stores plaintext
        val rawPrefs = context.jarvisDataStore.data.first()
        val rawOpenAi = rawPrefs[stringPreferencesKey("openai_api_key")].orEmpty()
        val rawNvidia = rawPrefs[stringPreferencesKey("nvidia_api_key")].orEmpty()
        assertTrue(rawOpenAi.startsWith("enc:v1:"))
        assertTrue(rawNvidia.startsWith("enc:v1:"))
        assertFalse(rawOpenAi.contains(secretOpenAi))
        assertFalse(rawNvidia.contains(secretNvidia))

        // Verify decrypted retrieval
        assertEquals(secretOpenAi, prefs.getProviderApiKey("openai").first())
        assertEquals(secretNvidia, prefs.getProviderApiKey("nvidia").first())
        assertFalse(prefs.keyDecryptionError.first())

        // Modify OpenAI key
        val updatedOpenAi = "sk-test-modified-openai-11111"
        prefs.updateProviderApiKey("openai", updatedOpenAi)
        assertEquals(updatedOpenAi, prefs.getProviderApiKey("openai").first())

        // Delete NVIDIA key
        prefs.updateProviderApiKey("nvidia", "")
        assertNull(prefs.getProviderApiKey("nvidia").first())

        // Simulate corrupted/tampered DataStore value -> decryption error flagged and null returned
        context.jarvisDataStore.edit { editable ->
            editable[stringPreferencesKey("groq_api_key")] = "enc:v1:corrupted-payload"
        }
        assertNull(prefs.getProviderApiKey("groq").first())
        assertTrue(prefs.keyDecryptionError.first())

        // Recovery by replacing or deleting corrupted entry
        prefs.updateProviderApiKey("groq", "gsk_recovered_key_12345")
        assertEquals("gsk_recovered_key_12345", prefs.getProviderApiKey("groq").first())
        assertFalse(prefs.keyDecryptionError.first())
    }
}
