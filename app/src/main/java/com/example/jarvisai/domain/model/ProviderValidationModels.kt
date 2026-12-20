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
    CONFIGURED_UNVERIFIED,
    VALIDATING,
    CONNECTED,
    ERROR
}

/**
 * Estado consolidado por proveedor para distinguir si está configurado localmente
 * y si la conexión real fue verificada con éxito.
 */
data class ProviderConnectionState(
    val provider: ModelProvider,
    val isConfigured: Boolean = false,
    val isValidating: Boolean = false,
    val lastValidation: ProviderValidationResult? = null,
    val availableModels: List<String> = emptyList(),
    val lastValidatedFingerprint: String? = null
) {
    val isConnected: Boolean
        get() = isConfigured && lastValidation?.isValid == true

    val stage: ProviderConfigStage
        get() = when {
            isValidating -> ProviderConfigStage.VALIDATING
            lastValidation != null && !lastValidation.isValid -> ProviderConfigStage.ERROR
            isConfigured && lastValidation?.isValid == true -> ProviderConfigStage.CONNECTED
            !isConfigured && lastValidation?.isValid == true -> ProviderConfigStage.CONNECTED
            isConfigured -> ProviderConfigStage.CONFIGURED_UNVERIFIED
            else -> ProviderConfigStage.NOT_CONFIGURED
        }

    companion object {
        fun fingerprint(apiKey: String, customEndpoint: String? = null): String {
            val material = "${apiKey.trim()}|${customEndpoint.orEmpty().trim().trimEnd('/')}"
            val digest = MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
