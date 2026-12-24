package com.anant.fitbuddy.data.remote

import com.anant.fitbuddy.data.model.ModelOption
import com.anant.fitbuddy.data.remote.dto.ArchitectureDto
import com.anant.fitbuddy.data.remote.dto.ChatErrorDto
import com.anant.fitbuddy.data.remote.dto.ChatRequest
import com.anant.fitbuddy.data.remote.dto.ChatRequestPlain
import com.anant.fitbuddy.data.remote.dto.ChatResponse
import com.anant.fitbuddy.data.remote.dto.Choice
import com.anant.fitbuddy.data.remote.dto.GeminiModelDto
import com.anant.fitbuddy.data.remote.dto.GeminiModelsResponse
import com.anant.fitbuddy.data.remote.dto.ModelDto
import com.anant.fitbuddy.data.remote.dto.ModelsResponse
import com.anant.fitbuddy.data.remote.dto.PricingDto
import com.anant.fitbuddy.data.remote.dto.ResponseMessage
import com.anant.fitbuddy.data.settings.AiProvider
import com.anant.fitbuddy.data.settings.AppSettings
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/** Records every call and serves canned [ChatResponse]s in order; no network involved. */
private class FakeAiApi(
    private val responses: MutableList<ChatResponse> = mutableListOf(),
    private val modelsResponse: ModelsResponse = ModelsResponse(),
    private val geminiModelsResponse: GeminiModelsResponse = GeminiModelsResponse(),
    private val probeCodes: Map<String, Int> = emptyMap()
) : AiApi {
    var callCount = 0
        private set
    var probeCallCount = 0
        private set
    var lastChatRequest: ChatRequest? = null
        private set
    var lastChatRequestPlain: ChatRequestPlain? = null
        private set

    override suspend fun chatCompletion(url: String, authorization: String?, request: ChatRequest): ChatResponse {
        callCount++
        lastChatRequest = request
        check(responses.isNotEmpty()) { "no fake response queued for call #$callCount" }
        return responses.removeAt(0)
    }

    override suspend fun chatCompletionPlain(url: String, authorization: String?, request: ChatRequestPlain): ChatResponse {
        callCount++
        lastChatRequestPlain = request
        check(responses.isNotEmpty()) { "no fake response queued for call #$callCount" }
        return responses.removeAt(0)
    }

    override suspend fun probeChatCompletion(
        url: String,
        authorization: String?,
        request: ChatRequestPlain
    ): Response<ResponseBody> {
        probeCallCount++
        val code = probeCodes[request.model] ?: 503
        val empty = ByteArray(0).toResponseBody(null)
        return if (code in 200..299) {
            Response.success(empty)
        } else {
            Response.error(code, empty)
        }
    }

    override suspend fun listModels(url: String, authorization: String?) = modelsResponse

    override suspend fun listGeminiModels(url: String) = geminiModelsResponse
}

/**
 * Regression coverage for the flaky-free-model bugs hit in manual testing: HTTP-200-with-error
 * bodies (top-level and per-choice), non-JSON replies from router aliases / non-chat models, and
 * the dropdown filters that should keep those models out in the first place.
 */
class RemoteAiDataSourceTest {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val settings = AppSettings(provider = AiProvider.OPENROUTER, openRouterApiKey = "k", openRouterModel = "m")

    private fun chatResponse(
        content: String?,
        reasoningContent: String? = null,
        choiceError: ChatErrorDto? = null,
        topLevelError: ChatErrorDto? = null
    ) = ChatResponse(
        choices = listOf(
            Choice(
                message = ResponseMessage(
                    role = "assistant",
                    content = content,
                    reasoningContent = reasoningContent
                ),
                error = choiceError
            )
        ),
        error = topLevelError
    )

    @Test
    fun `analyze parses valid JSON response`() = runTest {
        val json = """{"status":"SUCCESS","clarification_message":null,"food_analysis":{"dish_name":"Idli","macros":{"calories":100,"protein_g":2,"carbs_g":20,"fats_g":1},"ingredients":null},"exercise_analysis":null}"""
        val api = FakeAiApi(mutableListOf(chatResponse(json)))
        val source = RemoteAiDataSource(api, moshi)

        val result = source.analyze(settings, "idli", "{}", emptyList())

        assertEquals("SUCCESS", result.status)
        assertEquals("Idli", result.foodAnalysis?.dishName)
    }

