package com.example.ui.chat

import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.NotesQuery
import com.example.core.rag.IndexableContent
import com.example.core.rag.RagManager
import com.example.core.rag.RetrievalResult
import com.example.core.rag.RagOrchestrator
import com.example.services.NotesQueryService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.util.Locale

fun ChatViewModel.loadNotes(): List<CatNote> {
    val raw = prefs.getString("cat_notes_list", "") ?: ""
    if (raw.isEmpty()) return emptyList()
    return raw.split("###").mapNotNull { line ->
        val parts = line.split("||")
        if (parts.size >= 5) {
            CatNote(
                id = parts[0],
                title = parts[1],
                content = parts[2].replace("~newline~", "\n"),
                tags = if (parts[3].isEmpty()) emptyList() else parts[3].split(","),
                timestamp = parts[4].toLongOrNull() ?: System.currentTimeMillis(),
                sourceRoleId = parts.getOrNull(5)?.ifEmpty { null },
                sourceRoomId = parts.getOrNull(6)?.toIntOrNull(),
                sourceMessageId = parts.getOrNull(7)?.ifEmpty { null }
            )
        } else null
    }
}

fun ChatViewModel.saveNotes(notes: List<CatNote>, writeGuard: () -> Boolean = { true }) {
    viewModelScope.launch {
        domainListMutationMutex.withLock {
        if (!writeGuard()) return@withLock
        val currentDbNotes = repository.allNotes.first()
        val currentDbNoteIds = currentDbNotes.map { it.id }.toSet()
        val incomingNoteIds = notes.map { it.id }.toSet()

        val toDelete = currentDbNotes.filter { it.id !in incomingNoteIds }
        toDelete.forEach { 
            repository.deleteNote(it)
            deleteNoteFromRag(it.id)
        }

        notes.forEach { catNote ->
            val existing = currentDbNotes.firstOrNull { it.id == catNote.id }
            if (existing == null) {
                val newNote = Note(
                    id = catNote.id,
                    title = catNote.title,
                    content = catNote.content,
                    createdAt = catNote.timestamp,
                    updatedAt = catNote.timestamp,
                    sourceRoleId = catNote.sourceRoleId,
                    sourceRoomId = catNote.sourceRoomId,
                    sourceMessageId = catNote.sourceMessageId,
                    folderId = catNote.folderId,
                    isPinned = catNote.isPinned
                )
                repository.insertNote(newNote)
                indexNoteForRag(newNote)
                catNote.tags.forEach { tagName ->
                    val existingTags = repository.allNoteTags.first()
                    var tag = existingTags.firstOrNull { it.name.equals(tagName, ignoreCase = true) }
                    val tId = if (tag != null) {
                        tag.id
                    } else {
                        repository.insertNoteTag(NoteTag(name = tagName)).toInt()
                    }
                    repository.insertNoteTagCrossRef(NoteTagCrossRef(catNote.id, tId))
                }
            } else {
                if (existing.title != catNote.title || 
                    existing.content != catNote.content ||
                    existing.isPinned != catNote.isPinned ||
                    existing.folderId != catNote.folderId) {
                    if (existing.content != catNote.content) {
                        repository.insertRevision(NoteRevision(noteId = existing.id, content = existing.content))
                    }
                    val updatedNote = existing.copy(
                        title = catNote.title,
                        content = catNote.content,
                        isPinned = catNote.isPinned,
                        folderId = catNote.folderId,
                        updatedAt = System.currentTimeMillis()
                    )
                    repository.updateNote(updatedNote)
                    indexNoteForRag(updatedNote)
                }
                // Existing notes must also persist tag additions/removals.
                repository.clearNoteTags(catNote.id)
                catNote.tags.distinctBy { it.lowercase(Locale.ROOT) }.forEach { tagName ->
                    val existingTags = repository.allNoteTags.first()
                    val tagId = existingTags.firstOrNull { it.name.equals(tagName, ignoreCase = true) }?.id
                        ?: repository.insertNoteTag(NoteTag(name = tagName)).toInt()
                    repository.insertNoteTagCrossRef(NoteTagCrossRef(catNote.id, tagId))
                }
            }
        }
        triggerFirebaseSync()
        }
    }
}

fun ChatViewModel.insertNoteFolder(name: String, colorHex: String = "#E2E8F0") {
    viewModelScope.launch {
        repository.insertNoteFolder(NoteFolder(name = name, color = colorHex))
    }
}

