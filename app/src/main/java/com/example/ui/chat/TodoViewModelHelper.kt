package com.example.ui.chat

import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.parser.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

fun ChatViewModel.loadTasks(): List<TodoTask> {
    return _todoTasks.value
}

fun ChatViewModel.saveTasks(tasks: List<TodoTask>, writeGuard: () -> Boolean = { true }) {
    viewModelScope.launch {
        domainListMutationMutex.withLock {
        if (!writeGuard()) return@withLock
        val existing = repository.allTodoTasks.firstOrNull() ?: emptyList()
        val nextIds = tasks.map { it.id }.toSet()
        existing.forEach { task ->
            if (task.id !in nextIds) {
                repository.deleteTodoTask(task)
                try {
                    com.example.core.rag.RagManager.markSourceDeleted(db, task.id)
                } catch (e: Exception) {
                    android.util.Log.e("RAG", "Error deleting todo task ${task.id} from RAG", e)
                }
            }
        }
        tasks.forEach { task ->
            repository.insertTodoTask(task)
            indexTodoForRag(task)
        }
        triggerFirebaseSync()
        }
    }
}

fun ChatViewModel.insertTodoProject(name: String, colorHex: String = "#E2E8F0") {
    viewModelScope.launch {
        repository.insertTodoProject(TodoProject(name = name, color = colorHex))
    }
}

fun ChatViewModel.parseProject(text: String): String? {
    val pattern = Regex("(?i)\\bproyek\\s+(\\w+)\\b|\\bproject\\s+(\\w+)\\b")
    val match = pattern.find(text)
    return match?.groupValues?.get(1)?.ifBlank { null } ?: match?.groupValues?.get(2)?.ifBlank { null }
}

fun ChatViewModel.parseLabel(text: String): String? {
    val pattern = Regex("(?i)\\blabel\\s+(\\w+)\\b")
    val match = pattern.find(text)
    return match?.groupValues?.get(1)?.ifBlank { null }
}

fun ChatViewModel.parseReminder(text: String): Int? {
    val pattern = Regex("(?i)\\bingatkan\\s+(\\d+)\\b|\\breminder\\s+(\\d+)\\b")
    val match = pattern.find(text)
    return match?.groupValues?.get(1)?.toIntOrNull() ?: match?.groupValues?.get(2)?.toIntOrNull()
}

fun ChatViewModel.parseRecurrencePattern(text: String): String? {
    val clean = text.lowercase(Locale.ROOT)
    return when {
        clean.contains("setiap hari") || clean.contains("harian") || clean.contains("daily") -> "Daily"
        clean.contains("setiap minggu") || clean.contains("mingguan") || clean.contains("weekly") -> "Weekly"
        clean.contains("setiap bulan") || clean.contains("bulanan") || clean.contains("monthly") -> "Monthly"
        else -> null
    }
}

