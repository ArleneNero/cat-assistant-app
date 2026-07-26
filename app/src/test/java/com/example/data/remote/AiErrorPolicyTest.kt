package com.example.data.remote

import com.squareup.moshi.JsonDataException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class AiErrorPolicyTest {
    private fun http(code: Int, retryAfter: String? = null): HttpException {
        val headers = okhttp3.Headers.Builder().apply {
            if (retryAfter != null) add("Retry-After", retryAfter)
        }.build()
        val raw = okhttp3.Response.Builder()
            .request(okhttp3.Request.Builder().url("https://example.test").build())
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .headers(headers)
            .build()
        val body = "{}".toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(body, raw))
    }

    @Test fun maps401WithoutRetry() {
        val cause = http(401)
        assertTrue(AiErrorPolicy.classify(cause) is AiError.Unauthorized)
        assertFalse(AiErrorPolicy.shouldRetry(cause))
    }

    @Test fun maps429AndHonorsRetryAfter() {
        val cause = http(429, "7")
        val error = AiErrorPolicy.classify(cause) as AiError.RateLimited
        assertEquals(7000L, error.retryAfterMillis)
        assertTrue(AiErrorPolicy.shouldRetry(cause))
    }

    @Test fun mapsNetworkAnd503Separately() {
        assertTrue(AiErrorPolicy.classify(IOException("offline")) is AiError.Network)
        assertTrue(AiErrorPolicy.classify(http(503)) is AiError.ProviderUnavailable)
        assertTrue(AiErrorPolicy.shouldRetry(http(503)))
        assertTrue(AiErrorPolicy.shouldRetry(SocketTimeoutException("timeout")))
    }

    @Test fun parseErrorsAreInvalidResponseAndNeverRetried() {
        val cause = JsonDataException("bad json")
        assertTrue(AiErrorPolicy.classify(cause) is AiError.InvalidResponse)
        assertFalse(AiErrorPolicy.shouldRetry(cause))
    }

    @Test fun errorMessagesAreDistinct() {
        val messages = listOf(
            AiErrorPolicy.userMessage(AiError.Unauthorized),
            AiErrorPolicy.userMessage(AiError.RateLimited(null)),
            AiErrorPolicy.userMessage(AiError.Network),
            AiErrorPolicy.userMessage(AiError.ProviderUnavailable),
            AiErrorPolicy.userMessage(AiError.InvalidResponse)
        )
        assertEquals(messages.size, messages.toSet().size)
    }
}
