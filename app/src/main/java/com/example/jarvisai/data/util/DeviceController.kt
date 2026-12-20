package com.example.jarvisai.data.util

import android.content.Context
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Public facade for executing structured device commands and system navigation.
 * Hardware controls, app launching, and external intents are delegated to
 * dedicated internal helpers to keep responsibilities focused and maintainable.
 */
object DeviceController {
    private const val TAG = "DeviceController"

    data class BatteryInfo(
        val level: Int,
        val isCharging: Boolean,
        val temperatureCelsius: Float,
        val isPowerSaveMode: Boolean
    )

    fun executeActionCommand(context: Context, actionJsonString: String): String {
        return try {
            val json = JSONObject(actionJsonString)
            val action = json.optString("action").uppercase()

            when (action) {
                "FLASHLIGHT" -> {
                    val enable = json.optBoolean("enable", true)
                    DeviceHardwareController.toggleFlashlight(context, enable)
                    if (enable) "Linterna encendida, señor." else "Linterna apagada, señor."
                }
                "VOLUME" -> {
                    val level = json.optInt("level", 50)
                    val stream = json.optString("stream", "MEDIA").uppercase()
                    DeviceHardwareController.setVolume(context, level, stream)
                    "Volumen ajustado al $level%."
                }
                "MUTE" -> {
                    DeviceHardwareController.setVolume(context, 0, "MEDIA")
                    "Audio silenciado, señor."
                }
                "BATTERY", "BATTERY_STATUS" -> {
                    val batt = getBatteryInfo(context)
                    val chargingStr = if (batt.isCharging) "Conectado al cargador ⚡" else "Batería en descarga"
                    "Estado de batería: ${batt.level}% ($chargingStr). Temperatura: ${String.format("%.1f", batt.temperatureCelsius)}°C."
                }
                "GET_CURRENT_DATETIME" -> {
                    val now = ZonedDateTime.now()
                    val date = now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    val time = now.format(DateTimeFormatter.ofPattern("HH:mm"))
                    "Son las $time del $date. Zona horaria: ${now.zone.id}."
                }
                "SET_ALARM" -> {
                    val hour = json.optInt("hour", 7)
                    val minute = json.optInt("minute", 0)
                    val message = json.optString("message", "Alarma Jarvis")
                    DeviceHardwareController.setAlarm(context, hour, minute, message)
                    "Alarma programada para las ${String.format("%02d:%02d", hour, minute)}, señor."
                }
                "SET_TIMER" -> {
                    val seconds = json.optInt("seconds", 300)
                    val message = json.optString("message", "Temporizador Jarvis")
                    DeviceHardwareController.setTimer(context, seconds, message)
                    "Temporizador de ${seconds / 60}m ${seconds % 60}s iniciado, señor."
                }
                "OPEN_APP" -> DeviceAppLauncher.openApp(context, json.optString("appName", ""))
                "WHATSAPP_MESSAGE" -> {
                    val phone = json.optString("phone", "").replace("[^0-9+]".toRegex(), "")
                    val message = json.optString("message", "")
                    DeviceExternalIntents.sendWhatsAppMessage(context, phone, message)
                }
                "YOUTUBE_SEARCH", "YOUTUBE" -> DeviceExternalIntents.openYouTubeSearch(context, json.optString("query", ""))
                "MAPS_NAVIGATE", "NAVIGATE" -> {
                    val destination = json.optString("destination", json.optString("query", ""))
                    DeviceExternalIntents.openMapsNavigation(context, destination)
                }
                "MAPS_SEARCH" -> DeviceExternalIntents.openMapsSearch(context, json.optString("query", ""))
                "SPOTIFY", "SPOTIFY_PLAY" -> DeviceExternalIntents.openSpotifySearch(context, json.optString("query", ""))
                "CALL" -> {
                    val number = json.optString("number", "")
                    DeviceExternalIntents.makeCall(context, number)
                    "Abriendo marcador para $number..."
                }
                "WEB_SEARCH" -> {
                    val query = json.optString("query", "")
                    DeviceExternalIntents.openWebSearch(context, query)
                    "Buscando '$query' en Google..."
                }
                "OPEN_URL" -> {
                    val url = json.optString("url", "https://www.google.com")
                    if (DeviceExternalIntents.isForbiddenUrl(url)) {
                        "URL rechazada por seguridad: no se permiten esquemas peligrosos."
                    } else {
                        DeviceExternalIntents.openUrl(context, url)
                        "Abriendo $url..."
                    }
                }
                "GET_NOTIFICATIONS", "READ_NOTIFICATIONS" -> {
                    if (JarvisNotificationListenerService.isPermissionGranted(context)) {
                        JarvisNotificationListenerService.getRecentNotificationsSummary(6)
                    } else {
                        openNotificationAccessSettings(context)
                        "Por favor autorice el permiso de 'Acceso a Notificaciones' para que Jarvis pueda leer sus alertas."
                    }
                }
                "HOME", "BACK", "RECENTS", "RECENT_APPS", "NOTIFICATIONS", "OPEN_NOTIFICATIONS",
                "QUICK_SETTINGS", "LOCK_SCREEN", "SCREENSHOT", "SCROLL_UP", "SCROLL_DOWN",
                "CLICK_TEXT", "CLICK_COORDINATES", "TAP", "SWIPE", "TYPE_TEXT", "READ_SCREEN" -> {
                    executeAccessibilityAction(action, json)
                }
                "OPEN_SETTINGS" -> {
                    openSettings(context, Settings.ACTION_SETTINGS)
                    "Abriendo Ajustes del dispositivo..."
                }
                "OPEN_WIFI" -> {
                    openSettings(context, Settings.ACTION_WIFI_SETTINGS)
                    "Abriendo configuración de Wi-Fi..."
                }
                "OPEN_BLUETOOTH" -> {
                    openSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                    "Abriendo configuración de Bluetooth..."
                }
                "OPEN_ACCESSIBILITY_SETTINGS" -> {
                    openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    "Abriendo Ajustes de Accesibilidad..."
                }
                "OPEN_NOTIFICATION_SETTINGS" -> {
                    openNotificationAccessSettings(context)
                    "Abriendo configuración de acceso a notificaciones..."
                }
                "VIBRATE" -> {
                    DeviceHardwareController.vibrateDevice(context, json.optInt("durationMs", 200).toLong())
                    "Vibración emitida."
                }
                else -> "Comando de dispositivo no reconocido: $action"
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing device action", e)
            "Error ejecutando acción en el dispositivo: ${e.localizedMessage}"
        }
    }

    private fun executeAccessibilityAction(action: String, json: JSONObject): String {
        val service = JarvisAccessibilityService.instance
            ?: return "Active el Servicio de Accesibilidad de JarvisAI en Ajustes > Accesibilidad para usar esta función."

        return when (action) {
            "HOME" -> if (service.goHome()) "Pantalla de inicio activada." else "No se pudo ir al inicio."
            "BACK" -> if (service.goBack()) "Atrás ejecutado." else "No se pudo ejecutar Atrás."
            "RECENTS", "RECENT_APPS" -> if (service.openRecentApps()) "Aplicaciones recientes abiertas." else "No se pudieron abrir recientes."
            "NOTIFICATIONS", "OPEN_NOTIFICATIONS" -> if (service.openNotifications()) "Panel de notificaciones abierto." else "No se pudo abrir notificaciones."
            "QUICK_SETTINGS" -> if (service.openQuickSettings()) "Ajustes rápidos desplegados." else "No se pudieron abrir ajustes rápidos."
            "LOCK_SCREEN" -> if (service.lockScreen()) "Dispositivo bloqueado." else "No se pudo bloquear la pantalla."
            "SCREENSHOT" -> if (service.takeScreenshot()) "Captura de pantalla solicitada." else "No se pudo tomar la captura."
            "SCROLL_UP" -> if (service.scrollBackward()) "Desplazamiento arriba completado." else "No se pudo desplazar arriba."
            "SCROLL_DOWN" -> if (service.scrollForward()) "Desplazamiento abajo completado." else "No se pudo desplazar abajo."
            "CLICK_TEXT" -> {
                val text = json.optString("text", "")
                if (service.clickNodeByText(text)) "Elemento con texto '$text' pulsado en pantalla."
                else "No se encontró el elemento '$text' en pantalla."
            }
            "CLICK_COORDINATES", "TAP" -> {
                val x = json.optDouble("x", 0.0).toFloat()
                val y = json.optDouble("y", 0.0).toFloat()
                service.clickCoordinates(x, y)
                "Pulsando en pantalla en coordenadas ($x, $y)..."
            }
            "SWIPE" -> {
                val startX = json.optDouble("startX", 500.0).toFloat()
                val startY = json.optDouble("startY", 1200.0).toFloat()
                val endX = json.optDouble("endX", 500.0).toFloat()
                val endY = json.optDouble("endY", 400.0).toFloat()
                val duration = json.optLong("durationMs", 300L)
                service.swipe(startX, startY, endX, endY, duration)
                "Gesto de deslizamiento ejecutado en pantalla."
            }
            "TYPE_TEXT" -> {
                val text = json.optString("text", "")
                if (service.typeTextInFocusedField(text)) "Texto escrito en el campo activo: \"$text\""
                else "No se encontró un campo de texto enfocado."
            }
            "READ_SCREEN" -> "Contenido visible en pantalla:\n${service.dumpScreenHierarchyText()}"
            else -> "Acción de accesibilidad no reconocida: $action"
        }
    }

    fun getBatteryInfo(context: Context): BatteryInfo = DeviceHardwareController.getBatteryInfo(context)

    fun isAppInstalled(context: Context, appNameOrPackage: String): Boolean =
        DeviceAppLauncher.isAppInstalled(context, appNameOrPackage)

    fun openSettings(context: Context, action: String = Settings.ACTION_SETTINGS) =
        DeviceExternalIntents.openSettings(context, action)

    fun openNotificationAccessSettings(context: Context) =
        DeviceExternalIntents.openNotificationAccessSettings(context)

    fun openDefaultAssistantSettings(context: Context) =
        DeviceExternalIntents.openDefaultAssistantSettings(context)

    fun openAppDetailsSettings(context: Context) =
        DeviceExternalIntents.openAppDetailsSettings(context)

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun openOverlaySettings(context: Context) =
        DeviceExternalIntents.openOverlaySettings(context)
}