fun ChatViewModel.calculateNextOccurrenceDate(currentDateText: String, pattern: String): String {
    val timePart = if (currentDateText.contains(" ")) " " + currentDateText.substringAfter(" ") else ""
    val datePart = currentDateText.substringBefore(" ")
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    val date = try {
        sdf.parse(datePart)
    } catch (e: Exception) {
        java.util.Date()
    }
    val cal = Calendar.getInstance()
    cal.time = date
    when (pattern) {
        "Daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
        "Weekly" -> cal.add(Calendar.DAY_OF_YEAR, 7)
        "Monthly" -> cal.add(Calendar.MONTH, 1)
        else -> cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return sdf.format(cal.time) + timePart
}

suspend fun ChatViewModel.findTaskByQuery(query: String, tasks: List<TodoTask>): TodoTask? {
    if (tasks.isEmpty()) return null
    val stopWords = listOf("selesai", "selesaikan", "complete", "centang", "sudah selesai", "belum selesai", "batal selesai", "uncomplete", "undone", "belum", "tunda", "snooze", "undur", "hapus", "delete", "remove", "pindahkan", "pindah", "move", "subtask", "tambah subtask", "fokus", "focus", "set fokus", "utamakan", "tugas", "ubah", "update", "edit")
    var clean = query.lowercase(Locale.ROOT)
    for (sw in stopWords) {
        clean = clean.replace(sw, "").trim()
    }
    clean = clean.replace(Regex("(?i)\\bke proyek\\s+\\w+\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\bke\\s+\\w+\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\bmenjadi\\s+\\w+\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\bbesok\\b"), "").trim()
    clean = clean.replace(Regex("\\s+"), " ").trim()
    
    if (clean.isEmpty()) return null
    
    val exact = tasks.firstOrNull { it.title.equals(clean, ignoreCase = true) }
    if (exact != null) return exact
    
    val contains = tasks.firstOrNull { it.title.lowercase(Locale.ROOT).contains(clean) }
    if (contains != null) return contains
    
    return tasks.firstOrNull { clean.contains(it.title.lowercase(Locale.ROOT)) }
}

suspend fun ChatViewModel.handleTodoIntents(rawInput: String, roomId: Int, state: ChatUiState.Success): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val activeTasks = repository.allTodoTasks.firstOrNull() ?: emptyList()
    
    val isComplete = clean.contains("selesai") || clean.contains("complete") || clean.contains("centang") || clean.contains("sudah selesai") || clean.contains("done") || clean.contains("beres")
    val isUncomplete = clean.contains("belum selesai") || clean.contains("batal selesai") || clean.contains("uncomplete") || clean.contains("undone") || clean.contains("belum")
    val isDelete = isTodoDeleteCommand(clean)
    val isSnooze = clean.contains("tunda") || clean.contains("snooze") || clean.contains("undur") || clean.contains("reschedule")
    val isMove = clean.contains("pindahkan") || clean.contains("pindah") || clean.contains("move")
    val isSubtask = clean.contains("subtask") || clean.contains("tambah subtask") || clean.contains("anak tugas") || clean.contains("detail tugas")
    val isFocus = clean.contains("fokus") || clean.contains("focus") || clean.contains("utamakan") || clean.contains("set fokus")
    val isQuery = clean.contains("tampilkan") || clean.contains("lihat") || clean.contains("cari") || clean.contains("daftar") || clean.contains("list") || clean.contains("show") || clean.contains("query") || clean.contains("apa saja")
    val isUpdate = clean.contains("ubah") || clean.contains("update") || clean.contains("edit")

    if (isUncomplete) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            val updated = task.copy(isCompleted = false)
            repository.updateTodoTask(updated)
            appendAiFlat("Meow! Tugas '${task.title}' kucatat belum selesai ya. 🐾", roomId)
            return true
        }
    }
    if (isComplete) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            if (task.isRecurring) {
                queuePendingDbOperation(
                    UUID.randomUUID().toString(), task.id, PendingOperationKind.BULK,
                    "Selesaikan Tugas Berulang",
                    "${task.title} • ${task.dueDate} • occurrence berikutnya akan dibuat"
                ) {
                    viewModelScope.launch {
                        val current = repository.allTodoTasks.firstOrNull()?.firstOrNull { it.id == task.id }
                        if (current == null) appendAiFlat("Tugas '${task.title}' sudah tidak tersedia.", roomId)
                        else if (!current.isCompleted) {
                            repository.updateTodoTask(current.copy(isCompleted = true))
                            val nextDate = calculateNextOccurrenceDate(current.dueDate, current.recurrencePattern ?: "Daily")
                            repository.insertTodoTask(current.copy(id = UUID.randomUUID().toString(), isCompleted = false, dueDate = nextDate))
                            appendAiFlat("Hore meow! Tugas '${current.title}' selesai dan occurrence berikutnya sudah dibuat. 🐾", roomId)
                        }
                    }
                }
                return true
            }
            val updated = task.copy(isCompleted = true)
            repository.updateTodoTask(updated)
            appendAiFlat("Hore meow! Tugas '${task.title}' sudah selesai kucatat! 😺🐾", roomId)
            return true
        }
    }
    if (isDelete && isBareTodoDeleteCommand(clean)) {
        // P2 - destruktif tanpa target: klarifikasi, nol write.
        appendAiFlat(
            "Hapus tugas yang mana? Sebutkan nomor atau judul tugasnya, " +
                "misalnya \"Hapus tugas 2\". Belum ada data yang kuhapus.",
            roomId
        )
        return true
    }
    if (isDelete) {
        val ordinal = parseTodoDeleteOrdinal(clean)
        val task = if (ordinal != null) {
            activeTasks.filter { !it.isCompleted }.getOrNull(ordinal - 1)
        } else {
            findTaskByQuery(rawInput, activeTasks)
        }
        if (task != null) {
            queuePendingDbOperation(
                UUID.randomUUID().toString(), task.id, PendingOperationKind.BULK,
                "Hapus Tugas",
                "${task.title} • ${task.dueDate} • ${task.priority}"
            ) {
                viewModelScope.launch {
                    val current = repository.allTodoTasks.firstOrNull()?.firstOrNull { it.id == task.id }
                    if (current == null) appendAiFlat("Tugas '${task.title}' sudah tidak tersedia.", roomId)
                    else {
                        repository.deleteTodoTask(current)
                        appendAiFlat("Meow! Tugas '${current.title}' sudah dihapus dari papan tugas. 🐾", roomId)
                    }
                }
            }
            return true
        }
    }
    if (isSnooze) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            val newDate = parseIndonesianDateOrNull(rawInput)
            val newTime = parseIndonesianTime(rawInput).first
            if (newDate == null) {
                appendAiFlat("Ditunda sampai kapan? Sebutkan tanggal atau hari yang baru.", roomId)
                return true
            }
            val formattedDueDate = newDate
            val updatedDateText = if (newTime != null) "$formattedDueDate $newTime" else formattedDueDate
            val updatedTask = task.copy(dueDate = updatedDateText)
            repository.updateTodoTask(updatedTask)
            appendAiFlat("Meow! Tugas '${task.title}' ditunda sampai $updatedDateText ya. 🐾", roomId)
            return true
        }
    }
    if (isMove) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            val projName = parseProject(rawInput) ?: "Umum"
            val existingProjects = repository.allTodoProjects.firstOrNull() ?: emptyList()
            var proj = existingProjects.firstOrNull { it.name.equals(projName, ignoreCase = true) }
            if (proj == null) {
                val newId = repository.insertTodoProject(TodoProject(name = projName, color = "#64B5F6"))
                proj = TodoProject(id = newId.toInt(), name = projName)
            }
            val updated = task.copy(projectId = proj.id)
            repository.updateTodoTask(updated)
            appendAiFlat("Meow! Tugas '${task.title}' dipindahkan ke proyek '$projName'. 🐾", roomId)
            return true
        }
    }
    if (isSubtask) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            var subtaskTitle = ""
            val subMatch = Regex("(?:subtask|anak tugas|detail tugas)\\s+([^,]+?)(?:\\s+ke tugas|\\s+untuk tugas|$)").find(clean)
            if (subMatch != null) {
                subtaskTitle = subMatch.groupValues[1].trim()
            }
            if (subtaskTitle.isNotBlank()) {
                val oldNotes = task.notes ?: ""
                val newNotes = if (oldNotes.isBlank()) "- [ ] $subtaskTitle" else "$oldNotes\n- [ ] $subtaskTitle"
                val updated = task.copy(notes = newNotes)
                repository.updateTodoTask(updated)
                appendAiFlat("Meow! Subtask '$subtaskTitle' ditambahkan ke tugas '${task.title}'. 🐾", roomId)
                return true
            }
        }
    }
    if (isFocus) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            activeTasks.forEach { t ->
                if (t.isFocus && t.id != task.id) {
                    repository.updateTodoTask(t.copy(isFocus = false))
                }
            }
            val updated = task.copy(isFocus = true)
            repository.updateTodoTask(updated)
            appendAiFlat("Meow! Sekarang kamu sedang fokus mengerjakan tugas '${task.title}'. Semangat ya! 🐾🎯", roomId)
            return true
        }
    }
    if (isUpdate) {
        val task = findTaskByQuery(rawInput, activeTasks)
        if (task != null) {
            val parts = rawInput.split(Regex("(?i)\\bmenjadi\\b|\\bke\\b"))
            val newTitle = parts.getOrNull(1)?.trim()
            if (!newTitle.isNullOrBlank()) {
                val updated = task.copy(title = newTitle)
                repository.updateTodoTask(updated)
                appendAiFlat("Meow! Tugas '${task.title}' berhasil diubah menjadi '$newTitle'. 🐾", roomId)
                return true
            }
        }
    }
    if (isUncomplete || isComplete || isDelete || isSnooze || isMove || isSubtask || isFocus || isUpdate) {
        appendAiFlat("Tugas yang dimaksud tidak ditemukan. Tidak ada data yang diubah.", roomId)
        return true
    }
    if (isQuery) {
        val queryWord = clean.replace(Regex("tampilkan|lihat|cari|daftar|list|show|query|apa saja|tugas"), "").trim()
        val filtered = if (queryWord.isBlank()) {
            activeTasks.filter { !it.isCompleted }
        } else {
            activeTasks.filter { it.title.lowercase(Locale.ROOT).contains(queryWord) }
        }
        if (filtered.isEmpty()) {
            appendAiFlat("Meow! Tidak ada tugas yang cocok dengan pencarianmu.", roomId)
        } else {
            val listText = filtered.joinToString("\n") { t ->
                val status = if (t.isCompleted) "[✓]" else "[ ]"
                val focusStr = if (t.isFocus) "🌟 " else ""
                "• $status $focusStr${t.title} (Tenggat: ${t.dueDate}, Prioritas: ${t.priority})"
            }
            appendAiFlat("Meow! Berikut daftar tugas kamu:\n$listText", roomId)
        }
        return true
    }
    
    return false
}

