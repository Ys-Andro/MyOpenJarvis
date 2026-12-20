package com.example.jarvisai.data.ai

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.CostGuardDecision
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelCostTier

/**
 * Hard zero-cost enforcement gate evaluated INSIDE the routing and inference layers
 * before any HTTP request is ever constructed or dispatched.
 *
 * When [freeFirstEnabled] is true:
 * - ONLY [ModelCostTier.FREE] models that are not deprecated/unavailable may execute.
 * - [ModelCostTier.PAID], [ModelCostTier.UNKNOWN], and [ModelCostTier.UNAVAILABLE] are strictly blocked.
 */
object CostGuard {

    fun evaluate(
        model: CloudAiModel,
        freeFirstEnabled: Boolean
    ): CostGuardDecision {
        if (model.availabilityStatus == ModelAvailabilityStatus.DEPRECATED ||
            model.costTier == ModelCostTier.UNAVAILABLE
        ) {
            return CostGuardDecision.Blocked(
                model = model,
                reason = "El modelo '${model.name}' está retirado o no disponible."
            )
        }

        if (!freeFirstEnabled) {
            return CostGuardDecision.Allowed(model)
        }

        return when (model.costTier) {
            ModelCostTier.FREE -> CostGuardDecision.Allowed(model)
            ModelCostTier.PAID -> CostGuardDecision.Blocked(
                model = model,
                reason = "FREE-FIRST activo: '${model.name}' (${model.provider.displayName}) es DE PAGO y fue bloqueado antes de enviar la solicitud."
            )
            ModelCostTier.UNKNOWN -> CostGuardDecision.Blocked(
                model = model,
                reason = "FREE-FIRST activo: '${model.name}' (${model.provider.displayName}) tiene costo NO VERIFICADO y fue bloqueado por seguridad."
            )
            ModelCostTier.UNAVAILABLE -> CostGuardDecision.Blocked(
                model = model,
                reason = "FREE-FIRST activo: '${model.name}' no está disponible."
            )
        }
    }

    fun isAllowed(model: CloudAiModel, freeFirstEnabled: Boolean): Boolean {
        return evaluate(model, freeFirstEnabled) is CostGuardDecision.Allowed
    }

    fun filterAllowed(
        models: List<CloudAiModel>,
        freeFirstEnabled: Boolean
    ): List<CloudAiModel> {
        return models.filter { isAllowed(it, freeFirstEnabled) }
    }
}
