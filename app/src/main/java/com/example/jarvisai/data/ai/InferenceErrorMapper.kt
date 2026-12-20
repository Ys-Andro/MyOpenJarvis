package com.example.jarvisai.data.ai

import com.example.jarvisai.data.api.provider.ProviderErrorClassifier

object InferenceErrorMapper {
    fun friendly(message: String?): String {
        val raw = ProviderErrorClassifier.sanitizeErrorMessage(message)
        val lower = raw.lowercase()
        return when {
            "402" in lower || "cuota agotada" in lower || "insufficient_quota" in lower || "insufficient balance" in lower ->
                "El proveedor alcanzó el límite de cuota o saldo disponible."
            "429" in lower || "quota" in lower || "rate limit" in lower || "límite de solicitudes" in lower ->
                "El proveedor alcanzó su límite temporal de solicitudes o cuota."
            "401" in lower || "clave inválida" in lower || "api key" in lower || "unauthorized" in lower ->
                "La clave API del proveedor no es válida o ha expirado."
            "403" in lower || "permisos insuficientes" in lower || "forbidden" in lower ->
                "La credencial del proveedor no tiene permisos suficientes para esta operación."
            "404" in lower || "modelo no disponible" in lower || ("model" in lower && "not found" in lower) ->
                "El modelo seleccionado no está disponible en ese proveedor."
            "408" in lower || "timeout" in lower || "timed out" in lower ->
                "El proveedor tardó demasiado en responder."
            "500" in lower || "502" in lower || "503" in lower || "overloaded" in lower ->
                "El servicio de IA está temporalmente no disponible."
            "unknownhost" in lower || "unable to resolve host" in lower || "network" in lower || "error de conexión" in lower ->
                "No se pudo conectar con el servicio de IA. Comprueba tu conexión."
            else -> raw.ifBlank { "No se pudo completar la generación." }
        }
    }
}
