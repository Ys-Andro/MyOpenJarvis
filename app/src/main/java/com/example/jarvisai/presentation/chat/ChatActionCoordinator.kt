package com.example.jarvisai.presentation.chat

import com.example.jarvisai.data.action.ActionExecutionResult
import com.example.jarvisai.data.action.ActionRequest
import com.example.jarvisai.data.action.ActionValidator
import com.example.jarvisai.data.action.PermissionPolicy
import com.example.jarvisai.data.action.SemanticIntentInterpreter
import org.json.JSONObject

/**
 * Coordinates intent routing (agent vs direct stream), action payload detection,
 * and user confirmation result formatting for ChatViewModel.
 */
internal object ChatActionCoordinator {

    private val ACTION_TAG_REGEX = "\\[JARVIS_ACTION:\\s*(\\{[\\s\\S]*?\\})\\]".toRegex()
    private val ACTION_CODE_REGEX = "```(?:json)?\\s*(\\{[\\s\\S]*?\"action\"[\\s\\S]*?\\})\\s*```".toRegex()

    private val COMPLEX_PLANNING_SIGNALS = listOf(
        "planifica", "crea un plan", "organiza paso a paso", "secuencia", "varias acciones",
        "primero haz", "luego haz", "y despues", "y luego", "despues de eso",
        "investiga y luego", "compara y luego", "automatiza varios pasos",
        "paso 1", "paso a paso", "repite la accion y luego"
    )

    private val MULTI_STEP_FOLLOW_UPS = listOf(
        "ahora haz lo mismo y ademas", "haz lo anterior y luego", "ejecuta ambos pasos"
    )

    fun shouldUseAgent(prompt: String): Boolean {
        val norm = SemanticIntentInterpreter.normalize(prompt)
        if (norm.length < 5) return false
        return COMPLEX_PLANNING_SIGNALS.any { norm.contains(it) } ||
            MULTI_STEP_FOLLOW_UPS.any { norm.contains(it) }
    }

    fun detectActionRequiringConfirmation(text: String): Pair<ActionRequest, String>? {
        val match = ACTION_TAG_REGEX.find(text) ?: ACTION_CODE_REGEX.find(text) ?: return null
        val jsonPayload = match.groupValues[1]
        return try {
            val json = JSONObject(jsonPayload)
            val actionName = json.optString("action")
            val params = mutableMapOf<String, Any>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key != "action") {
                    params[key] = json.get(key)
                }
            }
            val valResult = ActionValidator().validate(actionName, params)
            if (valResult.isSuccess) {
                val req = valResult.getOrThrow()
                val policyResult = PermissionPolicy().evaluate(req)
                if (policyResult is ActionExecutionResult.RequiresConfirmation) {
                    req to jsonPayload
                } else {
                    null
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun formatExecutionResult(action: String, result: ActionExecutionResult): String = when (result) {
        is ActionExecutionResult.Success -> "✓ Acción $action ejecutada: ${result.message}"
        is ActionExecutionResult.Error -> "⚠️ Error al ejecutar $action: ${result.reason}"
        is ActionExecutionResult.Denied -> "🚫 Acción denegada: ${result.reason}"
        is ActionExecutionResult.RequiresConfirmation -> "🔒 Requiere confirmación: ${result.prompt}"
    }
}
