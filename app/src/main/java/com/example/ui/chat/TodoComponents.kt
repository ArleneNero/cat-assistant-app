package com.example.ui.chat

import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TodoProject
import com.example.data.local.TodoTask
import kotlinx.coroutines.launch

// 🖤 PALET WARNA DARK MODE (TickTick Style)
object TodoColors {
    val Background = Color(0xFF000000)
    val SurfaceCard = Color(0xFF1C1C1E)
    val SurfaceElevated = Color(0xFF2C2C2E)
    val Divider = Color(0xFF2C2C2E)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)
    val Accent = Color(0xFFFF8C00) // Oranye Cat Assistant
    val Completed = Color(0xFF636366)

    // Prioritas
    val PriorityHigh = Color(0xFFFF453A)
    val PriorityMedium = Color(0xFFFF9F0A)
    val PriorityLow = Color(0xFF0A84FF)
    val PriorityNone = Color(0xFF636366)

    val CompleteSwipe = Color(0xFF30D158) // Hijau
    val DeleteSwipe = Color(0xFFFF453A)   // Merah
}

enum class TaskPriority(val color: Color, val label: String) {
    HIGH(TodoColors.PriorityHigh, "Tinggi"),
    MEDIUM(TodoColors.PriorityMedium, "Sedang"),
    LOW(TodoColors.PriorityLow, "Rendah"),
    NONE(TodoColors.PriorityNone, "Rendah"); // default to Rendah or None

    companion object {
        fun fromLabel(label: String): TaskPriority {
            return values().firstOrNull { it.label.equals(label, ignoreCase = true) } ?: MEDIUM
        }
    }
}

@Composable
fun CircleCheckbox(
    checked: Boolean,
    priority: TaskPriority,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (checked) TodoColors.Accent else priority.color
    val backgroundColor = if (checked) TodoColors.Accent else Color.Transparent

    Box(
        modifier = modifier
            .size(22.dp)
            .border(2.dp, borderColor, CircleShape)
            .background(backgroundColor, CircleShape)
            .clickable { onCheckedChange(!checked) }
            .testTag("circle_checkbox"),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selesai",
                tint = Color.Black,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun TodoTaskItem(
    task: TodoTask,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val priority = TaskPriority.fromLabel(task.priority)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = TodoColors.SurfaceCard),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Garis priority 3dp di sebelah kiri
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(24.dp)
                    .background(priority.color, RoundedCornerShape(2.dp))
            )
            
            Spacer(modifier = Modifier.width(12.dp))

            // Custom Checkbox bulat
            CircleCheckbox(
                checked = task.isCompleted,
                priority = priority,
                onCheckedChange = onCheckedChange
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Text Judul & Tenggat waktu
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = task.title,
                    color = if (task.isCompleted) TodoColors.Completed else TodoColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                
                if (task.dueDate.isNotBlank() && task.dueDate != "Tidak ada tenggat" && task.dueDate != "Inbox") {
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    val isToday = task.dueDate.contains("Hari ini", ignoreCase = true)
                    val chipColor = if (isToday && !task.isCompleted) TodoColors.PriorityHigh.copy(alpha = 0.15f) else TodoColors.SurfaceElevated
                    val textColor = if (isToday && !task.isCompleted) TodoColors.PriorityHigh else TodoColors.TextSecondary

                    Box(
                        modifier = Modifier
                            .background(chipColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = task.dueDate,
                                color = textColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableTodoItem(
    task: TodoTask,
    onComplete: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onComplete(!task.isCompleted)
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }
                else -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> TodoColors.CompleteSwipe
                SwipeToDismissBoxValue.EndToStart -> TodoColors.DeleteSwipe
                else -> Color.Transparent
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                else -> Alignment.Center
            }
            val icon = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Icons.Default.Check
                SwipeToDismissBoxValue.EndToStart -> Icons.Default.Delete
                else -> Icons.Default.Inbox
            }
            val text = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> if (task.isCompleted) "Aktifkan" else "Selesai"
                SwipeToDismissBoxValue.EndToStart -> "Hapus"
                else -> ""
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (direction == SwipeToDismissBoxValue.StartToEnd) {
                        Icon(imageVector = icon, contentDescription = null, tint = Color.Black)
                        Text(text = text, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    } else {
                        Text(text = text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Icon(imageVector = icon, contentDescription = null, tint = Color.White)
                    }
                }
            }
        },
        content = {
            TodoTaskItem(task = task, onCheckedChange = onComplete, onClick = onClick)
        },
        modifier = modifier
    )
}

