package com.paisa.backend

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readUTF8Line
import io.ktor.utils.io.writeStringUtf8
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.security.Signature
import java.security.cert.CertificateFactory
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class ProxyChatMessage(val role: String, val content: String)

@Serializable
data class ProxyChatRequest(
    val model: String = "llama-3.3-70b-versatile",
    val messages: List<ProxyChatMessage>,
    val temperature: Double = 0.35,
    @SerialName("max_tokens") val maxTokens: Int = 1024,
    val stream: Boolean = true
)

@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val groqConfigured: Boolean,
    val firebaseAuthEnforced: Boolean
)

@Serializable
data class ErrorResponse(val error: String)

data class ProxyConfig(
    val groqApiKey: String = System.getenv("GROQ_API_KEY").orEmpty(),
    val firebaseProjectId: String = System.getenv("FIREBASE_PROJECT_ID").orEmpty(),
    val maxRequestsPerMinute: Int = System.getenv("RATE_LIMIT_PER_MIN")?.toIntOrNull() ?: 20
)

class SlidingWindowRateLimiter(private val maxRequests: Int, private val windowMillis: Long = 60_000L) {
    private val buckets = ConcurrentHashMap<String, ArrayDeque<Long>>()

    @Synchronized
    fun allow(clientKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val queue = buckets.getOrPut(clientKey) { ArrayDeque() }
        while (queue.isNotEmpty() && nowMillis - queue.first() >= windowMillis) {
            queue.removeFirst()
        }
        return if (queue.size >= maxRequests) {
            false
        } else {
            queue.addLast(nowMillis)
            true
        }
    }
}

object RequestValidator {
    private val allowedRoles = setOf("system", "user", "assistant")

    fun validate(request: ProxyChatRequest): String? = when {
        request.messages.isEmpty() -> "Messages cannot be empty."
        request.messages.size > 30 -> "Too many messages in request."
        request.messages.any { it.role !in allowedRoles } -> "Invalid message role."
        request.messages.sumOf { it.content.length } > 32_000 -> "Prompt payload exceeds limit."
        request.model.isBlank() || request.model.length > 80 -> "Invalid model identifier."
        else -> null
    }
}

