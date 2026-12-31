package com.paisa.finance.data.remote

import com.paisa.finance.core.common.AppResult
import com.paisa.finance.domain.model.AiMode
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GroqChatMessage(
    val role: String,
    val content: String
)

@Serializable
data class GroqChatRequest(
    val model: String,
    val messages: List<GroqChatMessage>,
    val temperature: Double = 0.35,
    @SerialName("max_tokens") val maxTokens: Int = 1024,
    val stream: Boolean = true
)

@Serializable
data class GroqStreamChunk(
    val choices: List<GroqStreamChoice> = emptyList()
)

@Serializable
data class GroqStreamChoice(
    val delta: GroqDelta = GroqDelta()
)

@Serializable
data class GroqDelta(
    val content: String? = null
)

@Serializable
data class GroqModelsResponse(
    val data: List<GroqModelInfo> = emptyList()
)

@Serializable
data class GroqModelInfo(
    val id: String,
    @SerialName("owned_by") val ownedBy: String? = null
)

sealed interface AnshStreamEvent {
    data class Delta(val text: String) : AnshStreamEvent
    data object Done : AnshStreamEvent
    data class Error(val message: String) : AnshStreamEvent
}

/**
 * Ktor Client for ANSH — Powered by Groq.
 * Supports:
 *  - Backend Proxy Mode (production recommended; proxy holds GROQ_API_KEY and verifies Firebase token)
 *  - Bring Your Own Key (BYOK) Mode (encrypted via Android Keystore)
 */
@Singleton
class GroqAiClient @Inject constructor(
    private val httpClient: HttpClient
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun streamChat(
        mode: AiMode,
        proxyBaseUrl: String,
        byokApiKey: String?,
        firebaseIdToken: String?,
        modelId: String,
        messages: List<GroqChatMessage>
    ): Flow<AnshStreamEvent> = flow {
        val (endpoint, authHeader) = when (mode) {
            AiMode.PROXY -> {
                val base = proxyBaseUrl.trim().trimEnd('/')
                if (base.isBlank() || !base.startsWith("https://")) {
                    emit(AnshStreamEvent.Error("Configure a valid HTTPS ANSH proxy URL in Settings → ANSH AI Configuration, or switch to BYOK mode."))
                    return@flow
                }
                "$base/v1/ansh/chat" to firebaseIdToken?.let { "Bearer $it" }
            }
            AiMode.BYOK -> {
                val key = byokApiKey?.trim()
                if (key.isNullOrBlank()) {
                    emit(AnshStreamEvent.Error("Add your Groq API key in Settings → ANSH AI Configuration (BYOK mode) or connect the PAISA backend proxy."))
                    return@flow
                }
                "https://api.groq.com/openai/v1/chat/completions" to "Bearer $key"
            }
        }

        val payload = GroqChatRequest(
            model = modelId.ifBlank { "llama-3.3-70b-versatile" },
            messages = messages,
            stream = true
        )

        try {
            httpClient.preparePost(endpoint) {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Accept, "text/event-stream")
                if (!authHeader.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, authHeader)
                }
                setBody(json.encodeToString(GroqChatRequest.serializer(), payload))
            }.execute { response ->
                when (response.status) {
                    HttpStatusCode.Unauthorized -> {
                        emit(AnshStreamEvent.Error("Authentication failed (401). Please check your Groq API key or sign in again."))
                        return@execute
                    }
                    HttpStatusCode.TooManyRequests -> {
                        emit(AnshStreamEvent.Error("Rate limit reached (429). Please wait a moment and try again."))
                        return@execute
                    }
                    else -> if (response.status.value >= 400) {
                        val errBody = runCatching { response.bodyAsText().take(240) }.getOrDefault("")
                        emit(AnshStreamEvent.Error("AI service returned ${response.status.value}. $errBody".trim()))
                        return@execute
                    }
                }

                val channel = response.bodyAsChannel()
                while (!channel.isClosedForRead) {
                    val line = channel.readUTF8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") {
                        emit(AnshStreamEvent.Done)
                        return@execute
                    }
                    val chunk = runCatching {
                        json.decodeFromString(GroqStreamChunk.serializer(), data)
                    }.getOrNull()
                    val text = chunk?.choices?.firstOrNull()?.delta?.content
                    if (!text.isNullOrEmpty()) {
                        emit(AnshStreamEvent.Delta(text))
                    }
                }
                emit(AnshStreamEvent.Done)
            }
        } catch (e: Exception) {
            emit(
                AnshStreamEvent.Error(
                    e.localizedMessage ?: "Network error while contacting ANSH AI service."
                )
            )
        }
    }

    suspend fun fetchAvailableModels(
        mode: AiMode,
        proxyBaseUrl: String,
        byokApiKey: String?,
        firebaseIdToken: String?
    ): AppResult<List<String>> {
        return try {
            val (endpoint, authHeader) = when (mode) {
                AiMode.PROXY -> {
                    val base = proxyBaseUrl.trim().trimEnd('/')
                    if (base.isBlank() || !base.startsWith("https://")) {
                        return AppResult.Error("Enter a valid HTTPS proxy URL first.")
                    }
                    "$base/v1/ansh/models" to firebaseIdToken?.let { "Bearer $it" }
                }
                AiMode.BYOK -> {
                    val key = byokApiKey?.trim()
                    if (key.isNullOrBlank()) {
                        return AppResult.Error("Enter your Groq API key first.")
                    }
                    "https://api.groq.com/openai/v1/models" to "Bearer $key"
                }
            }
            val response = httpClient.get(endpoint) {
                if (!authHeader.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, authHeader)
                }
            }
            if (response.status.value >= 400) {
                return AppResult.Error("Failed to verify models (HTTP ${response.status.value}).")
            }
            val body = response.bodyAsText()
            val parsed = json.decodeFromString(GroqModelsResponse.serializer(), body)
            val ids = parsed.data.map { it.id }.sorted()
            if (ids.isEmpty()) AppResult.Error("No models returned by Groq.") else AppResult.Success(ids)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Unable to reach Groq models endpoint.", e)
        }
    }
}
