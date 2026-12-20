package com.example.jarvisai.data.api.provider

import com.example.jarvisai.data.api.gemini.GeminiApiClient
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
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProviderValidationClientsTest {

    private lateinit var server: HttpServer
    private var port: Int = 0

    private var handler: ((String, String, Map<String, String>, String) -> Pair<Int, String>)? = null

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.rawPath + (exchange.requestURI.rawQuery?.let { "?$it" } ?: "")
            val method = exchange.requestMethod
            val headers = exchange.requestHeaders.entries.associate { (k, v) -> k.lowercase() to v.firstOrNull().orEmpty() }
            val body = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val (code, respBody) = handler?.invoke(method, path, headers, body)
                ?: (404 to "{\"error\":{\"message\":\"Not mocked\"}}")
            val bytes = respBody.toByteArray(Charsets.UTF_8)
            val contentType = if (respBody.startsWith("data:")) "text/event-stream" else "application/json"
            exchange.responseHeaders.set("Content-Type", contentType)
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun baseUrl(prefix: String = "") = "http://127.0.0.1:$port$prefix"

    @Test
    fun gemini_validKey_usesHeaderNotUrl_andParsesModels() = runBlocking {
        var capturedUrl = ""
        var capturedHeader: String? = null
        handler = { _, path, headers, _ ->
            capturedUrl = path
            capturedHeader = headers["x-goog-api-key"]
            200 to """{"models":[{"name":"models/gemini-3.6-flash"},{"name":"models/gemini-2.0-flash"}]}"""
        }

        val client = GeminiProviderClient(
            geminiApiClient = GeminiApiClient(baseUrl = "${baseUrl()}/models"),
            baseUrl = baseUrl()
        )
        val result = client.validateApiKey("AIzaFakeUnitTestKey1234567890")

        assertEquals(ValidationStatus.VALID, result.status)
        assertTrue(result.isValid)
        assertEquals(listOf("gemini-3.6-flash", "gemini-2.0-flash"), result.availableModels)
        assertEquals("AIzaFakeUnitTestKey1234567890", capturedHeader)
        assertFalse(capturedUrl.contains("AIzaFakeUnitTestKey1234567890"))
    }

    @Test
    fun gemini_400ApiKeyInvalid_mapsToInvalidKey() = runBlocking {
        handler = { _, _, _, _ ->
            400 to """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}"""
        }
        val client = GeminiProviderClient(baseUrl = baseUrl())
        val result = client.validateApiKey("AIzaBadKey00000000000000")
        assertEquals(ValidationStatus.INVALID_KEY, result.status)
        assertFalse(result.isValid)
    }

    @Test
    fun openAi_validAndErrorStatuses_classifiedAccurately() = runBlocking {
        val client = OpenAiProviderClient(baseUrl = baseUrl())

        // 200 Success
        handler = { _, path, headers, _ ->
            assertEquals("/models", path)
            assertEquals("Bearer sk-fake-openai-key-123", headers["authorization"])
            200 to """{"data":[{"id":"gpt-4o"},{"id":"gpt-4o-mini"}]}"""
        }
        val ok = client.validateApiKey("sk-fake-openai-key-123")
        assertEquals(ValidationStatus.VALID, ok.status)
        assertEquals(listOf("gpt-4o", "gpt-4o-mini"), ok.availableModels)

        // 401 Invalid key
        handler = { _, _, _, _ -> 401 to """{"error":{"message":"Incorrect API key provided","code":"invalid_api_key"}}""" }
        assertEquals(ValidationStatus.INVALID_KEY, client.validateApiKey("sk-bad").status)

        // 403 Insufficient permissions
        handler = { _, _, _, _ -> 403 to """{"error":{"message":"Organization does not have access"}}""" }
        assertEquals(ValidationStatus.INSUFFICIENT_PERMISSIONS, client.validateApiKey("sk-perm").status)

        // 429 Quota exceeded
        handler = { _, _, _, _ -> 429 to """{"error":{"message":"You exceeded your current quota","type":"insufficient_quota"}}""" }
        assertEquals(ValidationStatus.QUOTA_EXCEEDED, client.validateApiKey("sk-quota").status)

        // 429 Rate limited
        handler = { _, _, _, _ -> 429 to """{"error":{"message":"Rate limit reached for requests per min","type":"rate_limit_error"}}""" }
        assertEquals(ValidationStatus.RATE_LIMITED, client.validateApiKey("sk-rate").status)

        // Unknown error (422)
        handler = { _, _, _, _ -> 422 to """{"error":{"message":"Unprocessable entity payload"}}""" }
        assertEquals(ValidationStatus.UNKNOWN_ERROR, client.validateApiKey("sk-unk").status)
    }

    @Test
    fun anthropic_usesXApiKeyAndVersion_supportsFallbackAndMultimodal() = runBlocking {
        var sawXApiKey = ""
        var sawVersion = ""
        var capturedMessagesBody = ""
        handler = { method, path, headers, body ->
            sawXApiKey = headers["x-api-key"].orEmpty()
            sawVersion = headers["anthropic-version"].orEmpty()
            when {
                method == "GET" && path == "/models" -> 200 to """{"data":[{"id":"claude-3-5-sonnet-20241022"}]}"""
                method == "POST" && path == "/messages" -> {
                    capturedMessagesBody = body
                    200 to "data: {\"type\":\"content_block_delta\",\"delta\":{\"text\":\"Hola multimodal\"}}\n\n"
                }
                else -> 404 to "{}"
            }
        }

        val client = AnthropicProviderClient(baseUrl = baseUrl())
        val valid = client.validateApiKey("sk-ant-test-key-123456")
        assertEquals(ValidationStatus.VALID, valid.status)
        assertEquals("sk-ant-test-key-123456", sawXApiKey)
        assertEquals(AnthropicProviderClient.ANTHROPIC_VERSION, sawVersion)

        // Streaming multimodal payload includes image block when model supportsVision = true
        val model = CloudAiModel.findById("claude-3-5-sonnet-20241022")
        val chunks = client.streamCompletion(
            apiKey = "sk-ant-test-key-123456",
            model = model,
            prompt = "Describe esta imagen",
            history = emptyList(),
            settings = GenerationSettings(),
            imageBase64 = "ZmFrZUJhc2U2NA==",
            imageMimeType = "image/png"
        ).toList()

        assertEquals(listOf("Hola multimodal"), chunks)
        val parsedBody = org.json.JSONObject(capturedMessagesBody)
        val firstContent = parsedBody.getJSONArray("messages").getJSONObject(0).getJSONArray("content")
        val imageBlock = firstContent.getJSONObject(0)
        assertEquals("image", imageBlock.getString("type"))
        val source = imageBlock.getJSONObject("source")
        assertEquals("base64", source.getString("type"))
        assertEquals("image/png", source.getString("media_type"))
        assertEquals("ZmFrZUJhc2U2NA==", source.getString("data"))
    }

    @Test
    fun anthropic_fallbackToMessagesWhenModels404_andMapsPermissionError() = runBlocking {
        handler = { method, path, _, _ ->
            when {
                method == "GET" && path == "/models" -> 404 to """{"message":"not found"}"""
                method == "POST" && path == "/messages" -> 403 to """{"type":"error","error":{"type":"permission_error","message":"Account lacks access"}}"""
                else -> 404 to "{}"
            }
        }

        val client = AnthropicProviderClient(baseUrl = baseUrl())
        val result = client.validateApiKey("sk-ant-test-key-123456")
        assertEquals(ValidationStatus.INSUFFICIENT_PERMISSIONS, result.status)
    }

    @Test
    fun groq_validatesModels_andStripsImagesForNonVisionModels() = runBlocking {
        var capturedStreamBody = ""
        handler = { method, path, _, body ->
            when {
                method == "GET" && path == "/models" -> 200 to """{"data":[{"id":"openai/gpt-oss-120b"}]}"""
                method == "POST" && path == "/chat/completions" -> {
                    capturedStreamBody = body
                    200 to "data: {\"choices\":[{\"delta\":{\"content\":\"Texto sin imagen\"}}]}\n\ndata: [DONE]\n\n"
                }
                else -> 404 to "{}"
            }
        }

        val client = GroqProviderClient(baseUrl = baseUrl())
        val valid = client.validateApiKey("gsk_fake_test_key_123456")
        assertEquals(ValidationStatus.VALID, valid.status)

        val chunks = client.streamCompletion(
            apiKey = "gsk_fake_test_key_123456",
            model = CloudAiModel.findById("openai/gpt-oss-120b"),
            prompt = "Hola",
            history = emptyList(),
            settings = GenerationSettings(),
            imageBase64 = "SHOULD_NOT_BE_SENT",
            imageMimeType = "image/jpeg"
        ).toList()

        assertEquals(listOf("Texto sin imagen"), chunks)
        assertFalse(capturedStreamBody.contains("SHOULD_NOT_BE_SENT"))
        assertFalse(capturedStreamBody.contains("image_url"))
    }

    @Test
    fun openRouter_validatesViaAuthKeyEvenWhenModelsIsPublic() = runBlocking {
        handler = { _, path, headers, _ ->
            val auth = headers["authorization"].orEmpty()
            when (path) {
                // Public /models returns 200 regardless of key
                "/models" -> 200 to """{"data":[{"id":"anthropic/claude-3.5-sonnet"}]}"""
                "/auth/key" -> when {
                    auth == "Bearer sk-or-v1-valid" -> 200 to """{"data":{"limit":10.0,"limit_remaining":8.5}}"""
                    auth == "Bearer sk-or-v1-empty" -> 200 to """{"data":{"limit":5.0,"limit_remaining":0.0}}"""
                    else -> 401 to """{"error":{"message":"Invalid credentials"}}"""
                }
                else -> 404 to "{}"
            }
        }

        val client = OpenRouterProviderClient(baseUrl = baseUrl())
        assertEquals(ValidationStatus.INVALID_KEY, client.validateApiKey("sk-or-v1-wrong").status)
        assertEquals(ValidationStatus.QUOTA_EXCEEDED, client.validateApiKey("sk-or-v1-empty").status)

        val valid = client.validateApiKey("sk-or-v1-valid")
        assertEquals(ValidationStatus.VALID, valid.status)
        assertEquals(listOf("anthropic/claude-3.5-sonnet"), valid.availableModels)
    }

    @Test
    fun deepSeek_maps402InsufficientBalanceToQuotaExceeded_and200Valid() = runBlocking {
        val client = DeepSeekProviderClient(baseUrl = baseUrl())

        handler = { _, _, _, _ -> 402 to """{"error":{"message":"Insufficient Balance"}}""" }
        assertEquals(ValidationStatus.QUOTA_EXCEEDED, client.validateApiKey("sk-ds-empty").status)

        handler = { _, _, _, _ -> 200 to """{"data":[{"id":"deepseek-chat"},{"id":"deepseek-reasoner"}]}""" }
        val ok = client.validateApiKey("sk-ds-valid")
        assertEquals(ValidationStatus.VALID, ok.status)
        assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), ok.availableModels)
    }

    @Test
    fun nvidiaNim_probesChatCompletionsAfterModels_andDetectsModelUnavailable() = runBlocking {
        handler = { method, path, headers, body ->
            val auth = headers["authorization"].orEmpty()
            when {
                method == "GET" && path == "/models" ->
                    // Even if /models responds 200 publicly
                    200 to """{"data":[{"id":"nvidia/nemotron-3.5-lightning-30b"},{"id":"nvidia/nemotron-3-super-120b"}]}"""
                method == "POST" && path == "/chat/completions" -> when {
                    auth != "Bearer nvapi-valid-key" -> 401 to """{"detail":"Unauthorized Bearer token"}"""
                    body.contains("missing-model") -> 404 to """{"error":{"message":"Model not found"}}"""
                    else -> 200 to """{"choices":[{"message":{"content":"ok"}}]}"""
                }
                else -> 404 to "{}"
            }
        }

        val client = NvidiaNimProviderClient(baseUrl = baseUrl())
        assertEquals(ValidationStatus.INVALID_KEY, client.validateApiKey("nvapi-bad-key").status)
        assertEquals(
            ValidationStatus.MODEL_UNAVAILABLE,
            client.validateApiKey("nvapi-valid-key", testModelId = "nvidia/missing-model").status
        )

        val valid = client.validateApiKey("nvapi-valid-key")
        assertEquals(ValidationStatus.VALID, valid.status)
        assertEquals(2, valid.availableModels.size)
    }

    @Test
    fun customOpenAi_supportsLocalUrlWithoutKey_andRejectsInsecureRemoteHttp() = runBlocking {
        handler = { _, path, _, _ ->
            if (path == "/models") 200 to """{"data":[{"id":"llama3.2:latest"}]}""" else 404 to "{}"
        }

        val client = CustomOpenAiProviderClient()
        val okLocal = client.validateApiKey(apiKey = "", customBaseUrl = baseUrl())
        assertEquals(ValidationStatus.VALID, okLocal.status)
        assertEquals(listOf("llama3.2:latest"), okLocal.availableModels)

        val insecureRemote = client.validateApiKey(apiKey = "", customBaseUrl = "http://remote-server.example.com/v1")
        assertEquals(ValidationStatus.CONNECTION_ERROR, insecureRemote.status)

        val emptyUrl = client.validateApiKey(apiKey = "", customBaseUrl = "")
        assertEquals(ValidationStatus.CONNECTION_ERROR, emptyUrl.status)
    }

    @Test
    fun unreachablePort_returnsConnectionError_andErrorMessagesRedactSecrets() = runBlocking {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val unreachableClient = OpenAiProviderClient(baseUrl = "http://127.0.0.1:$unusedPort")
        val connResult = unreachableClient.validateApiKey("sk-secret-key-99999999")
        assertEquals(ValidationStatus.CONNECTION_ERROR, connResult.status)
        assertFalse(connResult.message.contains("sk-secret-key-99999999"))

        // Also test server echoing API key inside JSON error message
        handler = { _, _, _, _ ->
            401 to """{"error":{"message":"Invalid key sk-secret-key-99999999 with Bearer sk-secret-key-99999999"}}"""
        }
        val activeClient = OpenAiProviderClient(baseUrl = baseUrl())
        val sanitizedResult = activeClient.validateApiKey("sk-secret-key-99999999")
        assertEquals(ValidationStatus.INVALID_KEY, sanitizedResult.status)
        assertFalse(sanitizedResult.message.contains("sk-secret-key-99999999"))
        assertTrue(sanitizedResult.message.contains("[CREDENCIAL_OCULTA]"))
    }
}