suspend fun ChatViewModel.handleTodoReadOnlyIntents(
    rawInput: String,
    context: RequestContext
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val isTodoQuestion = listOf(
        "tugas", "todo", "to-do", "deadline", "overdue", "terlambat",
        "belum selesai", "sudah selesai", "prioritas", "proyek", "project"
    ).any(clean::contains)
    val isQuery = isTodoQuestion && (listOf(
        "apa", "mana", "daftar", "list", "lihat", "tampilkan", "berapa", "jumlah", "cari"
    ).any(clean::contains) || listOf("hari ini", "minggu ini", "overdue", "terlambat").any(clean::contains))
    if (!isQuery) return false

    val today = java.time.LocalDate.now(DateRangeResolver.JAKARTA).toString()
    var tasks = repository.allTodoTasks.firstOrNull() ?: emptyList()
    when {
        clean.contains("overdue") || clean.contains("terlambat") ->
            tasks = tasks.filter { !it.isCompleted && it.dueDate.take(10).matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && it.dueDate.take(10) < today }
        clean.contains("sudah selesai") || clean.contains("selesai apa") -> tasks = tasks.filter { it.isCompleted }
        clean.contains("belum selesai") || clean.contains("aktif") -> tasks = tasks.filter { !it.isCompleted }
        clean.contains("hari ini") -> tasks = tasks.filter { !it.isCompleted && it.dueDate.startsWith(today) }
        else -> tasks = tasks.filter { !it.isCompleted }
    }
    val priority = listOf("tinggi", "sedang", "rendah").firstOrNull(clean::contains)
    if (priority != null) tasks = tasks.filter { it.priority.equals(priority, true) }

    if (clean.contains("berapa") || clean.contains("jumlah")) {
        appendAiFlat("Jumlah tugas yang cocok: ${tasks.size}.", context.roomId, context.targetRole.toRoleString())
        return true
    }
    if (tasks.isEmpty()) {
        appendAiFlat("Tidak ada tugas yang cocok.", context.roomId, context.targetRole.toRoleString())
        return true
    }
    val rows = tasks.joinToString("\n") {
        val status = if (it.isCompleted) "[✓]" else "[ ]"
        "• $status [${it.id}] ${it.title} | Tenggat: ${it.dueDate} | Prioritas: ${it.priority}"
    }
    appendAiFlat("Tugas yang ditemukan:\n$rows", context.roomId, context.targetRole.toRoleString())
    return true
}


