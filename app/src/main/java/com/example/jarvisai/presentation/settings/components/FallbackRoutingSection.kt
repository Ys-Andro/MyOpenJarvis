package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisSubtleDivider
import com.example.jarvisai.presentation.components.jarvisSwitchColors
import com.example.jarvisai.presentation.models.ModelsUiState
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisMotion
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@Composable
internal fun ControlledFallbackCard(
    uiState: ModelsUiState,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onToggleFallbackProvider: (String, Boolean) -> Unit,
    onMoveFallbackProvider: (String, Int) -> Unit
) {
    val orderedProviderIds = remember(uiState.fallbackProviderOrder) {
        val enabled = uiState.fallbackProviderOrder
        val remaining = ModelProvider.entries.map { it.id }.filter { id ->
            enabled.none { it.equals(id, ignoreCase = true) }
        }
        enabled + remaining
    }

    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(JarvisMotion.standardMs),
        label = "fallback_arrow"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JarvisRadii.md),
        color = JarvisSurfaceElevated,
        border = BorderStroke(
            JarvisSizes.border,
            if (uiState.fallbackEnabled) JarvisAccentCyan.copy(alpha = 0.35f) else JarvisBorder
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                JarvisIconBadge(
                    icon = Icons.Default.SwapHoriz,
                    tint = if (uiState.fallbackEnabled) JarvisAccentCyan else JarvisTextSecondary,
                    size = 34.dp,
                    iconSize = 18.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Respaldo automático",
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = if (uiState.fallbackEnabled) {
                            "Cambia solo si falla o falta compatibilidad (${uiState.fallbackProviderOrder.size} activos)"
                        } else {
                            "Desactivado · usa únicamente el modelo elegido"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = uiState.fallbackEnabled,
                    onCheckedChange = onToggleFallback,
                    colors = jarvisSwitchColors(JarvisAccentCyan),
                    modifier = Modifier.testTag("fallback_enabled_switch")
                )
                if (uiState.fallbackEnabled) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Ocultar prioridad" else "Configurar prioridad",
                        tint = JarvisTextSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(arrowRotation)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded && uiState.fallbackEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = JarvisSpacing.md,
                            end = JarvisSpacing.md,
                            bottom = JarvisSpacing.md
                        ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JarvisSubtleDivider()
                    Text(
                        text = "Orden de prioridad ante fallos, límite de tasa o imagen no compatible. Solo se usan proveedores con clave configurada y siempre se te notifica el cambio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )

                    orderedProviderIds.forEach { provId ->
                        val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                            ?: return@forEach
                        val isEnabledInFallback = uiState.fallbackProviderOrder.any { it.equals(provId, ignoreCase = true) }
                        val isConfigured = uiState.isProviderConfigured(provider.id)
                        val isConnected = uiState.isProviderConnected(provider.id)
                        val idxInEnabled = uiState.fallbackProviderOrder.indexOfFirst { it.equals(provId, ignoreCase = true) }

                        Surface(
                            shape = RoundedCornerShape(JarvisRadii.sm),
                            color = JarvisSurfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(
                                JarvisSizes.borderThin,
                                if (isEnabledInFallback && isConfigured) JarvisAccentCyan.copy(alpha = 0.35f) else JarvisBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = JarvisSpacing.md, end = JarvisSpacing.sm, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (idxInEnabled >= 0) "${idxInEnabled + 1}" else "–",
                                        fontFamily = JarvisMonoFont,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idxInEnabled >= 0) JarvisAccentCyan else JarvisTextTertiary
                                    )
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = JarvisTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    JarvisStatusPill(
                                        text = when {
                                            isConnected -> "Conectado"
                                            isConfigured -> "Config."
                                            else -> "Sin clave"
                                        },
                                        color = when {
                                            isConnected -> JarvisAccentGreen
                                            isConfigured -> JarvisAccentGold
                                            else -> JarvisTextTertiary
                                        }
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isEnabledInFallback) {
                                        IconButton(
                                            onClick = { onMoveFallbackProvider(provider.id, -1) },
                                            enabled = idxInEnabled > 0
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowUp,
                                                contentDescription = "Subir prioridad de ${provider.displayName}",
                                                tint = if (idxInEnabled > 0) JarvisAccentCyan else JarvisBorder
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveFallbackProvider(provider.id, 1) },
                                            enabled = idxInEnabled in 0 until uiState.fallbackProviderOrder.lastIndex
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Bajar prioridad de ${provider.displayName}",
                                                tint = if (idxInEnabled in 0 until uiState.fallbackProviderOrder.lastIndex) JarvisAccentCyan else JarvisBorder
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isEnabledInFallback,
                                        onCheckedChange = { checked -> onToggleFallbackProvider(provider.id, checked) },
                                        colors = jarvisSwitchColors(JarvisPrimary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
