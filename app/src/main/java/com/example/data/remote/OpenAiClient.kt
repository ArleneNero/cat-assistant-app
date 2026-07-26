package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import kotlin.random.Random
import kotlinx.coroutines.delay
import retrofit2.HttpException
import com.squareup.moshi.JsonDataException

sealed interface AiError {
    data object Unauthorized : AiError
    data class RateLimited(val retryAfterMillis: Long?) : AiError
    data object Network : AiError
    data object ProviderUnavailable : AiError
    data object InvalidConfiguration : AiError
    data object InvalidResponse : AiError
    data class Unknown(val cause: Throwable) : AiError
}

class AiRequestException(val error: AiError, cause: Throwable? = null) : Exception(cause)

object AiErrorPolicy {
    fun classify(cause: Throwable): AiError = when (cause) {
        is AiRequestException -> cause.error
        is HttpException -> when (cause.code()) {
            401, 403 -> AiError.Unauthorized
            429 -> AiError.RateLimited(retryAfterMillis(cause))
            502, 503, 504 -> AiError.ProviderUnavailable
            400, 404 -> AiError.InvalidConfiguration
            in 500..599 -> AiError.ProviderUnavailable
            else -> AiError.Unknown(cause)
        }
        is JsonDataException -> AiError.InvalidResponse
        is IOException -> AiError.Network
        is IllegalArgumentException -> AiError.InvalidConfiguration
        else -> AiError.Unknown(cause)
    }

    fun shouldRetry(cause: Throwable): Boolean = when (cause) {
        is HttpException -> cause.code() in setOf(429, 502, 503, 504)
        is SocketTimeoutException -> true
        is SocketException -> cause.message.orEmpty().contains("reset", true) || cause.message.orEmpty().contains("timed out", true)
        else -> false
    }

    fun retryAfterMillis(cause: HttpException): Long? =
        cause.response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull()?.times(1000L)

    fun userMessage(error: AiError): String = when (error) {
        AiError.Unauthorized -> "API key tidak valid atau tidak memiliki izin."
        is AiError.RateLimited -> "Batas permintaan AI tercapai. Coba lagi setelah beberapa saat."
        AiError.Network -> "Jaringan ke layanan AI terputus. Periksa koneksi lalu coba lagi."
        AiError.ProviderUnavailable -> "Layanan AI sedang tidak tersedia. Coba lagi nanti."
        AiError.InvalidConfiguration -> "Konfigurasi layanan AI tidak valid. Periksa URL, model, dan API key."
        AiError.InvalidResponse -> "Layanan AI mengirim respons yang tidak dapat dibaca."
        is AiError.Unknown -> "Terjadi kesalahan AI yang tidak dikenal."
    }
}

data class OpenAiMessage(
    val role: String,
    val content: String
)

data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val temperature: Float? = null
)

data class OpenAiChatResponse(
    val choices: List<OpenAiChoice>? = null,
    val error: OpenAiErrorDetail? = null
)

data class OpenAiChoice(
    val message: OpenAiMessage
)

data class OpenAiErrorDetail(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null
)

interface OpenAiApiService {
    @POST
    suspend fun chatCompletions(
        @Url url: String,
        @Header("Authorization") authHeader: String,
        @Body request: OpenAiChatRequest
    ): OpenAiChatResponse
}

object OpenAiClient {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val service: OpenAiApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl("https://localhost/") // placeholder base URL, overridden by @Url
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        retrofit.create(OpenAiApiService::class.java)
    }

    suspend fun executeWithRetry(
        maxAttempts: Int = 3,
        call: suspend () -> OpenAiChatResponse
    ): OpenAiChatResponse {
        var attempt = 1
        while (true) {
            try {
                val response = call()
                if (response.choices?.firstOrNull()?.message?.content.isNullOrBlank()) {
                    throw AiRequestException(AiError.InvalidResponse)
                }
                return response
            } catch (cause: Throwable) {
                val classified = AiErrorPolicy.classify(cause)
                if (attempt >= maxAttempts || !AiErrorPolicy.shouldRetry(cause)) {
                    throw if (cause is AiRequestException) cause else AiRequestException(classified, cause)
                }
                val retryAfter = (classified as? AiError.RateLimited)?.retryAfterMillis
                val exponential = 1000L * (1L shl (attempt - 1))
                delay(retryAfter ?: (exponential + Random.nextLong(50L, 251L)))
                attempt++
            }
        }
    }
}
