package com.example.jarvisai.presentation.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.FreeAlternativeSummary
import com.example.jarvisai.domain.model.ModelCostTier
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.SelectionProfile
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

/**
 * Transparent control sheet showing the active FREE-FIRST zero-cost policy,
 * task selection profile, active/last executed model (including real OpenRouter
 * resolved model when reported), and ranked free alternatives across providers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeFirstStatusSheet(
    isOpen: Boolean,
    freeFirstEnabled: Boolean,
    autoSelectBestFreeModel: Boolean,
    selectionProfile: SelectionProfile,
    executionInfo: ModelExecutionInfo?,
    freeAlternatives: List<FreeAlternativeSummary>,
    onDismiss: () -> Unit,
    onToggleFreeFirst: (Boolean) -> Unit,
    onToggleAutoSelect: (Boolean) -> Unit,
    onSelectProfile: (SelectionProfile) -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val statusColor = if (freeFirstEnabled) JarvisAccentGreen else JarvisAccentOrange
    val readyCount = freeAlternatives.count { it.isReady }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = JarvisSurfaceElevated,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        dragHandle = {
            Surface(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(44.dp)
                    .height(4.dp),
                shape = RoundedCornerShape(2.dp),
                color = statusColor.copy(alpha = 0.7f)
            ) {}
        },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusColor.copy(alpha = 0.16f))
                            .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (freeFirstEnabled) Icons.Default.Security else Icons.Default.Warning,
                            contentDescription = if (freeFirstEnabled) "Free-First activo" else "Free-First desactivado",
                            tint = statusColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (freeFirstEnabled) "FREE-FIRST ACTIVO" else "FREE-FIRST DESACTIVADO",
                            color = statusColor,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (freeFirstEnabled) {
                                "Costo cero enforced · $readyCount modelo(s) gratis listos"
                            } else {
                                "Atención: se permiten modelos de pago si los seleccionas"
                            },
                            color = JarvisTextSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_free_first_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar panel Free-First",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Toggles
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = JarvisSurface,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Política de costo cero (CostGuard)",
                                color = JarvisTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Bloquea modelos DE PAGO y NO VERIFICADOS antes de cualquier llamada HTTP.",
                                color = JarvisTextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = freeFirstEnabled,
                            onCheckedChange = onToggleFreeFirst,
                            modifier = Modifier.testTag("free_first_policy_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = JarvisBackground,
                                checkedTrackColor = JarvisAccentGreen
                            )
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = JarvisSurface,
                    border = BorderStroke(1.dp, JarvisBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Selección automática por capacidad",
                                color = if (freeFirstEnabled) JarvisTextPrimary else JarvisTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Elige el modelo gratuito más capaz disponible según el perfil de tarea.",
                                color = JarvisTextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = autoSelectBestFreeModel && freeFirstEnabled,
                            onCheckedChange = onToggleAutoSelect,
                            enabled = freeFirstEnabled,
                            modifier = Modifier.testTag("free_first_auto_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = JarvisBackground,
                                checkedTrackColor = JarvisAccentCyan
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Profile selector
            Text(
                text = "PERFIL DE SELECCIÓN",
                color = JarvisAccentCyan,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SelectionProfile.entries.forEach { profile ->
                    val selected = profile == selectionProfile
                    Surface(
                        onClick = { onSelectProfile(profile) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) JarvisAccentCyan.copy(alpha = 0.2f) else JarvisSurface,
                        border = BorderStroke(1.dp, if (selected) JarvisAccentCyan else JarvisBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_chip_${profile.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (profile == SelectionProfile.AUTO) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (selected) JarvisAccentCyan else JarvisTextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = profile.shortLabel,
                                color = if (selected) JarvisTextPrimary else JarvisTextSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Last / Active execution card
            if (executionInfo != null) {
                ExecutionSummaryCard(
                    info = executionInfo,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Ranked free alternatives list
            Text(
                text = "ALTERNATIVAS GRATUITAS ORDENADAS (${freeAlternatives.size})",
                color = JarvisAccentGreen,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 280.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = freeAlternatives,
                    key = { "${it.provider.id}:${it.modelId}" }
                ) { alt ->
                    FreeAlternativeRow(alt = alt)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick settings button
            Surface(
                onClick = {
                    onDismiss()
                    onOpenSettingsClick()
                },
                shape = RoundedCornerShape(12.dp),
                color = JarvisSurface,
                border = BorderStroke(1.dp, JarvisBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("free_first_open_settings_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = JarvisAccentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "CONFIGURAR CLAVES GRATUITAS",
                            color = JarvisTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = "AJUSTES →",
                        color = JarvisAccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun ExecutionSummaryCard(
    info: ModelExecutionInfo,
    modifier: Modifier = Modifier
) {
    val costColor = when (info.costTier) {
        ModelCostTier.FREE -> JarvisAccentGreen
        ModelCostTier.PAID -> JarvisAccentRed
        ModelCostTier.UNKNOWN -> JarvisAccentGold
        ModelCostTier.UNAVAILABLE -> JarvisAccentOrange
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = JarvisSurface,
        border = BorderStroke(1.dp, costColor.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ÚLTIMA EJECUCIÓN",
                    color = JarvisPrimary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = costColor.copy(alpha = 0.16f),
                    border = BorderStroke(0.5.dp, costColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = info.costTier.displayLabel,
                        color = costColor,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = info.actualModelName,
                color = JarvisTextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${info.actualProvider.displayName} · Perfil: ${info.selectionProfile.shortLabel} · Capacidad: ${info.capabilityScore}/100",
                color = JarvisTextSecondary,
                fontSize = 10.sp
            )

            if (!info.resolvedRouterModelId.isNullOrBlank()) {
                Text(
                    text = "Modelo real reportado por el router: ${info.resolvedRouterModelId}",
                    color = JarvisAccentCyan,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (info.isFallbackUsed && !info.fallbackReason.isNullOrBlank()) {
                Text(
                    text = "Respaldo: ${info.fallbackReason}",
                    color = JarvisAccentGold,
                    fontSize = 9.5.sp
                )
            }
        }
    }
}

@Composable
private fun FreeAlternativeRow(alt: FreeAlternativeSummary) {
    val badgeColor = if (alt.isReady) JarvisAccentGreen else JarvisAccentOrange
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = JarvisSurface,
        border = BorderStroke(
            0.75.dp,
            if (alt.isReady) JarvisBorder else JarvisBorder.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alt.modelName,
                    color = if (alt.isReady) JarvisTextPrimary else JarvisTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${alt.provider.displayName} · Cap ${alt.capabilityScore}/100 · ${formatFreeCtx(alt.contextLength)}",
                    color = JarvisTextSecondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (alt.isReady) alt.quotaInfo else (alt.unavailableReason ?: "No disponible"),
                    color = if (alt.isReady) JarvisTextSecondary.copy(alpha = 0.8f) else JarvisAccentOrange,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (alt.isReady) "LISTO" else "NO LISTO",
                    color = badgeColor,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun formatFreeCtx(tokens: Int): String = when {
    tokens >= 1_000_000 -> "${tokens / 1_000_000}M ctx"
    tokens >= 1000 -> "${tokens / 1000}K ctx"
    else -> "$tokens ctx"
}