/**
 * Read-only Notes routing for ASK mode. Keep this separate from
 * [handleNotesIntents], because that handler also contains create/edit/delete
 * branches and must only be reachable from INPUT mode.
 */
suspend fun ChatViewModel.handleNotesReadOnlyIntents(
    rawInput: String,
    context: RequestContext
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val asksForList = listOf("apa saja", "daftar", "list", "tampilkan", "lihat catatan").any(clean::contains)
    val asksToFind = listOf("cari", "temukan", "find").any(clean::contains)
    val asksToOpen = listOf("buka", "baca", "detail", "tampilkan catatan").any(clean::contains)
    val asksToCount = listOf("berapa catatan", "jumlah catatan", "hitung catatan").any(clean::contains)
    val asksToSummarize = listOf("ringkas", "rangkum", "summary", "summarize").any(clean::contains)
    if (!asksForList && !asksToFind && !asksToOpen && !asksToCount && !asksToSummarize) return false

    val folders = repository.allNoteFolders.first()
    val tags = repository.allNoteTags.first()
    val requestedFolder = folders.firstOrNull { folder ->
        clean.contains("folder ${folder.name.lowercase(Locale.ROOT)}")
    }
    val requestedTag = tags.firstOrNull { tag ->
        clean.contains("tag ${tag.name.lowercase(Locale.ROOT)}") ||
            clean.contains("#${tag.name.lowercase(Locale.ROOT)}")
    }
    val includeArchived = clean.contains("arsip") || clean.contains("archived")
    val includeTrashed = clean.contains("trash") || clean.contains("sampah") || clean.contains("dihapus")
    val pinnedOnly = clean.contains("pin") || clean.contains("tersemat")

    var text = clean
        .replace(Regex("apa saja|daftar|list|tampilkan|lihat|cari|temukan|find|buka|baca|detail|berapa|jumlah|hitung|ringkas|rangkum|summary|summarize|catatan|yang ada"), " ")
        .replace(Regex("di folder\\s+[\\p{L}0-9 _'-]+?(?=\\?|,|$)"), " ")
        .replace(Regex("(?:dengan\\s+)?tag\\s+[\\p{L}0-9 _'-]+?(?=\\?|,|$)"), " ")
        .replace(Regex("#[\\p{L}0-9_-]+"), " ")
        .replace(Regex("arsip|archived|trash|sampah|dihapus|pin|tersemat"), " ")
        .replace(Regex("\\s+"), " ")
        .trim(' ', ':', '?', '!', '.', ',')
    if (asksForList || asksToCount) text = ""

    val query = NotesQuery(
        text = text.takeIf { it.isNotBlank() },
        folderIds = requestedFolder?.let { setOf(it.id) } ?: context.query.folderIds,
        tagIds = requestedTag?.let { setOf(it.id) } ?: context.query.tagIds,
        includeArchived = includeArchived,
        includeTrashed = includeTrashed,
        pinnedOnly = pinnedOnly
    )
    val queryService = NotesQueryService(repository)
    var results = queryService.query(query)
    if (asksToFind && query.text != null && !includeArchived && !includeTrashed) {
        val metadataCandidates = queryService.query(query.copy(text = null))
        val rankedHits = RagOrchestrator(db, embeddingService).retrieve(
            query = query.text,
            roleId = "NOTES",
            sourceType = "Note",
            roomId = null,
            topK = 20,
            threshold = 0f
        ).hits
        val rankedCandidates = queryService.rankMetadataCandidates(metadataCandidates, rankedHits)
        if (rankedCandidates.isNotEmpty()) results = rankedCandidates
    }
    val roleLabel = context.targetRole.toRoleString()

    if (asksToCount) {
        appendAiFlat("Jumlah catatan yang cocok: ${results.size}.", context.roomId, roleLabel)
        return true
    }
    if (results.isEmpty()) {
        appendAiFlat("Tidak ada catatan yang cocok.", context.roomId, roleLabel)
        return true
    }
    if ((asksToOpen || asksToSummarize) && results.size > 1) {
        val candidates = results.joinToString("\n") { "• [${it.id}] ${it.title}" }
        appendAiFlat("Ada beberapa catatan yang cocok. Pilih salah satu:\n$candidates", context.roomId, roleLabel)
        return true
    }
    if (asksToOpen || asksToSummarize) {
        val note = results.single()
        val heading = if (asksToSummarize) "Cuplikan catatan: ${note.title}" else "${note.title}"
        val body = if (asksToSummarize) note.content.take(500) else note.content
        appendAiFlat("📌 **$heading** [${note.id}]:\n$body", context.roomId, roleLabel)
        return true
    }

    val folderById = folders.associateBy { it.id }
    val rows = results.joinToString("\n") { note ->
        val folder = note.folderId?.let { folderById[it]?.name }?.let { " | Folder: $it" } ?: ""
        val status = buildList {
            if (note.isPinned) add("Pinned")
            if (note.isArchived) add("Arsip")
            if (note.isTrashed) add("Trash")
        }.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { " | $it" } ?: ""
        "• [${note.id}] ${note.title}$folder$status"
    }
    appendAiFlat("Catatan yang ditemukan:\n$rows", context.roomId, roleLabel)
    return true
}

