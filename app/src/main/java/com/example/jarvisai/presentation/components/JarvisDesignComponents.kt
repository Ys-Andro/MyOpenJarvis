package com.example.jarvisai.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisBorderSubtle
import com.example.jarvisai.ui.theme.JarvisBodyFont
import com.example.jarvisai.ui.theme.JarvisDisplayFont
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisOnPrimary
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
import com.example.jarvisai.ui.theme.ProviderColorAnthropic
import com.example.jarvisai.ui.theme.ProviderColorCustom
import com.example.jarvisai.ui.theme.ProviderColorDeepSeek
import com.example.jarvisai.ui.theme.ProviderColorGemini
import com.example.jarvisai.ui.theme.ProviderColorGroq
import com.example.jarvisai.ui.theme.ProviderColorNvidia
import com.example.jarvisai.ui.theme.ProviderColorOpenAi
import com.example.jarvisai.ui.theme.ProviderColorOpenRouter

/**
 * Single source of truth for visual metadata of every supported AI provider.
 */
data class ProviderVisualMeta(
    val provider: ModelProvider,
    val id: String,
    val name: String,
    val shortName: String,
    val description: String,
    val keyPlaceholder: String,
    val brandColor: Color,
    val icon: ImageVector
)

val JARVIS_PROVIDER_VISUALS: List<ProviderVisualMeta> = listOf(
    ProviderVisualMeta(
        provider = ModelProvider.GEMINI,
        id = ModelProvider.GEMINI.id,
        name = "Google Gemini",
        shortName = "Gemini",
        description = "Respuestas rápidas, visión multimodal, audio y vídeo.",
        keyPlaceholder = "AIzaSy...",
        brandColor = ProviderColorGemini,
        icon = Icons.Default.AutoAwesome
    ),
    ProviderVisualMeta(
        provider = ModelProvider.OPENAI,
        id = ModelProvider.OPENAI.id,
        name = "OpenAI",
        shortName = "OpenAI",
        description = "Modelos GPT-4o para redacción, análisis e imágenes.",
        keyPlaceholder = "sk-proj-...",
        brandColor = ProviderColorOpenAi,
        icon = Icons.Default.SmartToy
    ),
    ProviderVisualMeta(
        provider = ModelProvider.ANTHROPIC,
        id = ModelProvider.ANTHROPIC.id,
        name = "Anthropic Claude",
        shortName = "Claude",
        description = "Redacción precisa, visión y razonamiento complejo.",
        keyPlaceholder = "sk-ant-api...",
        brandColor = ProviderColorAnthropic,
        icon = Icons.Default.Psychology
    ),
    ProviderVisualMeta(
        provider = ModelProvider.NVIDIA,
        id = ModelProvider.NVIDIA.id,
        name = "NVIDIA NIM",
        shortName = "NVIDIA",
        description = "Nemotron de razonamiento, baja latencia y visión acelerada.",
        keyPlaceholder = "nvapi-...",
        brandColor = ProviderColorNvidia,
        icon = Icons.Default.Memory
    ),
    ProviderVisualMeta(
        provider = ModelProvider.GROQ,
        id = ModelProvider.GROQ.id,
        name = "Groq",
        shortName = "Groq",
        description = "Inferencia ultrarrápida para conversación y comandos.",
        keyPlaceholder = "gsk_...",
        brandColor = ProviderColorGroq,
        icon = Icons.Default.Bolt
    ),
    ProviderVisualMeta(
        provider = ModelProvider.DEEPSEEK,
        id = ModelProvider.DEEPSEEK.id,
        name = "DeepSeek",
        shortName = "DeepSeek",
        description = "Especializado en lógica, código y razonamiento profundo.",
        keyPlaceholder = "sk-...",
        brandColor = ProviderColorDeepSeek,
        icon = Icons.Default.Terminal
    ),
    ProviderVisualMeta(
        provider = ModelProvider.OPENROUTER,
        id = ModelProvider.OPENROUTER.id,
        name = "OpenRouter",
        shortName = "OpenRouter",
        description = "Puerta unificada a múltiples proveedores desde una clave.",
        keyPlaceholder = "sk-or-v1-...",
        brandColor = ProviderColorOpenRouter,
        icon = Icons.Default.Hub
    ),
    ProviderVisualMeta(
        provider = ModelProvider.CUSTOM_OPENAI,
        id = ModelProvider.CUSTOM_OPENAI.id,
        name = "Servidor personalizado",
        shortName = "Personalizado",
        description = "Endpoint compatible con OpenAI (Ollama, LM Studio, vLLM).",
        keyPlaceholder = "Clave Bearer opcional",
        brandColor = ProviderColorCustom,
        icon = Icons.Default.Dns
    )
)

