package com.example.jarvisai.data.api.provider

import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.gemini.GeminiGenerationConfig
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ValidationStatus
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/**
 * Integration tests against a LOCAL mocked HttpServer (NOT live external provider APIs).
 * Verifies official endpoint specs, per-model vision, reasoning params, Anthropic 2026-10-21,
 * HTTP error matrix (400/401/403/404/408/413/429/500/502/503/504/529), bounded retries, and secret redaction.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProviderRepairIntegrationTest {

    private data class RecordedCall(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String
    )

    private data class MockReply(
        val code: Int,
        val body: String,
        val contentType: String = if (body.startsWith("data:")) "text/event-stream" else "application/json",
        val extraHeaders: Map<String, String> = emptyMap()
    )

    private lateinit var server: HttpServer
    private var port: Int = 0
    private val calls = Collections.synchronizedList(mutableListOf<RecordedCall>())
    private var handler: ((RecordedCall) -> MockReply)? = null

    @Before
    fun setUp() {
        calls.clear()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            val headers = exchange.requestHeaders.entries.associate { (k, v) ->
                k.lowercase() to v.firstOrNull().orEmpty()
            }
            val body = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val call = RecordedCall(
                method = exchange.requestMethod,
                path = exchange.requestURI.rawPath + (exchange.requestURI.rawQuery?.let { "?$it" } ?: ""),
                headers = headers,
                body = body
            )
            calls.add(call)
            val reply = handler?.invoke(call) ?: MockReply(404, """{"error":{"message":"Not mocked"}}""")
            val bytes = reply.body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.set("Content-Type", reply.contentType)
            reply.extraHeaders.forEach { (k, v) -> exchange.responseHeaders.set(k, v) }
            exchange.sendResponseHeaders(reply.code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun baseUrl(suffix: String = ""): String = "http://127.0.0.1:$port$suffix"

    @Test
    fun deepSeek_officialBaseUrlHasNoV1_andPerModelVisionWorks() = runBlocking {
        assertEquals("https://api.deepseek.com", ModelProvider.DEEPSEEK.defaultEndpoint)
        assertFalse(ModelProvider.DEEPSEEK.defaultEndpoint.endsWith("/v1"))

        val flash = ModelRegistry.findByIdOrNull("deepseek-flash")
        val pro = ModelRegistry.findByIdOrNull("deepseek-v4-pro")
        assertNotNull(flash)
        assertNotNull(pro)
        assertTrue("deepseek-flash debe soportar visión", flash!!.supportsImages)
        assertFalse("deepseek-v4-pro debe ser solo texto", pro!!.supportsImages)

        handler = {
            MockReply(
                200,
                """data: {"choices":[{"delta":{"content":"vision ok"}}]}""" + "\n\ndata: [DONE]\n\n"
            )
        }

        val client = DeepSeekProviderClient(baseUrl = baseUrl())
        assertTrue(client.capabilities.supportsMultimodal)

        // deepseek-flash MUST send image_url base64
        calls.clear()
        val flashOut = client.streamCompletion(
            apiKey = "sk-deepseek-mock-key",
            model = flash,
            prompt = "Describe",
            history = emptyList(),
            settings = GenerationSettings(),
            imageBase64 = "aW1hZ2VfZGF0YQ==",
            imageMimeType = "image/png"
        ).toList().joinToString("")
        assertEquals("vision ok", flashOut)
        assertEquals("/chat/completions", calls.single().path)
        assertTrue(calls.single().body.contains("image_url"))
        assertTrue(calls.single().body.contains("aW1hZ2VfZGF0YQ=="))

        // deepseek-v4-pro MUST NOT send image_url even when image bytes are passed
        calls.clear()
        client.streamCompletion(
            apiKey = "sk-deepseek-mock-key",
            model = pro,
            prompt = "Describe",
            history = emptyList(),
            settings = GenerationSettings(),
            imageBase64 = "SHOULD_BE_OMITTED",
            imageMimeType = "image/png"
        ).toList()
        assertFalse(calls.single().body.contains("image_url"))
        assertFalse(calls.single().body.contains("SHOULD_BE_OMITTED"))
    }

    @Test
    fun groq_retiredModelsMarkedDeprecated_andQwen38ActiveMultimodal() {
        val qwen38 = ModelRegistry.findByIdOrNull("qwen/qwen3.8-27b")
        val qwen36 = ModelRegistry.findByIdOrNull("qwen/qwen3.6-27b")
        val llama8b = ModelRegistry.findByIdOrNull("llama-3.1-8b-instant")

        assertNotNull(qwen38)
        assertEquals(ModelAvailabilityStatus.ACTIVE, qwen38!!.availabilityStatus)
        assertTrue(qwen38.supportsImages)

        assertNotNull(qwen36)
        assertEquals(ModelAvailabilityStatus.DEPRECATED, qwen36!!.availabilityStatus)
        assertEquals("qwen/qwen3.8-27b", qwen36.replacementModelId)

        assertNotNull(llama8b)
        assertEquals(ModelAvailabilityStatus.DEPRECATED, llama8b!!.availabilityStatus)
        assertEquals("openai/gpt-oss-20b", llama8b.replacementModelId)
    }

    @Test
    fun anthropic_usesVersion20261021_omitsSamplingParams_handlesNullDelta_andRetries529() = runBlocking {
        assertEquals("2026-10-21", AnthropicProviderClient.ANTHROPIC_VERSION)

        val attemptCounter = AtomicInteger(0)
        handler = {
            if (attemptCounter.getAndIncrement() == 0) {
                MockReply(529, """{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}""")
            } else {
                MockReply(
                    200,
                    listOf(
                        """data: {"type":"content_block_delta","delta":{"type":"text_delta","text":null}}""",
                        """data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Claude OK"}}"""
                    ).joinToString("\n\n") + "\n\n"
                )
            }
        }

        val client = AnthropicProviderClient(baseUrl = baseUrl())
        val model = ModelRegistry.findByIdOrNull("claude-sonnet-5-5")!!
        val out = client.streamCompletion(
            apiKey = "sk-ant-mock-key-123456",
            model = model,
            prompt = "Hola",
            history = emptyList(),
            settings = GenerationSettings(temperature = 0.7f, topP = 0.9f, topK = 40)
        ).toList().joinToString("")

        assertEquals("Claude OK", out)
        assertEquals(2, calls.size)
        val firstCall = calls.first()
        assertEquals("2026-10-21", firstCall.headers["anthropic-version"])
        assertEquals("sk-ant-mock-key-123456", firstCall.headers["x-api-key"])
        val json = JSONObject(firstCall.body)
        assertFalse("No debe enviar temperature en Anthropic 2026-10-21", json.has("temperature"))
        assertFalse("No debe enviar top_p en Anthropic 2026-10-21", json.has("top_p"))
        assertFalse("No debe enviar top_k en Anthropic 2026-10-21", json.has("top_k"))
    }

    @Test
    fun openAi_reasoningModel_usesMaxCompletionTokensAndOmitsTemperatureAndTopP() = runBlocking {
        handler = {
            MockReply(200, """data: {"choices":[{"delta":{"content":"Reasoning OK"}}]}""" + "\n\ndata: [DONE]\n\n")
        }

        val client = OpenAiProviderClient(baseUrl = baseUrl())
        val reasoningModel = CloudAiModel(
            id = "o3-mini",
            provider = ModelProvider.OPENAI,
            name = "o3-mini",
            description = "Modelo de razonamiento"
        )
        val out = client.streamCompletion(
            apiKey = "sk-openai-mock-123",
            model = reasoningModel,
            prompt = "Resuelve 2+2",
            history = emptyList(),
            settings = GenerationSettings(temperature = 0.6f, topP = 0.85f, maxTokens = 1024)
        ).toList().joinToString("")

        assertEquals("Reasoning OK", out)
        val json = JSONObject(calls.single().body)
        assertEquals("o3-mini", json.getString("model"))
        assertEquals(1024, json.getInt("max_completion_tokens"))
        assertFalse(json.has("max_tokens"))
        assertFalse(json.has("temperature"))
        assertFalse(json.has("top_p"))
    }

    @Test
    fun openRouter_sendsRequiredRefererAndTitleHeaders() = runBlocking {
        handler = {
            MockReply(200, """data: {"choices":[{"delta":{"content":"OR ok"}}]}""" + "\n\ndata: [DONE]\n\n")
        }
        val client = OpenRouterProviderClient(baseUrl = baseUrl())
        val model = ModelRegistry.findByIdOrNull("openrouter/auto")!!
        val out = client.streamCompletion(
            apiKey = "sk-or-v1-mock",
            model = model,
            prompt = "Ping",
            history = emptyList(),
            settings = GenerationSettings()
        ).toList().joinToString("")
        assertEquals("OR ok", out)
        val hdrs = calls.single().headers
        assertEquals("Bearer sk-or-v1-mock", hdrs["authorization"])
        assertEquals("https://jarvis.ai", hdrs["http-referer"])
        assertEquals("Jarvis AI", hdrs["x-title"])
    }

    @Test
    fun nvidiaNim_probeFallback_skipsNonChatModels() = runBlocking {
        var probedModel = ""
        handler = { req ->
            when {
                req.method == "GET" && req.path == "/models" -> MockReply(
                    200,
                    """{"data":[{"id":"nvidia/nv-embedqa-e5-v5"},{"id":"nvidia/llama-3.2-nemoretriever-rerank"},{"id":"nvidia/nemotron-content-safety"},{"id":"meta/llama-3.3-70b-instruct"}]}"""
                )
                req.method == "POST" && req.path == "/chat/completions" -> {
                    probedModel = JSONObject(req.body).getString("model")
                    MockReply(200, """{"choices":[{"message":{"content":"ok"}}]}""")
                }
                else -> MockReply(404, "{}")
            }
        }
        val client = NvidiaNimProviderClient(baseUrl = baseUrl())
        val result = client.validateApiKey("nvapi-mock-valid-key-1234")
        assertEquals(ValidationStatus.VALID, result.status)
        assertEquals("meta/llama-3.3-70b-instruct", probedModel)
    }

    @Test
    fun customOpenAi_models404_stripsCustomPrefix_andProbesChatCompletions() = runBlocking {
        var probedModel = ""
        handler = { req ->
            when {
                req.method == "GET" && req.path == "/v1/models" ->
                    MockReply(404, """{"error":{"message":"Not Found"}}""")
                req.method == "POST" && req.path == "/v1/chat/completions" -> {
                    probedModel = JSONObject(req.body).getString("model")
                    MockReply(200, """{"choices":[{"message":{"content":"ok"}}]}""")
                }
                else -> MockReply(404, "{}")
            }
        }
        val client = CustomOpenAiProviderClient()
        val result = client.validateApiKey(
            apiKey = "",
            customBaseUrl = baseUrl("/v1"),
            testModelId = "custom/qwen2.5:7b"
        )
        assertEquals(ValidationStatus.VALID, result.status)
        assertEquals("qwen2.5:7b", probedModel)
    }

    @Test
    fun providerErrorClassifier_handlesFullHttpMatrixAndPermanentVsRetryable() {
        val permanentCases = mapOf(
            400 to """{"error":{"message":"Bad request"}}""",
            401 to """{"error":{"message":"Invalid key"}}""",
            403 to """{"error":{"message":"Forbidden"}}""",
            404 to """{"error":{"message":"Model not found"}}""",
            413 to """{"error":{"message":"Payload too large"}}"""
        )
        for ((code, body) in permanentCases) {
            val res = ProviderErrorClassifier.classifyHttpError(ModelProvider.OPENAI, code, body)
            assertFalse("HTTP $code debe ser permanente (no reintentable)", res.isRetryable)
            assertEquals(code, res.httpCode)
        }

        val retryableCodes = listOf(408, 429, 500, 502, 503, 504, 529)
        for (code in retryableCodes) {
            val res = ProviderErrorClassifier.classifyHttpError(
                ModelProvider.OPENAI,
                code,
                """{"error":{"message":"Transient $code"}}""",
                retryAfterMillis = if (code == 429) 1_000L else null
            )
            assertTrue("HTTP $code debe ser temporal (reintentable)", res.isRetryable)
            assertEquals(code, res.httpCode)
            if (code == 429) assertEquals(1_000L, res.retryAfterMillis)
        }

        // 429 with insufficient_quota MUST be permanent
        val quota429 = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.OPENAI,
            429,
            """{"error":{"type":"insufficient_quota","message":"You exceeded your current quota"}}"""
        )
        assertEquals(ValidationStatus.QUOTA_EXCEEDED, quota429.status)
        assertFalse(quota429.isRetryable)

        // model_decommissioned MUST map to MODEL_UNAVAILABLE and NOT retry
        val decommissioned = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.GROQ,
            400,
            """{"error":{"code":"model_decommissioned","message":"The model qwen/qwen3.6-27b has been decommissioned"}}"""
        )
        assertEquals(ValidationStatus.MODEL_UNAVAILABLE, decommissioned.status)
        assertFalse(decommissioned.isRetryable)
    }

    @Test
    fun streamRetries_recoverOn503And429_stopAfterMax2Retries_andNeverRetryPermanentErrors() = runBlocking {
        val client = OpenAiProviderClient(baseUrl = baseUrl())
        val model = ModelRegistry.findByIdOrNull("gpt-4.1")!!

        // 1. Transient 503 -> 429 (Retry-After: 0) -> 200 succeeds on attempt #3
        calls.clear()
        val counter = AtomicInteger(0)
        handler = {
            when (counter.getAndIncrement()) {
                0 -> MockReply(503, """{"error":{"message":"Unavailable"}}""")
                1 -> MockReply(
                    429,
                    """{"error":{"type":"rate_limit_error","message":"Slow down"}}""",
                    extraHeaders = mapOf("Retry-After" to "0")
                )
                else -> MockReply(200, """data: {"choices":[{"delta":{"content":"Recovered"}}]}""" + "\n\ndata: [DONE]\n\n")
            }
        }
        val recovered = client.streamCompletion(
            apiKey = "sk-retry-test",
            model = model,
            prompt = "Hola",
            history = emptyList(),
            settings = GenerationSettings()
        ).toList().joinToString("")
        assertEquals("Recovered", recovered)
        assertEquals(3, calls.size)

        // 2. Persistent 503 MUST stop after exactly 3 attempts (1 initial + 2 retries)
        calls.clear()
        handler = { MockReply(503, """{"error":{"message":"Still down"}}""") }
        var persistentFailed = false
        try {
            client.streamCompletion(
                apiKey = "sk-retry-test",
                model = model,
                prompt = "Hola",
                history = emptyList(),
                settings = GenerationSettings()
            ).toList()
        } catch (_: IllegalStateException) {
            persistentFailed = true
        }
        assertTrue(persistentFailed)
        assertEquals(1 + HttpTransportHelper.MAX_RETRY_ATTEMPTS, calls.size)

        // 3. Permanent errors (400, 401, 403, 404, 413, 429 quota) MUST make exactly 1 attempt
        val permanent = listOf(
            400 to """{"error":{"message":"Bad request"}}""",
            401 to """{"error":{"message":"Bad key"}}""",
            403 to """{"error":{"message":"Forbidden"}}""",
            404 to """{"error":{"message":"Model not found"}}""",
            413 to """{"error":{"message":"Too large"}}""",
            429 to """{"error":{"type":"insufficient_quota","message":"No quota"}}"""
        )
        for ((code, body) in permanent) {
            calls.clear()
            handler = { MockReply(code, body) }
            var failed = false
            try {
                client.streamCompletion(
                    apiKey = "sk-secret-perm-12345",
                    model = model,
                    prompt = "Hola",
                    history = emptyList(),
                    settings = GenerationSettings()
                ).toList()
            } catch (e: IllegalStateException) {
                failed = true
                assertFalse("No debe filtrar clave en excepción HTTP $code", e.message.orEmpty().contains("sk-secret-perm-12345"))
            }
            assertTrue("HTTP $code debe fallar", failed)
            assertEquals("HTTP $code no debe reintentarse", 1, calls.size)
        }
    }

    @Test
    fun geminiApiClient_retriesTransient503_andNeverRetries429Quota() = runBlocking {
        val client = GeminiApiClient(baseUrl = baseUrl("/models"))
        val secretKey = "AIzaMockSecretKey987654321"

        // 503 -> 200 recovers
        val counter = AtomicInteger(0)
        handler = {
            if (counter.getAndIncrement() == 0) {
                MockReply(503, """{"error":{"message":"Service unavailable $secretKey"}}""")
            } else {
                MockReply(200, """data: {"candidates":[{"content":{"parts":[{"text":"Gemini OK"}]}}]}""" + "\n\n")
            }
        }
        val out = client.streamGenerateContent(
            apiKey = secretKey,
            modelName = "gemini-3.6-flash",
            prompt = "Hola",
            history = emptyList(),
            systemPrompt = null,
            config = GeminiGenerationConfig()
        ).toList().joinToString("")
        assertEquals("Gemini OK", out)
        assertEquals(2, calls.size)

        // 429 insufficient quota -> 1 attempt only, secret redacted
        calls.clear()
        handler = {
            MockReply(429, """{"error":{"status":"RESOURCE_EXHAUSTED","message":"Quota exceeded for $secretKey"}}""")
        }
        var caughtMsg = ""
        try {
            client.streamGenerateContent(
                apiKey = secretKey,
                modelName = "gemini-3.6-flash",
                prompt = "Hola",
                history = emptyList(),
                systemPrompt = null,
                config = GeminiGenerationConfig()
            ).toList()
        } catch (e: IllegalStateException) {
            caughtMsg = e.message.orEmpty()
        }
        assertTrue(caughtMsg.isNotBlank())
        assertFalse(caughtMsg.contains(secretKey))
        assertEquals(1, calls.size)
    }
}
