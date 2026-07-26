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
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import com.example.services.CalendarQueryService

fun ChatViewModel.loadEvents(): List<CatEvent> {
    return _catEvents.value
}

fun ChatViewModel.saveEvents(events: List<CatEvent>, writeGuard: () -> Boolean = { true }) {
    viewModelScope.launch {
        domainListMutationMutex.withLock {
        if (!writeGuard()) return@withLock
        val existing = repository.allEvents.firstOrNull() ?: emptyList()
        val nextIds = events.map { it.id }.toSet()
        
        // 1. Identify deleted events and trigger deletion sync
        existing.forEach { event ->
            if (event.id !in nextIds) {
                com.example.core.reminder.LocalNotificationScheduler.cancelReminder(getApplication(), event.id)
                repository.clearEventReminders(event.id)
                repository.deleteEvent(event)
                triggerGoogleCalendarSync(event, isDelete = true)
            }
        }
        
        // 2. Identify new or modified events and trigger update sync
        val existingMap = existing.associateBy { it.id }
        events.forEach { event ->
            val prev = existingMap[event.id]
            val isNewOrModified = prev == null || 
                prev.title != event.title || 
                prev.date != event.date || 
                prev.time != event.time || 
                prev.location != event.location || 
                prev.notes != event.notes
                
            repository.insertEvent(event)
            if (isNewOrModified) {
                triggerGoogleCalendarSync(event)
            }
        }
        triggerFirebaseSync()
        }
    }
}

suspend fun ChatViewModel.handleCalendarQuery(
    rawInput: String,
    context: RequestContext,
    clock: Clock = Clock.system(DateRangeResolver.JAKARTA)
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val isCalendarQuestion = listOf(
        "jadwal", "agenda", "acara", "event", "meeting", "rapat", "pertemuan",
        "hari ini", "kemarin", "besok", "minggu ini", "minggu lalu", "bulan ini", "tanggal"
    ).any(clean::contains)
    if (!isCalendarQuestion) return false

    val events = CalendarQueryService(repository, clock).query(rawInput, context.query.calendarIds)
    val roleLabel = context.targetRole.toRoleString()
    if (events.isEmpty()) {
        appendAiFlat("Tidak ada event yang cocok pada rentang tersebut.", context.roomId, roleLabel)
        return true
    }

    val formatter = DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
        .withZone(DateRangeResolver.JAKARTA)
    val records = events.joinToString("\n") { event ->
        val start = event.startEpochMillis?.let { formatter.format(Instant.ofEpochMilli(it)) } ?: "Tanggal legacy: ${event.date} ${event.time}"
        val end = event.endEpochMillis?.takeIf { it != event.startEpochMillis }?.let { " – ${formatter.format(Instant.ofEpochMilli(it))}" } ?: ""
        val location = event.location.takeIf { it.isNotBlank() }?.let { " | Lokasi: $it" } ?: ""
        "• [${event.id}] ${event.title} | $start$end$location"
    }
    appendAiFlat("Jadwal yang ditemukan:\n$records", context.roomId, roleLabel)
    return true
}

suspend fun ChatViewModel.handleEventReadOnlyIntents(
    rawInput: String,
    context: RequestContext
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val isAvailability = listOf("luang", "kosong", "free", "slot", "apakah saya luang").any(clean::contains)
    if (isAvailability) {
        val targetDate = parseIndonesianDateOrNull(rawInput)
        if (targetDate == null) {
            appendAiFlat("Mau cek waktu luang untuk tanggal berapa?", context.roomId, context.targetRole.toRoleString())
            return true
        }
        val events = repository.allEvents.firstOrNull() ?: emptyList()
        val freeSlots = getFreeSlots(targetDate, events)
        val message = if (freeSlots.isEmpty()) {
            "Tidak ada slot kosong pada $targetDate."
        } else {
            "Slot kosong pada $targetDate:\n" + freeSlots.joinToString("\n") { "• $it" }
        }
        appendAiFlat(message, context.roomId, context.targetRole.toRoleString())
        return true
    }
    val isQuery = InputHardening.isExplicitEventQuery(rawInput)
    return isQuery && handleCalendarQuery(rawInput, context)
}

