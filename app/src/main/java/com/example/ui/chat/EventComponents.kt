package com.example.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CatEvent
import com.example.data.local.EventReminder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// 📆 PALET WARNA EVENT (Google Calendar Minimalist Style - Neutral Only)
object EventColors {
    val Background = Color(0xFF000000)
    val SurfaceCard = Color(0xFF1C1C1E)
    val SurfaceElevated = Color(0xFF2C2C2E)
    val Divider = Color(0xFF3A3A3C)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)
    val ActiveHighlight = Color(0xFFFFFFFF) // White highlight for active selection
    val InactiveBorder = Color(0xFF2C2C2E)
}

enum class EventWorkspaceMode { AGENDA, CALENDAR }

@Composable
fun MonthCalendarStrip(
    selectedDate: Calendar,
    events: List<CatEvent>,
    onDateSelected: (Calendar) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMonth = selectedDate.get(Calendar.MONTH)
    val currentYear = selectedDate.get(Calendar.YEAR)

    // Calculate days
    val calendarHelper = remember(currentMonth, currentYear) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, currentYear)
        cal.set(Calendar.MONTH, currentMonth)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal
    }

    val firstDayOfWeek = calendarHelper.get(Calendar.DAY_OF_WEEK) // 1 = Sun, 2 = Mon ...
    val maxDays = calendarHelper.getActualMaximum(Calendar.DAY_OF_MONTH)

    val monthName = remember(currentMonth) {
        SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(calendarHelper.time)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = EventColors.SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EventColors.InactiveBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Month Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthName,
                    color = EventColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = EventColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Day labels (Sun to Sat)
            Row(modifier = Modifier.fillMaxWidth()) {
                val daysOfWeek = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
                daysOfWeek.forEach { day ->
                    Text(
                        text = day,
                        color = EventColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Days Grid
            val totalCells = 42 // 6 weeks maximum
            val startOffset = firstDayOfWeek - 1 // 0-indexed offset

            var cellIndex = 0
            for (week in 0 until 6) {
                if (cellIndex >= maxDays + startOffset) break

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (dayOfWeek in 0 until 7) {
                        val currentCellDay = cellIndex - startOffset + 1
                        val isValidDay = cellIndex >= startOffset && currentCellDay <= maxDays

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isValidDay) {
                                val isSelected = selectedDate.get(Calendar.DAY_OF_MONTH) == currentCellDay
                                val hasEvents = remember(events, currentCellDay, currentMonth, currentYear) {
                                    val dateStr = String.format(java.util.Locale.US, "%04d-%02d-%02d", currentYear, currentMonth + 1, currentCellDay)
                                    events.any { it.date == dateStr }
                                }

                                val bg = if (isSelected) EventColors.ActiveHighlight else Color.Transparent
                                val tc = if (isSelected) Color.Black else EventColors.TextPrimary

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(bg, CircleShape)
                                        .clickable {
                                            val newCal = Calendar.getInstance().apply {
                                                set(Calendar.YEAR, currentYear)
                                                set(Calendar.MONTH, currentMonth)
                                                set(Calendar.DAY_OF_MONTH, currentCellDay)
                                            }
                                            onDateSelected(newCal)
                                        },
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = currentCellDay.toString(),
                                        color = tc,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Normal
                                    )
                                    if (hasEvents) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .background(if (isSelected) Color.Black else EventColors.TextSecondary, CircleShape)
                                                .padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        cellIndex++
                    }
                }
            }
        }
    }
}