    @Test
    fun `analyze throws when no choices and no error present`() = runTest {
        val api = FakeAiApi(mutableListOf(ChatResponse(choices = emptyList())))
        val source = RemoteAiDataSource(api, moshi)

        val error = runCatching { source.analyze(settings, "idli", "{}", emptyList()) }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.startsWith("Empty response from AI service"))
    }

    @Test
    fun `analyze parses JSON from reasoning_content when content is empty`() = runTest {
        val json = """{"status":"SUCCESS","clarification_message":null,"food_analysis":{"dish_name":"Idli","macros":{"calories":100,"protein_g":2,"carbs_g":20,"fats_g":1},"ingredients":null},"exercise_analysis":null}"""
        val api = FakeAiApi(mutableListOf(chatResponse(content = null, reasoningContent = json)))
        val source = RemoteAiDataSource(api, moshi)

        val result = source.analyze(settings, "idli", "{}", emptyList())

        assertEquals("SUCCESS", result.status)
        assertEquals("Idli", result.foodAnalysis?.dishName)
    }

    @Test
    fun `analyze surfaces gateway message bodies without choices`() = runTest {
        val api = FakeAiApi(mutableListOf(ChatResponse(message = "Model not found")))
        val source = RemoteAiDataSource(api, moshi)

        val error = runCatching { source.analyze(settings, "idli", "{}", emptyList()) }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("Model not found"))
    }

    @Test
    fun `analyze surfaces non-retryable per-choice upstream error immediately`() = runTest {
        val api = FakeAiApi(mutableListOf(
            chatResponse(content = null, choiceError = ChatErrorDto(message = "content policy violation", code = 400))
        ))
        val source = RemoteAiDataSource(api, moshi)

        val error = runCatching { source.analyze(settings, "idli", "{}", emptyList()) }.exceptionOrNull()

        assertEquals(1, api.callCount)
        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("400"))
        assertTrue(error.message!!.contains("content policy violation"))
    }

    @Test
    fun `analyze retries transient per-choice error then surfaces it after exhausting retries`() = runTest {
        // Reproduces the gpt-oss-20b bug: reasoning model burns its time budget, provider cuts it
        // off (per-choice error, HTTP 502), message.content stays null.
        val timeout = ChatErrorDto(message = "request exceeded 120s deadline", code = 502)
        val api = FakeAiApi(mutableListOf(
            chatResponse(content = null, choiceError = timeout),
            chatResponse(content = null, choiceError = timeout),
            chatResponse(content = null, choiceError = timeout)
        ))
        val source = RemoteAiDataSource(api, moshi)

        val error = runCatching { source.analyze(settings, "idli", "{}", emptyList()) }.exceptionOrNull()

        assertEquals(3, api.callCount) // initial attempt + 2 retries
        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("502"))
        assertTrue(error.message!!.contains("120s deadline"))
    }

    @Test
    fun `analyze recovers when a retry succeeds after a top-level 200-body error`() = runTest {
        // Reproduces OpenRouter reporting a provider failure with HTTP 200 + {"error":{...}}.
        val json = """{"status":"SUCCESS","clarification_message":null,"food_analysis":{"dish_name":"Idli","macros":{"calories":100,"protein_g":2,"carbs_g":20,"fats_g":1},"ingredients":null},"exercise_analysis":null}"""
        val api = FakeAiApi(mutableListOf(
            chatResponse(content = null, topLevelError = ChatErrorDto(message = "Internal Server Error", code = 500)),
            chatResponse(content = json)
        ))
        val source = RemoteAiDataSource(api, moshi)

        val result = source.analyze(settings, "idli", "{}", emptyList())

        assertEquals(2, api.callCount)
        assertEquals("SUCCESS", result.status)
    }

    @Test
    fun `analyze rejects plain-text content from non-chat models`() = runTest {
        // Safety classifiers (and similar) reply with a plain-text verdict instead of JSON.
        val api = FakeAiApi(mutableListOf(chatResponse(content = "User Safety: safe")))
        val source = RemoteAiDataSource(api, moshi)

        val error = runCatching { source.analyze(settings, "idli", "{}", emptyList()) }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("plain text"))
    }

    @Test
    fun `fetchFreeVisionModels keeps openrouter free router and excludes unsuitable models`() = runTest {
        fun freeVision(id: String, name: String) = ModelDto(
            id = id,
            name = name,
            architecture = ArchitectureDto(inputModalities = listOf("text", "image")),
            pricing = PricingDto(prompt = "0", completion = "0")
        )
        val visionModel = freeVision("google/gemma-4-26b-a4b-it:free", "Gemma 4 26B")
        val freeRouter = freeVision("openrouter/free", "Free Models Router")
        val autoRouter = freeVision("openrouter/auto", "Auto router")
        val safetyClassifier = freeVision("nvidia/nemotron-3.5-content-safety:free", "Nemotron Content Safety")
        val guardModel = freeVision("meta-llama/llama-guard-4-12b", "Llama Guard 4 12B")
        // Reproduces a real catalog entry: Lyria (music generation) reports an "image" input
        // modality (likely for cover-art prompts) and slips past the naive vision filter.
        val musicGenModel = freeVision("google/lyria-3-clip-preview", "Google: Lyria 3 Clip Preview")
        val api = FakeAiApi(modelsResponse = ModelsResponse(
            listOf(visionModel, freeRouter, autoRouter, safetyClassifier, guardModel, musicGenModel)
        ))
        val source = RemoteAiDataSource(api, moshi)

        val result = source.fetchFreeVisionModels("key")

        assertEquals(listOf("openrouter/free", "google/gemma-4-26b-a4b-it:free"), result.map { it.id })
    }

    @Test
    fun `fetchFreeModels keeps openrouter free router and excludes unsuitable models`() = runTest {
        val textModel = ModelDto(
            id = "meta-llama/llama-3.3-70b-instruct:free",
            name = "Llama 3.3 70B",
            pricing = PricingDto(prompt = "0", completion = "0")
        )
        val freeRouter = ModelDto(id = "openrouter/free", name = "Free router", pricing = PricingDto("0", "0"))
        val autoRouter = ModelDto(id = "openrouter/auto", name = "Auto router", pricing = PricingDto("0", "0"))
        val safetyClassifier = ModelDto(
            id = "nvidia/nemotron-3.5-content-safety:free",
            name = "Nemotron Content Safety",
            pricing = PricingDto("0", "0")
        )
        val api = FakeAiApi(
            modelsResponse = ModelsResponse(listOf(textModel, freeRouter, autoRouter, safetyClassifier))
        )
        val source = RemoteAiDataSource(api, moshi)

        val result = source.fetchFreeModels("key")

        assertEquals(listOf("openrouter/free", "meta-llama/llama-3.3-70b-instruct:free"), result.map { it.id })
    }

    @Test
    fun `fetchGeminiVisionModels excludes non-gemini and image-generation models`() = runTest {
        val chat = GeminiModelDto(
            name = "models/gemini-2.0-flash",
            displayName = "Gemini 2.0 Flash",
            supportedGenerationMethods = listOf("generateContent")
        )
        val imageGen = GeminiModelDto(
            name = "models/gemini-2.5-flash-image",
            displayName = "Gemini 2.5 Flash Image",
            supportedGenerationMethods = listOf("generateContent")
        )
        val api = FakeAiApi(geminiModelsResponse = GeminiModelsResponse(listOf(chat, imageGen)))
        val source = RemoteAiDataSource(api, moshi)

        val result = source.fetchGeminiVisionModels("key")

        assertEquals(listOf("gemini-2.0-flash"), result.map { it.id })
    }

    @Test
    fun `fetchGeminiVisionModels keeps free flash only and orders by FailoverLadders`() = runTest {
        val flash20 = GeminiModelDto(
            name = "models/gemini-2.0-flash",
            displayName = "Gemini 2.0 Flash",
            supportedGenerationMethods = listOf("generateContent")
        )
        val flash25 = GeminiModelDto(
            name = "models/gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            supportedGenerationMethods = listOf("generateContent")
        )
        val flash35 = GeminiModelDto(
            name = "models/gemini-3.5-flash",
            displayName = "Gemini 3.5 Flash",
            supportedGenerationMethods = listOf("generateContent")
        )
        val lite = GeminiModelDto(
            name = "models/gemini-2.0-flash-lite",
            displayName = "Gemini 2.0 Flash Lite",
            supportedGenerationMethods = listOf("generateContent")
        )
        val pro = GeminiModelDto(
            name = "models/gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            supportedGenerationMethods = listOf("generateContent")
        )
        val omni = GeminiModelDto(
            name = "models/gemini-omni-flash-preview",
            displayName = "Gemini Omni Flash Preview",
            supportedGenerationMethods = listOf("generateContent")
        )
        val api = FakeAiApi(
            geminiModelsResponse = GeminiModelsResponse(
                listOf(flash20, pro, lite, omni, flash25, flash35)
            )
        )
        val source = RemoteAiDataSource(api, moshi)

        val result = source.fetchGeminiVisionModels("key")

        // Ladder head among present ids, then leftovers A–Z (pro/omni filtered out).
        assertEquals(
            listOf(
                "gemini-3.5-flash",
                "gemini-2.5-flash",
                "gemini-2.0-flash",
                "gemini-2.0-flash-lite"
            ),
            result.map { it.id }
        )
    }

    @Test
    fun `fetchFreeVisionModels includePaid keeps paid vision models`() = runTest {
        fun vision(id: String, free: Boolean) = ModelDto(
            id = id,
            name = id,
            architecture = ArchitectureDto(inputModalities = listOf("text", "image")),
            pricing = if (free) {
                PricingDto(prompt = "0", completion = "0")
            } else {
                PricingDto(prompt = "0.0001", completion = "0.0002")
            }
        )
        val free = vision("google/gemma-4-31b-it:free", free = true)
        val paid = vision("google/gemma-3-27b-it", free = false)
        val api = FakeAiApi(modelsResponse = ModelsResponse(listOf(free, paid)))
        val source = RemoteAiDataSource(api, moshi)

        assertEquals(
            listOf("google/gemma-4-31b-it:free"),
            source.fetchFreeVisionModels("key", includePaid = false).map { it.id }
        )
        // No OpenRouter ladder — live catalog sorts A–Z after openrouter/free (absent here).
        assertEquals(
            listOf("google/gemma-3-27b-it", "google/gemma-4-31b-it:free"),
            source.fetchFreeVisionModels("key", includePaid = true).map { it.id }
        )
    }

    @Test
    fun `fetchGeminiVisionModels includePaid keeps pro models`() = runTest {
        val flash = GeminiModelDto(
            name = "models/gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            supportedGenerationMethods = listOf("generateContent")
        )
        val pro = GeminiModelDto(
            name = "models/gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            supportedGenerationMethods = listOf("generateContent")
        )
        val api = FakeAiApi(geminiModelsResponse = GeminiModelsResponse(listOf(flash, pro)))
        val source = RemoteAiDataSource(api, moshi)

        assertEquals(listOf("gemini-2.5-flash"), source.fetchGeminiVisionModels("key").map { it.id })
        assertEquals(
            listOf("gemini-2.5-flash", "gemini-2.5-pro"),
            source.fetchGeminiVisionModels("key", includePaid = true).map { it.id }
        )
    }

    @Test
    fun `filterReachableModels keeps only http 200 and 429`() = runTest {
        val api = FakeAiApi(
            probeCodes = mapOf(
                "ok-model" to 200,
                "rate-limited" to 429,
                "bad-request" to 400,
                "not-found" to 404,
                "server-error" to 503
            )
        )
        val source = RemoteAiDataSource(api, moshi)
        val catalog = listOf(
            ModelOption("ok-model", "OK"),
            ModelOption("rate-limited", "RL"),
            ModelOption("bad-request", "Bad"),
            ModelOption("not-found", "Missing"),
            ModelOption("server-error", "Down")
        )

        val result = source.filterReachableModels(
            catalog,
            chatUrl = "https://example.test/v1/chat/completions",
            authHeader = "Bearer k"
        )

        assertEquals(listOf("ok-model", "rate-limited"), result.map { it.id })
        assertEquals(5, api.probeCallCount)
    }

    private val successJson =
        """{"status":"SUCCESS","clarification_message":null,"food_analysis":{"dish_name":"Idli","macros":{"calories":100,"protein_g":2,"carbs_g":20,"fats_g":1},"ingredients":null},"exercise_analysis":null}"""

    @Test
    fun `analyze sends enable_thinking false for CUSTOM alias models`() = runTest {
        val api = FakeAiApi(mutableListOf(chatResponse(successJson)))
        val source = RemoteAiDataSource(api, moshi)
        val custom = AppSettings(
            provider = AiProvider.CUSTOM,
            customBaseUrl = "https://llm.example.com",
            customApiKey = "k",
            customModel = "fitbutler",
            customTextModel = "fitbutler"
        )

        source.analyze(custom, "idli", "{}", emptyList())

        assertEquals(false, api.lastChatRequest?.enableThinking)
    }

    @Test
    fun `analyze omits enable_thinking for official OpenAI CUSTOM host`() = runTest {
        val api = FakeAiApi(mutableListOf(chatResponse(successJson)))
        val source = RemoteAiDataSource(api, moshi)
        val openAi = AppSettings(
            provider = AiProvider.CUSTOM,
            customBaseUrl = AppSettings.DEFAULT_CUSTOM_BASE_URL,
            customApiKey = "sk-test",
            customModel = "gpt-4o",
            customTextModel = "gpt-4o"
        )

        source.analyze(openAi, "idli", "{}", emptyList())

        assertNull(api.lastChatRequest?.enableThinking)
    }

    @Test
    fun `analyze sends enable_thinking false for OLLAMA regardless of model id`() = runTest {
        val api = FakeAiApi(mutableListOf(chatResponse(successJson)))
        val source = RemoteAiDataSource(api, moshi)
        val ollama = AppSettings(
            provider = AiProvider.OLLAMA,
            ollamaBaseUrl = "http://192.168.1.10:11434",
            ollamaModel = "llama3.2",
            ollamaTextModel = "llama3.2"
        )

        source.analyze(ollama, "idli", "{}", emptyList())

        assertEquals(false, api.lastChatRequest?.enableThinking)
    }

    @Test
    fun `analyze sends enable_thinking false for OpenRouter qwen3 path-style ids`() = runTest {
        val api = FakeAiApi(mutableListOf(chatResponse(successJson)))
        val source = RemoteAiDataSource(api, moshi)
        val openRouter = settings.copy(
            openRouterModel = "/home/verelias/models/Qwen3.6-35B-A3B.gguf",
            openRouterTextModel = "/home/verelias/models/Qwen3.6-35B-A3B.gguf"
        )

        source.analyze(openRouter, "idli", "{}", emptyList())

        assertEquals(false, api.lastChatRequest?.enableThinking)
    }

    @Test
    fun `analyze sends enable_thinking false for OpenRouter org-slash qwen3 ids`() = runTest {
        val api = FakeAiApi(mutableListOf(chatResponse(successJson)))
        val source = RemoteAiDataSource(api, moshi)
        val openRouter = settings.copy(
            openRouterModel = "qwen/qwen3-32b:free",
            openRouterTextModel = "qwen/qwen3-32b:free"
        )

        source.analyze(openRouter, "idli", "{}", emptyList())

        assertEquals(false, api.lastChatRequest?.enableThinking)
    }

    @Test
    fun `analyze omits enable_thinking for ordinary OpenRouter models`() = runTest {
        val api = FakeAiApi(mutableListOf(chatResponse(successJson)))
        val source = RemoteAiDataSource(api, moshi)

        source.analyze(settings, "idli", "{}", emptyList())

        assertNull(api.lastChatRequest?.enableThinking)
    }
}
