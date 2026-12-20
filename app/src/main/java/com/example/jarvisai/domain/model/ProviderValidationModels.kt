package com.example.jarvisai.domain.model

import java.security.MessageDigest

/**
 * Estados detallados de verificación real de conexión y credenciales por proveedor.
 */
enum class ValidationStatus(
    val displayLabel: String,
    val isSuccess: Boolean
) {
    VALID("Conexión correcta", true),
    INVALID_KEY("Clave inválida", false),
    INSUFFICIENT_PERMISSIONS("Permisos insuficientes", false),
    QUOTA_EXCEEDED("Cuota agotada", false),
    RATE_LIMITED("Límite de solicitudes", false),
    MODEL_UNAVAILABLE("Modelo no disponible", false),
    CONNECTION_ERROR("Error de conexión", false),
    UNKNOWN_ERROR("Error desconocido", false)
}

/**
 * Resultado de una verificación HTTP real frente al proveedor correspondiente.
 */
data class ProviderValidationResult(
    val provider: ModelProvider,
    val status: ValidationStatus,
    val message: String,
    val httpCode: Int? = null,
    val availableModels: List<String> = emptyList(),
    val testedModelId: String? = null,
    val validatedAtMillis: Long = System.currentTimeMillis(),
    val isRetryable: Boolean = false,
    val retryAfterMillis: Long? = null
) {
    val isValid: Boolean get() = status.isSuccess
}

enum class ProviderConfigStage {
    NOT_CONFIGURED,
    REQUIRES_REENTRY,
    CONFIGURED_UNVERIFIED,
    VALIDATING,
    CONNECTED,
    ERROR
}

enum class ProviderAvailabilityState(val displayLabel: String) {
    UNKNOWN("Sin verificar"),
    AVAILABLE("Disponible"),
    DEGRADED("Degradado"),
    UNAVAILABLE("No disponible"),
    REQUIRES_REENTRY("Requiere nueva clave"),
    DISCONNECTED("Sin configurar")
}

enum class ModelCacheStatus(val displayLabel: String) {
    EMPTY("Sin caché"),
    FRESH("Verificado"),
    STALE("Caché obsoleta"),
    INVALIDATED("Invalidado")
}

/**
 * Cached list of models discovered for a specific provider, bound strictly
 * to the cryptographic configuration fingerprint that produced it.
 */
data class ProviderModelCacheEntry(
    val providerId: String,
    val models: List<String> = emptyList(),
    val configFingerprint: String? = null,
    val updatedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val isInvalidated: Boolean = false
) {
    companion object {
        const val DEFAULT_TTL_MS: Long = 6L * 60L * 60L * 1000L // 6 hours
        const val AUTO_REFRESH_MIN_INTERVAL_MS: Long = 5L * 60L * 1000L // 5 minutes
    }

    fun matchesConfig(currentFingerprint: String?): Boolean {
        return !isInvalidated &&
            !currentFingerprint.isNullOrBlank() &&
            !configFingerprint.isNullOrBlank() &&
            configFingerprint == currentFingerprint
    }

    fun isExpired(nowMillis: Long): Boolean {
        return updatedAtMillis <= 0L || expiresAtMillis <= 0L || nowMillis >= expiresAtMillis
    }

    fun cacheStatus(currentFingerprint: String?, nowMillis: Long): ModelCacheStatus = when {
        isInvalidated -> ModelCacheStatus.INVALIDATED
        models.isEmpty() -> ModelCacheStatus.EMPTY
        !matchesConfig(currentFingerprint) -> ModelCacheStatus.INVALIDATED
        isExpired(nowMillis) -> ModelCacheStatus.STALE
        else -> ModelCacheStatus.FRESH
    }

    /**
     * Returns models ONLY when they belong to the active configuration fingerprint.
     * Never returns models from a previous credential, endpoint, or invalidated entry.
     */
    fun verifiedModelsFor(currentFingerprint: String?): List<String> {
        return if (matchesConfig(currentFingerprint)) models else emptyList()
    }
}

/**
 * Durable per-provider metadata persisted across app restarts.
 * Never contains plaintext API keys; references configuration strictly via SHA-256 fingerprint.
 */