@Composable
fun EventAgendaItem(
    event: CatEvent,
    isConflicted: Boolean,
    reminderMinutes: Int? = null,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = EventColors.SurfaceCard),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isConflicted) Color(0xFFFF453A) else EventColors.InactiveBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Minimalist timeline indicator
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .background(EventColors.TextPrimary, RoundedCornerShape(2.dp))
            )

            Spacer(modifier = Modifier.width(16.dp))

            // Title & Info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.title,
                        color = EventColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isConflicted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFF453A), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "BENTROK!",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = EventColors.TextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = event.time,
                            color = EventColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    if (!event.location.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = EventColors.TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = event.location,
                                color = EventColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                if (reminderMinutes != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = EventColors.ActiveHighlight, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (reminderMinutes) {
                                1440 -> "Pengingat H-1"
                                720 -> "Pengingat 12 jam"
                                60 -> "Pengingat 1 jam"
                                0 -> "Pengingat saat mulai"
                                else -> "Pengingat $reminderMinutes menit"
                            },
                            color = EventColors.ActiveHighlight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Quick Delete Button
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Hapus Acara",
                    tint = EventColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddEventSheet(
    selectedDate: Calendar,
    onAddEvent: (title: String, date: String, time: String, location: String, reminder: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedReminder by remember { mutableStateOf("Tepat Waktu") }
    
    // Default time is 09:00
    var timeHours by remember { mutableStateOf("09") }
    var timeMinutes by remember { mutableStateOf("00") }

    val formattedDate = remember(selectedDate) {
        val y = selectedDate.get(Calendar.YEAR)
        val m = selectedDate.get(Calendar.MONTH) + 1
        val d = selectedDate.get(Calendar.DAY_OF_MONTH)
        String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    val displayDate = remember(selectedDate) {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(selectedDate.time)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = EventColors.SurfaceCard,
        dragHandle = { BottomSheetDefaults.DragHandle(color = EventColors.Divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Text(
                text = "Acara Baru",
                color = EventColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = displayDate,
                color = EventColors.TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Judul Acara...", color = EventColors.TextSecondary) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_title_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Time Selector
            Text("Waktu", color = EventColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = timeHours,
                    onValueChange = { if (it.length <= 2) timeHours = it },
                    modifier = Modifier.width(60.dp).testTag("event_hours_input"),
                    placeholder = { Text("09") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EventColors.ActiveHighlight,
                        unfocusedBorderColor = EventColors.Divider,
                        focusedTextColor = EventColors.TextPrimary
                    )
                )
                Text(":", color = EventColors.TextPrimary, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = timeMinutes,
                    onValueChange = { if (it.length <= 2) timeMinutes = it },
                    modifier = Modifier.width(60.dp).testTag("event_minutes_input"),
                    placeholder = { Text("00") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EventColors.ActiveHighlight,
                        unfocusedBorderColor = EventColors.Divider,
                        focusedTextColor = EventColors.TextPrimary
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Location
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                placeholder = { Text("Lokasi (opsional)...", color = EventColors.TextSecondary) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_location_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Reminder selector
            var showReminderDropdown by remember { mutableStateOf(false) }
            Text("Pengingat", color = EventColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = selectedReminder,
                    onValueChange = { },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().clickable { showReminderDropdown = true },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EventColors.ActiveHighlight,
                        unfocusedBorderColor = EventColors.Divider,
                        focusedTextColor = EventColors.TextPrimary,
                        unfocusedTextColor = EventColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { showReminderDropdown = true }
                )
                DropdownMenu(
                    expanded = showReminderDropdown,
                    onDismissRequest = { showReminderDropdown = false },
                    modifier = Modifier.background(EventColors.SurfaceElevated)
                ) {
                    listOf("Tepat Waktu", "1 Jam Sebelum", "12 Jam Sebelum", "1 Hari Sebelum", "Tidak Ada").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option, color = EventColors.TextPrimary) },
                            onClick = {
                                selectedReminder = option
                                showReminderDropdown = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val finalTime = "${timeHours.padStart(2, '0')}:${timeMinutes.padStart(2, '0')}"
                        onAddEvent(title.trim(), formattedDate, finalTime, location.trim(), selectedReminder)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_event_button"),
                colors = ButtonDefaults.buttonColors(containerColor = EventColors.ActiveHighlight, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Simpan Acara", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun EventDashboardScreenNew(
    viewModel: ChatViewModel,
    onBack: () -> Unit,
    initialMode: EventWorkspaceMode = EventWorkspaceMode.AGENDA
) {
    val events by viewModel.catEvents.collectAsState()
    val eventReminders by viewModel.repository.allEventReminders.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedDate by remember { mutableStateOf(Calendar.getInstance()) }
    var showBottomSheet by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CatEvent?>(null) }
    var conflictToConfirm by remember { mutableStateOf<CatEvent?>(null) }
    var conflictReminderOffset by remember { mutableStateOf(-1) }
    var workspaceMode by remember(initialMode) { mutableStateOf(initialMode) }

    var loadedReminderText by remember { mutableStateOf("Tepat Waktu") }

    LaunchedEffect(editingEvent) {
        val ev = editingEvent
        if (ev != null) {
            val reminders = viewModel.repository.getRemindersForEvent(ev.id)
            if (reminders.isNotEmpty()) {
                val offset = reminders.first().minutesBefore
                loadedReminderText = when (offset) {
                    0 -> "Tepat Waktu"
                    60 -> "1 Jam Sebelum"
                    720 -> "12 Jam Sebelum"
                    1440 -> "1 Hari Sebelum"
                    else -> "Tidak Ada"
                }
            } else {
                loadedReminderText = "Tidak Ada"
            }
        } else {
            loadedReminderText = "Tepat Waktu"
        }
    }

    val formattedSelectedDateStr = remember(selectedDate) {
        val y = selectedDate.get(Calendar.YEAR)
        val m = selectedDate.get(Calendar.MONTH) + 1
        val d = selectedDate.get(Calendar.DAY_OF_MONTH)
        String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    val displaySelectedDayName = remember(selectedDate) {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(selectedDate.time)
    }

    val agendaEvents = remember(events, formattedSelectedDateStr) {
        events.filter { it.date == formattedSelectedDateStr }
    }

    // Dynamic conflict checker
    fun hasConflict(event: CatEvent, allEvents: List<CatEvent>): Boolean {
        return allEvents.any { it.id != event.id && it.date == event.date && it.time == event.time }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = EventColors.Background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showBottomSheet = true },
                containerColor = EventColors.ActiveHighlight,
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier.testTag("add_event_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Acara", modifier = Modifier.size(24.dp))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = EventColors.TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (workspaceMode == EventWorkspaceMode.AGENDA) "Agenda" else "Kalender",
                    color = EventColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Agenda and Calendar are intentionally separate workspaces, while
            // retaining a fast switch for users who need both contexts.
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = workspaceMode == EventWorkspaceMode.AGENDA,
                    onClick = { workspaceMode = EventWorkspaceMode.AGENDA },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    label = { Text("Agenda") },
                    icon = { Icon(Icons.Default.Schedule, null, Modifier.size(16.dp)) }
                )
                SegmentedButton(
                    selected = workspaceMode == EventWorkspaceMode.CALENDAR,
                    onClick = { workspaceMode = EventWorkspaceMode.CALENDAR },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    label = { Text("Kalender") },
                    icon = { Icon(Icons.Default.CalendarMonth, null, Modifier.size(16.dp)) }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (workspaceMode == EventWorkspaceMode.CALENDAR) {
                MonthCalendarStrip(
                    selectedDate = selectedDate,
                    events = events,
                    onDateSelected = { selectedDate = it }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Agenda Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displaySelectedDayName.uppercase(),
                    color = EventColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "· ${agendaEvents.size} acara",
                    color = EventColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(thickness = 0.5.dp, color = EventColors.Divider)

            Spacer(modifier = Modifier.height(10.dp))

            // Agenda List
            if (agendaEvents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada acara terjadwal",
                        color = EventColors.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(agendaEvents, key = { it.id }) { event ->
                        val isConflicted = hasConflict(event, events)
                        EventAgendaItem(
                            event = event,
                            isConflicted = isConflicted,
                            reminderMinutes = eventReminders.firstOrNull { it.eventId == event.id }?.minutesBefore,
                            onDelete = {
                                scope.launch {
                                    com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), event.id)
                                    viewModel.repository.clearEventReminders(event.id)
                                }
                                val updated = events.filter { it.id != event.id }
                                viewModel.saveEvents(updated)
                            },
                            onClick = {
                                editingEvent = event
                            }
                        )
                    }
                }
            }
        }
    }

    if (showBottomSheet) {
        QuickAddEventSheet(
            selectedDate = selectedDate,
            onAddEvent = { title, date, time, location, reminderStr ->
                val newEvent = CatEvent(
                    title = title,
                    date = date,
                    time = time,
                    location = location
                )
                val offset = com.example.core.reminder.LocalNotificationScheduler.getMinutesOffset(reminderStr)
                if (hasConflict(newEvent, events)) {
                    conflictToConfirm = newEvent
                    conflictReminderOffset = offset
                } else {
                    viewModel.saveEvents(events + newEvent)
                    
                    com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), newEvent.id)
                    val scheduled = offset >= 0 &&
                        com.example.core.reminder.LocalNotificationScheduler.scheduleReminder(
                            context = viewModel.getApplication(),
                            id = newEvent.id,
                            title = "Pengingat Acara: ${newEvent.title}",
                            message = "Acara '${newEvent.title}' akan dimulai pada ${newEvent.time} di ${newEvent.location}.",
                            dueDateStr = newEvent.date,
                            dueTimeStr = newEvent.time,
                            reminderMinutesOffset = offset
                        )
                    scope.launch {
                        viewModel.repository.clearEventReminders(newEvent.id)
                        if (scheduled) {
                            viewModel.repository.insertEventReminder(
                                EventReminder(
                                    eventId = newEvent.id,
                                    minutesBefore = offset
                                )
                            )
                        }
                    }

                    val token = viewModel.getGoogleCalendarToken()
                    if (token.isNotBlank()) {
                        scope.launch {
                            try {
                                val startStr = "${newEvent.date}T${newEvent.time}:00"
                                val hr = newEvent.time.substringBefore(":").toIntOrNull() ?: 9
                                val endHours = (hr + 1).toString().padStart(2, '0')
                                val endMinutes = newEvent.time.substringAfter(":")
                                val endStr = "${newEvent.date}T$endHours:$endMinutes:00"

                                val request = com.example.data.remote.CalendarEventRequest(
                                    summary = newEvent.title,
                                    location = newEvent.location,
                                    description = newEvent.notes ?: "Sync from Cat Assistant",
                                    start = com.example.data.remote.EventDateTime(dateTime = startStr, timeZone = "Asia/Jakarta"),
                                    end = com.example.data.remote.EventDateTime(dateTime = endStr, timeZone = "Asia/Jakarta")
                                )

                                com.example.data.remote.GoogleCalendarClient.api.createEvent("Bearer $token", request)
                            } catch (e: Exception) {
                                android.util.Log.e("GoogleCalendar", "Failed to sync to Google Calendar", e)
                            }
                        }
                    }
                    
                    showBottomSheet = false
                }
            },
            onDismiss = { showBottomSheet = false }
        )
    }

    val conflictSnapshot = conflictToConfirm
    if (conflictSnapshot != null) {
        AlertDialog(
            onDismissRequest = {
                conflictToConfirm = null
                conflictReminderOffset = -1
            },
            title = { Text("Konfirmasi Konflik Jadwal", color = EventColors.TextPrimary) },
            text = { Text("Ada acara lain yang terjadwal pada jam ${conflictSnapshot.time}. Tetap simpan acara ini?", color = EventColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val confirmed = conflictSnapshot
                        viewModel.saveEvents(events + confirmed)
                        
                        com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), confirmed.id)
                        val scheduled = conflictReminderOffset >= 0 &&
                            com.example.core.reminder.LocalNotificationScheduler.scheduleReminder(
                            context = viewModel.getApplication(),
                            id = confirmed.id,
                            title = "Pengingat Acara: ${confirmed.title}",
                            message = "Acara '${confirmed.title}' akan dimulai pada ${confirmed.time} di ${confirmed.location}.",
                            dueDateStr = confirmed.date,
                            dueTimeStr = confirmed.time,
                            reminderMinutesOffset = conflictReminderOffset
                        )
                        scope.launch {
                            viewModel.repository.clearEventReminders(confirmed.id)
                            if (scheduled) {
                                viewModel.repository.insertEventReminder(
                                    EventReminder(
                                        eventId = confirmed.id,
                                        minutesBefore = conflictReminderOffset
                                    )
                                )
                            }
                        }

                        val token = viewModel.getGoogleCalendarToken()
                        if (token.isNotBlank()) {
                            scope.launch {
                                try {
                                    val startStr = "${confirmed.date}T${confirmed.time}:00"
                                    val hr = confirmed.time.substringBefore(":").toIntOrNull() ?: 9
                                    val endHours = (hr + 1).toString().padStart(2, '0')
                                    val endMinutes = confirmed.time.substringAfter(":")
                                    val endStr = "${confirmed.date}T$endHours:$endMinutes:00"

                                    val request = com.example.data.remote.CalendarEventRequest(
                                        summary = confirmed.title,
                                        location = confirmed.location,
                                        description = confirmed.notes ?: "Sync from Cat Assistant",
                                        start = com.example.data.remote.EventDateTime(dateTime = startStr, timeZone = "Asia/Jakarta"),
                                        end = com.example.data.remote.EventDateTime(dateTime = endStr, timeZone = "Asia/Jakarta")
                                    )

                                    com.example.data.remote.GoogleCalendarClient.api.createEvent("Bearer $token", request)
                                } catch (e: Exception) {
                                    android.util.Log.e("GoogleCalendar", "Failed to sync to Google Calendar", e)
                                }
                            }
                        }
                        
                        conflictToConfirm = null
                        conflictReminderOffset = -1
                        showBottomSheet = false
                    }
                ) {
                    Text("Tetap Simpan", color = EventColors.ActiveHighlight)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    conflictToConfirm = null
                    conflictReminderOffset = -1
                }) {
                    Text("Batal", color = EventColors.TextSecondary)
                }
            },
            containerColor = EventColors.SurfaceCard
        )
    }

    val editingEventSnapshot = editingEvent
    if (editingEventSnapshot != null) {
        EditEventScreen(
            event = editingEventSnapshot,
            allEvents = events,
            initialReminder = loadedReminderText,
            onSave = { t, d, timeStr, loc, desc, rem ->
                val eventBeingEdited = editingEventSnapshot
                val eventId = eventBeingEdited.id
                val updatedEvent = eventBeingEdited.copy(
                    title = t,
                    date = d,
                    time = timeStr,
                    location = loc,
                    notes = desc
                )
                val updatedList = events.map { if (it.id == eventId) updatedEvent else it }
                viewModel.saveEvents(updatedList)
                
                val offset = com.example.core.reminder.LocalNotificationScheduler.getMinutesOffset(rem)
                com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), eventId)
                val scheduled = offset >= 0 &&
                    com.example.core.reminder.LocalNotificationScheduler.scheduleReminder(
                        context = viewModel.getApplication(),
                        id = eventId,
                        title = "Pengingat Acara: $t",
                        message = "Acara '$t' akan dimulai pada $timeStr di $loc.",
                        dueDateStr = d,
                        dueTimeStr = timeStr,
                        reminderMinutesOffset = offset
                    )

                scope.launch {
                    viewModel.repository.clearEventReminders(eventId)
                    if (scheduled) {
                        viewModel.repository.insertEventReminder(
                            EventReminder(
                                eventId = eventId,
                                minutesBefore = offset
                            )
                        )
                    }
                }

                val token = viewModel.getGoogleCalendarToken()
                if (token.isNotBlank()) {
                    scope.launch {
                        try {
                            val startStr = "${updatedEvent.date}T${updatedEvent.time}:00"
                            val hr = updatedEvent.time.substringBefore(":").toIntOrNull() ?: 9
                            val endHours = (hr + 1).toString().padStart(2, '0')
                            val endMinutes = updatedEvent.time.substringAfter(":")
                            val endStr = "${updatedEvent.date}T$endHours:$endMinutes:00"

                            val request = com.example.data.remote.CalendarEventRequest(
                                summary = updatedEvent.title,
                                location = updatedEvent.location,
                                description = updatedEvent.notes ?: "Sync from Cat Assistant",
                                start = com.example.data.remote.EventDateTime(dateTime = startStr, timeZone = "Asia/Jakarta"),
                                end = com.example.data.remote.EventDateTime(dateTime = endStr, timeZone = "Asia/Jakarta")
                            )

                            try {
                                com.example.data.remote.GoogleCalendarClient.api.deleteEvent("Bearer $token", updatedEvent.id)
                            } catch (e: Exception) {
                                // Ignore
                            }
                            com.example.data.remote.GoogleCalendarClient.api.createEvent("Bearer $token", request)
                        } catch (e: Exception) {
                            android.util.Log.e("GoogleCalendar", "Failed to sync to Google Calendar", e)
                        }
                    }
                }

                editingEvent = null
            },
            onDelete = {
                val eventBeingDeleted = editingEvent ?: return@EditEventScreen
                val eventId = eventBeingDeleted.id
                val updated = events.filter { it.id != eventId }
                viewModel.saveEvents(updated)
                com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), eventId)
                scope.launch {
                    viewModel.repository.clearEventReminders(eventId)
                }
                
                val token = viewModel.getGoogleCalendarToken()
                if (token.isNotBlank()) {
                    scope.launch {
                        try {
                            com.example.data.remote.GoogleCalendarClient.api.deleteEvent("Bearer $token", eventId)
                        } catch (e: Exception) {
                            android.util.Log.e("GoogleCalendar", "Failed to delete from Google Calendar", e)
                        }
                    }
                }

                editingEvent = null
            },
            onDismiss = { editingEvent = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEventScreen(
    event: CatEvent,
    allEvents: List<CatEvent>,
    initialReminder: String,
    onSave: (title: String, date: String, time: String, location: String, notes: String, reminder: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(event.title) }
    var date by remember { mutableStateOf(event.date) }
    var timeStr by remember { mutableStateOf(event.time) }
    var location by remember { mutableStateOf(event.location ?: "") }
    var notes by remember { mutableStateOf(event.notes ?: "") }
    var reminder by remember(initialReminder) { mutableStateOf(initialReminder) }

    var showConflictWarning by remember { mutableStateOf(false) }

    val hasConflictNow = remember(title, date, timeStr, allEvents) {
        allEvents.any { it.id != event.id && it.date == date && it.time == timeStr }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = EventColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = EventColors.TextPrimary)
                }
                Text("Detail Acara", color = EventColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFFF453A))
                }
            }

            if (hasConflictNow) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFF453A).copy(alpha = 0.15f)),
                    border = BorderStroke(1.dp, Color(0xFFFF453A))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = "BENTROK", tint = Color(0xFFFF453A))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Konflik Jadwal: Ada acara lain pada tanggal & waktu yang sama!",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul Acara", color = EventColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Date input
            OutlinedTextField(
                value = date,
                onValueChange = { date = it },
                label = { Text("Tanggal (YYYY-MM-DD)", color = EventColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Time input
            OutlinedTextField(
                value = timeStr,
                onValueChange = { timeStr = it },
                label = { Text("Waktu (HH:MM)", color = EventColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Location input
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Lokasi", color = EventColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Description / Role alignment input
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Penyelaras Peran / Deskripsi", color = EventColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EventColors.ActiveHighlight,
                    unfocusedBorderColor = EventColors.Divider,
                    focusedTextColor = EventColors.TextPrimary,
                    unfocusedTextColor = EventColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Reminder selector dropdown
            var showReminderDropdown by remember { mutableStateOf(false) }
            Text("Pengingat", color = EventColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = reminder,
                    onValueChange = { },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().clickable { showReminderDropdown = true },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EventColors.ActiveHighlight,
                        unfocusedBorderColor = EventColors.Divider,
                        focusedTextColor = EventColors.TextPrimary,
                        unfocusedTextColor = EventColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { showReminderDropdown = true }
                )
                DropdownMenu(
                    expanded = showReminderDropdown,
                    onDismissRequest = { showReminderDropdown = false },
                    modifier = Modifier.background(EventColors.SurfaceElevated)
                ) {
                    listOf("Tepat Waktu", "1 Jam Sebelum", "12 Jam Sebelum", "1 Hari Sebelum", "Tidak Ada").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option, color = EventColors.TextPrimary) },
                            onClick = {
                                reminder = option
                                showReminderDropdown = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Save Button
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        if (hasConflictNow) {
                            showConflictWarning = true
                        } else {
                            onSave(title.trim(), date.trim(), timeStr.trim(), location.trim(), notes.trim(), reminder)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EventColors.ActiveHighlight, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Simpan Perubahan", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }

    if (showConflictWarning) {
        AlertDialog(
            onDismissRequest = { showConflictWarning = false },
            title = { Text("Tetap Simpan Acara?", color = EventColors.TextPrimary) },
            text = { Text("Terdapat konflik jadwal pada tanggal dan waktu ini. Apakah Anda ingin tetap menyimpannya?", color = EventColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSave(title.trim(), date.trim(), timeStr.trim(), location.trim(), notes.trim(), reminder)
                        showConflictWarning = false
                    }
                ) {
                    Text("Tetap Simpan", color = EventColors.ActiveHighlight)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConflictWarning = false }) {
                    Text("Batal", color = EventColors.TextSecondary)
                }
            },
            containerColor = EventColors.SurfaceCard
        )
    }
}