fun findEventCandidates(query: String, events: List<CatEvent>): List<CatEvent> {
    if (events.isEmpty()) return emptyList()
    val stopWords = listOf("ubah", "update", "edit", "reschedule", "jadwal ulang", "batalkan", "cancel", "hapus", "delete", "acara", "event", "rapat", "pertemuan", "tunda")
    var clean = query.lowercase(Locale.ROOT)
    for (sw in stopWords) {
        clean = clean.replace(sw, "").trim()
    }
    clean = clean.replace(Regex("(?i)\\bke\\s+\\w+\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\bmenjadi\\s+\\w+\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\bbesok\\b"), "").trim()
    clean = clean.replace(Regex("\\s+"), " ").trim()
    
    if (clean.isEmpty()) return emptyList()
    
    val exact = events.filter { it.title.equals(clean, ignoreCase = true) }
    if (exact.isNotEmpty()) return exact
    return events.filter {
        it.title.contains(clean, ignoreCase = true) || clean.contains(it.title.lowercase(Locale.ROOT))
    }
}

suspend fun ChatViewModel.findEventByQuery(query: String, events: List<CatEvent>): CatEvent? =
    findEventCandidates(query, events).singleOrNull()

suspend fun ChatViewModel.handleEventIntents(
    rawInput: String,
    roomId: Int,
    state: ChatUiState.Success,
    requestId: String = UUID.randomUUID().toString()
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val activeEvents = repository.allEvents.firstOrNull() ?: emptyList()
    
    val isQuery = clean.contains("tampilkan") || clean.contains("lihat") || clean.contains("cari") || clean.contains("daftar") || clean.contains("list") || clean.contains("show") || clean.contains("query") || clean.contains("jadwalku") || clean.contains("apa saja")
    val isUpdate = clean.contains("ubah") || clean.contains("update") || clean.contains("edit")
    val isReschedule = clean.contains("reschedule") || clean.contains("jadwal ulang") || clean.contains("tunda")
    val isCancel = isEventCancelCommand(clean)
    val isAvailability = clean.contains("luang") || clean.contains("kosong") || clean.contains("free") || clean.contains("bisa") || clean.contains("slot") || clean.contains("apakah saya luang")
    
    if (isCancel) {
        val candidates = findEventCandidates(rawInput, activeEvents)
        when {
            candidates.isEmpty() -> {
                // P2 - destruktif tanpa target: klarifikasi, nol write.
                if (isBareEventCancelCommand(clean)) {
                    appendAiFlat(
                        "Acara mana yang mau dibatalkan? Sebutkan judul, tanggal, atau ID acaranya. " +
                            "Belum ada data yang kuhapus.",
                        roomId
                    )
                } else {
                    appendAiFlat("Acara target tidak ditemukan.", roomId)
                }
            }
            candidates.size > 1 -> {
                val choices = candidates.joinToString("\n") { "• [${it.id}] ${it.title} • ${it.date} ${it.time}" }
                appendAiFlat("Ada beberapa acara yang cocok. Pilih ID acara:\n$choices", roomId)
            }
            else -> {
                val event = candidates.single()
                queuePendingDbOperation(
                    requestId, event.id, PendingOperationKind.DELETE_EVENT,
                    "Hapus Acara",
                    "${event.title} • ${event.date} ${event.time} • ${event.location}"
                ) {
                    viewModelScope.launch {
                        val current = repository.getEvent(event.id)
                        if (current == null) appendAiFlat("Acara '${event.title}' sudah tidak tersedia.", roomId)
                        else {
                            repository.deleteEvent(current)
                            triggerGoogleCalendarSync(current, isDelete = true)
                            triggerFirebaseSync()
                            appendAiFlat("Meow! Acara '${current.title}' sudah dihapus dari jadwal. 🐾", roomId)
                        }
                    }
                }
            }
        }
        return true
    }
    if (isReschedule) {
        val event = findEventByQuery(rawInput, activeEvents)
        if (event != null) {
            val newDate = parseIndonesianDateOrNull(rawInput)
            if (newDate == null) {
                appendAiFlat("Acara akan dijadwalkan ulang ke tanggal berapa?", roomId)
                return true
            }
            val (startTime, endTime) = parseIndonesianTime(rawInput)
            val hasTimeSignal = clean.contains("jam") || clean.contains("pk.") || Regex("\\b\\d{1,2}[:.]\\d{2}\\b").containsMatchIn(clean)
            if (hasTimeSignal && startTime == null) {
                appendAiFlat("Jam yang diberikan tidak valid. Gunakan format 00:00–23:59.", roomId)
                return true
            }
            val eventTimeText = if (startTime == null && endTime == null) "Seharian" else {
                if (endTime != null) "$startTime-$endTime" else "$startTime"
            }
            val (hasConflict, conflictList) = checkEventConflict(
                activeEvents.filterNot { it.id == event.id },
                newDate,
                startTime,
                endTime,
                startTime == null && endTime == null
            )
            val updated = event.copy(
                date = newDate,
                time = eventTimeText,
                isAllDay = startTime == null && endTime == null
            )
            repository.updateEvent(updated)
            triggerGoogleCalendarSync(updated)
            triggerFirebaseSync()
            var msg = "Meow! Acara '${event.title}' berhasil di-reschedule ke tanggal $newDate jam $eventTimeText. 🗓️"
            if (hasConflict) {
                msg += "\n⚠️ Ada bentrok jadwal dengan: ${conflictList.joinToString(", ")} meow!"
            }
            appendAiFlat(msg, roomId)
            return true
        }
    }
    if (isUpdate) {
        val event = findEventByQuery(rawInput, activeEvents)
        if (event != null) {
            val parts = rawInput.split(Regex("(?i)\\bmenjadi\\b|\\bke\\b"))
            val newTitle = parts.getOrNull(1)?.trim()
            if (!newTitle.isNullOrBlank()) {
                val updated = event.copy(title = newTitle)
                repository.updateEvent(updated)
                triggerGoogleCalendarSync(updated)
                triggerFirebaseSync()
                appendAiFlat("Meow! Acara '${event.title}' berhasil diubah namanya menjadi '$newTitle'. 🐾", roomId)
                return true
            }
        }
    }
    if (isAvailability) {
        val targetDate = parseIndonesianDateOrNull(rawInput)
        if (targetDate == null) {
            appendAiFlat("Mau cek waktu luang untuk tanggal berapa?", roomId)
            return true
        }
        val freeSlots = getFreeSlots(targetDate, activeEvents)
        if (freeSlots.isEmpty()) {
            appendAiFlat("Meow! Jadwal kamu padat sekali pada $targetDate. Tidak ada slot kosong meow. 😿", roomId)
        } else {
            appendAiFlat("Meow! Pada tanggal $targetDate, kamu luang di slot berikut:\n" + freeSlots.joinToString("\n") { "• $it" }, roomId)
        }
        return true
    }
    if (isQuery) {
        val queryWord = clean.replace(Regex("tampilkan|lihat|cari|daftar|list|show|query|jadwalku|acara"), "").trim()
        val filtered = if (queryWord.isBlank()) {
            activeEvents
        } else {
            activeEvents.filter { it.title.lowercase(Locale.ROOT).contains(queryWord) }
        }
        if (filtered.isEmpty()) {
            appendAiFlat("Meow! Tidak ada acara yang cocok dengan jadwalmu.", roomId)
        } else {
            val listText = filtered.joinToString("\n") { ev ->
                val locStr = if (ev.location.isNotBlank()) " di ${ev.location}" else ""
                "• ${ev.title} (${ev.date}, jam ${ev.time}$locStr)"
            }
            appendAiFlat("Meow! Berikut jadwal acara kamu:\n$listText", roomId)
        }
        return true
    }
    
    return false
}

