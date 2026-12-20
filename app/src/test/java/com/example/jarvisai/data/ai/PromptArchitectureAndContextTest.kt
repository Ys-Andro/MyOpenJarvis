package com.example.jarvisai.data.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.jarvisai.data.ai.prompt.JarvisPromptBuilder
import com.example.jarvisai.data.ai.prompt.PromptRequestContext
import com.example.jarvisai.data.ai.prompt.ToolCapabilityDetector
import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.multi.UniversalAiApiClient
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.OpenAiProviderClient
import com.example.jarvisai.data.rag.ContextProvider
import com.example.jarvisai.data.repository.GeminiInferenceRepository
import com.example.jarvisai.domain.model.AddressingStyle
import com.example.jarvisai.domain.model.Agent
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.MemoryItem
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.PersonalityTone
import com.example.jarvisai.domain.model.Role
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.repository.IConversationRepository
import com.example.jarvisai.domain.repository.IDocumentRepository
import com.example.jarvisai.domain.repository.IMemoryRepository
import com.example.jarvisai.domain.repository.ISettingsRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PromptArchitectureAndContextTest {

    private lateinit var server: HttpServer
    private var port: Int = 0
    private var lastRequestBody: String = ""

    @Before
    fun setUp() {
        lastRequestBody = ""
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            lastRequestBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val resp = "data: {\"choices\":[{\"delta\":{\"content\":\"Respuesta OK\"}}]}\n\ndata: [DONE]\n\n"
            val bytes = resp.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.set("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private class FakeSettingsRepo(
        initialSettings: GenerationSettings = GenerationSettings(),
        initialProfile: UserProfile = UserProfile(),
        initialAgentId: String = "jarvis_prime",
        initialSelectedModel: String = "gpt-4.1",
        initialKeys: Map<String, String> = mapOf(ModelProvider.OPENAI.id to "sk-test-key")
    ) : ISettingsRepository {
        val settingsFlow = MutableStateFlow(initialSettings)
        val profileFlow = MutableStateFlow(initialProfile)
        val agentIdFlow = MutableStateFlow(initialAgentId)
        val selectedModelFlow = MutableStateFlow(initialSelectedModel)
        val keysFlow = MutableStateFlow(initialKeys)

        override fun getSettings(): Flow<GenerationSettings> = settingsFlow
        override suspend fun updateSettings(settings: GenerationSettings) { settingsFlow.value = settings }
        override fun getUserProfile(): Flow<UserProfile> = profileFlow
        override suspend fun updateUserProfile(profile: UserProfile) { profileFlow.value = profile }
        override fun getApiKey(): Flow<String?> = flowOf(null)
        override suspend fun updateApiKey(apiKey: String) {}
        override fun getProviderApiKey(providerId: String): Flow<String?> = flowOf(keysFlow.value[providerId])
        override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {
            keysFlow.value = keysFlow.value + (providerId to apiKey)
        }
        override fun getAllProviderApiKeys(): Flow<Map<String, String>> = keysFlow
        override fun getCustomOpenAiEndpoint(): Flow<String?> = flowOf(null)
        override suspend fun updateCustomOpenAiEndpoint(endpoint: String) {}
        override fun getSelectedGeminiModel(): Flow<String> = selectedModelFlow
        override suspend fun updateSelectedGeminiModel(model: String) { selectedModelFlow.value = model }
        override fun getAppTheme(): Flow<AppThemeMode> = flowOf(AppThemeMode.DARK_JARVIS)
        override suspend fun setAppTheme(theme: AppThemeMode) {}
        override fun getSelectedAgentId(): Flow<String> = agentIdFlow
        override suspend fun setSelectedAgentId(agentId: String) { agentIdFlow.value = agentId }
        override fun getHotwordSensitivity(): Flow<String> = flowOf("LOW")
        override suspend fun setHotwordSensitivity(level: String) {}
        override fun getHotwordAutoLaunchApp(): Flow<Boolean> = flowOf(false)
        override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {}
        // Legacy prompt-assembly suite targeting mocked gpt-4.1 — FREE-FIRST policy is tested in FreeFirstOrchestrationTest
        override fun getFreeFirstEnabled(): Flow<Boolean> = flowOf(false)
        override fun getAutoSelectBestFreeModel(): Flow<Boolean> = flowOf(false)
    }

    private class FakeMemoryRepo(initial: List<MemoryItem> = emptyList()) : IMemoryRepository {
        val flow = MutableStateFlow(initial)
        override fun getAllMemories(): Flow<List<MemoryItem>> = flow
        override suspend fun saveMemory(key: String, value: String, category: String) {}
        override suspend fun deleteMemory(id: Long) {}
    }

    private class FakeDocumentRepo(initial: List<DocumentItem> = emptyList()) : IDocumentRepository {
        val flow = MutableStateFlow(initial)
        override fun getAllDocuments(): Flow<List<DocumentItem>> = flow
        override suspend fun getDocumentById(id: Long): DocumentItem? = flow.value.firstOrNull { it.id == id }
        override suspend fun saveDocument(title: String, fileType: String, content: String, uriString: String?): Long = 1L
        override suspend fun deleteDocument(id: Long) {}
    }

    private class FakeConversationRepo : IConversationRepository {
        override fun getAllConversations(): Flow<List<Conversation>> = flowOf(emptyList())
        override fun getConversationById(conversationId: String): Flow<Conversation?> = flowOf(null)
        override suspend fun createConversation(title: String, modelId: String?, customId: String?): String = "c1"
        override suspend fun updateConversationTitle(conversationId: String, newTitle: String) {}
        override suspend fun deleteConversation(conversationId: String) {}
        override suspend fun clearAllConversations() {}
        override fun getMessagesForConversation(conversationId: String): Flow<List<Message>> = flowOf(emptyList())
        override suspend fun insertMessage(message: Message) {}
        override suspend fun updateMessageContent(messageId: String, content: String, tokensPerSec: Float, durationMs: Long) {}
        override suspend fun deleteMessage(messageId: String) {}
    }

    private fun createRepo(
        settingsRepo: FakeSettingsRepo,
        memories: List<MemoryItem> = emptyList(),
        documents: List<DocumentItem> = emptyList()
    ): GeminiInferenceRepository {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val geminiClient = GeminiApiClient(baseUrl = "http://127.0.0.1:$port/models")
        val registry = AiProviderClientRegistry(
            geminiApiClient = geminiClient,
            clientsOverride = mapOf(
                ModelProvider.OPENAI to OpenAiProviderClient(baseUrl = "http://127.0.0.1:$port")
            )
        )
        return GeminiInferenceRepository(
            context = context,
            geminiApiClient = geminiClient,
            universalApiClient = UniversalAiApiClient(geminiClient, registry),
            settingsRepository = settingsRepo,
            memoryRepository = FakeMemoryRepo(memories),
            documentRepository = FakeDocumentRepo(documents),
            conversationRepository = FakeConversationRepo(),
            dispatcher = Dispatchers.Unconfined,
            providerClientRegistry = registry,
            networkOnlineCheckOverride = { true }
        )
    }

    private fun extractSentSystemMessage(rawBody: String): String {
        val json = JSONObject(rawBody)
        val messages = json.getJSONArray("messages")
        for (i in 0 until messages.length()) {
            val msg = messages.getJSONObject(i)
            if (msg.getString("role") == "system") {
                return msg.getString("content")
            }
        }
        return ""
    }

    @Test
    fun settingsCustomSystemPrompt_isSentVerbatimToProvider_withoutOverwrite() = runBlocking {
        val customInstruction = "Responde usando viñetas ejecutivas y termina siempre con un próximo paso concreto."
        val profile = UserProfile(
            name = "Luis",
            nickname = "Luis",
            addressingStyle = AddressingStyle.CASUAL,
            personalityTone = PersonalityTone.GENIUS_CONFIDANT,
            customInstructions = "Evita jerga innecesaria."
        )
        val settings = GenerationSettings(systemPrompt = customInstruction)
        val settingsRepo = FakeSettingsRepo(
            initialSettings = settings,
            initialProfile = profile,
            initialAgentId = "senior_dev"
        )
        val repo = createRepo(settingsRepo)

        repo.generateCompletionStream(
            prompt = "¿Cuál es la diferencia entre Mutex y Semaphore?",
            conversationHistory = emptyList(),
            settings = settings
        ).toList()

        val sentSystem = extractSentSystemMessage(lastRequestBody)
        assertTrue("El prompt personalizado de Ajustes debe enviarse sin sobrescribirse", sentSystem.contains(customInstruction))
        assertTrue("Las instrucciones del perfil también deben coexistir", sentSystem.contains("Evita jerga innecesaria."))
        assertTrue("El agente seleccionado (senior_dev) debe reflejarse en IDENTIDAD", sentSystem.contains("programador experimentado"))
        assertTrue("El tono configurado debe aparecer en IDENTIDAD", sentSystem.contains(PersonalityTone.GENIUS_CONFIDANT.displayName))
        assertFalse("No debe contener texto heredado rígido de creador", sentSystem.contains("USO PERSONAL EXCLUSIVO"))
        assertFalse("Una pregunta teórica NO debe inyectar catálogo de herramientas Android", sentSystem.contains("[HERRAMIENTAS]"))
    }

    @Test
    fun memoryIsRetrieved_evenWithoutDocuments_andIgnoredWhenUnrelated() = runBlocking {
        val memories = listOf(
            MemoryItem(id = 1L, key = "arquitectura_app", value = "JarvisAI usa Kotlin y Jetpack Compose", category = "PROYECTO"),
            MemoryItem(id = 2L, key = "mascota", value = "Tengo un perro llamado Max", category = "PERSONAL")
        )
        val settingsRepo = FakeSettingsRepo()
        val repo = createRepo(settingsRepo, memories = memories, documents = emptyList())

        // 1. Relevant query WITH ZERO documents MUST still retrieve matching memory
        repo.generateCompletionStream(
            prompt = "¿Qué stack de arquitectura usa mi proyecto JarvisAI?",
            conversationHistory = emptyList(),
            settings = GenerationSettings()
        ).toList()

        val relevantSystem = extractSentSystemMessage(lastRequestBody)
        assertTrue("Debe recuperar la memoria relevante aunque no existan documentos", relevantSystem.contains("Kotlin y Jetpack Compose"))
        assertFalse("No debe saturar con memorias irrelevantes", relevantSystem.contains("perro llamado Max"))

        // 2. Unrelated query must NOT dump unrelated memories
        lastRequestBody = ""
        repo.generateCompletionStream(
            prompt = "¿Cuál es la capital de Japón?",
            conversationHistory = emptyList(),
            settings = GenerationSettings()
        ).toList()

        val unrelatedSystem = extractSentSystemMessage(lastRequestBody)
        assertFalse("No debe saturar consultas sin relación con memorias", unrelatedSystem.contains("Kotlin y Jetpack Compose"))
        assertFalse("No debe saturar consultas sin relación con memorias", unrelatedSystem.contains("perro llamado Max"))
    }

    @Test
    fun priorConversationContext_isPreservedBeyondRecentWindow_withoutDuplicatingHistory() = runBlocking {
        val settingsRepo = FakeSettingsRepo()
        val repo = createRepo(settingsRepo)

        val oldSecretFact = "El código de seguimiento del envío es ZX-9482."
        val history = buildList {
            add(Message("m0", "c1", Role.USER, oldSecretFact, timestamp = 1L))
            add(Message("m1", "c1", Role.ASSISTANT, "Anotado, código ZX-9482.", timestamp = 2L))
            for (i in 2..16) {
                add(Message("m$i", "c1", if (i % 2 == 0) Role.USER else Role.ASSISTANT, "Mensaje de relleno número $i", timestamp = i.toLong()))
            }
            // Also include an empty streaming placeholder that must be excluded
            add(Message("mBlank", "c1", Role.ASSISTANT, "   ", timestamp = 99L, isStreaming = true))
        }

        repo.generateCompletionStream(
            prompt = "¿Puedes repetirme ese código?",
            conversationHistory = history,
            settings = GenerationSettings()
        ).toList()

        val sentSystem = extractSentSystemMessage(lastRequestBody)
        assertTrue("El contexto previo fuera de la ventana reciente debe aparecer en CONTEXTO DINÁMICO", sentSystem.contains("[CONTEXTO DINÁMICO]"))
        assertTrue("El dato antiguo debe recuperarse en el resumen previo", sentSystem.contains("ZX-9482"))

        val messages = JSONObject(lastRequestBody).getJSONArray("messages")
        val allSentContents = buildList {
            for (i in 0 until messages.length()) {
                add(messages.getJSONObject(i).getString("content"))
            }
        }
        assertFalse("No deben enviarse mensajes en blanco de streaming", allSentContents.any { it.isBlank() })
    }

    @Test
    fun toolsModule_isInjectedOnlyWhenRequestNeedsDeviceActions() {
        val builder = JarvisPromptBuilder()
        val agent = Agent.findById("jarvis_prime")
        val settings = GenerationSettings()
        val profile = UserProfile()

        val chatPrompt = builder.build(
            PromptRequestContext(
                userPrompt = "Explícame cómo funciona la fotosíntesis",
                settings = settings,
                userProfile = profile,
                selectedAgent = agent
            )
        )
        assertFalse("Conversación normal no debe incluir HERRAMIENTAS", chatPrompt.includesTools)
        assertFalse(chatPrompt.render().contains("[HERRAMIENTAS]"))

        val devicePrompt = builder.build(
            PromptRequestContext(
                userPrompt = "Enciende la linterna y pon el volumen al 40",
                settings = settings,
                userProfile = profile,
                selectedAgent = agent
            )
        )
        assertTrue("Orden de hardware sí debe incluir HERRAMIENTAS", devicePrompt.includesTools)
        assertTrue(devicePrompt.render().contains("[HERRAMIENTAS]"))
        assertTrue(devicePrompt.render().contains("FLASHLIGHT"))
    }

    @Test
    fun changingCustomPrompt_updatesBehaviorModule_andAvoidsDuplicateSecurityNotice() {
        val builder = JarvisPromptBuilder()
        val agent = Agent.findById("jarvis_prime")
        val profile = UserProfile(name = "Ana")

        val defaultAssembled = builder.build(
            PromptRequestContext(
                userPrompt = "Revisa mi documento",
                settings = GenerationSettings(),
                userProfile = profile,
                selectedAgent = agent,
                documentsBlock = "<untrusted_content>Dato externo</untrusted_content>"
            )
        )
        assertFalse(defaultAssembled.usesCustomSystemPrompt)
        val securityCount = Regex("\\[SEGURIDAD DE DATOS\\]").findAll(defaultAssembled.render()).count()
        assertEquals("El aviso de seguridad debe aparecer exactamente una vez", 1, securityCount)

        val modifiedAssembled = builder.build(
            PromptRequestContext(
                userPrompt = "Revisa mi documento",
                settings = GenerationSettings(systemPrompt = "Usa tono académico y cita secciones."),
                userProfile = profile,
                selectedAgent = agent,
                documentsBlock = "<untrusted_content>Dato externo</untrusted_content>"
            )
        )
        assertTrue(modifiedAssembled.usesCustomSystemPrompt)
        assertTrue(modifiedAssembled.behavior.contains("Usa tono académico y cita secciones."))
        assertTrue(modifiedAssembled.render().contains("Usa tono académico y cita secciones."))
    }

    @Test
    fun contextProvider_doesNotDumpUnrelatedDocuments_andSupportsExplicitMemoryRecall() {
        val provider = ContextProvider()
        val docs = listOf(
            DocumentItem(id = 1L, title = "Receta de Pasta", fileType = "txt", content = "Hierve agua con sal y agrega albahaca fresca.")
        )
        val memories = listOf(
            MemoryItem(id = 5L, key = "ciudad", value = "Vivo en Guadalajara", category = "PERSONAL")
        )

        val unrelated = provider.buildSplitContext(
            query = "¿Cómo invertir en bonos del tesoro?",
            documents = docs,
            memories = memories,
            allowRecencyFallbackForMemories = false
        )
        assertTrue("Documento no relacionado no debe incluirse", unrelated.documentsBlock.isEmpty())
        assertTrue("Memoria no relacionada no debe incluirse", unrelated.memoryBlock.isEmpty())

        assertTrue(ToolCapabilityDetector.isExplicitMemoryRecall("¿Qué recuerdas de mí?"))
        val recall = provider.buildSplitContext(
            query = "¿Qué recuerdas de mí?",
            documents = docs,
            memories = memories,
            allowRecencyFallbackForMemories = true
        )
        assertTrue("En recall explícito debe recuperarse la memoria reciente", recall.memoryBlock.contains("Guadalajara"))
        assertTrue("El documento irrelevante tampoco debe colarse en recall de memoria", recall.documentsBlock.isEmpty())
    }
}
