package com.example.services

import com.example.core.rag.RetrievalHit
import com.example.data.local.Note
import com.example.data.repository.NotesQuery
import com.example.data.repository.NotesRepository

class NotesQueryService(private val repository: NotesRepository) {
    suspend fun query(query: NotesQuery): List<Note> = repository.queryNotes(query)

    fun rankMetadataCandidates(candidates: List<Note>, hits: List<RetrievalHit>): List<Note> {
        val byId = candidates.associateBy { it.id }
        return hits.mapNotNull { byId[it.chunk.sourceId] }.distinctBy { it.id }
    }
}
