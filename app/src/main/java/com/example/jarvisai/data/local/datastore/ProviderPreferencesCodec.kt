package com.example.jarvisai.data.local.datastore

import com.example.jarvisai.domain.model.ProviderAvailabilityState
import com.example.jarvisai.domain.model.ProviderModelCacheEntry
import com.example.jarvisai.domain.model.ProviderPersistedState
import com.example.jarvisai.domain.model.ValidationStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON codec for per-provider state, model cache metadata, base URL overrides,
 * and SHA-256 configuration fingerprints. Never stores raw API keys.
 */
internal object ProviderPreferencesCodec {

    fun parseStringMap(rawJson: String?): MutableMap<String, String> {
        if (rawJson.isNullOrBlank()) return mutableMapOf()
        return try {
            val obj = JSONObject(rawJson)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next().trim().lowercase()
                val value = obj.optString(key).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    result[key] = value
                }
            }
            result
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            val key = k.trim().lowercase()
            val value = v.trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                obj.put(key, value)
            }
        }
        return obj.toString()
    }

    fun parseDiscoveredLists(rawJson: String?): MutableMap<String, List<String>> {
        if (rawJson.isNullOrBlank()) return mutableMapOf()
        return try {
            val obj = JSONObject(rawJson)
            val result = mutableMapOf<String, List<String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val provId = keys.next().trim().lowercase()
                val arr = obj.optJSONArray(provId) ?: continue
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val m = arr.optString(i).trim()
                        if (m.isNotEmpty()) add(m)
                    }
                }.distinct()
                if (list.isNotEmpty()) {
                    result[provId] = list
                }
            }
            result
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    fun encodeDiscoveredLists(map: Map<String, List<String>>): String {
        val obj = JSONObject()
        map.forEach { (provId, list) ->
            val cleaned = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isNotEmpty()) {
                obj.put(provId.trim().lowercase(), JSONArray(cleaned))
            }
        }
        return obj.toString()
    }

    fun parseModelCaches(rawJson: String?): MutableMap<String, ProviderModelCacheEntry> {
        if (rawJson.isNullOrBlank()) return mutableMapOf()
        return try {
            val obj = JSONObject(rawJson)
            val result = mutableMapOf<String, ProviderModelCacheEntry>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val provId = keys.next().trim().lowercase()
                val entryObj = obj.optJSONObject(provId) ?: continue
                val arr = entryObj.optJSONArray("models")
                val models = if (arr == null) {
                    emptyList()
                } else {
                    buildList {
                        for (i in 0 until arr.length()) {
                            val m = arr.optString(i).trim()
                            if (m.isNotEmpty()) add(m)
                        }
                    }.distinct()
                }
                val fingerprint = entryObj.optString("configFingerprint").trim().ifBlank { null }
                result[provId] = ProviderModelCacheEntry(
                    providerId = provId,
                    models = models,
                    configFingerprint = fingerprint,
                    updatedAtMillis = entryObj.optLong("updatedAtMillis", 0L),
                    expiresAtMillis = entryObj.optLong("expiresAtMillis", 0L),
                    isInvalidated = entryObj.optBoolean("isInvalidated", false)
                )
            }
            result
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    fun encodeModelCaches(map: Map<String, ProviderModelCacheEntry>): String {
        val root = JSONObject()
        map.forEach { (provId, entry) ->
            val obj = JSONObject().apply {
                put("models", JSONArray(entry.models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()))
                if (!entry.configFingerprint.isNullOrBlank()) {
                    put("configFingerprint", entry.configFingerprint)
                }
                put("updatedAtMillis", entry.updatedAtMillis)
                put("expiresAtMillis", entry.expiresAtMillis)
                put("isInvalidated", entry.isInvalidated)
            }
            root.put(provId.trim().lowercase(), obj)
        }
        return root.toString()
    }

    fun parseProviderStates(rawJson: String?): MutableMap<String, ProviderPersistedState> {
        if (rawJson.isNullOrBlank()) return mutableMapOf()
        return try {
            val root = JSONObject(rawJson)
            val result = mutableMapOf<String, ProviderPersistedState>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val provId = keys.next().trim().lowercase()
                val obj = root.optJSONObject(provId) ?: continue
                val statusName = obj.optString("validationStatus").trim().ifBlank { null }
                val validationStatus = statusName?.let {
                    runCatching { ValidationStatus.valueOf(it) }.getOrNull()
                }
                val availName = obj.optString("availabilityState").trim().ifBlank { null }
                val availabilityState = availName?.let {
                    runCatching { ProviderAvailabilityState.valueOf(it) }.getOrNull()
                } ?: ProviderAvailabilityState.UNKNOWN
                val httpCode = if (obj.has("lastValidationHttpCode") && !obj.isNull("lastValidationHttpCode")) {
                    obj.optInt("lastValidationHttpCode")
                } else {
                    null
                }
                val validatedAt = if (obj.has("lastValidatedAtMillis") && !obj.isNull("lastValidatedAtMillis")) {
                    obj.optLong("lastValidatedAtMillis")
                } else {
                    null
                }
                result[provId] = ProviderPersistedState(
                    providerId = provId,
                    validationStatus = validationStatus,
                    lastValidatedAtMillis = validatedAt,
                    lastValidationMessage = obj.optString("lastValidationMessage").trim().ifBlank { null },
                    lastValidationHttpCode = httpCode,
                    lastValidatedFingerprint = obj.optString("lastValidatedFingerprint").trim().ifBlank { null },
                    selectedModelId = obj.optString("selectedModelId").trim().ifBlank { null },
                    lastErrorMessage = obj.optString("lastErrorMessage").trim().ifBlank { null },
                    availabilityState = availabilityState,
                    requiresKeyReentry = obj.optBoolean("requiresKeyReentry", false),
                    decryptionErrorMessage = obj.optString("decryptionErrorMessage").trim().ifBlank { null },
                    baseUrlOverride = obj.optString("baseUrlOverride").trim().ifBlank { null }
                )
            }
            result
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    fun encodeProviderStates(map: Map<String, ProviderPersistedState>): String {
        val root = JSONObject()
        map.forEach { (provId, state) ->
            val obj = JSONObject().apply {
                state.validationStatus?.let { put("validationStatus", it.name) }
                state.lastValidatedAtMillis?.let { put("lastValidatedAtMillis", it) }
                state.lastValidationMessage?.let { put("lastValidationMessage", it) }
                state.lastValidationHttpCode?.let { put("lastValidationHttpCode", it) }
                state.lastValidatedFingerprint?.let { put("lastValidatedFingerprint", it) }
                state.selectedModelId?.let { put("selectedModelId", it) }
                state.lastErrorMessage?.let { put("lastErrorMessage", it) }
                put("availabilityState", state.availabilityState.name)
                put("requiresKeyReentry", state.requiresKeyReentry)
                state.decryptionErrorMessage?.let { put("decryptionErrorMessage", it) }
                state.baseUrlOverride?.let { put("baseUrlOverride", it) }
            }
            root.put(provId.trim().lowercase(), obj)
        }
        return root.toString()
    }
}
