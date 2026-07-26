package com.example.data.repository

import com.example.data.local.*
import kotlinx.coroutines.flow.Flow

data class NotesQuery(
    val text: String? = null,
    val folderIds: Set<Int>? = null,
    val tagIds: Set<Int>? = null,
    val includeArchived: Boolean = false,
    val includeTrashed: Boolean = false,
    val pinnedOnly: Boolean = false
)

interface NotesRepository {
    val allNotes: Flow<List<Note>>
    val allNoteFolders: Flow<List<NoteFolder>>
    val allNoteTags: Flow<List<NoteTag>>
    val allNoteCrossRefs: Flow<List<NoteTagCrossRef>>

    suspend fun getNote(id: String): Note?
    suspend fun insertNote(note: Note)
    suspend fun updateNote(note: Note)
    suspend fun deleteNote(note: Note)

    suspend fun searchNotes(query: String): List<Note>
    suspend fun queryNotes(query: NotesQuery): List<Note>

    suspend fun getRevisions(noteId: String): List<NoteRevision>
    suspend fun insertRevision(revision: NoteRevision)

    suspend fun getAttachments(noteId: String): List<NoteAttachment>
    suspend fun insertAttachment(attachment: NoteAttachment)
    suspend fun deleteAttachment(attachment: NoteAttachment)

    suspend fun getTagsForNote(noteId: String): List<NoteTag>
    suspend fun insertNoteTagCrossRef(crossRef: NoteTagCrossRef)
    suspend fun deleteNoteTagCrossRef(noteId: String, tagId: Int)
    suspend fun clearNoteTags(noteId: String)

    suspend fun insertNoteFolder(folder: NoteFolder): Long
    suspend fun deleteNoteFolder(folder: NoteFolder)

    suspend fun insertNoteTag(tag: NoteTag): Long
    suspend fun deleteNoteTag(tag: NoteTag)
}
