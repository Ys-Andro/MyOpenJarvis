package com.example.jarvisai.presentation.chat.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisMotion
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@Composable
internal fun FilterChipPill(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) accentColor.copy(alpha = 0.16f) else JarvisSurface,
        animationSpec = tween(JarvisMotion.fastMs),
        label = "filter_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accentColor.copy(alpha = 0.65f) else JarvisBorder,
        animationSpec = tween(JarvisMotion.fastMs),
        label = "filter_border"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(JarvisRadii.pill),
        color = bgColor,
        border = BorderStroke(JarvisSizes.border, borderColor),
        modifier = Modifier.heightIn(min = JarvisSizes.minTouchTarget)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) accentColor else JarvisTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) JarvisTextPrimary else JarvisTextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupedModelCard(
    model: CloudAiModel,
    isSelected: Boolean,
    isProviderReady: Boolean,
    brandColor: Color,
    onClick: () -> Unit
) {
    val isDeprecated = model.availabilityStatus == ModelAvailabilityStatus.DEPRECATED
    val isUsable = isProviderReady && !isDeprecated
    val borderColor = when {
        isSelected -> JarvisPrimary
        isDeprecated -> JarvisAccentOrange.copy(alpha = 0.4f)
        else -> JarvisBorder
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(JarvisRadii.md),
        color = if (isSelected) brandColor.copy(alpha = 0.08f) else JarvisSurface,
        border = BorderStroke(if (isSelected) JarvisSizes.borderActive else JarvisSizes.border, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isUsable || isSelected) 1f else 0.72f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(JarvisSpacing.md),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) JarvisPrimary else JarvisTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = formatContextLength(model.defaultContextLength),
                        fontFamily = JarvisMonoFont,
                        fontSize = 10.sp,
                        color = JarvisTextTertiary
                    )
                    if (model.availabilityStatus != ModelAvailabilityStatus.ACTIVE) {
                        JarvisStatusPill(
                            text = model.availabilityStatus.displayLabel,
                            color = when (model.availabilityStatus) {
                                ModelAvailabilityStatus.PREVIEW -> JarvisAccentCyan
                                ModelAvailabilityStatus.DEPRECATED -> JarvisAccentOrange
                                ModelAvailabilityStatus.DYNAMIC -> JarvisAccentCyan
                                ModelAvailabilityStatus.ACTIVE -> JarvisAccentGreen
                            }
                        )
                    }
                }

                Text(
                    text = model.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (model.modalities.supportsText) {
                        CapabilityChip(Icons.Default.TextFields, "Texto", JarvisTextSecondary)
                    }
                    CapabilityChip(
                        icon = Icons.Default.Image,
                        label = if (model.modalities.supportsImages) "Visión" else "Sin visión",
                        color = if (model.modalities.supportsImages) JarvisAccentGreen else JarvisTextTertiary
                    )
                    if (model.modalities.supportsAudio) {
                        CapabilityChip(Icons.Default.GraphicEq, "Audio", JarvisAccentCyan)
                    }
                    if (model.modalities.supportsVideo) {
                        CapabilityChip(Icons.Default.Videocam, "Vídeo", JarvisAccentGold)
                    }
                    if (model.generationCapabilities.supportsReasoning) {
                        CapabilityChip(Icons.Default.Psychology, "Razonamiento", JarvisPrimary)
                    }
                }

                val warningText = when {
                    isDeprecated -> model.knownRestrictions.firstOrNull() ?: "Modelo obsoleto; considera elegir una alternativa actual."
                    !isProviderReady -> "Requiere configurar la clave de ${model.provider.displayName} para usarse."
                    else -> model.knownRestrictions.firstOrNull()
                }
                if (!warningText.isNullOrBlank()) {
                    Text(
                        text = warningText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDeprecated) JarvisAccentOrange else JarvisTextTertiary,
                        fontSize = 10.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) JarvisPrimary else Color.Transparent)
                    .border(
                        width = if (isSelected) 0.dp else 1.5.dp,
                        color = if (isSelected) JarvisPrimary else JarvisBorder,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Modelo seleccionado",
                        tint = JarvisOnPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CapabilityChip(
    icon: ImageVector,
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(JarvisRadii.xs))
            .background(JarvisSurfaceVariant.copy(alpha = 0.7f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = color,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun formatContextLength(tokens: Int): String = when {
    tokens >= 1_000_000 -> "${tokens / 1_000_000}M ctx"
    tokens >= 1_000 -> "${tokens / 1_000}K ctx"
    else -> "$tokens ctx"
}