// ---------------------------------------------------------------------
// R3 - Gerbang intent hapus To-do berbasis PERINTAH, bukan substring.
//
// "buang" sengaja TIDAK masuk daftar verba: dalam bahasa Indonesia sehari-hari
// ia hampir selalu konten tugas ("Buang sampah besok"), bukan instruksi hapus.
// ---------------------------------------------------------------------
internal val TODO_DELETE_VERBS = listOf("hapus", "delete", "remove", "batalkan")

private val TODO_DELETE_TARGET_NOUNS = listOf(
    "tugas", "task", "todo", "to-do", "item", "semua", "nomor", "no"
)

internal fun isTodoDeleteCommand(clean: String): Boolean =
    InputHardening.isDestructiveCommand(clean, TODO_DELETE_VERBS, TODO_DELETE_TARGET_NOUNS)

internal fun isBareTodoDeleteCommand(clean: String): Boolean =
    InputHardening.isBareDestructiveCommand(clean, TODO_DELETE_VERBS)

/** "Hapus tugas 2" / "Hapus 2" / "Hapus nomor 2" -> 2. Selain itu null. */
internal fun parseTodoDeleteOrdinal(clean: String): Int? {
    val normalized = clean.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
        .trimEnd('.', '!', '?', ' ')
    val verb = TODO_DELETE_VERBS.firstOrNull {
        normalized == it || normalized.startsWith("$it ")
    } ?: return null
    var rest = normalized.removePrefix(verb).trim()
    for (noun in listOf("tugas", "task", "todo", "to-do", "item", "nomor", "no")) {
        if (rest == noun || rest.startsWith("$noun ")) {
            rest = rest.removePrefix(noun).trim()
            break
        }
    }
    return rest.toIntOrNull()?.takeIf { it > 0 }
}
