package com.example.jarvisai.presentation.device

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.jarvisai.data.util.DeviceController
import com.example.jarvisai.data.util.JarvisAccessibilityService
import com.example.jarvisai.data.util.JarvisNotificationListenerService
import com.example.jarvisai.presentation.components.JarvisCard
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisSectionLabel
import com.example.jarvisai.presentation.components.JarvisTopAppBar
import com.example.jarvisai.presentation.device.components.CommandsCheatSheetCard
import com.example.jarvisai.presentation.device.components.DefaultAssistantCard
import com.example.jarvisai.presentation.device.components.DeviceOverviewCard
import com.example.jarvisai.presentation.device.components.GesturesActionRow
import com.example.jarvisai.presentation.device.components.HardwareControlsCard
import com.example.jarvisai.presentation.device.components.NotificationItemCard
import com.example.jarvisai.presentation.device.components.ServiceStatusCard
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import kotlinx.coroutines.delay

@Composable
fun DeviceControlScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var isAccessibilityEnabled by remember {
        mutableStateOf(JarvisAccessibilityService.isAccessibilityServiceEnabled(context))
    }
    var isDefaultAssistant by remember {
        mutableStateOf(checkDefaultAssistant(context))
    }
    var isNotificationAccessEnabled by remember {
        mutableStateOf(JarvisNotificationListenerService.isPermissionGranted(context))
    }

    var isFlashlightOn by remember { mutableStateOf(false) }
    var volumeLevel by remember { mutableFloatStateOf(50f) }
    var batteryInfo by remember { mutableStateOf(DeviceController.getBatteryInfo(context)) }

    val recentNotifications by JarvisNotificationListenerService.notifications.collectAsState()

    LaunchedEffect(Unit) {
        while (true) {
            isAccessibilityEnabled = JarvisAccessibilityService.isAccessibilityServiceEnabled(context)
            isDefaultAssistant = checkDefaultAssistant(context)
            isNotificationAccessEnabled = JarvisNotificationListenerService.isPermissionGranted(context)
            batteryInfo = DeviceController.getBatteryInfo(context)
            delay(1500)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBackground),
        containerColor = JarvisBackground,
        topBar = {
            JarvisTopAppBar(
                title = "Control de dispositivo",
                subtitle = "Permisos, accesos directos y ejemplos",
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = JarvisSpacing.maxContentWidth),
                contentPadding = PaddingValues(
                    horizontal = JarvisSpacing.screenHorizontal,
                    vertical = JarvisSpacing.screenVertical
                ),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.lg)
            ) {
                item {
                    DeviceOverviewCard(
                        isAccessibilityActive = isAccessibilityEnabled,
                        isNotificationsActive = isNotificationAccessEnabled,
                        isDefaultAssistant = isDefaultAssistant,
                        batteryLevel = batteryInfo.level,
                        isCharging = batteryInfo.isCharging
                    )
                }

                item {
                    JarvisSectionLabel(title = "Permisos y servicios")
                }

                item {
                    DefaultAssistantCard(
                        isDefaultAssistant = isDefaultAssistant,
                        onOpenSettings = { DeviceController.openDefaultAssistantSettings(context) }
                    )
                }

                item {
                    ServiceStatusCard(
                        title = "Servicio de accesibilidad",
                        description = "Permite interactuar con botones y navegar entre aplicaciones cuando se lo pidas.",
                        isActive = isAccessibilityEnabled,
                        icon = Icons.Default.AccessibilityNew,
                        onConfigureClick = {
                            DeviceController.openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        }
                    )
                }

                if (!isAccessibilityEnabled) {
                    item {
                        JarvisCard(
                            containerColor = JarvisSurfaceElevated,
                            borderColor = JarvisAccentOrange.copy(alpha = 0.4f),
                            contentPadding = PaddingValues(JarvisSpacing.md)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = JarvisAccentOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "¿Aparece «Ajuste restringido» en Android 13+?",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = JarvisAccentOrange
                                    )
                                }
                                Text(
                                    text = "1. Abre Ajustes de Jarvis.\n2. Pulsa los tres puntos (⋮) arriba a la derecha y elige «Permitir ajustes restringidos».\n3. Vuelve a Accesibilidad y activa Jarvis.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisTextSecondary
                                )
                                JarvisOutlinedButton(
                                    text = "Abrir ajustes de la app",
                                    accentColor = JarvisPrimary,
                                    borderColor = JarvisPrimary.copy(alpha = 0.5f),
                                    onClick = { DeviceController.openAppDetailsSettings(context) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item {
                    ServiceStatusCard(
                        title = "Lectura de notificaciones",
                        description = "Permite consultar y resumir avisos recientes de tus aplicaciones.",
                        isActive = isNotificationAccessEnabled,
                        icon = Icons.Default.NotificationsActive,
                        onConfigureClick = {
                            DeviceController.openNotificationAccessSettings(context)
                        }
                    )
                }

                item {
                    JarvisSectionLabel(title = "Controles rápidos")
                }

                item {
                    HardwareControlsCard(
                        isFlashlightOn = isFlashlightOn,
                        onToggleFlashlight = { enable ->
                            isFlashlightOn = enable
                            DeviceController.executeActionCommand(context, """{"action":"FLASHLIGHT","enable":$enable}""")
                        },
                        volumeLevel = volumeLevel,
                        onVolumeChange = { newLevel ->
                            volumeLevel = newLevel
                            DeviceController.executeActionCommand(context, """{"action":"VOLUME","level":${newLevel.toInt()}}""")
                        }
                    )
                }

                item {
                    JarvisSectionLabel(title = "Acciones de pantalla")
                }

                item {
                    GesturesActionRow(context = context)
                }

                if (isNotificationAccessEnabled) {
                    item {
                        JarvisSectionLabel(title = "Notificaciones recientes (${recentNotifications.size})")
                    }
                    if (recentNotifications.isEmpty()) {
                        item {
                            JarvisCard(contentPadding = PaddingValues(JarvisSpacing.lg)) {
                                Text(
                                    text = "No hay notificaciones recientes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextSecondary
                                )
                            }
                        }
                    } else {
                        items(recentNotifications.take(4).size) { index ->
                            NotificationItemCard(item = recentNotifications[index])
                        }
                    }
                }

                item {
                    JarvisSectionLabel(title = "Ejemplos de órdenes")
                }

                item {
                    CommandsCheatSheetCard()
                }
            }
        }
    }
}

private fun checkDefaultAssistant(context: Context): Boolean {
    return try {
        val assistant = Settings.Secure.getString(context.contentResolver, "assistant")
        val voiceService = Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
        (assistant != null && assistant.contains(context.packageName)) ||
            (voiceService != null && voiceService.contains(context.packageName))
    } catch (_: Exception) {
        false
    }
}
