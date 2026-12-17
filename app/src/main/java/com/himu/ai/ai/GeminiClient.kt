package com.himu.ai.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable data class InlineData(val mimeType: String, val data: String)
@Serializable data class Part(val text: String? = null, val inlineData: InlineData? = null)
@Serializable data class Content(val role: String? = null, val parts: List<Part>)
@Serializable data class GenConfig(val temperature: Float, val maxOutputTokens: Int)
@Serializable data class GenRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenConfig
)

@Serializable data class PromptFeedback(val blockReason: String? = null)
@Serializable data class Candidate(val content: Content? = null, val finishReason: String? = null)
@Serializable data class GenResponse(val candidates: List<Candidate>? = null, val promptFeedback: PromptFeedback? = null)
@Serializable data class ModelInfo(val name: String, val supportedGenerationMethods: List<String>? = null)
@Serializable data class ModelList(val models: List<ModelInfo>? = null)
@Serializable data class ErrBody(val code: Int? = null, val message: String? = null, val status: String? = null)
@Serializable data class ApiError(val error: ErrBody? = null)

/** Message is already a user-friendly Bangla text. */
class GeminiException(message: String) : Exception(message)

@OptIn(ExperimentalSerializationApi::class)
class GeminiClient {
    private val base = "https://generativelanguage.googleapis.com/v1beta"
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    // No logging interceptor on purpose: the API key must never reach logs.
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun listModels(apiKey: String): List<String> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$base/models?pageSize=100").header("x-goog-api-key", apiKey).build()
        http.newCall(req).execute().use { r ->
            val body = r.body?.string()
            if (!r.isSuccessful) throw mapHttp(r.code, body)
            json.decodeFromString<ModelList>(body ?: "{}").models.orEmpty()
                .filter { it.supportedGenerationMethods?.contains("generateContent") == true }
                .map { it.name.removePrefix("models/") }
                .filter { it.startsWith("gemini") }
                .sortedDescending()
        }
    }

    /** Streams text chunks (SSE). Cancelling the collector cancels the HTTP call. */
    fun stream(apiKey: String, model: String, req: GenRequest): Flow<String> = flow {
        val body = json.encodeToString(req).toRequestBody(jsonType)
        val request = Request.Builder()
            .url("$base/models/$model:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", apiKey)
            .post(body).build()
        val call = http.newCall(request)
        val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
        var any = false
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw mapHttp(resp.code, resp.body?.string())
                val source = resp.body?.source() ?: throw GeminiException("সার্ভার থেকে খালি উত্তর এসেছে।")
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.substring(5).trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val r = try {
                        json.decodeFromString<GenResponse>(data)
                    } catch (e: SerializationException) {
                        continue
                    }
                    r.promptFeedback?.blockReason?.let {
                        throw GeminiException("🚫 নিরাপত্তা নীতির কারণে এই অনুরোধের উত্তর দেওয়া যায়নি ($it)।")
                    }
                    val cand = r.candidates?.firstOrNull()
                    val text = cand?.content?.parts?.mapNotNull { it.text }?.joinToString("") ?: ""
                    if (text.isNotEmpty()) {
                        any = true
                        emit(text)
                    } else if (cand?.finishReason == "SAFETY") {
                        throw GeminiException("🚫 নিরাপত্তা নীতির কারণে উত্তর থামানো হয়েছে।")
                    }
                }
            }
        } finally {
            handle?.dispose()
        }
        if (!any) throw GeminiException("😔 AI কোনো উত্তর দেয়নি। আবার চেষ্টা করো বা প্রশ্নটি একটু বদলে নাও।")
    }.flowOn(Dispatchers.IO)

    private fun mapHttp(code: Int, body: String?): GeminiException {
        val serverMsg = try {
            body?.let { json.decodeFromString<ApiError>(it).error?.message }
        } catch (e: Exception) { null }.orEmpty()
        return when {
            code == 400 && (serverMsg.contains("API key", true) || serverMsg.contains("API_KEY", true)) ->
                GeminiException("🔑 API key সঠিক নয়। Settings-এ গিয়ে নতুন key দাও।")
            code == 400 -> GeminiException("⚠️ অনুরোধে সমস্যা (400): ${serverMsg.take(160)}")
            code == 401 || code == 403 ->
                GeminiException("🔒 API key কাজ করছে না বা অনুমতি নেই ($code)। key ও Gemini API চালু আছে কি না দেখো।")
            code == 404 -> GeminiException("🧩 এই মডেলটি পাওয়া যাচ্ছে না। Settings থেকে অন্য মডেল বেছে নাও।")
            code == 429 -> GeminiException("⏳ কোটা/রেট লিমিট শেষ (429)। কিছুক্ষণ পরে চেষ্টা করো বা অন্য মডেল নাও।")
            code in 500..599 -> GeminiException("🛠️ Gemini সার্ভার এখন ব্যস্ত ($code)। একটু পরে আবার চেষ্টা করো।")
            else -> GeminiException("⚠️ অজানা সমস্যা (HTTP $code)।")
        }
    }
}
