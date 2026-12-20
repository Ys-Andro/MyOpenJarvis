package com.example.jarvisai.data.ai.prompt

import com.example.jarvisai.data.action.SemanticIntentInterpreter
import com.example.jarvisai.domain.model.Message

/**
 * Decides deterministically whether Module F (device tools & action schema)
 * and Module D (persistent memory / RAG retrieval) should be activated
 * for a given turn, avoiding prompt bloat on ordinary conversation.
 */
object ToolCapabilityDetector {

    private val PURE_GREETINGS = listOf(
        "hola", "buenos dias", "buenas tardes", "buenas noches",
        "hey", "que tal", "como estas", "hi", "hello", "gracias", "adios", "hasta luego"
    )

    private val TOOL_INTENT_KEYWORDS = listOf(
        // Hardware & system controls
        "linterna", "antorcha", "flash", "torch", "luz del telefono", "enciende la luz", "apaga la luz", "oscuro", "obscuro", "ilumina",
        "volumen", "sonido", "silencia", "silencio", "mute", "mutear", "mutea", "mutealo", "sube el audio", "baja el audio",
        "bateria", "pila", "carga", "energia", "porcentaje",
        "vibra", "vibrar", "vibracion",
        "bloquea la pantalla", "bloquear pantalla", "apaga la pantalla",
        // Time & scheduling
        "alarma", "despiertame", "temporizador", "timer", "cronometro", "cuenta regresiva", "avisame en", "avisame dentro",
        "recordatorio", "recuerdame", "programa", "automatiza", "cancela la automatizacion",
        "que hora es", "hora actual", "fecha de hoy", "que dia es",
        // Apps, communication & web
        "abre ", "abrir ", "inicia ", "lanza ", "pon musica", "ponme musica", "reproduce", "spotify",
        "youtube", "maps", "navega", "como llegar", "direccion",
        "llama", "llamar", "llamada", "marca a", "telefono",
        "whatsapp", "wasap", "watsap", "envia un mensaje", "escribele a", "manda mensaje",
        "busca en internet", "busca en la web", "busca en google", "abre la url", "abre el enlace", "abre este link",
        // System settings & navigation
        "ajustes", "configuracion", "wifi", "wi-fi", "bluetooth", "accesibilidad",
        "pantalla de inicio", "volver atras", "recientes", "panel de notificaciones", "ajustes rapidos",
        "desliza abajo", "desliza arriba", "scroll", "haz click", "presiona", "toca en", "escribe en pantalla",
        // Screen & notifications
        "notificaciones", "avisos nuevos", "captura de pantalla", "screenshot", "pantallazo",
        "lee la pantalla", "que hay en la pantalla", "mira la pantalla", "analiza la pantalla",
        // Memory persistence actions
        "guarda en memoria", "guarda esto", "recuerda que", "recuerda mi", "anota que", "memoriza",
        "olvida que", "borra de memoria", "elimina de memoria", "borra el recuerdo", "elimina el recuerdo",
        // Agent orchestration / explicit tool markers
        "[jarvis agent planner]", "[agent replanning]", "[jarvis_action"
    )

    private val CONTEXTUAL_FOLLOW_UPS = listOf(
        "apagala", "enciendela", "subelo", "bajalo", "hazlo de nuevo", "repite eso", "lo mismo", "ahora desactivalo"
    )

    private val MEMORY_RECALL_SIGNALS = listOf(
        "recuerdas", "te acuerdas", "sabes de mi", "mi perfil", "mis preferencias",
        "mis metas", "mi proyecto", "mi trabajo", "como quedamos", "antes te dije",
        "mencione", "guardado", "memoria", "documento", "archivo", "nota"
    )

