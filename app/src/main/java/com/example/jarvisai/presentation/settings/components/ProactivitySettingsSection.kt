package com.example.jarvisai.presentation.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarvisai.presentation.components.jarvisSwitchColors
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

@Composable
internal fun ProactivitySettingsSection(
    isHotwordActive: Boolean,
    hotwordSensitivity: String,
    hotwordAutoLaunchApp: Boolean,
    isMorningBriefingActive: Boolean,
    onToggleHotword: (Boolean) -> Unit,
    onSetSensitivity: (String) -> Unit,
    onSetAutoLaunchApp: (Boolean) -> Unit,
    onToggleMorningBriefing: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
    ) {
        ToggleSettingRow(
            title = "Detección de 'Oye Jarvis'",
            subtitle = "Invoca al asistente con la voz en segundo plano.",
            checked = isHotwordActive,
            onCheckedChange = onToggleHotword
        )

        if (isHotwordActive) {
            Surface(
                shape = RoundedCornerShape(JarvisRadii.sm),
                color = JarvisSurfaceElevated,
                border = BorderStroke(JarvisSizes.border, JarvisBorder)
            ) {
                Column(
                    modifier = Modifier.padding(JarvisSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                ) {
                    Text(
                        text = "Sensibilidad de activación",
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "Una sensibilidad baja reduce activaciones accidentales por ruido ambiental.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        listOf(
                            "LOW" to "Baja",
                            "MEDIUM" to "Media",
                            "HIGH" to "Alta"
                        ).forEach { (level, label) ->
                            val isSelected = hotwordSensitivity.equals(level, ignoreCase = true)
                            Surface(
                                onClick = { onSetSensitivity(level) },
                                shape = RoundedCornerShape(JarvisRadii.sm),
                                color = if (isSelected) JarvisPrimary.copy(alpha = 0.16f) else JarvisSurfaceVariant,
                                border = BorderStroke(
                                    JarvisSizes.border,
                                    if (isSelected) JarvisPrimary else JarvisBorder
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) JarvisPrimary else JarvisTextSecondary,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ToggleSettingRow(
                title = "Abrir pantalla completa al activar",
                subtitle = if (hotwordAutoLaunchApp) {
                    "Abre la aplicación principal automáticamente."
                } else {
                    "Modo discreto: responde por voz sin interrumpir otras apps."
                },
                checked = hotwordAutoLaunchApp,
                onCheckedChange = onSetAutoLaunchApp
            )
        }

        ToggleSettingRow(
            title = "Resumen matutino (8:00 AM)",
            subtitle = "Notificación diaria con estado de batería y recordatorios.",
            checked = isMorningBriefingActive,
            onCheckedChange = onToggleMorningBriefing
        )
    }
}

@Composable
internal fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = JarvisSurfaceElevated,
        border = BorderStroke(JarvisSizes.border, JarvisBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisTextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = jarvisSwitchColors()
            )
        }
    }
}
