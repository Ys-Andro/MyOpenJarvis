package com.example.jarvisai.presentation.chat.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.presentation.components.providerVisuals
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisBorderGlow
import com.example.jarvisai.ui.theme.JarvisBorderSubtle
import com.example.jarvisai.ui.theme.JarvisDisplayFont
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import java.util.Locale

@Composable
internal fun ChatTopBar(
    selectedModelId: String,
    discoveredModelsByProvider: Map<ModelProvider, List<String>> = emptyMap(),
    activeExecutionInfo: ModelExecutionInfo? = null,
    onModelSelected: (String) -> Unit,
    isModelLoaded: Boolean,
    isProviderReady: (ModelProvider) -> Boolean = { true },
    tokensPerSecond: Float,
    onShareClick: () -> Unit,
    onDeviceControlClick: () -> Unit = {},
    onModelsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    isLiveModeActive: Boolean = false,
    onLiveModeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isModelSheetOpen by remember { mutableStateOf(false) }
    val currentModel = CloudAiModel.findByIdOrNull(selectedModelId, discoveredModelsByProvider)

    val currentMeta = currentModel?.let { providerVisuals(it.provider) }
    val brandColor = currentMeta?.brandColor ?: JarvisAccentRed

    val infiniteTransition = rememberInfiniteTransition(label = "topbar_glow")
    val livePulse by infiniteTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_pulse"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(JarvisSurfaceElevated)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = JarvisSpacing.sm, vertical = JarvisSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = JarvisSizes.minTouchTarget)
                    .clip(RoundedCornerShape(JarvisRadii.sm))
                    .clickable { isModelSheetOpen = true }
                    .padding(horizontal = JarvisSpacing.xs, vertical = JarvisSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(JarvisSizes.iconContainerSm)
                        .clip(RoundedCornerShape(JarvisRadii.sm))
                        .background(JarvisSurface)
                        .border(
                            JarvisSizes.border,
                            if (isModelLoaded) JarvisBorderGlow.copy(alpha = 0.7f) else JarvisAccentOrange.copy(alpha = 0.6f),
                            RoundedCornerShape(JarvisRadii.sm)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .width(15.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(JarvisPrimary)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isModelLoaded) JarvisAccentGreen else JarvisAccentOrange)
                        )
                        Text(
                            text = currentModel?.name ?: selectedModelId,
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisTextPrimary,
                            fontFamily = JarvisDisplayFont,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val subtitleText = if (activeExecutionInfo != null && activeExecutionInfo.isFallbackUsed) {
                        "Respaldo → ${activeExecutionInfo.actualModelName}"
                    } else {
                        currentMeta?.name ?: "Modelo no registrado"
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeExecutionInfo?.isFallbackUsed == true) JarvisAccentGold else brandColor,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Cambiar modelo",
                    tint = JarvisTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            ModelSelectionBottomSheet(
                isOpen = isModelSheetOpen,
                onDismiss = { isModelSheetOpen = false },
                selectedModelId = selectedModelId,
                onModelSelected = onModelSelected,
                isProviderReady = isProviderReady,
                onConfigureKeysClick = onModelsClick,
                discoveredModelsByProvider = discoveredModelsByProvider
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.xs)
            ) {
                if (tokensPerSecond > 0f) {
                    Surface(
                        shape = RoundedCornerShape(JarvisRadii.pill),
                        color = JarvisSurface,
                        border = BorderStroke(JarvisSizes.borderThin, JarvisPrimary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(JarvisAccentGreen)
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%.1f t/s", tokensPerSecond),
                                color = JarvisPrimary,
                                fontSize = 10.sp,
                                fontFamily = JarvisMonoFont,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                val liveAccent = if (isLiveModeActive) JarvisAccentGreen else JarvisPrimary
                Surface(
                    onClick = onLiveModeClick,
                    shape = RoundedCornerShape(JarvisRadii.pill),
                    color = liveAccent.copy(alpha = 0.14f),
                    border = BorderStroke(JarvisSizes.border, liveAccent.copy(alpha = livePulse)),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        if (isLiveModeActive) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(JarvisAccentGreen)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Modo Live de voz continua",
                                tint = liveAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Live",
                            style = MaterialTheme.typography.labelMedium,
                            color = liveAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                var isMenuExpanded by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { isMenuExpanded = true }) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(JarvisSurface)
                                .border(JarvisSizes.border, JarvisBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Menú de opciones",
                                tint = JarvisPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isMenuExpanded,
                        onDismissRequest = { isMenuExpanded = false },
                        modifier = Modifier
                            .background(JarvisSurfaceElevated)
                            .border(JarvisSizes.border, JarvisBorder, RoundedCornerShape(JarvisRadii.sm))
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Smartphone,
                                    contentDescription = null,
                                    tint = JarvisAccentGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = "Control de dispositivo",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextPrimary
                                )
                            },
                            onClick = {
                                isMenuExpanded = false
                                onDeviceControlClick()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = JarvisTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = "Historial",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextPrimary
                                )
                            },
                            onClick = {
                                isMenuExpanded = false
                                onHistoryClick()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = JarvisTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = "Exportar conversación",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextPrimary
                                )
                            },
                            onClick = {
                                isMenuExpanded = false
                                onShareClick()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = JarvisPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = "Ajustes",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                isMenuExpanded = false
                                onModelsClick()
                            }
                        )
                    }
                }
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(JarvisSizes.border)
                .background(JarvisBorderSubtle)
        )
    }
}