fun providerVisuals(provider: ModelProvider): ProviderVisualMeta =
    JARVIS_PROVIDER_VISUALS.first { it.provider == provider }

fun providerVisualsById(id: String): ProviderVisualMeta =
    JARVIS_PROVIDER_VISUALS.firstOrNull { it.id.equals(id, ignoreCase = true) }
        ?: JARVIS_PROVIDER_VISUALS.first()

/**
 * Clean, consistent container card used across all screens.
 */
@Composable
fun JarvisCard(
    modifier: Modifier = Modifier,
    containerColor: Color = JarvisSurface,
    borderColor: Color = JarvisBorder,
    borderWidth: Dp = JarvisSizes.border,
    cornerRadius: Dp = JarvisRadii.md,
    contentPadding: PaddingValues = PaddingValues(JarvisSpacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            modifier = modifier
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            modifier = modifier
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    }
}

/**
 * Discreet, consistent rounded icon badge.
 */
@Composable
fun JarvisIconBadge(
    icon: ImageVector,
    tint: Color = JarvisPrimary,
    containerColor: Color = tint.copy(alpha = 0.13f),
    borderColor: Color = tint.copy(alpha = 0.28f),
    size: Dp = JarvisSizes.iconContainerSm,
    iconSize: Dp = JarvisSizes.iconSm,
    cornerRadius: Dp = JarvisRadii.sm,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .border(JarvisSizes.borderThin, borderColor, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Restrained, readable semantic status pill. Optionally shows a tiny indicator dot.
 */
@Composable
fun JarvisStatusPill(
    text: String,
    color: Color = JarvisAccentGreen,
    showDot: Boolean = false,
    useMono: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(JarvisRadii.pill),
        border = BorderStroke(JarvisSizes.borderThin, color.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
            Text(
                text = text,
                color = color,
                fontSize = 10.5.sp,
                fontFamily = if (useMono) JarvisMonoFont else JarvisBodyFont,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean section label without aggressive ALL_CAPS clutter.
 */
@Composable
fun JarvisSectionLabel(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JarvisSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = JarvisTextSecondary,
            fontFamily = JarvisDisplayFont,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp
        )
        trailing?.invoke()
    }
}

/**
 * Consistent single-layer search input used across Library and Model Picker.
 */
@Composable
fun JarvisSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = JarvisSurfaceVariant,
        border = BorderStroke(JarvisSizes.border, JarvisBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = JarvisSizes.minTouchTarget)
                .padding(start = JarvisSpacing.md, end = JarvisSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = JarvisTextTertiary,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = JarvisTextPrimary,
                        fontSize = 14.sp
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(JarvisPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpiar búsqueda",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(JarvisSpacing.sm))
            }
        }
    }
}

/**
 * Shared empty state component with balanced spacing and optional CTA.
 */
@Composable
fun JarvisEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JarvisSpacing.xxl, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        JarvisIconBadge(
            icon = icon,
            tint = JarvisPrimary,
            containerColor = JarvisSurfaceElevated,
            borderColor = JarvisBorder,
            size = 56.dp,
            iconSize = 26.dp,
            cornerRadius = JarvisRadii.md
        )
        Spacer(modifier = Modifier.height(JarvisSpacing.lg))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = JarvisTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(JarvisSpacing.xs))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = JarvisTextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(JarvisSpacing.xl))
            JarvisPrimaryButton(
                text = actionLabel,
                onClick = onActionClick
            )
        }
    }
}

