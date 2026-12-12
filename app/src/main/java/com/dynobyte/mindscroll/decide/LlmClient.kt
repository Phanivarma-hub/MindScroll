package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.debug.DebugLog
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

private const val TAG = "MS_DECIDE"

data class LlmExchange(
    val requestJson: String,
    val responseText: String
)

class LlmCallException(
    val requestJson: String,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Minimal Groq Chat Completions client over HTTPS.
 *
 * Credentials stay in [BuildConfig] (loaded from `local.properties`) and are never logged
 * or included in [LlmExchange.requestJson].
 */
class LlmClient(
    private val endpoint: String = BuildConfig.GROQ_ENDPOINT,
    private val apiKey: String = BuildConfig.GROQ_API_KEY,
    private val model: String = BuildConfig.GROQ_MODEL,
    private val client: OkHttpClient = defaultHttpClient()
) {

    private data class ChatMessage(
        val role: String,
        val content: String
    )

    private data class JsonSchemaSpec(
        val name: String,
        val strict: Boolean,
        val schema: Map<String, Any>
    )

    private data class ResponseFormat(
        val type: String,
        val json_schema: JsonSchemaSpec? = null
    )

    private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double,
        val max_tokens: Int,
        val reasoning_effort: String? = null,
        val response_format: ResponseFormat? = null
    )

    private val gson = Gson()

    /**
     * Groq accepts `reasoning_effort` only on its reasoning models, and it rejects the field
     * on the others. Send `low` for GPT-OSS models to keep reasoning tokens bounded.
     */
    private val reasoningEffort: String? =
        if (model.startsWith(GPT_OSS_MODEL_PREFIX)) REASONING_EFFORT else null

    suspend fun call(prompt: String, systemPrompt: String? = null): String =
        callWithDetails(prompt, systemPrompt).responseText

    suspend fun callWithDetails(prompt: String, systemPrompt: String? = null): LlmExchange {
        val parsedEndpoint = try {
            URI(endpoint.trim())
        } catch (_: Throwable) {
            null
        }
        if (parsedEndpoint == null ||
            !parsedEndpoint.scheme.equals("https", ignoreCase = true) ||
            parsedEndpoint.host.isNullOrBlank()
        ) {
            DebugLog.e(TAG, "LLM_CONFIG_ERR invalid endpoint")
            throw IllegalStateException("LLM endpoint must be a valid HTTPS URL")
        }
        if (apiKey.isBlank()) {
            DebugLog.e(TAG, "LLM_CONFIG_ERR GROQ_API_KEY is blank in BuildConfig")
            throw IllegalStateException("GROQ_API_KEY is not configured")
        }
        if (prompt.isBlank()) {
            DebugLog.e(TAG, "LLM_CONFIG_ERR prompt is blank")
            throw IllegalArgumentException("LLM prompt must not be blank")
        }

        DebugLog.i(
            TAG,
            "LLM_CALL_START host=${parsedEndpoint.host} model=$model " +
                "keyPresent=true keyLen=${apiKey.length} promptChars=${prompt.length}"
        )

        val messages = buildList {
            if (!systemPrompt.isNullOrBlank()) {
                add(ChatMessage(role = "system", content = systemPrompt))
            }
            add(ChatMessage(role = "user", content = prompt))
        }
        val format = responseFormatForModel(model)
        val primaryPayload = gson.toJson(
            ChatRequest(
                model = model,
                messages = messages,
                temperature = TEMPERATURE,
                max_tokens = MAX_TOKENS,
                reasoning_effort = reasoningEffort,
                response_format = format
            )
        )
        return try {
            val content = executeChatRequest(primaryPayload, formatMode = format.type)
            LlmExchange(requestJson = primaryPayload, responseText = content)
        } catch (err: GroqHttpException) {
            if (err.code == 400) {
                DebugLog.w(TAG, "LLM_HTTP_400_RETRY retrying without response_format")
                val fallbackPayload = gson.toJson(
                    ChatRequest(
                        model = model,
                        messages = messages,
                        temperature = TEMPERATURE,
                        max_tokens = MAX_TOKENS,
                        reasoning_effort = reasoningEffort,
                        response_format = null
                    )
                )
                try {
                    val content = executeChatRequest(fallbackPayload, formatMode = "none")
                    LlmExchange(requestJson = fallbackPayload, responseText = content)
                } catch (retryErr: Throwable) {
                    throw LlmCallException(
                        requestJson = fallbackPayload,
                        message = retryErr.message ?: "Groq API error",
                        cause = retryErr
                    )
                }
            } else {
                throw LlmCallException(
                    requestJson = primaryPayload,
                    message = err.message ?: "Groq API error",
                    cause = err
                )
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            throw LlmCallException(
                requestJson = primaryPayload,
                message = t.message ?: t.javaClass.simpleName,
                cause = t
            )
        }
    }

    private suspend fun executeChatRequest(payload: String, formatMode: String): String {
        val startedAt = System.currentTimeMillis()
        DebugLog.i(TAG, "LLM_HTTP_POST url=$endpoint format=$formatMode bodyChars=${payload.length}")
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = client.newCall(request)
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                DebugLog.w(TAG, "LLM_HTTP_CANCELLED")
                call.cancel()
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    val elapsed = System.currentTimeMillis() - startedAt
                    DebugLog.e(
                        TAG,
                        "LLM_HTTP_FAIL ms=$elapsed ${e.javaClass.simpleName}: ${e.message}",
                        e
                    )
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    val elapsed = System.currentTimeMillis() - startedAt
                    try {
                        response.use { res ->
                            DebugLog.i(TAG, "LLM_HTTP_RESP code=${res.code} ms=$elapsed")
                            if (!res.isSuccessful) {
                                val detail = readSafeErrorDetail(res)
                                DebugLog.w(
                                    TAG,
                                    "LLM_HTTP_ERR code=${res.code} detail=${detail ?: "-"}"
                                )
                                val msg = if (detail.isNullOrBlank()) {
                                    "Groq API error HTTP ${res.code}"
                                } else {
                                    "Groq API error HTTP ${res.code}: $detail"
                                }
                                if (cont.isActive) {
                                    cont.resumeWithException(GroqHttpException(res.code, msg))
                                }
                                return
                            }
                            val rawBody = readBoundedBody(res)
                            val content = extractContent(rawBody)
                            DebugLog.i(TAG, "LLM_CONTENT_OK chars=${content.length}")
                            if (cont.isActive) cont.resume(content)
                        }
                    } catch (t: Throwable) {
                        DebugLog.e(
                            TAG,
                            "LLM_RESP_PARSE_ERR ms=$elapsed ${t.javaClass.simpleName}: ${t.message}",
                            t
                        )
                        if (cont.isActive) cont.resumeWithException(t)
                    }
                }
            })
        }
    }

    private class GroqHttpException(val code: Int, message: String) : IOException(message)

    private fun readSafeErrorDetail(response: Response): String? {
        val raw = runCatching {
            val body = response.body ?: return null
            val reader = body.charStream()
            val buf = CharArray(MAX_ERROR_CHARS)
            reader.use {
                val n = it.read(buf, 0, buf.size)
                if (n <= 0) "" else String(buf, 0, n)
            }
        }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        val parsedMessage = runCatching {
            val root = JsonParser.parseString(raw).asJsonObject
            val err = root.getAsJsonObject("error") ?: return@runCatching null
            val type = err.get("type")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            val msg = err.get("message")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            listOfNotNull(type?.takeIf { it.isNotEmpty() }, msg?.takeIf { it.isNotEmpty() })
                .joinToString(" — ")
                .takeIf { it.isNotEmpty() }
        }.getOrNull()

        return (parsedMessage ?: raw)
            .replace(Regex("\\s+"), " ")
            .take(180)
    }

    private fun readBoundedBody(response: Response): String {
        val body = response.body ?: throw IOException("Groq response missing body")
        val reader = body.charStream()
        val buffer = CharArray(1024)
        val out = StringBuilder()
        reader.use {
            while (out.length < MAX_RESPONSE_CHARS) {
                val toRead = minOf(buffer.size, MAX_RESPONSE_CHARS - out.length)
                val n = it.read(buffer, 0, toRead)
                if (n < 0) break
                out.append(buffer, 0, n)
            }
            if (out.length >= MAX_RESPONSE_CHARS && it.read() != -1) {
                throw IOException("Groq response exceeded max allowed size")
            }
        }
        return out.toString()
    }

    private fun extractContent(rawBody: String): String {
        val parsed = JsonParser.parseString(rawBody)
        if (!parsed.isJsonObject) throw IOException("Groq response is not a JSON object")
        val root = parsed.asJsonObject
        val choicesElement = root.get("choices")
        if (choicesElement == null || !choicesElement.isJsonArray) {
            throw IOException("Groq response missing choices")
        }
        val choices = choicesElement.asJsonArray
        if (choices.size() == 0 || !choices[0].isJsonObject) {
            throw IOException("Groq response has empty choices")
        }
        val messageElement = choices[0].asJsonObject.get("message")
        if (messageElement == null || !messageElement.isJsonObject) {
            throw IOException("Groq response missing message")
        }
        val contentElement = messageElement.asJsonObject.get("content")
        val content = if (contentElement != null && contentElement.isJsonPrimitive) {
            contentElement.asString.trim()
        } else {
            ""
        }
        if (content.isEmpty()) throw IOException("Groq response returned empty content")
        return content
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val GPT_OSS_MODEL_PREFIX = "openai/gpt-oss-"
        private const val REASONING_EFFORT = "low"
        private const val TEMPERATURE = 0.7
        private const val MAX_TOKENS = 1000
        private const val MAX_RESPONSE_CHARS = 65_536
        private const val MAX_ERROR_CHARS = 1024

        private val JSON_SCHEMA_PREFIXES = listOf(
            "openai/gpt-oss-",
            "meta-llama/llama-4-",
            "moonshotai/kimi-k2"
        )

        internal fun supportsJsonSchema(model: String): Boolean =
            JSON_SCHEMA_PREFIXES.any { model.startsWith(it, ignoreCase = true) }

        private fun responseFormatForModel(model: String): ResponseFormat {
            if (!supportsJsonSchema(model)) {
                return ResponseFormat(type = "json_object")
            }
            val actionSchema = mapOf(
                "type" to "object",
                "additionalProperties" to false,
                "required" to listOf("type", "query"),
                "properties" to mapOf(
                    "type" to mapOf(
                        "type" to "string",
                        "enum" to listOf("none", "maps", "youtube")
                    ),
                    "query" to mapOf("type" to "string")
                )
            )
            val rootSchema = mapOf(
                "type" to "object",
                "additionalProperties" to false,
                "required" to listOf("message", "activity", "durationMin", "topic", "action"),
                "properties" to mapOf(
                    "message" to mapOf("type" to "string"),
                    "activity" to mapOf("type" to "string"),
                    "durationMin" to mapOf("type" to "integer"),
                    "topic" to mapOf("type" to "string"),
                    "action" to actionSchema
                )
            )
            return ResponseFormat(
                type = "json_schema",
                json_schema = JsonSchemaSpec(
                    name = "activity_recommendation",
                    strict = true,
                    schema = rootSchema
                )
            )
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