fun ChatViewModel.getFreeSlots(date: String, events: List<CatEvent>): List<String> {
    val standardSlots = listOf(
        Pair("09:00", "10:00"),
        Pair("13:00", "14:00"),
        Pair("16:00", "17:00"),
        Pair("19:00", "20:00")
    )
    val free = mutableListOf<String>()
    for (slot in standardSlots) {
        val (s, e) = slot
        val (hasConflict, _) = checkEventConflict(events, date, s, e, false)
        if (!hasConflict) {
            free.add("$s-$e")
        }
    }
    return free
}


// ---------------------------------------------------------------------
// R3 - Gerbang pembatalan Acara: verba memimpin kalimat + target eksplisit.
// "Besok ada meeting yang dibatalkan sepihak" bukan perintah hapus.
// ---------------------------------------------------------------------
internal val EVENT_CANCEL_VERBS = listOf("batalkan", "cancel", "hapus", "delete", "remove")

private val EVENT_TARGET_NOUNS = listOf(
    "acara", "event", "jadwal", "agenda", "meeting", "rapat", "pertemuan",
    "semua", "nomor", "no", "id"
)

internal fun isEventCancelCommand(clean: String): Boolean =
    InputHardening.isDestructiveCommand(clean, EVENT_CANCEL_VERBS, EVENT_TARGET_NOUNS)

internal fun isBareEventCancelCommand(clean: String): Boolean =
    InputHardening.isBareDestructiveCommand(clean, EVENT_CANCEL_VERBS)
