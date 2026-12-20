package com.example.jarvisai.data.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import com.example.BuildConfig
import java.net.URLEncoder

/**
 * Handles external app intents (WhatsApp, YouTube, Maps, Spotify, dialer, browser)
 * and Android system settings navigation with URL scheme safety checks.
 */
internal object DeviceExternalIntents {
    private const val TAG = "DeviceExternalIntents"
    private val FORBIDDEN_SCHEMES = listOf("intent:", "file:", "javascript:", "content:", "data:", "about:", "blob:")

    fun isForbiddenUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return FORBIDDEN_SCHEMES.any { lower.startsWith(it) }
    }

    fun sendWhatsAppMessage(context: Context, phone: String, message: String): String {
        return try {
            val encodedMessage = URLEncoder.encode(message, "UTF-8")
            val uri = if (phone.isNotBlank()) {
                Uri.parse("https://api.whatsapp.com/send?phone=$phone&text=$encodedMessage")
            } else {
                Uri.parse("https://api.whatsapp.com/send?text=$encodedMessage")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (phone.isNotBlank()) "Abriendo chat de WhatsApp con $phone..." else "Abriendo WhatsApp para compartir mensaje..."
        } catch (e: Exception) {
            Log.e(TAG, "WhatsApp error", e)
            "No se pudo abrir WhatsApp: ${e.localizedMessage}"
        }
    }

    fun openYouTubeSearch(context: Context, query: String): String {
        return try {
            val intent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Buscando '$query' en YouTube..."
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${URLEncoder.encode(query, "UTF-8")}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            "Buscando '$query' en YouTube Web..."
        }
    }

    fun openMapsNavigation(context: Context, destination: String): String {
        return try {
            val uri = Uri.parse("google.navigation:q=${URLEncoder.encode(destination, "UTF-8")}")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Iniciando navegación GPS hacia $destination, señor."
        } catch (_: Exception) {
            val geoUri = Uri.parse("geo:0,0?q=${URLEncoder.encode(destination, "UTF-8")}")
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Buscando ubicación '$destination' en Mapas..."
        }
    }

    fun openMapsSearch(context: Context, query: String): String {
        return try {
            val geoUri = Uri.parse("geo:0,0?q=${URLEncoder.encode(query, "UTF-8")}")
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Buscando '$query' en el mapa..."
        } catch (_: Exception) {
            "No se pudo abrir la aplicación de Mapas."
        }
    }

    fun openSpotifySearch(context: Context, query: String): String {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:${URLEncoder.encode(query, "UTF-8")}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Buscando '$query' en Spotify..."
        } catch (_: Exception) {
            openWebSearch(context, "spotify $query")
            "Buscando Spotify '$query' en el navegador..."
        }
    }

    fun makeCall(context: Context, number: String): String {
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Marcando $number..."
        } catch (e: Exception) {
            Log.e(TAG, "Call error", e)
            "No se pudo iniciar la llamada."
        }
    }

    fun openWebSearch(context: Context, query: String): String {
        return try {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=${URLEncoder.encode(query, "UTF-8")}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Buscando '$query' en Google..."
        } catch (e: Exception) {
            Log.e(TAG, "Search error", e)
            "No se pudo realizar la búsqueda."
        }
    }

    fun openUrl(context: Context, url: String) {
        try {
            if (isForbiddenUrl(url)) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Blocked unsafe URL in openUrl")
                }
                return
            }
            val formatted = if (!url.startsWith("http://") && !url.startsWith("https://")) "https://$url" else url
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formatted)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "URL error", e)
        }
    }

    fun openSettings(context: Context, action: String = Settings.ACTION_SETTINGS) {
        try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Settings error", e)
        }
    }

    fun openNotificationAccessSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            openSettings(context)
        }
    }

    fun openDefaultAssistantSettings(context: Context) {
        val actions = listOf(
            Settings.ACTION_VOICE_INPUT_SETTINGS,
            Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
            "com.android.settings.action.ASSIST_GESTURE",
            Settings.ACTION_SETTINGS
        )
        for (action in actions) {
            try {
                val intent = Intent(action).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                break
            } catch (_: Exception) {
            }
        }
    }

    fun openAppDetailsSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            openSettings(context)
        }
    }

    fun openOverlaySettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            openSettings(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        }
    }
}