    /**
     * Returns true only when the current request (or a short contextual follow-up)
     * warrants injecting the Android device action catalog (Module F).
     */
    fun needsDeviceTools(
        prompt: String,
        history: List<Message> = emptyList(),
        override: Boolean? = null
    ): Boolean {
        if (override != null) return override
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return false

        val normalized = SemanticIntentInterpreter.normalize(trimmed)
        if (containsToolSignal(normalized)) return true

        // Allow short elliptical follow-ups if the immediately preceding turn involved a device action
        if (normalized.length <= 32 && CONTEXTUAL_FOLLOW_UPS.any { containsPhrase(normalized, it) }) {
            val recentTail = history.takeLast(2).joinToString(" ") { it.content }
            val recentNorm = SemanticIntentInterpreter.normalize(recentTail)
            if (recentTail.contains("[JARVIS_ACTION") ||
                recentTail.contains("✓ ") ||
                containsToolSignal(recentNorm)
            ) {
                return true
            }
        }
        return false
    }

    private fun containsToolSignal(normalized: String): Boolean {
        if (TOOL_INTENT_KEYWORDS.any { containsPhrase(normalized, it) }) return true
        return false
    }

    private fun containsPhrase(haystack: String, phrase: String): Boolean {
        val clean = phrase.trim()
        if (clean.isEmpty()) return false
        if (clean.startsWith("[")) return haystack.contains(clean)
        val regex = Regex("(^|[^\\p{L}\\p{Nd}])${Regex.escape(clean)}([^\\p{L}\\p{Nd}]|$)")
        return regex.containsMatchIn(haystack)
    }

    /**
     * Returns true when the prompt is a pure short greeting or closing phrase
     * that doesn't need persistent memory/RAG lookup.
     */
    fun isPureGreetingOrFiller(prompt: String): Boolean {
        val normalized = SemanticIntentInterpreter.normalize(prompt)
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), "")
            .trim()
        if (normalized.isEmpty()) return true
        if (normalized.length > 28) return false
        return PURE_GREETINGS.any { normalized == it || normalized == "$it jarvis" }
    }

    /**
     * Returns true when the user is explicitly asking Jarvis to recall personal facts,
     * memories, or prior stored context even if specific keywords aren't repeated.
     */
    fun isExplicitMemoryRecall(prompt: String): Boolean {
        val normalized = SemanticIntentInterpreter.normalize(prompt)
        return MEMORY_RECALL_SIGNALS.any { normalized.contains(it) }
    }

    /**
     * Builds the compact, single-source-of-truth device tools specification (Module F).
     */
    fun buildCompactToolsBlock(): String = """
        [HERRAMIENTAS]
        Solo cuando el usuario pida explícitamente una acción en el dispositivo en su mensaje actual, inicia tu respuesta con el bloque JSON y añade una confirmación breve:
        [JARVIS_ACTION: {"action":"NOMBRE", ...parámetros}]
        No repitas acciones de turnos anteriores ni ejecutes capturas o lectura de pantalla por iniciativa propia.
        Acciones disponibles:
        - Hardware/Sistema: FLASHLIGHT(enable), VOLUME(level:0-100), MUTE, BATTERY_STATUS, VIBRATE(durationMs), LOCK_SCREEN
        - Tiempo/Agenda: GET_CURRENT_DATETIME, SET_ALARM(hour, minute, message), SET_TIMER(seconds, message), SCHEDULE_ACTION
        - Apps/Web/Comms: OPEN_APP(appName), CALL(number), WHATSAPP_MESSAGE(phone, message), WEB_SEARCH(query), OPEN_URL(url), MAPS_NAVIGATE, YOUTUBE_SEARCH, SPOTIFY_PLAY
        - Pantalla/Notificaciones: READ_NOTIFICATIONS, SCREENSHOT, READ_SCREEN, HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, SCROLL_DOWN, SCROLL_UP, CLICK_TEXT(text), TYPE_TEXT(text)
        - Ajustes: OPEN_SETTINGS, OPEN_WIFI, OPEN_BLUETOOTH, OPEN_ACCESSIBILITY_SETTINGS
        - Memoria: SAVE_MEMORY(key, value, category), DELETE_MEMORY(id)
    """.trimIndent()
}