@Composable
fun JarvisPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = JarvisPrimary,
    contentColor: Color = JarvisOnPrimary
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(JarvisRadii.sm),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = JarvisSurfaceVariant,
            disabledContentColor = JarvisTextTertiary
        ),
        contentPadding = PaddingValues(horizontal = JarvisSpacing.lg, vertical = 10.dp),
        modifier = modifier.heightIn(min = JarvisSizes.buttonHeight)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(JarvisSpacing.sm))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun JarvisOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color = JarvisPrimary,
    borderColor: Color = JarvisBorder
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(JarvisRadii.sm),
        border = BorderStroke(JarvisSizes.border, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = accentColor,
            disabledContentColor = JarvisTextTertiary
        ),
        contentPadding = PaddingValues(horizontal = JarvisSpacing.md, vertical = 10.dp),
        modifier = modifier.heightIn(min = JarvisSizes.buttonHeight)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(JarvisSpacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Shared notification/feedback banner for status messages, warnings, and errors.
 */
@Composable
fun JarvisInfoBanner(
    message: String,
    accentColor: Color = JarvisAccentCyan,
    title: String? = null,
    icon: ImageVector? = null,
    onDismiss: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = JarvisSpacing.md,
                    end = if (onDismiss != null) JarvisSpacing.xs else JarvisSpacing.md,
                    top = JarvisSpacing.sm,
                    bottom = JarvisSpacing.sm
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(JarvisSizes.statusDot)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar aviso",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    val shape = RoundedCornerShape(JarvisRadii.md)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = JarvisSurfaceElevated,
            border = BorderStroke(JarvisSizes.border, accentColor.copy(alpha = 0.45f)),
            modifier = modifier.fillMaxWidth()
        ) { content() }
    } else {
        Surface(
            shape = shape,
            color = JarvisSurfaceElevated,
            border = BorderStroke(JarvisSizes.border, accentColor.copy(alpha = 0.45f)),
            modifier = modifier.fillMaxWidth()
        ) { content() }
    }
}

@Composable
fun jarvisOutlinedFieldColors(accentColor: Color = JarvisPrimary) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accentColor,
    unfocusedBorderColor = JarvisBorder,
    focusedLabelColor = accentColor,
    unfocusedLabelColor = JarvisTextSecondary,
    focusedTextColor = JarvisTextPrimary,
    unfocusedTextColor = JarvisTextPrimary,
    cursorColor = accentColor,
    focusedContainerColor = JarvisSurfaceVariant,
    unfocusedContainerColor = JarvisSurfaceVariant,
    focusedSupportingTextColor = JarvisTextTertiary,
    unfocusedSupportingTextColor = JarvisTextTertiary,
    focusedPlaceholderColor = JarvisTextTertiary,
    unfocusedPlaceholderColor = JarvisTextTertiary
)

@Composable
fun jarvisSwitchColors(accentColor: Color = JarvisPrimary) = SwitchDefaults.colors(
    checkedThumbColor = JarvisOnPrimary,
    checkedTrackColor = accentColor,
    checkedBorderColor = accentColor,
    uncheckedThumbColor = JarvisTextSecondary,
    uncheckedTrackColor = JarvisSurfaceVariant,
    uncheckedBorderColor = JarvisBorder
)

@Composable
fun jarvisSliderColors(accentColor: Color = JarvisPrimary) = SliderDefaults.colors(
    thumbColor = accentColor,
    activeTrackColor = accentColor,
    inactiveTrackColor = JarvisSurfaceVariant,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent
)

@Composable
fun JarvisSubtleDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(JarvisSizes.borderThin)
            .background(JarvisBorderSubtle)
    )
}
