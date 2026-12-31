package com.paisa.backend

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyServerTest {

    @Test
    fun healthEndpointReportsStatusWithoutExposingSecrets() = testApplication {
        application {
            configurePaisaProxy(ProxyConfig(groqApiKey = "", firebaseProjectId = ""))
        }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("paisa-ansh-proxy"))
        assertTrue(body.contains("\"groqConfigured\":false"))
    }

    @Test
    fun chatEndpointReturns503WhenGroqKeyMissing() = testApplication {
        application {
            configurePaisaProxy(ProxyConfig(groqApiKey = "", firebaseProjectId = ""))
        }
        val response = client.post("/v1/ansh/chat") {
            contentType(ContentType.Application.Json)
            setBody("""{"messages":[{"role":"user","content":"Hello"}]}""")
        }
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
    }

    @Test
    fun rateLimiterBlocksExcessRequests() {
        val limiter = SlidingWindowRateLimiter(maxRequests = 2, windowMillis = 10_000L)
        assertTrue(limiter.allow("user1", 1000L))
        assertTrue(limiter.allow("user1", 2000L))
        assertFalse(limiter.allow("user1", 3000L))
        assertTrue(limiter.allow("user1", 12_000L))
    }

    @Test
    fun requestValidatorRejectsInvalidRolesAndEmptyMessages() {
        assertNotNull(RequestValidator.validate(ProxyChatRequest(messages = emptyList())))
        assertNotNull(
            RequestValidator.validate(
                ProxyChatRequest(messages = listOf(ProxyChatMessage("tool_hack", "SELECT *")))
            )
        )
        assertNull(
            RequestValidator.validate(
                ProxyChatRequest(messages = listOf(ProxyChatMessage("user", "Mera kharcha kitna hai?")))
            )
        )
    }
}