data class ProviderPersistedState(
    val providerId: String,
    val validationStatus: ValidationStatus? = null,
    val lastValidatedAtMillis: Long? = null,
    val lastValidationMessage: String? = null,
    val lastValidationHttpCode: Int? = null,
    val lastValidatedFingerprint: String? = null,
    val selectedModelId: String? = null,
    val lastErrorMessage: String? = null,
    val availabilityState: ProviderAvailabilityState = ProviderAvailabilityState.UNKNOWN,
    val requiresKeyReentry: Boolean = false,
    val decryptionErrorMessage: String? = null,
    val baseUrlOverride: String? = null
)

/**
 * Estado consolidado por proveedor para distinguir si está configurado localmente,
 * si requiere reingresar una credencial corrupta, si su caché expiró y si la conexión real fue verificada.
 */
data class ProviderConnectionState(
    val provider: ModelProvider,
    val isConfigured: Boolean = false,
    val isValidating: Boolean = false,
    val lastValidation: ProviderValidationResult? = null,
    val availableModels: List<String> = emptyList(),
    val lastValidatedFingerprint: String? = null,
    val lastValidatedAtMillis: Long? = null,
    val selectedModelId: String? = null,
    val lastErrorMessage: String? = null,
    val availabilityState: ProviderAvailabilityState = ProviderAvailabilityState.UNKNOWN,
    val requiresKeyReentry: Boolean = false,
    val decryptionErrorMessage: String? = null,
    val cacheStatus: ModelCacheStatus = ModelCacheStatus.EMPTY,
    val cacheUpdatedAtMillis: Long? = null,
    val cacheExpiresAtMillis: Long? = null,
    val cachedModels: List<String> = emptyList(),
    val baseUrlOverride: String? = null
) {
    val isConnected: Boolean
        get() = !requiresKeyReentry && isConfigured && lastValidation?.isValid == true

    val isCacheStale: Boolean
        get() = cacheStatus == ModelCacheStatus.STALE || cacheStatus == ModelCacheStatus.INVALIDATED

    val stage: ProviderConfigStage
        get() = when {
            isValidating -> ProviderConfigStage.VALIDATING
            requiresKeyReentry -> ProviderConfigStage.REQUIRES_REENTRY
            lastValidation != null && !lastValidation.isValid -> ProviderConfigStage.ERROR
            isConfigured && lastValidation?.isValid == true -> ProviderConfigStage.CONNECTED
            !isConfigured && lastValidation?.isValid == true -> ProviderConfigStage.CONNECTED
            isConfigured -> ProviderConfigStage.CONFIGURED_UNVERIFIED
            else -> ProviderConfigStage.NOT_CONFIGURED
        }

    companion object {
        private const val FINGERPRINT_VERSION = "sha256:v1:"

        /**
         * Computes a non-reversible SHA-256 fingerprint for a provider configuration.
         * Never logs or exposes the raw API key.
         */
        fun fingerprintFor(
            providerId: String,
            apiKey: String,
            baseUrl: String? = null,
            accountTag: String? = null
        ): String {
            val normalizedProvider = providerId.trim().lowercase()
            val normalizedKey = apiKey.trim()
            val normalizedUrl = baseUrl.orEmpty().trim().trimEnd('/').lowercase()
            val normalizedAccount = accountTag.orEmpty().trim().lowercase()
            val material = "jarvis:cfg:v1|$normalizedProvider|$normalizedKey|$normalizedUrl|$normalizedAccount"
            val digest = MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
            return FINGERPRINT_VERSION + digest.joinToString("") { "%02x".format(it) }
        }

        fun fingerprint(apiKey: String, customEndpoint: String? = null): String {
            return fingerprintFor(
                providerId = "generic",
                apiKey = apiKey,
                baseUrl = customEndpoint
            )
        }
    }
}

/**
 * Summary returned by atomic legacy credential and cache migration.
 * Contains provider IDs only — never API keys or secret material.
 */
data class CredentialMigrationReport(
    val migratedProviders: List<String> = emptyList(),
    val failedProviders: Map<String, String> = emptyMap(),
    val migratedLegacyCacheProviders: List<String> = emptyList(),
    val schemaVersionAfter: Int = 2
) {
    val hasFailures: Boolean get() = failedProviders.isNotEmpty()
    val didMigrateAnything: Boolean
        get() = migratedProviders.isNotEmpty() || migratedLegacyCacheProviders.isNotEmpty()
}
