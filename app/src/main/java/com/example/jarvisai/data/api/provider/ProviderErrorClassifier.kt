package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object ProviderErrorClassifier {

    private val secretPatterns = listOf(
        Regex("(?i)(Bearer\\s+)[A-Za-z0-9._\\-+/=]{6,}"),
        Regex("(?i)(x-goog-api-key\\s*[:=]\\s*)[^\\s,;]+"),
        Regex("(?i)(x-api-key\\s*[:=]\\s*)[^\\s,;]+"),
        Regex("([?&]key=)[^&\\s]+"),
        Regex("AIza[0-9A-Za-z_\\-]{12,}"),
        Regex("sk-(?:proj-|ant-|or-v1-)?[0-9A-Za-z_\\-]{12,}"),
        Regex("nvapi-[0-9A-Za-z_\\-]{12,}"),
        Regex("gsk_[0-9A-Za-z_\\-]{12,}")
    )

    fun sanitizeErrorMessage(rawMessage: String?, apiKey: String? = null): String {
        var result = rawMessage.orEmpty()
        val key = apiKey?.trim().orEmpty()
        if (key.length >= 4) {
            result = result.replace(key, "[CREDENCIAL_OCULTA]")
        }
        for (pattern in secretPatterns) {
            result = pattern.replace(result) { match ->
                if (match.groupValues.size > 1 && match.groupValues[1].isNotEmpty()) {
                    "${match.groupValues[1]}[CREDENCIAL_OCULTA]"
                } else {
                    "[CREDENCIAL_OCULTA]"
                }
            }
        }
        return result.trim()
    }

    internal data class ParsedProviderError(
        val message: String = "",
        val type: String = "",
        val code: String = "",
        val status: String = "",
        val reason: String = ""
    )

    internal fun parseProviderError(errorBody: String): ParsedProviderError {
        val trimmed = errorBody.trim()
        if (!trimmed.startsWith("{")) {
            return ParsedProviderError(message = trimmed.take(300))
        }
        return try {
            val json = JSONObject(trimmed)
            val errorObj = json.optJSONObject("error")
            val message = errorObj?.optString("message").orEmpty()
                .ifBlank { json.optString("message").orEmpty() }
                .ifBlank { json.optString("detail").orEmpty() }
            val type = errorObj?.optString("type").orEmpty()
                .ifBlank { json.optString("type").orEmpty() }
            val code = errorObj?.optString("code").orEmpty()
                .ifBlank { json.optString("code").orEmpty() }
            val status = errorObj?.optString("status").orEmpty()
            var reason = ""
            val details = errorObj?.optJSONArray("details")
            if (details != null) {
                for (i in 0 until details.length()) {
                    val item = details.optJSONObject(i) ?: continue
                    val r = item.optString("reason")
                    if (r.isNotBlank()) {
                        reason = r
                        break
                    }
                }
            }
            ParsedProviderError(
                message = message,
                type = type,
                code = code,
                status = status,
                reason = reason
            )
        } catch (_: Exception) {
            ParsedProviderError(message = trimmed.take(300))
        }
    }

    fun isRetryableHttpCode(httpCode: Int): Boolean {
        return httpCode == 408 || httpCode == 429 ||
            httpCode == 500 || httpCode == 502 || httpCode == 503 || httpCode == 504 || httpCode == 529
    }

    fun isRetryableException(throwable: Throwable): Boolean {
        return when (throwable) {
            is SocketTimeoutException -> true
            is MalformedURLException, is SSLException -> false
            is IOException -> true
            else -> false
        }
    }

    fun classifyHttpError(
        provider: ModelProvider,
        httpCode: Int,
        errorBody: String,
        apiKey: String? = null,
        testedModelId: String? = null,
        retryAfterMillis: Long? = null
    ): ProviderValidationResult {
        val parsed = parseProviderError(errorBody)
        val combined = listOf(parsed.message, parsed.type, parsed.code, parsed.status, parsed.reason, errorBody)
            .joinToString(" ")
            .lowercase()

        val safeDetail = sanitizeErrorMessage(parsed.message, apiKey)
            .takeIf { it.isNotBlank() && !it.startsWith("<") }

        // 1. Quota / Billing Exhausted
        val isQuotaError = httpCode == 402 ||
            parsed.code.equals("insufficient_quota", ignoreCase = true) ||
            parsed.type.equals("insufficient_quota", ignoreCase = true) ||
            listOf(
                "insufficient_quota",
                "exceeded your current quota",
                "credit balance is too low",
                "insufficient balance",
                "out of credits",
                "payment required",
                "billing_hard_limit",
                "billing limit",
                "spending cap",
                "quota_exceeded",
                "quota exceeded"
            ).any { it in combined } ||
            ("resource_exhausted" in combined && "quota" in combined)

        if (isQuotaError) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.QUOTA_EXCEEDED,
                message = safeDetail ?: "Tu cuenta en ${provider.displayName} agotó su cuota o saldo disponible (HTTP $httpCode).",
                httpCode = httpCode,
                testedModelId = testedModelId
            )
        }

        // 2. Invalid Key / Authentication failure
        val isInvalidKey = httpCode == 401 ||
            parsed.reason.equals("API_KEY_INVALID", ignoreCase = true) ||
            parsed.reason.equals("API_KEY_EXPIRED", ignoreCase = true) ||
            parsed.type.equals("authentication_error", ignoreCase = true) ||
            parsed.code.equals("invalid_api_key", ignoreCase = true) ||
            listOf(
                "api_key_invalid",
                "api key not valid",
                "api key expired",
                "invalid api key",
                "invalid_api_key",
                "incorrect api key",
                "invalid x-api-key",
                "invalid authentication credentials",
                "authentication_error",
                "invalid bearer",
                "invalid token",
                "unauthorized"
            ).any { it in combined }

        if (isInvalidKey) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.INVALID_KEY,
                message = safeDetail ?: "La clave API de ${provider.displayName} es inválida o ha expirado (HTTP $httpCode).",
                httpCode = httpCode,
                testedModelId = testedModelId
            )
        }

        // 3. Insufficient Permissions
        val isPermissionError = httpCode == 403 ||
            parsed.type.equals("permission_error", ignoreCase = true) ||
            parsed.status.equals("PERMISSION_DENIED", ignoreCase = true) ||
            listOf(
                "permission_denied",
                "permission denied",
                "insufficient permissions",
                "does not have access",
                "not authorized",
                "access denied",
                "forbidden",
                "account is not active",
                "organization does not have access"
            ).any { it in combined }

        if (isPermissionError) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.INSUFFICIENT_PERMISSIONS,
                message = safeDetail ?: "La clave no tiene permisos suficientes en ${provider.displayName} (HTTP $httpCode).",
                httpCode = httpCode,
                testedModelId = testedModelId
            )
        }

        // 4. Rate Limited (RPM/TPM throttling, distinct from billing quota)
        val isRateLimit = httpCode == 429 ||
            parsed.type.equals("rate_limit_error", ignoreCase = true) ||
            listOf("rate_limit", "rate limit", "too many requests", "requests per minute", "tokens per minute").any { it in combined }

        if (isRateLimit) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.RATE_LIMITED,
                message = safeDetail ?: "Límite temporal de solicitudes alcanzado en ${provider.displayName} (HTTP $httpCode).",
                httpCode = httpCode,
                testedModelId = testedModelId,
                isRetryable = true,
                retryAfterMillis = retryAfterMillis
            )
        }

        // 5. Payload too large (permanent)
        if (httpCode == 413 || "payload too large" in combined || "request_too_large" in combined) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.UNKNOWN_ERROR,
                message = safeDetail ?: "La solicitud o imagen supera el tamaño máximo permitido por ${provider.displayName} (HTTP 413).",
                httpCode = httpCode,
                testedModelId = testedModelId,
                isRetryable = false
            )
        }

        // 6. Model Unavailable (permanent: 404 or 400 decommissioned/invalid model)
        val mentionsModel = listOf(
            "model_not_found",
            "model_decommissioned",
            "not_found_error",
            "unknown model",
            "does not exist",
            "model not found",
            "is not found for api version",
            "not supported for generatecontent",
            "deprecated",
            "decommissioned",
            "invalid model"
        ).any { it in combined } || (httpCode == 404 && ("model" in combined || testedModelId != null))

        if (mentionsModel) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.MODEL_UNAVAILABLE,
                message = safeDetail ?: "El modelo solicitado no está disponible en ${provider.displayName} (HTTP $httpCode).",
                httpCode = httpCode,
                testedModelId = testedModelId,
                isRetryable = false
            )
        }

        // 7. Bad Request (400 - permanent)
        if (httpCode == 400) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.UNKNOWN_ERROR,
                message = safeDetail ?: "Solicitud inválida enviada a ${provider.displayName} (HTTP 400).",
                httpCode = httpCode,
                testedModelId = testedModelId,
                isRetryable = false
            )
        }

        // 8. Endpoint not found (generic 404 - permanent) or temporary 408 / 500 / 502 / 503 / 504 / 529
        if (httpCode == 404) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.CONNECTION_ERROR,
                message = safeDetail ?: "No se encontró el endpoint del proveedor (HTTP 404). Revisa la URL base.",
                httpCode = httpCode,
                testedModelId = testedModelId,
                isRetryable = false
            )
        }

        if (httpCode == 408 || httpCode in 500..599) {
            val defaultMsg = when (httpCode) {
                408 -> "Tiempo de espera agotado en ${provider.displayName} (HTTP 408)."
                502 -> "Puerta de enlace inválida en ${provider.displayName} (HTTP 502)."
                503, 529 -> "Servicio temporalmente saturado o no disponible en ${provider.displayName} (HTTP $httpCode)."
                504 -> "Tiempo de espera agotado en la puerta de enlace de ${provider.displayName} (HTTP 504)."
                else -> "Error interno o indisponibilidad temporal en ${provider.displayName} (HTTP $httpCode)."
            }
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.CONNECTION_ERROR,
                message = safeDetail ?: defaultMsg,
                httpCode = httpCode,
                testedModelId = testedModelId,
                isRetryable = isRetryableHttpCode(httpCode),
                retryAfterMillis = retryAfterMillis
            )
        }

        // 9. Fallback Unknown Error (permanent)
        return ProviderValidationResult(
            provider = provider,
            status = ValidationStatus.UNKNOWN_ERROR,
            message = safeDetail ?: "Respuesta inesperada de ${provider.displayName} (HTTP $httpCode).",
            httpCode = httpCode,
            testedModelId = testedModelId,
            isRetryable = false
        )
    }

    fun classifyException(
        provider: ModelProvider,
        throwable: Throwable,
        apiKey: String? = null,
        testedModelId: String? = null
    ): ProviderValidationResult {
        val safeMsg = sanitizeErrorMessage(throwable.message, apiKey)
        val status = when (throwable) {
            is UnknownHostException,
            is ConnectException,
            is SocketTimeoutException,
            is MalformedURLException,
            is SSLException,
            is IOException,
            is IllegalArgumentException -> ValidationStatus.CONNECTION_ERROR
            else -> ValidationStatus.UNKNOWN_ERROR
        }
        val message = when (throwable) {
            is UnknownHostException -> "No se pudo resolver el servidor de ${provider.displayName}. Comprueba tu conexión."
            is SocketTimeoutException -> "Tiempo de espera agotado al conectar con ${provider.displayName}."
            is ConnectException -> "No se pudo establecer conexión con ${provider.displayName}."
            is SSLException -> "Error de certificado SSL/TLS al conectar con ${provider.displayName}."
            is MalformedURLException -> "La URL del servidor de ${provider.displayName} no es válida."
            else -> safeMsg.ifBlank { "Error al comunicarse con ${provider.displayName}." }
        }
        return ProviderValidationResult(
            provider = provider,
            status = status,
            message = message,
            testedModelId = testedModelId,
            isRetryable = isRetryableException(throwable)
        )
    }
}
