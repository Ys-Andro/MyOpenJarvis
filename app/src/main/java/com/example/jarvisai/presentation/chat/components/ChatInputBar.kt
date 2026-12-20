package com.example.jarvisai.presentation.chat.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBodyFont
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisPrimaryLight
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@Composable
fun ChatInputBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onMicClick: () -> Unit,
    onPickImageClick: () -> Unit,
    attachedImageUri: String? = null,
    onRemoveImageClick: () -> Unit = {},
    attachedDocumentTitle: String? = null,
    attachedDocumentType: String? = null,
    onPickDocumentClick: () -> Unit = {},
    onRemoveDocumentClick: () -> Unit = {},
    isGenerating: Boolean,
    onStopClick: () -> Unit,
    isEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "arc_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val hasText = inputText.trim().isNotEmpty()
    val hasAttachments = !attachedImageUri.isNullOrBlank() || !attachedDocumentTitle.isNullOrBlank()
    val canSend = (hasText || hasAttachments) && isEnabled && !isGenerating

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JarvisSpacing.md, vertical = 6.dp)
    ) {
        // Preview thumbnail for attached image
        AnimatedVisibility(
            visible = !attachedImageUri.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = JarvisSpacing.sm)
                    .size(88.dp)
            ) {
                AsyncImage(
                    model = attachedImageUri,
                    contentDescription = "Vista previa de imagen adjunta",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(JarvisRadii.sm))
                        .background(JarvisSurfaceElevated)
                        .border(JarvisSizes.border, JarvisPrimary.copy(alpha = 0.6f), RoundedCornerShape(JarvisRadii.sm))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.82f))
                        .clickable { onRemoveImageClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Quitar imagen",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Preview badge for attached document
        AnimatedVisibility(
            visible = !attachedDocumentTitle.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .padding(bottom = JarvisSpacing.sm)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(JarvisRadii.sm))
                    .background(JarvisSurfaceElevated)
                    .border(JarvisSizes.border, JarvisPrimary.copy(alpha = 0.4f), RoundedCornerShape(JarvisRadii.sm))
                    .padding(start = JarvisSpacing.sm, end = JarvisSpacing.xxs, top = JarvisSpacing.xs, bottom = JarvisSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JarvisIconBadge(
                    icon = Icons.Default.Description,
                    tint = JarvisPrimary,
                    size = JarvisSizes.iconContainerSm,
                    iconSize = JarvisSizes.iconSm
                )
                Spacer(modifier = Modifier.width(JarvisSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachedDocumentTitle ?: "Documento",
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Archivo ${attachedDocumentType ?: "TXT"} adjunto",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                }
                IconButton(onClick = onRemoveDocumentClick) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Quitar documento",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Main input capsule with 48.dp touch targets on all actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(JarvisRadii.xl))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(JarvisSurfaceElevated, JarvisSurface)
                    )
                )
                .border(
                    width = JarvisSizes.border,
                    brush = if (canSend) {
                        Brush.horizontalGradient(
                            listOf(
                                JarvisPrimary.copy(alpha = pulseAlpha),
                                JarvisBorder,
                                JarvisPrimary.copy(alpha = pulseAlpha)
                            )
                        )
                    } else {
                        SolidColor(JarvisBorder)
                    },
                    shape = RoundedCornerShape(JarvisRadii.xl)
                )
                .padding(horizontal = JarvisSpacing.xs, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPickImageClick,
                enabled = isEnabled && !isGenerating
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Adjuntar imagen",
                    tint = if (!attachedImageUri.isNullOrBlank()) JarvisPrimary else JarvisTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onPickDocumentClick,
                enabled = isEnabled && !isGenerating
            ) {
                Icon(
                    imageVector = Icons.Default.AttachFile,
                    contentDescription = "Adjuntar documento",
                    tint = if (!attachedDocumentTitle.isNullOrBlank()) JarvisPrimary else JarvisTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onMicClick,
                enabled = isEnabled && !isGenerating
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Dictado por voz",
                    tint = JarvisTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputText.isEmpty() && attachedImageUri.isNullOrBlank() && attachedDocumentTitle.isNullOrBlank()) {
                    Text(
                        text = if (isEnabled) "Escribe a Jarvis..." else "Configura una clave en Ajustes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BasicTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    enabled = !isGenerating,
                    textStyle = TextStyle(
                        color = JarvisTextPrimary,
                        fontFamily = JarvisBodyFont,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(JarvisPrimary),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            }

            // Primary Send / Stop button with guaranteed 48.dp touch target
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isGenerating -> JarvisAccentRed
                            canSend -> JarvisPrimary
                            else -> JarvisSurfaceVariant
                        }
                    )
                    .then(
                        if (!isGenerating && canSend) {
                            Modifier.border(JarvisSizes.border, JarvisPrimaryLight.copy(alpha = 0.7f), CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        enabled = isGenerating || canSend,
                        onClick = { if (isGenerating) onStopClick() else onSendClick() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGenerating) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                    contentDescription = if (isGenerating) "Detener generación" else "Enviar mensaje",
                    tint = when {
                        isGenerating -> Color.White
                        canSend -> JarvisOnPrimary
                        else -> JarvisTextTertiary
                    },
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
