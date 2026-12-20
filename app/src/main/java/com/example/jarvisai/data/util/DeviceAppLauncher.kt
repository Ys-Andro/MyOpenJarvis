package com.example.jarvisai.data.util

import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Resolves and launches installed Android applications using a single shared
 * fallback table of common app packages to prevent duplicated mappings.
 */
internal object DeviceAppLauncher {
    private const val TAG = "DeviceAppLauncher"

    private val COMMON_APP_PACKAGES: List<Pair<List<String>, String>> = listOf(
        listOf("whatsapp") to "com.whatsapp",
        listOf("youtube") to "com.google.android.youtube",
        listOf("spotify") to "com.spotify.music",
        listOf("maps", "mapa") to "com.google.android.apps.maps",
        listOf("instagram") to "com.instagram.android",
        listOf("facebook") to "com.facebook.katana",
        listOf("telegram") to "org.telegram.messenger",
        listOf("gmail", "correo") to "com.google.android.gm",
        listOf("calendar", "calendario") to "com.google.android.calendar",
        listOf("clock", "reloj") to "com.google.android.deskclock",
        listOf("netflix") to "com.netflix.mediaclient"
    )

    private fun resolveFallbackPackage(query: String): String? =
        COMMON_APP_PACKAGES.firstOrNull { (keywords, _) ->
            keywords.any { query.contains(it) }
        }?.second

    fun openApp(context: Context, appName: String): String {
        val pm = context.packageManager
        val query = appName.lowercase().trim()

        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val match = pm.queryIntentActivities(mainIntent, 0).firstOrNull { resolveInfo ->
                val label = resolveInfo.loadLabel(pm).toString().lowercase()
                val pkgName = resolveInfo.activityInfo.packageName.lowercase()
                label.contains(query) || pkgName.contains(query)
            }

            if (match != null) {
                val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    return "Abriendo ${match.loadLabel(pm)}, señor."
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying apps", e)
        }

        val fallbackPackage = resolveFallbackPackage(query)
        if (fallbackPackage != null) {
            val launchIntent = pm.getLaunchIntentForPackage(fallbackPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return "Abriendo $appName, señor."
            }
        }

        return "No pude encontrar la aplicación '$appName' instalada en este dispositivo, señor."
    }

    fun isAppInstalled(context: Context, appNameOrPackage: String): Boolean {
        val trimmed = appNameOrPackage.trim()
        val query = trimmed.lowercase()
        if (query.isBlank()) return false
        val pm = context.packageManager

        // 1. Direct package check
        try {
            if (pm.getLaunchIntentForPackage(trimmed) != null) return true
            pm.getPackageInfo(trimmed, 0)
            return true
        } catch (_: Exception) {}

        if (query != trimmed) {
            try {
                if (pm.getLaunchIntentForPackage(query) != null) return true
                pm.getPackageInfo(query, 0)
                return true
            } catch (_: Exception) {}
        }

        // 2. Query launcher activities
        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val match = pm.queryIntentActivities(mainIntent, 0).firstOrNull { resolveInfo ->
                val label = resolveInfo.loadLabel(pm).toString().lowercase()
                val pkgName = resolveInfo.activityInfo.packageName.lowercase()
                label == query || label.contains(query) || pkgName == query || pkgName.contains(query)
            }
            if (match != null) return true
        } catch (_: Exception) {}

        // 3. Shared fallback common package check
        val fallbackPackage = resolveFallbackPackage(query)
        if (fallbackPackage != null) {
            try {
                if (pm.getLaunchIntentForPackage(fallbackPackage) != null) return true
                pm.getPackageInfo(fallbackPackage, 0)
                return true
            } catch (_: Exception) {}
        }

        return false
    }
}
