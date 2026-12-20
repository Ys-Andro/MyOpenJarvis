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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.Role
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAssistantBubble
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisBorderSubtle
import com.example.jarvisai.ui.theme.JarvisDisplayFont
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisPrimaryLight
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary
import com.example.jarvisai.ui.theme.JarvisUserBubble
import com.example.jarvisai.ui.theme.JarvisUserBubbleEnd
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessageBubble(
    message: Message,
    isSpeaking: Boolean,
    onSpeakClick: (String) -> Unit,
    onStopSpeakClick: () -> Unit,
    executionInfo: ModelExecutionInfo? = null,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == Role.USER
    val clipboardManager = LocalClipboardManager.current
    var isCopied by remember { mutableStateOf(false) }

    val hasAction = remember(message.content, isUser) {
        !isUser && (message.content.contains("[JARVIS_ACTION:") || message.content.contains("✓ "))
    }
    val displayContent = remember(message.content) {
        if (message.content.contains("[JARVIS_ACTION:")) {
            message.content.replace(Regex("\\[JARVIS_ACTION:\\s*\\{[\\s\\S]*?\\}\\]"), "").trim()
        } else {
            message.content
        }
    }

    val formattedTime = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(2000)
            isCopied = false
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JarvisSpacing.md, vertical = 6.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(JarvisSizes.avatarSm)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                JarvisPrimary.copy(alpha = 0.28f),
                                JarvisSurfaceElevated
                            )
                        )
                    )
                    .border(JarvisSizes.border, JarvisPrimary.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Memory,
                    contentDescription = "Jarvis",
                    tint = JarvisPrimaryLight,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(JarvisSpacing.sm))
        }

        Column(
            modifier = Modifier.widthIn(max = 330.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            val bubbleShape = RoundedCornerShape(
                topStart = JarvisRadii.md,
                topEnd = JarvisRadii.md,
                bottomStart = if (isUser) JarvisRadii.md else JarvisSpacing.xs,
                bottomEnd = if (isUser) JarvisSpacing.xs else JarvisRadii.md
            )

            Box(
                modifier = Modifier
                    .clip(bubbleShape)
                    .then(
                        if (isUser) {
                            Modifier
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(JarvisUserBubble, JarvisUserBubbleEnd)
                                    )
                                )
                                .border(
                                    JarvisSizes.borderThin,
                                    JarvisPrimary.copy(alpha = 0.35f),
                                    bubbleShape
                                )
                        } else {
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(JarvisSurfaceElevated, JarvisAssistantBubble)
                                    )
                                )
                                .border(
                                    JarvisSizes.borderThin,
                                    JarvisBorder,
                                    bubbleShape
                                )
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Column {
                    if (!isUser) {
                        val headerColor = if (executionInfo?.isFallbackUsed == true) JarvisAccentGold else JarvisPrimary
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(headerColor)
                            )
                            Text(
                                text = if (executionInfo != null) {
                                    "${executionInfo.actualModelName} · ${executionInfo.actualProvider.displayName}"
                                } else {
                                    "Jarvis"
                                },
                                color = headerColor,
                                fontSize = 11.sp,
                                fontFamily = JarvisDisplayFont,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (executionInfo != null && executionInfo.isFallbackUsed) {
                            Surface(
                                shape = RoundedCornerShape(JarvisRadii.xs),
                                color = JarvisAccentOrange.copy(alpha = 0.12f),
                                border = BorderStroke(JarvisSizes.borderThin, JarvisAccentGold.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Respaldo: ${executionInfo.requestedModelName} → ${executionInfo.actualModelName}",
                                        color = JarvisAccentGold,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (!executionInfo.fallbackReason.isNullOrBlank()) {
                                        Text(
                                            text = executionInfo.fallbackReason,
                                            color = JarvisTextSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!message.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = message.imageUri,
                            contentDescription = "Imagen adjunta",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(JarvisRadii.sm))
                                .border(JarvisSizes.borderThin, JarvisBorder, RoundedCornerShape(JarvisRadii.sm)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    if (displayContent.isEmpty() && message.isStreaming) {
                        GeneratingDotsIndicator()
                    } else {
                        SimpleMarkdownText(
                            content = displayContent,
                            textColor = if (isUser) Color(0xFFF9FBFD) else JarvisTextPrimary,
                            fontSize = 15
                        )
                    }

                    if (hasAction) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(JarvisRadii.pill),
                            color = JarvisPrimary.copy(alpha = 0.1f),
                            border = BorderStroke(JarvisSizes.borderThin, JarvisPrimary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = JarvisPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Acción ejecutada",
                                    color = JarvisPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (!isUser && !message.isStreaming && message.tokensPerSecond > 0f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(JarvisRadii.xs))
                                .background(JarvisBorderSubtle.copy(alpha = 0.35f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(JarvisAccentGreen)
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%.1f tok/s", message.tokensPerSecond),
                                color = JarvisAccentGreen,
                                fontSize = 10.sp,
                                fontFamily = JarvisMonoFont,
                                fontWeight = FontWeight.Medium
                            )
                            if (message.generationDurationMs > 0) {
                                Text(
                                    text = "· ${String.format(Locale.getDefault(), "%.2f", message.generationDurationMs / 1000f)}s",
                                    color = JarvisTextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = JarvisMonoFont
                                )
                            }
                        }
                    }
                }
            }

            // Bottom timestamp & accessible actions (48.dp min touch targets)
            Row(
                modifier = Modifier.padding(start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextTertiary,
                    fontFamily = JarvisMonoFont,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                if (!isUser && message.content.isNotBlank()) {
                    Surface(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(displayContent))
                            isCopied = true
                        },
                        shape = RoundedCornerShape(JarvisRadii.xs),
                        color = Color.Transparent,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copiar mensaje",
                                tint = if (isCopied) JarvisAccentGreen else JarvisTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            if (isCopied) {
                                Text(
                                    text = "Copiado",
                                    color = JarvisAccentGreen,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            if (isSpeaking) onStopSpeakClick() else onSpeakClick(displayContent)
                        },
                        shape = RoundedCornerShape(JarvisRadii.xs),
                        color = if (isSpeaking) JarvisPrimary.copy(alpha = 0.14f) else Color.Transparent,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.GraphicEq else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "Detener audio" else "Escuchar respuesta",
                                tint = if (isSpeaking) JarvisPrimary else JarvisTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            if (isSpeaking) {
                                Text(
                                    text = "Leyendo",
                                    color = JarvisPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeneratingDotsIndicator(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val alpha2 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, delayMillis = 180, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val alpha3 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, delayMillis = 360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Row(
        modifier = modifier.padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(JarvisPrimary.copy(alpha = alpha1))
        )
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(JarvisPrimary.copy(alpha = alpha2))
        )
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(JarvisPrimary.copy(alpha = alpha3))
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Pensando...",
            style = MaterialTheme.typography.bodySmall,
            color = JarvisPrimaryLight
        )
    }
}
