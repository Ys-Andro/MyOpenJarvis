package com.example.jarvisai.presentation.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.Agent
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.providerVisuals
import com.example.jarvisai.presentation.models.ModelsUiState
import com.example.jarvisai.ui.mascot.JarvisMascot
import com.example.jarvisai.ui.mascot.MascotExpression
import com.example.jarvisai.ui.mascot.MascotState
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisBorderGlow
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

/**
 * Clean executive summary header for Settings.
 * Preserves the interactive Jarvis mascot identity without decorative fake telemetry.
 */
@Composable
fun SettingsHeader(
    uiState: ModelsUiState,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var mascotExpression by remember { mutableStateOf(MascotExpression.FELIZ) }
    var expressionCounter by remember { mutableIntStateOf(0) }

    val configuredCount = uiState.configuredProvidersCount
    val connectedCount = uiState.connectedProvidersCount

    val currentModel = remember(uiState.selectedGeminiModel, uiState.discoveredModelsByProvider) {
        CloudAiModel.findByIdOrNull(uiState.selectedGeminiModel, uiState.discoveredModelsByProvider)
    }
    val currentAgent = remember(uiState.selectedAgentId) {
        Agent.findById(uiState.selectedAgentId)
    }
    val statusColor = when {
        connectedCount > 0 -> JarvisAccentGreen
        configuredCount > 0 -> JarvisAccentGold
        else -> JarvisAccentRed
    }
    val statusLabel = when {
        connectedCount > 0 -> "$connectedCount conectado${if (connectedCount > 1) "s" else ""}"
        configuredCount > 0 -> "$configuredCount configurado${if (configuredCount > 1) "s" else ""}"
        else -> "Sin proveedores"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JarvisRadii.lg),
        color = JarvisSurface,
        border = BorderStroke(JarvisSizes.border, JarvisBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            JarvisSurfaceElevated.copy(alpha = 0.85f),
                            JarvisSurface
                        )
                    )
                )
                .padding(JarvisSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    JarvisPrimary.copy(alpha = 0.16f),
                                    JarvisSurfaceElevated
                                )
                            )
                        )
                        .border(JarvisSizes.border, JarvisBorderGlow, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            expressionCounter++
                            mascotExpression = when (expressionCounter % 4) {
                                0 -> MascotExpression.FELIZ
                                1 -> MascotExpression.CURIOSO
                                2 -> MascotExpression.EMOCIONADO
                                else -> MascotExpression.SERENO
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    JarvisMascot(
                        state = MascotState.IDLE,
                        expression = mascotExpression,
                        size = 60.dp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(JarvisSpacing.xs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        Text(
                            text = "Jarvis",
                            style = MaterialTheme.typography.titleLarge,
                            color = JarvisTextPrimary
                        )
                        JarvisStatusPill(
                            text = statusLabel,
                            color = statusColor,
                            showDot = true
                        )
                    }

                    Text(
                        text = if (uiState.userProfile.isConfigured) {
                            "Personalizado para ${uiState.userProfile.effectiveDisplayName}"
                        } else {
                            "Configura tus proveedores, voz y trato personal"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Real, non-redundant summary metrics (2x2 compact grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                SummaryTile(
                    icon = Icons.Default.Memory,
                    label = "Modelo activo",
                    value = currentModel?.name ?: uiState.selectedGeminiModel,
                    accentColor = currentModel?.let { providerVisuals(it.provider).brandColor } ?: JarvisPrimary,
                    modifier = Modifier.weight(1f)
                )
                SummaryTile(
                    icon = Icons.Default.SmartToy,
                    label = "Personalidad",
                    value = currentAgent.name,
                    accentColor = JarvisPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                SummaryTile(
                    icon = Icons.Default.Key,
                    label = "Claves activas",
                    value = "$configuredCount de 8 proveedores",
                    accentColor = statusColor,
                    modifier = Modifier.weight(1f)
                )
                SummaryTile(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Lectura en voz",
                    value = if (uiState.settings.autoTts) "Automática" else "Manual",
                    accentColor = if (uiState.settings.autoTts) JarvisAccentGreen else JarvisTextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryTile(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = JarvisSurfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(JarvisSizes.borderThin, JarvisBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = JarvisTextTertiary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
