package com.example.jarvisai.presentation.chat.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.presentation.components.JarvisInfoBanner
import com.example.jarvisai.ui.mascot.JarvisMascot
import com.example.jarvisai.ui.mascot.MascotController
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisDisplayFont
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
internal fun NoModelLoadedBanner(
    providerName: String,
    onLoadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    JarvisInfoBanner(
        title = "Falta clave de $providerName",
        message = "Toca para configurar tu clave o elegir otro proveedor.",
        accentColor = JarvisAccentRed,
        icon = Icons.Default.Warning,
        onClick = onLoadClick,
        modifier = modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.xs)
    )
}

@Composable
internal fun FallbackNoticeBanner(
    executionInfo: ModelExecutionInfo,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detail = buildString {
        append("${executionInfo.requestedModelName} → ${executionInfo.actualModelName}")
        if (!executionInfo.fallbackReason.isNullOrBlank()) {
            append(" (${executionInfo.fallbackReason})")
        }
    }
    JarvisInfoBanner(
        title = "Respaldo activo · ${executionInfo.actualProvider.displayName}",
        message = detail,
        accentColor = JarvisAccentGold,
        icon = Icons.Default.Warning,
        onDismiss = onDismiss,
        modifier = modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.xs)
    )
}

@Composable
internal fun ChatActiveMascotBanner(
    isGenerating: Boolean,
    isSpeakingTts: Boolean,
    tokensPerSecond: Float,
    isStreaming: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isGenerating || isSpeakingTts,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.xs),
            shape = RoundedCornerShape(JarvisRadii.md),
            color = JarvisSurfaceElevated,
            border = BorderStroke(JarvisSizes.border, JarvisPrimary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = JarvisSpacing.md, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                val chatMascotController = remember { MascotController() }
                LaunchedEffect(isGenerating, isSpeakingTts) {
                    chatMascotController.updateForChat(isGenerating, isSpeakingTts)
                }
                val chatState by chatMascotController.state.collectAsState()
                val chatExpr by chatMascotController.expression.collectAsState()
                val chatAmp by chatMascotController.audioAmplitude.collectAsState()

                JarvisMascot(
                    state = chatState,
                    expression = chatExpr,
                    size = 48.dp,
                    audioAmplitude = chatAmp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isSpeakingTts -> "Hablando"
                            tokensPerSecond > 0f || isStreaming -> "Respondiendo"
                            else -> "Pensando"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisPrimary,
                        fontFamily = JarvisDisplayFont,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            isSpeakingTts -> "Reproduciendo respuesta de voz"
                            tokensPerSecond > 0f || isStreaming -> "Generando texto en tiempo real"
                            else -> "Analizando tu solicitud"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                }
            }
        }
    }
}