suspend fun ChatViewModel.handleNotesIntents(
    rawInput: String, 
    roomId: Int, 
    state: ChatUiState.Success,
    sourceRoleId: String? = null,
    sourceRoomId: Int? = null,
    requestId: String = java.util.UUID.randomUUID().toString()
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val activeNotes = repository.allNotes.first()
    
    val isCreate = listOf("buat catatan", "tulis catatan", "catat ", "buat note", "tulis note").any { clean.startsWith(it) }
    val isQuery = clean.contains("cari") || clean.contains("temukan") || clean.contains("tampilkan") || clean.contains("lihat catatan") || clean.contains("daftar") || clean.contains("list")
    val isOpen = clean.contains("buka") || clean.contains("baca") || clean.contains("tampilkan catatan") || clean.contains("detail")
    val isAppend = clean.contains("tambahkan ke") || clean.contains("tambah ke") || clean.contains("tambahkan") || clean.contains("tambah") || clean.contains("append")
    val isReplace = clean.contains("ganti isi") || clean.contains("ganti") || clean.contains("replace") || clean.contains("tulis ulang")
    val isRename = clean.contains("ganti nama") || clean.contains("ubah judul") || clean.contains("ganti judul") || clean.contains("rename")
    val isPin = clean.contains("pin") || clean.contains("sematkan")
    val isUnpin = clean.contains("unpin") || clean.contains("lepas sematan") || clean.contains("lepaskan sematan")
    val isMove = clean.contains("pindahkan") || clean.contains("pindah") || clean.contains("move")
    val isTag = clean.contains("tag") || clean.contains("tandai") || clean.contains("labeli")
    val isArchive = clean.contains("arsip") || clean.contains("arsipkan")
    val isRestore = clean.contains("pulihkan") || clean.contains("restore") || clean.contains("batal hapus") || clean.contains("batal arsip")
    val isTrash = isNotesTrashCommand(clean)
    val isDelete = isNotesDeleteCommand(clean)
    val isChecklist = clean.contains("checklist") || clean.contains("daftar centang") || clean.contains("buat daftar")

    val isCheckAction = clean.contains("centang") || clean.contains("selesai") || clean.contains("sudah") || clean.contains("complete") || clean.contains("check")
    val isUncheckAction = clean.contains("belum") || clean.contains("batal centang") || clean.contains("batal selesai") || clean.contains("uncheck")
    val targetMutation = isRestore || isTrash || isArchive || isDelete || isUnpin || isPin ||
        isRename || isReplace || isAppend || isMove || isTag
    val targetNote = if (targetMutation) {
        val candidates = findNoteCandidates(rawInput, activeNotes)
        when {
            candidates.isEmpty() -> {
                // P2 - perintah destruktif tanpa target yang bisa diselesaikan:
                // tanya balik, jangan menebak catatan mana pun.
                if (isBareNotesDestructiveCommand(clean)) {
                    appendAiFlat(
                        "Catatan mana yang kamu maksud? Sebutkan judul atau ID catatannya. " +
                            "Belum ada data yang kuubah.",
                        roomId
                    )
                } else {
                    appendAiFlat("Catatan target tidak ditemukan.", roomId)
                }
                return true
            }
            candidates.size > 1 -> {
                val choices = candidates.joinToString("\n") { "• [${it.id}] ${it.title}" }
                appendAiFlat("Ada beberapa catatan yang cocok. Pilih ID catatan sebelum melanjutkan:\n$choices", roomId)
                return true
            }
            else -> candidates.single()
        }
    } else null
    if ((isCheckAction || isUncheckAction) && !isCreate) {
        val wordsToIgnore = listOf("centang", "selesai", "sudah", "complete", "check", "belum", "batal", "uncheck", "pada", "catatan", "di")
        var targetItemName = clean
        for (w in wordsToIgnore) {
            targetItemName = targetItemName.replace(Regex("(?i)\\b$w\\b"), "")
        }
        targetItemName = targetItemName.trim().trim(':', ' ', '"', '\'')
        
        val checklistNote = activeNotes.firstOrNull { it.content.contains("- [ ]") || it.content.contains("- [x]") }
        if (checklistNote != null && targetItemName.isNotEmpty()) {
            val oldContent = checklistNote.content
            val newContent = if (isCheckAction) {
                oldContent.replace("- [ ] $targetItemName", "- [x] $targetItemName", ignoreCase = true)
            } else {
                oldContent.replace("- [x] $targetItemName", "- [ ] $targetItemName", ignoreCase = true)
            }
            if (newContent != oldContent) {
                val updated = checklistNote.copy(content = newContent, updatedAt = System.currentTimeMillis())
                repository.updateNote(updated)
                indexNoteForRag(updated)
                val actionWord = if (isCheckAction) "selesai" else "belum selesai"
                appendAiFlat("Meow! Item '$targetItemName' di catatan '${checklistNote.title}' kucatat $actionWord ya! 🐾", roomId)
                return true
            }
        }
    }

    if (isRestore) {
        val note = targetNote
        if (note != null) {
            val updated = note.copy(isArchived = false, isTrashed = false, updatedAt = System.currentTimeMillis())
            repository.updateNote(updated)
            indexNoteForRag(updated)
            appendAiFlat("Meow! Catatan '${note.title}' berhasil dipulihkan dari sampah/arsip. 🐾", roomId)
            return true
        }
    }
    if (isTrash) {
        val note = targetNote
        if (note != null) {
            queuePendingDbOperation(
                requestId, note.id, PendingOperationKind.DELETE_NOTE,
                "Pindahkan Catatan ke Sampah",
                "${note.title}\n${note.content.take(160)}"
            ) {
                viewModelScope.launch {
                    val current = repository.getNote(note.id)
                    if (current == null) appendAiFlat("Catatan '${note.title}' sudah tidak tersedia.", roomId)
                    else {
                        val updated = current.copy(isTrashed = true, updatedAt = System.currentTimeMillis())
                        repository.updateNote(updated)
                        deleteNoteFromRag(current.id)
                        appendAiFlat("Meow! Catatan '${current.title}' dipindahkan ke tong sampah. 🐾", roomId)
                    }
                }
            }
            return true
        }
    }
    if (isArchive) {
        val note = targetNote
        if (note != null) {
            queuePendingDbOperation(
                requestId, note.id, PendingOperationKind.BULK,
                "Arsipkan Catatan",
                "${note.title}\n${note.content.take(160)}"
            ) {
                viewModelScope.launch {
                    val current = repository.getNote(note.id)
                    if (current == null) appendAiFlat("Catatan '${note.title}' sudah tidak tersedia.", roomId)
                    else {
                        val updated = current.copy(isArchived = true, updatedAt = System.currentTimeMillis())
                        repository.updateNote(updated)
                        deleteNoteFromRag(current.id)
                        appendAiFlat("Meow! Catatan '${current.title}' berhasil diarsipkan. 🐾", roomId)
                    }
                }
            }
            return true
        }
    }
    if (isDelete) {
        val note = targetNote
        if (note != null) {
            queuePendingDbOperation(
                requestId, note.id, PendingOperationKind.DELETE_NOTE,
                "Hapus Catatan Permanen",
                "${note.title}\n${note.content.take(160)}"
            ) {
                viewModelScope.launch {
                    val current = repository.getNote(note.id)
                    if (current == null) appendAiFlat("Catatan '${note.title}' sudah tidak tersedia.", roomId)
                    else {
                        repository.deleteNote(current)
                        deleteNoteFromRag(current.id)
                        appendAiFlat("Meow! Catatan '${current.title}' telah dihapus secara permanen. 🐾", roomId)
                    }
                }
            }
            return true
        }
    }
    if (isUnpin) {
        val note = targetNote
        if (note != null) {
            val updated = note.copy(isPinned = false, updatedAt = System.currentTimeMillis())
            repository.updateNote(updated)
            indexNoteForRag(updated)
            appendAiFlat("Meow! Catatan '${note.title}' berhasil dilepas sematannya. 🐾", roomId)
            return true
        }
    }
    if (isPin) {
        val note = targetNote
        if (note != null) {
            val updated = note.copy(isPinned = true, updatedAt = System.currentTimeMillis())
            repository.updateNote(updated)
            indexNoteForRag(updated)
            appendAiFlat("Meow! Catatan '${note.title}' berhasil disematkan di paling atas. 🐾", roomId)
            return true
        }
    }
    if (isRename) {
        val note = targetNote
        if (note != null) {
            val markers = listOf("menjadi", "ke", "to", "dengan")
            var newTitle = ""
            for (marker in markers) {
                if (clean.contains(marker)) {
                    val idx = clean.lastIndexOf(marker)
                    newTitle = rawInput.substring(idx + marker.length).trim().trim(':', ' ', '"', '\'')
                    break
                }
            }
            if (newTitle.isNotEmpty()) {
                val updated = note.copy(title = newTitle, updatedAt = System.currentTimeMillis())
                repository.updateNote(updated)
                indexNoteForRag(updated)
                appendAiFlat("Meow! Judul catatan berhasil diubah menjadi '$newTitle'. 🐾", roomId)
                return true
            }
        }
    }
    if (isReplace) {
        val note = targetNote
        if (note != null) {
            val markers = listOf("menjadi", "dengan", "isi", "dengan isi")
            var newContent = ""
            for (marker in markers) {
                if (clean.contains(marker)) {
                    val idx = clean.indexOf(marker)
                    newContent = rawInput.substring(idx + marker.length).trim().trim(':', ' ', '"', '\'')
                    break
                }
            }
            if (newContent.isNotEmpty()) {
                queuePendingDbOperation(
                    requestId, note.id, PendingOperationKind.BULK,
                    "Ganti Seluruh Isi Catatan",
                    "${note.title}\nIsi baru: ${newContent.take(160)}"
                ) {
                    viewModelScope.launch {
                        val current = repository.getNote(note.id)
                        if (current == null) appendAiFlat("Catatan '${note.title}' sudah tidak tersedia.", roomId)
                        else {
                            repository.insertRevision(NoteRevision(noteId = current.id, content = current.content))
                            val updated = current.copy(content = newContent, updatedAt = System.currentTimeMillis())
                            repository.updateNote(updated)
                            indexNoteForRag(updated)
                            appendAiFlat("Meow! Isi catatan '${current.title}' berhasil diganti dengan yang baru. 🐾", roomId)
                        }
                    }
                }
                return true
            }
        }
    }
    if (isAppend) {
        val note = targetNote
        if (note != null) {
            val markers = listOf("tambahkan ke", "tambah ke", "tambahkan", "tambah")
            var contentToAppend = ""
            for (marker in markers) {
                if (clean.contains(marker)) {
                    val idx = clean.indexOf(marker)
                    contentToAppend = rawInput.substring(idx + marker.length).trim().trim(':', ' ', '"', '\'')
                    break
                }
            }
            if (contentToAppend.isNotEmpty()) {
                repository.insertRevision(NoteRevision(noteId = note.id, content = note.content))
                val newContent = note.content + "\n" + contentToAppend
                val updated = note.copy(content = newContent, updatedAt = System.currentTimeMillis())
                repository.updateNote(updated)
                indexNoteForRag(updated)
                appendAiFlat("Meow! Berhasil menambahkan teks baru ke catatan '${note.title}'. 🐾", roomId)
                return true
            }
        }
    }
    if (isMove) {
        val note = targetNote
        if (note != null) {
            val markers = listOf("ke folder", "pindah ke", "ke")
            var folderName = ""
            for (marker in markers) {
                if (clean.contains(marker)) {
                    val idx = clean.lastIndexOf(marker)
                    folderName = rawInput.substring(idx + marker.length).trim().trim(':', ' ', '"', '\'')
                    break
                }
            }
            if (folderName.isNotEmpty()) {
                val folders = repository.allNoteFolders.first()
                var folder = folders.firstOrNull { it.name.equals(folderName, ignoreCase = true) }
                val fId = if (folder != null) {
                    folder.id
                } else {
                    val newFolder = NoteFolder(name = folderName)
                    repository.insertNoteFolder(newFolder).toInt()
                }
                val updated = note.copy(folderId = fId, updatedAt = System.currentTimeMillis())
                repository.updateNote(updated)
                indexNoteForRag(updated)
                appendAiFlat("Meow! Catatan '${note.title}' dipindahkan ke folder '$folderName'. 🐾", roomId)
                return true
            }
        }
    }
    if (isTag) {
        val note = targetNote
        if (note != null) {
            val markers = listOf("dengan tag", "tag", "labeli")
            var tagName = ""
            for (marker in markers) {
                if (clean.contains(marker)) {
                    val idx = clean.lastIndexOf(marker)
                    tagName = rawInput.substring(idx + marker.length).trim().trim(':', ' ', '"', '\'')
                    break
                }
            }
            if (tagName.isNotEmpty()) {
                val tags = repository.allNoteTags.first()
                var tag = tags.firstOrNull { it.name.equals(tagName, ignoreCase = true) }
                val tId = if (tag != null) {
                    tag.id
                } else {
                    val newTag = NoteTag(name = tagName)
                    repository.insertNoteTag(newTag).toInt()
                }
                repository.insertNoteTagCrossRef(NoteTagCrossRef(note.id, tId))
                indexNoteForRag(note)
                appendAiFlat("Meow! Catatan '${note.title}' ditandai dengan tag '$tagName'. 🐾", roomId)
                return true
            }
        }
    }
    if (isChecklist) {
        val (title, content) = extractNoteTitleAndContent(rawInput)
        val listItems = content.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }
        val checklistBody = listItems.joinToString("\n") { "- [ ] $it" }
        queuePendingDbOperation(
            requestId, requestId, PendingOperationKind.CREATE,
            "Tambah Daftar Centang",
            "$title\n${checklistBody.take(220)}"
        ) {
            viewModelScope.launch {
                val newNote = Note(
                    title = title,
                    content = checklistBody,
                    folderId = state.selectedFolder?.id,
                    sourceRoleId = sourceRoleId,
                    sourceRoomId = sourceRoomId,
                    sourceMessageId = requestId
                )
                repository.insertNote(newNote)
                indexNoteForRag(newNote)
                val folderSuffix = state.selectedFolder?.let { " di folder ${it.name}" } ?: ""
                appendAiFlat("Meow! Daftar centang '${title}' berhasil dibuat$folderSuffix. 🐾", roomId)
            }
        }
        return true
    }
    if (isOpen) {
        val note = findNoteByQuery(rawInput, activeNotes)
        if (note != null) {
            appendAiFlat("📌 **${note.title}**:\n${note.content}", roomId)
            return true
        }
        appendAiFlat("Catatan yang dimaksud tidak ditemukan. Tidak ada data yang dibuat atau diubah.", roomId)
        return true
    }
    if (isQuery) {
        val queryText = clean.replace(Regex("cari|tampilkan|lihat|temukan|daftar|list"), "").trim().trim(':', ' ')
        if (queryText.isNotEmpty()) {
            val found = repository.searchNotes(queryText)
            if (found.isNotEmpty()) {
                val res = found.joinToString("\n\n") { note ->
                    val highlightedTitle = highlightText(note.title, queryText)
                    val highlightedContent = highlightText(note.content, queryText)
                    "📌 **$highlightedTitle**:\n$highlightedContent"
                }
                appendAiFlat("Meow! Berikut hasil pencarian untuk '$queryText':\n\n$res 🐾", roomId)
            } else {
                appendAiFlat("Meow, tidak menemukan catatan dengan kata kunci '$queryText'. 🐾", roomId)
            }
            return true
        }
    }
    if (isCreate) {
        // Explicit create follows the same parser -> preview -> confirm pipeline
        // as plain text notes. Returning false delegates to the shared rule engine.
        return false
    }

    return false
}

