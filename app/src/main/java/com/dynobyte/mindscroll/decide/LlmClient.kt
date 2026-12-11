package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.BuildConfig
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

/**
 * Minimal Groq Chat Completions client over HTTPS.
 *
 * Credentials stay in [BuildConfig] (loaded from `local.properties`) and are never logged.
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

    private data class ResponseFormat(
        val type: String = "json_object"
    )

    private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double,
        val max_tokens: Int,
        val response_format: ResponseFormat
    )

    private val gson = Gson()

    suspend fun call(prompt: String, systemPrompt: String? = null): String {
        val parsedEndpoint = try {
            URI(endpoint.trim())
        } catch (_: Throwable) {
            null
        }
        if (parsedEndpoint == null ||
            !parsedEndpoint.scheme.equals("https", ignoreCase = true) ||
            parsedEndpoint.host.isNullOrBlank()
        ) {
            throw IllegalStateException("LLM endpoint must be a valid HTTPS URL")
        }
        if (apiKey.isBlank()) {
            throw IllegalStateException("GROQ_API_KEY is not configured")
        }
        if (prompt.isBlank()) {
            throw IllegalArgumentException("LLM prompt must not be blank")
        }

        val messages = buildList {
            if (!systemPrompt.isNullOrBlank()) {
                add(ChatMessage(role = "system", content = systemPrompt))
            }
            add(ChatMessage(role = "user", content = prompt))
        }
        val payload = gson.toJson(
            ChatRequest(
                model = model,
                messages = messages,
                temperature = TEMPERATURE,
                max_tokens = MAX_TOKENS,
                response_format = ResponseFormat()
            )
        )
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = client.newCall(request)
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { res ->
                            if (!res.isSuccessful) {
                                if (cont.isActive) {
                                    cont.resumeWithException(
                                        IOException("Groq API error HTTP ${res.code}")
                                    )
                                }
                                return
                            }
                            val rawBody = readBoundedBody(res)
                            val content = extractContent(rawBody)
                            if (cont.isActive) cont.resume(content)
                        }
                    } catch (t: Throwable) {
                        if (cont.isActive) cont.resumeWithException(t)
                    }
                }
            })
        }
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
        private const val TEMPERATURE = 0.2
        private const val MAX_TOKENS = 200
        private const val MAX_RESPONSE_CHARS = 65_536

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
