package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ValidationStatus
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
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

/**
 * Audit tests using a LOCAL HttpServer mock (NOT live external provider APIs).
 * Explicitly checks edge cases flagged during QA audit.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenAiSseAndCustomModelAuditTest {

    private lateinit var server: HttpServer
    private var port: Int = 0
    private var lastRequestBody: String = ""
    private var responseCode: Int = 200
    private var responseContentType: String = "application/json"
    private var responseBody: String = "{}"

    @Before
    fun setUp() {
        lastRequestBody = ""
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            lastRequestBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val bytes = responseBody.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.set("Content-Type", responseContentType)
            exchange.sendResponseHeaders(responseCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun baseUrl(): String = "http://127.0.0.1:$port/v1"

    @Test
    fun openAiSseStream_withJsonNullContent_shouldNotEmitLiteralNullString() = runBlocking {
        responseContentType = "text/event-stream"
        responseBody = listOf(
            """data: {"choices":[{"delta":{"role":"assistant","content":null}}]}""",
            """data: {"choices":[{"delta":{"content":"Hola"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n\n") + "\n\n"

        val model = CloudAiModel(
            id = "gpt-4o-mini",
            provider = ModelProvider.OPENAI,
            name = "GPT Test",
            description = "Modelo local simulado",
            supportsVision = true
        )
        val chunks = OpenAiCompatibleSupport.streamChatCompletions(
            provider = ModelProvider.OPENAI,
            baseUrl = baseUrl(),
            apiKey = "sk-test-local-mock-key",
            model = model,
            prompt = "Hola",
            history = emptyList(),
            settings = GenerationSettings(),
            allowMultimodalForModel = false
        ).toList()

        val combined = chunks.joinToString("")
        assertFalse(
            "SSE no debe emitir la cadena literal 'null' cuando delta.content es JSON null; emitido='$combined'",
            combined.contains("null")
        )
        assertEquals("Hola", combined)
    }

    @Test
    fun customOpenAiClient_currentlySendsLiteralCustomPrefix_inChatRequest() = runBlocking {
        responseContentType = "text/event-stream"
        responseBody = """data: {"choices":[{"delta":{"content":"ok"}}]}""" + "\n\ndata: [DONE]\n\n"

        val model = CloudAiModel(
            id = "custom/default",
            provider = ModelProvider.CUSTOM_OPENAI,
            name = "Custom Default",
            description = "Endpoint local simulado"
        )
        OpenAiCompatibleSupport.streamChatCompletions(
            provider = ModelProvider.CUSTOM_OPENAI,
            baseUrl = baseUrl(),
            apiKey = "",
            model = model,
            prompt = "test",
            history = emptyList(),
            settings = GenerationSettings(),
            allowMultimodalForModel = false
        ).toList()

        // Verifies the ACTUAL observed behavior (audit finding: prefix is NOT stripped)
        val parsedModel = org.json.JSONObject(lastRequestBody).getString("model")
        assertEquals(
            "Audit record: currently sends literal 'custom/default' in body",
            "custom/default",
            parsedModel
        )
    }

    @Test
    fun geminiProviderClient_modelsEndpoint_includesNonGenerateContentModels_auditCheck() = runBlocking {
        responseContentType = "application/json"
        responseBody = """
            {
              "models": [
                {"name": "models/gemini-2.5-flash", "supportedGenerationMethods": ["generateContent"]},
                {"name": "models/text-embedding-004", "supportedGenerationMethods": ["embedContent"]}
              ]
            }
        """.trimIndent()

        val client = GeminiProviderClient(baseUrl = "http://127.0.0.1:$port")
        val result = client.validateApiKey("AIzaTestMockKey1234567890")
        assertEquals(ValidationStatus.VALID, result.status)
        assertTrue(result.availableModels.contains("gemini-2.5-flash"))
        // Audit check: verifies embedding model is currently NOT filtered out by supportedGenerationMethods
        assertTrue(
            "Audit finding: text-embedding-004 should ideally be filtered out; returned=${result.availableModels}",
            result.availableModels.contains("text-embedding-004")
        )
    }

    @Test
    fun customOpenAiClient_models404_withoutTestModelId_failsInsteadOfProbingChat() = runBlocking {
        responseCode = 404
        responseContentType = "application/json"
        responseBody = """{"error":{"message":"Not Found"}}"""

        val client = CustomOpenAiProviderClient()
        val result = client.validateApiKey(
            apiKey = "",
            customBaseUrl = baseUrl(),
            testModelId = null
        )
        assertEquals(ValidationStatus.CONNECTION_ERROR, result.status)
    }
}