fun ChatViewModel.highlightText(text: String, query: String): String {
    val regex = Regex("(?i)(${Regex.escape(query)})")
    return text.replace(regex, "**$1**")
}

fun findNoteCandidates(query: String, notes: List<Note>): List<Note> {
    val cleanQuery = query.lowercase(Locale.ROOT)
    val verbs = listOf(
        "buka catatan", "baca catatan", "buka", "baca", "tampilkan", "lihat", "detail",
        "tambahkan ke catatan", "tambah ke catatan", "tambahkan ke", "tambah ke", "tambahkan", "tambah",
        "ganti isi catatan", "ganti isi", "ganti", "replace", "tulis ulang",
        "ganti nama catatan", "ganti nama", "ubah judul catatan", "ubah judul", "rename",
        "sematkan catatan", "sematkan", "unpin", "lepas sematan", "pin",
        "pindahkan catatan", "pindahkan", "pindah", "move",
        "tag", "tandai", "labeli", "arsipkan", "arsip", "pulihkan", "restore", "batal arsip",
        "buang catatan", "buang", "tong sampah", "trash", "hapus catatan", "delete catatan", "hapus", "delete"
    )
    var searchTitle = cleanQuery
    for (verb in verbs) {
        if (searchTitle.startsWith(verb)) {
            searchTitle = searchTitle.substring(verb.length).trim()
        }
        searchTitle = searchTitle.replace(verb, "").trim()
    }
    searchTitle = searchTitle.trim(':', ' ', '"', '\'')
    
    if (searchTitle.isBlank()) return emptyList()
    
    val sortedNotes = notes.sortedByDescending { it.updatedAt }
    
    val exact = sortedNotes.filter { it.title.equals(searchTitle, ignoreCase = true) }
    if (exact.isNotEmpty()) return exact
    return sortedNotes.filter {
        it.title.contains(searchTitle, ignoreCase = true) ||
            searchTitle.contains(it.title.lowercase(Locale.ROOT))
    }
}

