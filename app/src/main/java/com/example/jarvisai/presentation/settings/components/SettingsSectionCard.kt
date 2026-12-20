package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisSubtleDivider
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMotion
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    badgeText: String? = null,
    badgeColor: Color = JarvisAccentGreen,
    isExpanded: Boolean = true,
    onToggleExpand: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val rotationAngle by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = JarvisMotion.standardMs),
        label = "section_arrow_rotation"
    )

    val borderColor = if (isExpanded) JarvisPrimary.copy(alpha = 0.35f) else JarvisBorder

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JarvisRadii.md),
        color = JarvisSurface,
        border = BorderStroke(JarvisSizes.border, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row (minimum 48.dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .then(
                        if (onToggleExpand != null) {
                            Modifier.clickable { onToggleExpand() }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = JarvisSpacing.lg, vertical = JarvisSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    JarvisIconBadge(
                        icon = icon,
                        tint = if (isExpanded) JarvisPrimary else JarvisTextSecondary,
                        containerColor = if (isExpanded) JarvisPrimary.copy(alpha = 0.12f) else JarvisSurfaceElevated,
                        borderColor = if (isExpanded) JarvisPrimary.copy(alpha = 0.32f) else JarvisBorder,
                        size = JarvisSizes.iconContainerSm,
                        iconSize = 18.dp
                    )

                    Spacer(modifier = Modifier.width(JarvisSpacing.md))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    if (!badgeText.isNullOrBlank()) {
                        JarvisStatusPill(
                            text = badgeText,
                            color = badgeColor
                        )
                    }
                    if (onToggleExpand != null) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Contraer sección" else "Expandir sección",
                            tint = if (isExpanded) JarvisPrimary else JarvisTextSecondary,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(rotationAngle)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(JarvisMotion.standardMs)) + fadeIn(animationSpec = tween(JarvisMotion.fastMs)),
                exit = shrinkVertically(animationSpec = tween(JarvisMotion.standardMs)) + fadeOut(animationSpec = tween(JarvisMotion.fastMs))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    JarvisSubtleDivider(
                        modifier = Modifier.padding(horizontal = JarvisSpacing.lg)
                    )
                    Spacer(modifier = Modifier.height(JarvisSpacing.md))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = JarvisSpacing.lg,
                                end = JarvisSpacing.lg,
                                bottom = JarvisSpacing.lg
                            )
                    ) {
                        content()
                    }
                }
            }
        }
    }
}
