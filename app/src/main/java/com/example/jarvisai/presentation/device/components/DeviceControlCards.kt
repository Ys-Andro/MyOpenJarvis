package com.example.jarvisai.presentation.device.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.data.util.DeviceController
import com.example.jarvisai.data.util.JarvisNotificationItem
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisSubtleDivider
import com.example.jarvisai.presentation.components.jarvisSliderColors
import com.example.jarvisai.presentation.components.jarvisSwitchColors
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisBorderSubtle
import com.example.jarvisai.ui.theme.JarvisMonoFont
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

@Composable
internal fun DeviceOverviewCard(
    isAccessibilityActive: Boolean,
    isNotificationsActive: Boolean,
    isDefaultAssistant: Boolean,
    batteryLevel: Int,
    isCharging: Boolean
) {
    val activeCount = listOf(isAccessibilityActive, isNotificationsActive, isDefaultAssistant).count { it }
    JarvisCard(
        containerColor = JarvisSurfaceElevated,
        borderColor = if (activeCount == 3) JarvisAccentGreen.copy(alpha = 0.4f) else JarvisBorder,
        contentPadding = PaddingValues(JarvisSpacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Estado del dispositivo",
                    style = MaterialTheme.typography.titleMedium,
                    color = JarvisTextPrimary
                )
                JarvisStatusPill(
                    text = if (activeCount == 3) "Completo" else "$activeCount/3 activos",
                    color = if (activeCount == 3) JarvisAccentGreen else JarvisAccentOrange,
                    showDot = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                StatusMetricTile(
                    label = "Accesibilidad",
                    value = if (isAccessibilityActive) "Activa" else "Inactiva",
                    color = if (isAccessibilityActive) JarvisAccentGreen else JarvisAccentRed,
                    modifier = Modifier.weight(1f)
                )
                StatusMetricTile(
                    label = "Avisos",
                    value = if (isNotificationsActive) "Activos" else "Pendiente",
                    color = if (isNotificationsActive) JarvisAccentGreen else JarvisAccentOrange,
                    modifier = Modifier.weight(1f)
                )
                StatusMetricTile(
                    label = "Batería",
                    value = if (isCharging) "$batteryLevel% +" else "$batteryLevel%",
                    color = JarvisAccentCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatusMetricTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = JarvisSurface,
        border = BorderStroke(JarvisSizes.borderThin, JarvisBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontFamily = JarvisMonoFont,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DefaultAssistantCard(
    isDefaultAssistant: Boolean,
    onOpenSettings: () -> Unit
) {
    JarvisCard(
        containerColor = JarvisSurfaceElevated,
        borderColor = if (isDefaultAssistant) JarvisAccentGreen.copy(alpha = 0.45f) else JarvisBorder,
        contentPadding = PaddingValues(JarvisSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
            ) {
                JarvisIconBadge(
                    icon = Icons.Default.Mic,
                    tint = if (isDefaultAssistant) JarvisAccentGreen else JarvisPrimary,
                    size = JarvisSizes.iconContainerMd,
                    iconSize = JarvisSizes.iconMd
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Asistente predeterminado",
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    JarvisStatusPill(
                        text = if (isDefaultAssistant) "Seleccionado" else "Sin configurar",
                        color = if (isDefaultAssistant) JarvisAccentGreen else JarvisAccentOrange,
                        showDot = true,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Text(
                text = "Invoca a Jarvis manteniendo pulsado el botón de inicio/encendido o deslizando desde las esquinas.",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextSecondary
            )

            Surface(
                shape = RoundedCornerShape(JarvisRadii.sm),
                color = JarvisSurfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(JarvisSizes.borderThin, JarvisBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(JarvisSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Pasos rápidos",
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisPrimary
                    )
                    Text(
                        text = "1. Pulsa «Abrir ajustes de asistente».",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                    Text(
                        text = "2. Entra en «Aplicación de asistencia digital».",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )
                    Text(
                        text = "3. Selecciona «Jarvis» y confirma.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (isDefaultAssistant) {
                JarvisOutlinedButton(
                    text = "Cambiar ajustes de asistente",
                    accentColor = JarvisAccentGreen,
                    borderColor = JarvisAccentGreen.copy(alpha = 0.5f),
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                JarvisPrimaryButton(
                    text = "Abrir ajustes de asistente",
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
internal fun ServiceStatusCard(
    title: String,
    description: String,
    isActive: Boolean,
    icon: ImageVector,
    onConfigureClick: () -> Unit
) {
    JarvisCard(
        containerColor = JarvisSurfaceElevated,
        borderColor = if (isActive) JarvisBorder else JarvisAccentOrange.copy(alpha = 0.4f),
        contentPadding = PaddingValues(JarvisSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
            ) {
                JarvisIconBadge(
                    icon = icon,
                    tint = if (isActive) JarvisPrimary else JarvisAccentOrange,
                    size = JarvisSizes.iconContainerMd,
                    iconSize = JarvisSizes.iconMd
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = JarvisTextPrimary
                    )
                    JarvisStatusPill(
                        text = if (isActive) "Activo" else "Inactivo",
                        color = if (isActive) JarvisAccentGreen else JarvisAccentOrange,
                        showDot = true,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (isActive) {
                    JarvisOutlinedButton(
                        text = "Ajustes",
                        accentColor = JarvisTextPrimary,
                        onClick = onConfigureClick
                    )
                } else {
                    JarvisPrimaryButton(
                        text = "Activar",
                        onClick = onConfigureClick
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextSecondary
            )
        }
    }
}

@Composable
internal fun HardwareControlsCard(
    isFlashlightOn: Boolean,
    onToggleFlashlight: (Boolean) -> Unit,
    volumeLevel: Float,
    onVolumeChange: (Float) -> Unit
) {
    JarvisCard(
        containerColor = JarvisSurfaceElevated,
        contentPadding = PaddingValues(JarvisSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
                ) {
                    JarvisIconBadge(
                        icon = Icons.Default.FlashlightOn,
                        tint = if (isFlashlightOn) JarvisAccentCyan else JarvisTextSecondary
                    )
                    Column {
                        Text(
                            text = "Linterna",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisTextPrimary
                        )
                        Text(
                            text = if (isFlashlightOn) "Encendida" else "Apagada",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFlashlightOn) JarvisAccentCyan else JarvisTextTertiary
                        )
                    }
                }
                Switch(
                    checked = isFlashlightOn,
                    onCheckedChange = onToggleFlashlight,
                    colors = jarvisSwitchColors()
                )
            }

            JarvisSubtleDivider()

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = JarvisTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Volumen multimedia",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisTextPrimary
                        )
                    }
                    Text(
                        text = "${volumeLevel.toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisAccentCyan,
                        fontFamily = JarvisMonoFont
                    )
                }
                Slider(
                    value = volumeLevel,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..100f,
                    colors = jarvisSliderColors()
                )
            }
        }
    }
}

@Composable
internal fun GesturesActionRow(context: Context) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
    ) {
        GestureQuickButton(
            label = "Inicio",
            icon = Icons.Default.Smartphone,
            onClick = { DeviceController.executeActionCommand(context, """{"action":"HOME"}""") },
            modifier = Modifier.weight(1f)
        )
        GestureQuickButton(
            label = "Atrás",
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            onClick = { DeviceController.executeActionCommand(context, """{"action":"BACK"}""") },
            modifier = Modifier.weight(1f)
        )
        GestureQuickButton(
            label = "Avisos",
            icon = Icons.Default.Notifications,
            onClick = { DeviceController.executeActionCommand(context, """{"action":"NOTIFICATIONS"}""") },
            modifier = Modifier.weight(1f)
        )
        GestureQuickButton(
            label = "Bloquear",
            icon = Icons.Default.Lock,
            onClick = { DeviceController.executeActionCommand(context, """{"action":"LOCK_SCREEN"}""") },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GestureQuickButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(JarvisRadii.sm),
        color = JarvisSurfaceElevated,
        border = BorderStroke(JarvisSizes.border, JarvisBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = JarvisPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun NotificationItemCard(item: JarvisNotificationItem) {
    JarvisCard(contentPadding = PaddingValues(JarvisSpacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.labelMedium,
                    color = JarvisAccentCyan
                )
                JarvisStatusPill(text = "Reciente", color = JarvisAccentGreen)
            }
            if (item.title.isNotBlank()) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisTextPrimary
                )
            }
            if (item.text.isNotBlank()) {
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun CommandsCheatSheetCard() {
    JarvisCard(
        containerColor = JarvisSurfaceElevated,
        contentPadding = PaddingValues(JarvisSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
            CommandExampleItem(Icons.Default.FlashlightOn, "«Jarvis, enciende la linterna»", "Linterna")
            CommandExampleItem(Icons.Default.Alarm, "«Pon una alarma a las 7:00 AM»", "Alarmas y reloj")
            CommandExampleItem(Icons.Default.Chat, "«Abre WhatsApp y envía un mensaje a...»", "Mensajes y apps")
            CommandExampleItem(Icons.Default.MusicNote, "«Reproduce música en Spotify»", "Música")
            CommandExampleItem(Icons.Default.Navigation, "«Navega a la Ciudad de México»", "Rutas y mapas")
            CommandExampleItem(Icons.Default.VolumeUp, "«Sube el volumen al 80%»", "Sonido")
            CommandExampleItem(Icons.Default.BatteryChargingFull, "«¿Cuánta batería tengo?»", "Batería")
            CommandExampleItem(Icons.Default.Notifications, "«Lee mis notificaciones recientes»", "Notificaciones")
        }
    }
}

@Composable
private fun CommandExampleItem(
    icon: ImageVector,
    command: String,
    category: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
    ) {
        JarvisIconBadge(
            icon = icon,
            tint = JarvisPrimary,
            size = 30.dp,
            iconSize = 15.dp,
            cornerRadius = JarvisRadii.xs
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = command,
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = category,
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextTertiary
            )
        }
    }
}