fun findNoteByQuery(query: String, notes: List<Note>): Note? =
    findNoteCandidates(query, notes).singleOrNull()


fun ChatViewModel.extractNoteTitleAndContent(rawInput: String): Pair<String, String> {
    var cleanInput = rawInput
    val triggers = listOf(
        "buat catatan baru", "tulis catatan baru", "buat catatan", "tulis catatan",
        "buat daftar", "buat", "tulis", "catat", "note", "catatan"
    )
    for (trig in triggers) {
        if (cleanInput.lowercase(Locale.ROOT).startsWith(trig)) {
            cleanInput = cleanInput.substring(trig.length).trim()
            break
        }
    }
    
    cleanInput = cleanInput.trimStart(':', ' ', '"', '\'').trimEnd('"', '\'')
    
    if (cleanInput.contains(":")) {
        val idx = cleanInput.indexOf(":")
        val title = cleanInput.substring(0, idx).trim()
        val content = cleanInput.substring(idx + 1).trim()
        if (title.isNotEmpty() && content.isNotEmpty()) {
            return Pair(title, content)
        }
    }

    val lines = cleanInput.split("\n")
    val firstLine = lines.firstOrNull() ?: "Tanpa Judul"
    val words = firstLine.split(" ")
    val title = if (words.size <= 5) {
        firstLine
    } else {
        words.take(5).joinToString(" ") + "..."
    }
    
    return Pair(title, cleanInput)
}

