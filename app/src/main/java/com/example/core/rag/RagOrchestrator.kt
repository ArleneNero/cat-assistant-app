package com.example.core.rag

import com.example.data.local.AppDatabase
import java.time.Clock
import java.time.ZoneId

data class RagOrchestration(
    val result: RetrievalResult,
    val hits: List<RetrievalHit>,
    val evaluated: List<RetrievalHit>,
    val prompt: String,
    val deterministicMessage: String?,
    val elapsedMillis: Long
)

class RagOrchestrator(
    private val db: AppDatabase,
    private val embeddingGateway: EmbeddingGateway,
    private val clock: Clock = Clock.system(ZoneId.of("Asia/Jakarta"))
) {
    suspend fun retrieve(query: String, roleId: String, sourceType: String?, roomId: Int?, topK: Int = 5, threshold: Float = 0.30f): RagOrchestration {
        val started = System.currentTimeMillis()
        var evaluated = emptyList<RetrievalHit>()
        val result = RagManager.retrieveHybrid(
            db = db,
            embeddingGateway = embeddingGateway,
            assistantId = IndexableContent.OWNER_ID,
            roleId = roleId,
            query = query,
            filterSourceType = sourceType,
            filterRoomId = roomId,
            topK = topK,
            scoreThreshold = threshold,
            onEvaluated = { evaluated = it }
        )
        val hits = (result as? RetrievalResult.Ready)?.hits.orEmpty()
        val deterministic = when (result) {
            RetrievalResult.NoData -> "Belum ada data pribadi yang tersimpan untuk menjawab pertanyaan ini."
            RetrievalResult.NoRelevantContext -> "Data tersedia, tetapi tidak ada konteks yang cukup relevan untuk menjawab pertanyaan ini."
            is RetrievalResult.Failed -> "Pencarian data gagal. Coba lagi setelah penyimpanan lokal siap."
            is RetrievalResult.Ready -> null
        }
        val prompt = if (hits.isNotEmpty()) PromptBuilder.buildPrompt(query, hits.map { it.chunk }, clock) else query
        return RagOrchestration(result, hits, evaluated, prompt, deterministic, System.currentTimeMillis() - started)
    }
}
