package com.example.data.remote

import java.net.URI

sealed interface AiGatewayResult {
    data class Success(val text: String) : AiGatewayResult
    data class Failure(val error: AiError) : AiGatewayResult
}

class AiGateway {
    suspend fun chat(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Float = 0.7f
    ): AiGatewayResult {
        if (apiKey.isBlank() || model.isBlank()) return AiGatewayResult.Failure(AiError.InvalidConfiguration)
        val safeBaseUrl = validateAiBaseUrl(baseUrl) ?: return AiGatewayResult.Failure(AiError.InvalidConfiguration)
        val url = "${safeBaseUrl.trimEnd('/')}/chat/completions"
        val request = OpenAiChatRequest(
            model,
            listOf(OpenAiMessage("system", systemPrompt), OpenAiMessage("user", userPrompt)),
            temperature.coerceIn(0.0f, 1.0f)
        )
        return try {
            val response = OpenAiClient.executeWithRetry { OpenAiClient.service.chatCompletions(url, "Bearer $apiKey", request) }
            val content = response.choices?.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
                ?: return AiGatewayResult.Failure(AiError.InvalidResponse)
            AiGatewayResult.Success(content)
        } catch (e: AiRequestException) {
            AiGatewayResult.Failure(e.error)
        } catch (e: Throwable) {
            AiGatewayResult.Failure(AiErrorPolicy.classify(e))
        }
    }
}

internal fun validateAiBaseUrl(raw: String): String? = runCatching {
    val uri = URI(raw.trim())
    val host = uri.host?.lowercase() ?: return null
    if (uri.scheme != "https" || uri.userInfo != null || uri.fragment != null) return null
    val blocked = host == "localhost" || host == "0.0.0.0" || host == "::1" ||
        host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") ||
        Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(host)
    if (blocked) null else uri.toString().trimEnd('/')
}.getOrNull()


/**
 * R5 - Penyebab kegagalan mode Tanya.
 *
 * Kontrak mode Tanya tetap "retrieval + AI, nol write": tipe ini TIDAK mengganti
 * jawaban AI dengan jawaban deterministik, ia hanya membedakan PENYEBAB kegagalan
 * agar pesan yang tampil spesifik dan bisa ditindaklanjuti pengguna.
 */
sealed interface AskDegradation {
    data object AiDisabled : AskDegradation
    data object ApiKeyMissing : AskDegradation
    data object RetrievalEmpty : AskDegradation
    data class Failed(val error: AiError) : AskDegradation
}

object AskDegradationPolicy {
    private const val INPUT_HINT =
        "Untuk mencatat atau mengubah data, kamu tetap bisa pakai mode Input."

    fun message(cause: AskDegradation): String = when (cause) {
        AskDegradation.AiDisabled ->
            "AI masih nonaktif di Setelan, jadi mode Tanya belum bisa menyusun jawaban. " +
                "Aktifkan AI di Setelan AI dulu. $INPUT_HINT"

        AskDegradation.ApiKeyMissing ->
            "Kunci AI (API key) belum diisi di Setelan AI, jadi mode Tanya belum bisa menyusun jawaban. " +
                "Isi API key-nya dulu. $INPUT_HINT"

        AskDegradation.RetrievalEmpty ->
            "Aku tidak menemukan data yang relevan di catatanmu untuk pertanyaan ini, " +
                "jadi aku tidak akan mengarang jawaban. " +
                "Coba sebutkan kata kunci, tanggal, atau nama yang lebih spesifik."

        is AskDegradation.Failed -> when (val error = cause.error) {
            is AiError.RateLimited -> {
                val waitHint = error.retryAfterMillis
                    ?.let { " Coba lagi sekitar ${(it / 1000).coerceAtLeast(1)} detik lagi." }
                    ?: " Coba lagi beberapa saat lagi."
                "Batas pemakaian layanan AI sedang tercapai, jadi jawaban Tanya belum bisa dibuat." +
                    waitHint + " " + INPUT_HINT
            }
            AiError.Network ->
                "Koneksi ke layanan AI gagal, jadi jawaban Tanya belum bisa dibuat. " +
                    "Periksa jaringanmu lalu coba lagi. $INPUT_HINT"
            AiError.Unauthorized ->
                "Kunci AI ditolak layanan (tidak valid atau tanpa izin), jadi jawaban Tanya belum bisa dibuat. " +
                    "Perbarui API key di Setelan AI. $INPUT_HINT"
            AiError.InvalidConfiguration ->
                "Konfigurasi AI belum benar (URL, model, atau API key), jadi jawaban Tanya belum bisa dibuat. " +
                    "Periksa Setelan AI. $INPUT_HINT"
            AiError.ProviderUnavailable ->
                "Layanan AI sedang tidak tersedia, jadi jawaban Tanya belum bisa dibuat. " +
                    "Coba lagi nanti. $INPUT_HINT"
            AiError.InvalidResponse ->
                "Layanan AI mengirim respons yang tidak bisa kubaca, jadi aku tidak menampilkan " +
                    "jawaban yang belum terverifikasi. Coba ulangi pertanyaannya. $INPUT_HINT"
            is AiError.Unknown ->
                "Terjadi kesalahan AI yang tidak dikenali, jadi jawaban Tanya belum bisa dibuat. " +
                    "Coba lagi sebentar. $INPUT_HINT"
        }
    }
}