suspend fun ChatViewModel.resolveUniqueTitle(title: String, activeNotes: List<Note>): String {
    var uniqueTitle = title
    var count = 1
    while (activeNotes.any { it.title.equals(uniqueTitle, ignoreCase = true) }) {
        uniqueTitle = "$title ($count)"
        count++
    }
    return uniqueTitle
}


// ---------------------------------------------------------------------
// R3 - Gerbang destruktif Catatan: verba wajib memimpin kalimat DAN sisanya
// harus merujuk target eksplisit (kata benda domain, angka, atau judul dikutip).
// "Buang sampah besok" karena itu bukan perintah buang-catatan.
// ---------------------------------------------------------------------
internal val NOTES_TRASH_VERBS = listOf("buang", "tong sampah", "keranjang", "trash")
internal val NOTES_DELETE_VERBS = listOf("hapus", "delete", "remove")

private val NOTES_TARGET_NOUNS = listOf(
    "catatan", "note", "notes", "memo", "semua", "nomor", "no", "id"
)

internal fun isNotesTrashCommand(clean: String): Boolean =
    InputHardening.isDestructiveCommand(clean, NOTES_TRASH_VERBS, NOTES_TARGET_NOUNS)

internal fun isNotesDeleteCommand(clean: String): Boolean =
    InputHardening.isDestructiveCommand(clean, NOTES_DELETE_VERBS, NOTES_TARGET_NOUNS)

internal fun isBareNotesDestructiveCommand(clean: String): Boolean =
    InputHardening.isBareDestructiveCommand(clean, NOTES_TRASH_VERBS + NOTES_DELETE_VERBS)