@Composable
fun TodoFilterTabs(
    activeRoute: String,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        Triple("today_todo", "Hari Ini", Icons.Default.CheckCircle),
        Triple("upcoming_todo", "Mendatang", Icons.Default.CalendarToday),
        Triple("inbox_todo", "Inbox", Icons.Default.Inbox)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (route, label, icon) ->
            val isSelected = activeRoute == route
            val containerColor = if (isSelected) TodoColors.Accent else TodoColors.SurfaceCard
            val contentColor = if (isSelected) Color.Black else TodoColors.TextSecondary

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(containerColor, RoundedCornerShape(12.dp))
                    .clickable { onTabSelected(route) }
                    .padding(vertical = 12.dp)
                    .testTag("tab_$route"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun TodoSectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                color = TodoColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Text(
                text = "· $count",
                color = TodoColors.Completed,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(thickness = 0.5.dp, color = TodoColors.Divider)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddTaskSheet(
    projects: List<TodoProject>,
    onAddTask: (title: String, dueDate: String, priority: String, projectId: Int?, reminder: String) -> Unit,
    onAddProject: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var taskTitle by remember { mutableStateOf("") }
    var selectedDeadline by remember { mutableStateOf("Hari ini") }
    var selectedPriority by remember { mutableStateOf("Sedang") }
    var selectedReminder by remember { mutableStateOf("Tepat Waktu") }
    var selectedProjectId by remember { mutableStateOf<Int?>(null) }
    
    var showProjectDialog by remember { mutableStateOf(false) }
    var newProjectName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TodoColors.SurfaceCard,
        dragHandle = { BottomSheetDefaults.DragHandle(color = TodoColors.Divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Text(
                text = "Tugas Baru",
                color = TodoColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Input field
            OutlinedTextField(
                value = taskTitle,
                onValueChange = { taskTitle = it },
                placeholder = { Text("Apa yang harus dikerjakan?", color = TodoColors.TextSecondary) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_task_title_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TodoColors.Accent,
                    unfocusedBorderColor = TodoColors.Divider,
                    focusedTextColor = TodoColors.TextPrimary,
                    unfocusedTextColor = TodoColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            // Deadline selector
            Text("Tenggat Waktu", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Hari ini", "Esok", "Inbox").forEach { option ->
                    val isSel = selectedDeadline == option
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) TodoColors.Accent else TodoColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedDeadline = option }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option,
                            color = if (isSel) Color.Black else TodoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Priority selector
            Text("Prioritas", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Tinggi", "Sedang", "Rendah").forEach { option ->
                    val isSel = selectedPriority == option
                    val color = when (option) {
                        "Tinggi" -> TodoColors.PriorityHigh
                        "Sedang" -> TodoColors.PriorityMedium
                        else -> TodoColors.PriorityLow
                    }
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) color else TodoColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedPriority = option }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option,
                            color = if (isSel) Color.Black else TodoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Reminder selector
            Text("Pengingat", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                listOf("Tepat Waktu", "1 Jam Sebelum", "12 Jam Sebelum", "1 Hari Sebelum", "Tidak Ada").forEach { option ->
                    val isSel = selectedReminder == option
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) TodoColors.Accent else TodoColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedReminder = option }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option,
                            color = if (isSel) Color.Black else TodoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Project Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("List / Proyek", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "+ Tambah Proyek",
                    color = TodoColors.Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showProjectDialog = true }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            
            // Grid or Row of Projects
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Inbox Project (default)
                val isInboxSel = selectedProjectId == null
                Box(
                    modifier = Modifier
                        .background(
                            if (isInboxSel) TodoColors.Accent else TodoColors.SurfaceElevated,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { selectedProjectId = null }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Inbox",
                        color = if (isInboxSel) Color.Black else TodoColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                projects.forEach { proj ->
                    val isSel = selectedProjectId == proj.id
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) TodoColors.Accent else TodoColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedProjectId = proj.id }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = proj.name,
                            color = if (isSel) Color.Black else TodoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button
            Button(
                onClick = {
                    if (taskTitle.isNotBlank()) {
                        onAddTask(
                            taskTitle.trim(),
                            selectedDeadline,
                            selectedPriority,
                            selectedProjectId,
                            selectedReminder
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_task_button"),
                colors = ButtonDefaults.buttonColors(containerColor = TodoColors.Accent, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Tambah Tugas", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }

    // Add Project Dialog
    if (showProjectDialog) {
        AlertDialog(
            onDismissRequest = { showProjectDialog = false },
            title = { Text("Proyek Baru", color = TodoColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newProjectName,
                    onValueChange = { newProjectName = it },
                    placeholder = { Text("Nama Proyek...") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TodoColors.Accent,
                        focusedTextColor = TodoColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newProjectName.isNotBlank()) {
                            onAddProject(newProjectName.trim())
                            newProjectName = ""
                            showProjectDialog = false
                        }
                    }
                ) {
                    Text("Tambah", color = TodoColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProjectDialog = false }) {
                    Text("Batal", color = TodoColors.TextSecondary)
                }
            },
            containerColor = TodoColors.SurfaceCard
        )
    }
}

@Composable
fun TodoDashboardScreenNew(
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val tasks by viewModel.todoTasks.collectAsState()
    val projects by viewModel.todoProjects.collectAsState()
    val rawActiveRoute by viewModel.activeSidebarRoute.collectAsState()
    val activeRoute = if (rawActiveRoute.isEmpty() || !rawActiveRoute.endsWith("_todo")) "today_todo" else rawActiveRoute

    var showBottomSheet by remember { mutableStateOf(false) }
    var selectedProjectId by remember { mutableStateOf<Int?>(null) } // null = Semua Proyek
    var showProjectSelector by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TodoTask?>(null) }

    // Filter tasks based on selected tab: TODAY, UPCOMING, INBOX & selectedProjectId
    val filteredTasks = remember(tasks, activeRoute, selectedProjectId) {
        tasks.filter { task ->
            val matchesRoute = when (activeRoute) {
                "today_todo" -> task.dueDate.contains("Hari ini", ignoreCase = true)
                "upcoming_todo" -> !task.dueDate.contains("Hari ini", ignoreCase = true) && !task.dueDate.contains("Inbox", ignoreCase = true) && task.dueDate != "Tidak ada tenggat" && task.dueDate.isNotBlank()
                else -> task.dueDate.contains("Inbox", ignoreCase = true) || task.dueDate == "Tidak ada tenggat" || task.dueDate.isBlank()
            }
            val matchesProject = if (selectedProjectId == null) true else task.projectId == selectedProjectId
            matchesRoute && matchesProject
        }
    }

    val activeTasks = filteredTasks.filter { !it.isCompleted }
    val completedTasks = filteredTasks.filter { it.isCompleted }

    // Section active tasks for Hari Ini: Overdue vs Today
    val overdueTasks = remember(activeTasks, activeRoute) {
        if (activeRoute == "today_todo") {
            activeTasks.filter { it.title.contains("terlambat", ignoreCase = true) || it.title.contains("overdue", ignoreCase = true) }
        } else emptyList()
    }
    
    val normalActiveTasks = remember(activeTasks, overdueTasks) {
        activeTasks.filter { !overdueTasks.contains(it) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = TodoColors.Background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showBottomSheet = true },
                containerColor = TodoColors.Accent,
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier.testTag("add_todo_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Tugas", modifier = Modifier.size(24.dp))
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
                        tint = TodoColors.TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (activeRoute) {
                        "today_todo" -> "Tugas Hari Ini"
                        "upcoming_todo" -> "Tugas Mendatang"
                        else -> "Inbox"
                    },
                    color = TodoColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Tabs
            TodoFilterTabs(
                activeRoute = activeRoute,
                onTabSelected = { route ->
                    viewModel.setActiveSidebarRoute(route)
                }
            )

            // Project Selector Bar
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier
                        .background(TodoColors.SurfaceCard, RoundedCornerShape(8.dp))
                        .clickable { showProjectSelector = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = TodoColors.Accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedProjectId == null) "Semua Proyek" else (projects.find { it.id == selectedProjectId }?.name ?: "Proyek"),
                            color = TodoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Pilih Proyek",
                        tint = TodoColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showProjectSelector,
                    onDismissRequest = { showProjectSelector = false },
                    modifier = Modifier.background(TodoColors.SurfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text("Semua Proyek", color = TodoColors.TextPrimary) },
                        onClick = {
                            selectedProjectId = null
                            showProjectSelector = false
                        }
                    )
                    projects.forEach { proj ->
                        DropdownMenuItem(
                            text = { Text(proj.name, color = TodoColors.TextPrimary) },
                            onClick = {
                                selectedProjectId = proj.id
                                showProjectSelector = false
                            }
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = "Selesai",
                            tint = TodoColors.Completed,
                            modifier = Modifier.size(64.dp)
                        )
                        Text(
                            text = "Semua tugas telah selesai",
                            color = TodoColors.TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    if (overdueTasks.isNotEmpty()) {
                        item {
                            TodoSectionHeader(title = "TERLAMBAT", count = overdueTasks.size)
                        }
                        items(overdueTasks, key = { it.id }) { task ->
                            SwipeableTodoItem(
                                task = task,
                                onComplete = { completed ->
                                    val updated = tasks.map { if (it.id == task.id) it.copy(isCompleted = completed) else it }
                                    viewModel.saveTasks(updated)
                                },
                                onDelete = {
                                    val updated = tasks.filter { it.id != task.id }
                                    viewModel.saveTasks(updated)
                                },
                                onClick = {
                                    editingTask = task
                                }
                            )
                        }
                    }

                    if (normalActiveTasks.isNotEmpty()) {
                        item {
                            TodoSectionHeader(title = if (activeRoute == "today_todo") "HARI INI" else "TUGAS BERJALAN", count = normalActiveTasks.size)
                        }
                        items(normalActiveTasks, key = { it.id }) { task ->
                            SwipeableTodoItem(
                                task = task,
                                onComplete = { completed ->
                                    val updated = tasks.map { if (it.id == task.id) it.copy(isCompleted = completed) else it }
                                    viewModel.saveTasks(updated)
                                },
                                onDelete = {
                                    val updated = tasks.filter { it.id != task.id }
                                    viewModel.saveTasks(updated)
                                },
                                onClick = {
                                    editingTask = task
                                }
                            )
                        }
                    }

                    if (completedTasks.isNotEmpty()) {
                        item {
                            TodoSectionHeader(title = "SELESAI", count = completedTasks.size)
                        }
                        items(completedTasks, key = { it.id }) { task ->
                            SwipeableTodoItem(
                                task = task,
                                onComplete = { completed ->
                                    val updated = tasks.map { if (it.id == task.id) it.copy(isCompleted = completed) else it }
                                    viewModel.saveTasks(updated)
                                },
                                onDelete = {
                                    val updated = tasks.filter { it.id != task.id }
                                    viewModel.saveTasks(updated)
                                },
                                onClick = {
                                    editingTask = task
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBottomSheet) {
        QuickAddTaskSheet(
            projects = projects,
            onAddTask = { title, dueDate, priority, projId, reminderStr ->
                val newTask = TodoTask(
                    title = title,
                    dueDate = if (dueDate == "Inbox") "Inbox" else dueDate,
                    priority = priority,
                    projectId = projId
                )
                viewModel.saveTasks(tasks + newTask)
                
                val offset = com.example.core.reminder.LocalNotificationScheduler.getMinutesOffset(reminderStr)
                if (offset >= 0 && dueDate != "Inbox") {
                    com.example.core.reminder.LocalNotificationScheduler.scheduleReminder(
                        context = viewModel.getApplication(),
                        id = newTask.id,
                        title = "Tenggat Tugas: ${newTask.title}",
                        message = "Tugas '${newTask.title}' jatuh tempo pada $dueDate.",
                        dueDateStr = dueDate,
                        dueTimeStr = "08:00",
                        reminderMinutesOffset = offset
                    )
                }
                showBottomSheet = false
            },
            onAddProject = { projName ->
                viewModel.insertTodoProject(projName)
            },
            onDismiss = { showBottomSheet = false }
        )
    }

    val editingTaskSnapshot = editingTask
    if (editingTaskSnapshot != null) {
        EditTaskScreen(
            task = editingTaskSnapshot,
            projects = projects,
            onSave = { t, d, p, pId, rem, rec, lbl ->
                val taskBeingEdited = editingTaskSnapshot
                val taskId = taskBeingEdited.id
                val updated = tasks.map {
                    if (it.id == taskId) {
                        it.copy(title = t, dueDate = d, priority = p, projectId = pId)
                    } else it
                }
                viewModel.saveTasks(updated)
                
                val offset = com.example.core.reminder.LocalNotificationScheduler.getMinutesOffset(rem)
                com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), taskId)
                if (offset >= 0 && d != "Inbox") {
                    com.example.core.reminder.LocalNotificationScheduler.scheduleReminder(
                        context = viewModel.getApplication(),
                        id = taskId,
                        title = "Tenggat Tugas: $t",
                        message = "Tugas '$t' jatuh tempo pada $d.",
                        dueDateStr = d,
                        dueTimeStr = "08:00",
                        reminderMinutesOffset = offset
                    )
                }
                editingTask = null
            },
            onDelete = {
                val taskBeingDeleted = editingTaskSnapshot
                val taskId = taskBeingDeleted.id
                val updated = tasks.filter { it.id != taskId }
                viewModel.saveTasks(updated)
                com.example.core.reminder.LocalNotificationScheduler.cancelReminder(viewModel.getApplication(), taskId)
                editingTask = null
            },
            onDismiss = { editingTask = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTaskScreen(
    task: TodoTask,
    projects: List<TodoProject>,
    onSave: (title: String, dueDate: String, priority: String, projectId: Int?, reminder: String, recurrence: String, label: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(task.title) }
    var dueDate by remember { mutableStateOf(task.dueDate) }
    var priority by remember { mutableStateOf(task.priority) }
    var projectId by remember { mutableStateOf(task.projectId) }
    var reminder by remember { mutableStateOf("Tepat Waktu") }
    var recurrence by remember { mutableStateOf("Tidak Ada") }
    var label by remember { mutableStateOf("") }
    
    var showProjectDropdown by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = TodoColors.Background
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
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = TodoColors.TextPrimary)
                }
                Text("Detail Tugas", color = TodoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = TodoColors.PriorityHigh)
                }
            }

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul Tugas", color = TodoColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TodoColors.Accent,
                    unfocusedBorderColor = TodoColors.Divider,
                    focusedTextColor = TodoColors.TextPrimary,
                    unfocusedTextColor = TodoColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Deadline selector
            Text("Tenggat Waktu", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Hari ini", "Esok", "Inbox").forEach { option ->
                    val isSel = dueDate == option
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) TodoColors.Accent else TodoColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { dueDate = option }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option,
                            color = if (isSel) Color.Black else TodoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Priority selector
            Text("Prioritas", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Tinggi", "Sedang", "Rendah").forEach { option ->
                    val isSel = priority == option
                    val color = when (option) {
                        "Tinggi" -> TodoColors.PriorityHigh
                        "Sedang" -> TodoColors.PriorityMedium
                        else -> TodoColors.PriorityLow
                    }
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) color else TodoColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { priority = option }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option,
                            color = if (isSel) Color.Black else TodoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Project Selector
            Text("Proyek", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TodoColors.SurfaceElevated, RoundedCornerShape(12.dp))
                        .clickable { showProjectDropdown = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (projectId == null) "Inbox" else (projects.find { it.id == projectId }?.name ?: "Inbox"),
                        color = TodoColors.TextPrimary,
                        fontSize = 14.sp
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = TodoColors.TextSecondary)
                }

                DropdownMenu(
                    expanded = showProjectDropdown,
                    onDismissRequest = { showProjectDropdown = false },
                    modifier = Modifier.background(TodoColors.SurfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text("Inbox", color = TodoColors.TextPrimary) },
                        onClick = {
                            projectId = null
                            showProjectDropdown = false
                        }
                    )
                    projects.forEach { proj ->
                        DropdownMenuItem(
                            text = { Text(proj.name, color = TodoColors.TextPrimary) },
                            onClick = {
                                projectId = proj.id
                                showProjectDropdown = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Reminder & Recurrence & Label fields
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Reminder Selector
                var showReminderDropdown by remember { mutableStateOf(false) }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pengingat", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = reminder,
                            onValueChange = { },
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth().clickable { showReminderDropdown = true },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TodoColors.Accent,
                                unfocusedBorderColor = TodoColors.Divider,
                                focusedTextColor = TodoColors.TextPrimary,
                                unfocusedTextColor = TodoColors.TextPrimary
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
                            modifier = Modifier.background(TodoColors.SurfaceElevated)
                        ) {
                            listOf("Tepat Waktu", "1 Jam Sebelum", "12 Jam Sebelum", "1 Hari Sebelum", "Tidak Ada").forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option, color = TodoColors.TextPrimary) },
                                    onClick = {
                                        reminder = option
                                        showReminderDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Recurrence Selector
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ulangi", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = recurrence,
                        onValueChange = { recurrence = it },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TodoColors.Accent,
                            unfocusedBorderColor = TodoColors.Divider,
                            focusedTextColor = TodoColors.TextPrimary,
                            unfocusedTextColor = TodoColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Label/Tag input
            Text("Label", color = TodoColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                placeholder = { Text("Contoh: Rumah, Belanja", color = TodoColors.TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TodoColors.Accent,
                    unfocusedBorderColor = TodoColors.Divider,
                    focusedTextColor = TodoColors.TextPrimary,
                    unfocusedTextColor = TodoColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // CTA Button
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title.trim(), dueDate, priority, projectId, reminder, recurrence, label)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TodoColors.Accent, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Simpan Perubahan", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