class FirebaseJwtVerifier(
    private val projectId: String,
    private val httpClient: HttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cachedCerts: Map<String, String> = emptyMap()
    @Volatile private var cacheExpiryMillis: Long = 0L

    suspend fun verifyBearerToken(authHeader: String?): String? {
        if (projectId.isBlank()) return "anonymous"
        val token = authHeader?.removePrefix("Bearer ")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parts = token.split('.')
        if (parts.size != 3) return null

        return runCatching {
            val decoder = Base64.getUrlDecoder()
            val headerJson = String(decoder.decode(parts[0]), Charsets.UTF_8)
            val payloadJson = String(decoder.decode(parts[1]), Charsets.UTF_8)
            val sigBytes = decoder.decode(parts[2])

            val headerObj = json.decodeFromString<Map<String, String>>(headerJson)
            val kid = headerObj["kid"] ?: return null
            val alg = headerObj["alg"] ?: return null
            if (alg != "RS256") return null

            val certs = loadPublicCerts()
            val certPem = certs[kid] ?: return null
            val certFactory = CertificateFactory.getInstance("X.509")
            val cert = certFactory.generateCertificate(ByteArrayInputStream(certPem.toByteArray(Charsets.UTF_8)))

            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(cert.publicKey)
            verifier.update("${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII))
            if (!verifier.verify(sigBytes)) return null

            val element = json.parseToJsonElement(payloadJson)
            val obj = element as? kotlinx.serialization.json.JsonObject ?: return null
            val aud = (obj["aud"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            val iss = (obj["iss"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            val sub = (obj["sub"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            val exp = (obj["exp"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull() ?: return null
            val nowSec = System.currentTimeMillis() / 1000L

            if (aud != projectId) return null
            if (iss != "https://securetoken.google.com/$projectId") return null
            if (sub.isNullOrBlank()) return null
            if (exp <= nowSec) return null
            sub
        }.getOrNull()
    }

    private suspend fun loadPublicCerts(): Map<String, String> {
        val now = System.currentTimeMillis()
        if (cachedCerts.isNotEmpty() && now < cacheExpiryMillis) return cachedCerts
        val response = httpClient.get("https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com")
        val map = json.decodeFromString<Map<String, String>>(response.bodyAsText())
        cachedCerts = map
        cacheExpiryMillis = now + 3_600_000L
        return map
    }
}

fun Application.configurePaisaProxy(
    config: ProxyConfig = ProxyConfig(),
    outboundClient: HttpClient = HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000L
            connectTimeoutMillis = 15_000L
        }
    }
) {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val rateLimiter = SlidingWindowRateLimiter(config.maxRequestsPerMinute)
    val jwtVerifier = FirebaseJwtVerifier(config.firebaseProjectId, outboundClient)

    install(CallLogging)
    install(ContentNegotiation) { json(json) }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse(cause.message ?: "Internal server error")
            )
        }
    }

    routing {
        get("/") {
            call.respond(
                HealthResponse(
                    status = "ok",
                    service = "paisa-ansh-proxy",
                    groqConfigured = config.groqApiKey.isNotBlank(),
                    firebaseAuthEnforced = config.firebaseProjectId.isNotBlank()
                )
            )
        }

        get("/health") {
            call.respond(
                HealthResponse(
                    status = "ok",
                    service = "paisa-ansh-proxy",
                    groqConfigured = config.groqApiKey.isNotBlank(),
                    firebaseAuthEnforced = config.firebaseProjectId.isNotBlank()
                )
            )
        }

        get("/v1/ansh/models") {
            if (config.groqApiKey.isBlank()) {
                call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("GROQ_API_KEY is not configured on proxy."))
                return@get
            }
            val uid = jwtVerifier.verifyBearerToken(call.request.header(HttpHeaders.Authorization))
            if (uid == null) {
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Valid Firebase ID token required."))
                return@get
            }
            if (!rateLimiter.allow(uid)) {
                call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Rate limit exceeded. Try again shortly."))
                return@get
            }
            val resp = outboundClient.get("https://api.groq.com/openai/v1/models") {
                header(HttpHeaders.Authorization, "Bearer ${config.groqApiKey}")
            }
            call.respondText(resp.bodyAsText(), ContentType.Application.Json, resp.status)
        }

        post("/v1/ansh/chat") {
            if (config.groqApiKey.isBlank()) {
                call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("GROQ_API_KEY is not configured on proxy."))
                return@post
            }
            val uid = jwtVerifier.verifyBearerToken(call.request.header(HttpHeaders.Authorization))
            if (uid == null) {
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Valid Firebase ID token required."))
                return@post
            }
            if (!rateLimiter.allow(uid)) {
                call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Rate limit exceeded. Try again shortly."))
                return@post
            }
            val req = call.receive<ProxyChatRequest>()
            val err = RequestValidator.validate(req)
            if (err != null) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(err))
                return@post
            }

            val sanitized = req.copy(
                maxTokens = req.maxTokens.coerceIn(64, 2048),
                temperature = req.temperature.coerceIn(0.0, 1.2),
                stream = true
            )
            val bodyJson = json.encodeToString(ProxyChatRequest.serializer(), sanitized)

            call.respondBytesWriter(contentType = ContentType.Text.EventStream) {
                outboundClient.preparePost("https://api.groq.com/openai/v1/chat/completions") {
                    contentType(ContentType.Application.Json)
                    header(HttpHeaders.Authorization, "Bearer ${config.groqApiKey}")
                    header(HttpHeaders.Accept, "text/event-stream")
                    setBody(bodyJson)
                }.execute { groqResp ->
                    if (groqResp.status.value >= 400) {
                        val txt = groqResp.bodyAsText().take(200)
                        writeStringUtf8("data: {\"choices\":[{\"delta\":{\"content\":\"Groq error ${groqResp.status.value}: $txt\"}}]}\n\n")
                        writeStringUtf8("data: [DONE]\n\n")
                        return@execute
                    }
                    val channel = groqResp.bodyAsChannel()
                    while (!channel.isClosedForRead) {
                        val line = channel.readUTF8Line() ?: break
                        writeStringUtf8("$line\n")
                        flush()
                    }
                }
            }
        }
    }
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 80
    val server = embeddedServer(Netty, port = port, host = "0.0.0.0") {
        configurePaisaProxy()
    }
    Runtime.getRuntime().addShutdownHook(Thread {
        server.stop(gracePeriodMillis = 2_000L, timeoutMillis = 5_000L)
    })
    server.start(wait = true)
}
