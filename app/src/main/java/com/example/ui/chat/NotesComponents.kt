package com.example.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NoteFolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 📝 PALET WARNA BEAR NOTES (Luxury Minimalist Style - Dark Mode)
object NoteColors {
    val Background = Color(0xFF000000)
    val SurfaceCard = Color(0xFF1C1C1E)
    val SurfaceElevated = Color(0xFF2C2C2E)
    val Divider = Color(0xFF2C2C2E)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)
    val Accent = Color(0xFFFF8C00) // Bear red/orange accent
    val Completed = Color(0xFF636366)
    val InactiveBorder = Color(0xFF2C2C2E)

    val PinSwipe = Color(0xFFFF8C00)    // Oranye
    val DeleteSwipe = Color(0xFFFF453A) // Merah
}

@Composable
fun NoteItem(
    note: CatNote,
    onPinToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateStr = remember(note.timestamp) {
        SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(note.timestamp))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = NoteColors.SurfaceCard),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    color = NoteColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "Tersemat",
                        tint = NoteColors.Accent,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onPinToggle() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = note.content,
                color = NoteColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateStr,
                    color = NoteColors.Completed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )

                if (note.tags.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        note.tags.take(2).forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .background(NoteColors.SurfaceElevated, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    color = NoteColors.Accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableNoteItem(
    note: CatNote,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onPinToggle()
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
                SwipeToDismissBoxValue.StartToEnd -> NoteColors.PinSwipe
                SwipeToDismissBoxValue.EndToStart -> NoteColors.DeleteSwipe
                else -> Color.Transparent
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                else -> Alignment.Center
            }
            val icon = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Icons.Default.PushPin
                SwipeToDismissBoxValue.EndToStart -> Icons.Default.Delete
                else -> Icons.Default.Folder
            }
            val text = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> if (note.isPinned) "Lepas Pin" else "Pin"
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
            NoteItem(note = note, onPinToggle = onPinToggle, onClick = onClick)
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditNoteScreen(
    note: CatNote?,
    folders: List<NoteFolder>,
    onSaveNote: (title: String, content: String, tags: List<String>, isPinned: Boolean, folderId: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(note?.title ?: "") }
    var content by remember { mutableStateOf(note?.content ?: "") }
    var rawTagInput by remember { mutableStateOf("") }
    var activeTags by remember { mutableStateOf(note?.tags ?: emptyList<String>()) }
    var isPinned by remember { mutableStateOf(note?.isPinned ?: false) }
    var selectedFolderId by remember { mutableStateOf<Int?>(note?.folderId) }
    var useMonospace by remember { mutableStateOf(false) }

    val charCount = content.length
    val wordCount = remember(content) {
        if (content.isBlank()) 0 else content.trim().split("\\s+".toRegex()).size
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = NoteColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp)
        ) {
            // Top Editor Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = NoteColors.TextPrimary)
                }
                Text(
                    text = if (note == null) "Catatan Baru" else "Edit Catatan",
                    color = NoteColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(onClick = { useMonospace = !useMonospace }) {
                        Icon(
                            imageVector = if (useMonospace) Icons.Default.FontDownload else Icons.Default.FontDownloadOff,
                            contentDescription = "Ganti Font",
                            tint = if (useMonospace) NoteColors.Accent else NoteColors.TextSecondary
                        )
                    }
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pin",
                            tint = if (isPinned) NoteColors.Accent else NoteColors.TextSecondary
                        )
                    }
                }
            }

            // Note Title (Borderless & Clean)
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Judul Catatan...", color = NoteColors.TextSecondary, fontSize = 22.sp, fontWeight = FontWeight.Bold) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input"),
                textStyle = LocalTextStyle.current.copy(
                    color = NoteColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Note Content / Body
            TextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("Mulai menulis ide-ide brilian di sini...", color = NoteColors.TextSecondary, fontSize = 15.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("note_content_input"),
                textStyle = LocalTextStyle.current.copy(
                    color = NoteColors.TextPrimary,
                    fontSize = 15.sp,
                    fontFamily = if (useMonospace) androidx.compose.ui.text.font.FontFamily.Monospace else androidx.compose.ui.text.font.FontFamily.SansSerif
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )

            // Tag Manager Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "Label Tag Manager",
                    color = NoteColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Tag Input & Add Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = rawTagInput,
                        onValueChange = { rawTagInput = it },
                        placeholder = { Text("Tambah tag...", color = NoteColors.TextSecondary, fontSize = 13.sp) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NoteColors.Accent,
                            unfocusedBorderColor = NoteColors.Divider,
                            focusedTextColor = NoteColors.TextPrimary,
                            unfocusedTextColor = NoteColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                    Button(
                        onClick = {
                            if (rawTagInput.isNotBlank()) {
                                val cleanTag = rawTagInput.trim().lowercase()
                                if (!activeTags.contains(cleanTag)) {
                                    activeTags = activeTags + cleanTag
                                }
                                rawTagInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NoteColors.Accent, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Tambah", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Active Tags Chips Row with Cross button
                if (activeTags.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(activeTags) { tag ->
                            Box(
                                modifier = Modifier
                                    .background(NoteColors.SurfaceElevated, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = "#$tag", color = NoteColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus Tag",
                                        tint = NoteColors.TextSecondary,
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clickable { activeTags = activeTags.filter { it != tag } }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Folder Selection Row
            Text("Pilih Folder", color = NoteColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    val isNoneSelected = selectedFolderId == null
                    Box(
                        modifier = Modifier
                            .background(
                                if (isNoneSelected) NoteColors.Accent else NoteColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedFolderId = null }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Tanpa Folder",
                            color = if (isNoneSelected) Color.Black else NoteColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                items(folders) { f ->
                    val isSel = selectedFolderId == f.id
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSel) NoteColors.Accent else NoteColors.SurfaceElevated,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedFolderId = f.id }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = f.name,
                            color = if (isSel) Color.Black else NoteColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Bottom toolbar showing word count and Auto Save indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$charCount karakter · $wordCount kata",
                    color = NoteColors.TextSecondary,
                    fontSize = 12.sp
                )

                Button(
                    onClick = {
                        if (title.isNotBlank() || content.isNotBlank()) {
                            onSaveNote(title.trim(), content.trim(), activeTags, isPinned, selectedFolderId)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NoteColors.Accent, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("save_note_button")
                ) {
                    Text("Simpan", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun CatatanDashboardScreenNew(
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val notes by viewModel.catNotes.collectAsState()
    val folders by viewModel.noteFolders.collectAsState()
    val rawActiveRoute by viewModel.activeSidebarRoute.collectAsState()
    val activeRoute = if (rawActiveRoute.isEmpty() || (!rawActiveRoute.startsWith("all_") && !rawActiveRoute.startsWith("pinned_"))) "all_notes" else rawActiveRoute

    var selectedFolderId by remember { mutableStateOf<Int?>(null) }
    var selectedNoteToEdit by remember { mutableStateOf<CatNote?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }

    var showFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    // Filter notes:
    // 1. By sidebar route (pinned vs all)
    // 2. By selected folder (if any)
    val filteredNotes = remember(notes, activeRoute, selectedFolderId) {
        notes.filter { note ->
            val matchesRoute = when (activeRoute) {
                "pinned_notes" -> note.isPinned
                else -> true
            }
            val matchesFolder = if (selectedFolderId == null) true else note.folderId == selectedFolderId
            matchesRoute && matchesFolder
        }
    }

    // Split filtered notes into Pinned vs All
    val pinnedGroup = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val otherGroup = remember(filteredNotes) { filteredNotes.filter { !it.isPinned } }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = NoteColors.Background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    selectedNoteToEdit = null
                    showEditorSheet = true
                },
                containerColor = NoteColors.Accent,
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier.testTag("add_note_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Catatan Baru", modifier = Modifier.size(24.dp))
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
                        tint = NoteColors.TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (activeRoute) {
                        "pinned_notes" -> "Catatan Tersemat"
                        else -> "Semua Catatan"
                    },
                    color = NoteColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Folders bar (Minimalist horizontal chips)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("FOLDER", color = NoteColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "+ Folder Baru",
                    color = NoteColors.Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showFolderDialog = true }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                item {
                    val isSelected = selectedFolderId == null
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFolderId = null },
                        label = { Text("Semua") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NoteColors.Accent,
                            selectedLabelColor = Color.Black,
                            containerColor = NoteColors.SurfaceCard,
                            labelColor = NoteColors.TextSecondary
                        ),
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else NoteColors.InactiveBorder)
                    )
                }

                items(folders) { f ->
                    val isSelected = selectedFolderId == f.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFolderId = f.id },
                        label = { Text(f.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NoteColors.Accent,
                            selectedLabelColor = Color.Black,
                            containerColor = NoteColors.SurfaceCard,
                            labelColor = NoteColors.TextSecondary
                        ),
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else NoteColors.InactiveBorder)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Notes List
            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada catatan",
                        color = NoteColors.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    // Pinned Group (only if activeRoute is "all_notes", otherwise they are all pinned anyway)
                    if (activeRoute == "all_notes" && pinnedGroup.isNotEmpty()) {
                        item {
                            TodoSectionHeader(title = "TERSEMAT", count = pinnedGroup.size)
                        }
                        items(pinnedGroup, key = { it.id }) { note ->
                            SwipeableNoteItem(
                                note = note,
                                onPinToggle = {
                                    val updated = notes.map { if (it.id == note.id) it.copy(isPinned = !note.isPinned) else it }
                                    viewModel.saveNotes(updated)
                                },
                                onDelete = {
                                    val updated = notes.filter { it.id != note.id }
                                    viewModel.saveNotes(updated)
                                },
                                onClick = {
                                    selectedNoteToEdit = note
                                    showEditorSheet = true
                                }
                            )
                        }
                    }

                    // Other Group
                    if (otherGroup.isNotEmpty()) {
                        item {
                            TodoSectionHeader(
                                title = if (activeRoute == "all_notes" && pinnedGroup.isNotEmpty()) "SEMUA CATATAN" else "CATATAN",
                                count = otherGroup.size
                            )
                        }
                        items(otherGroup, key = { it.id }) { note ->
                            SwipeableNoteItem(
                                note = note,
                                onPinToggle = {
                                    val updated = notes.map { if (it.id == note.id) it.copy(isPinned = !note.isPinned) else it }
                                    viewModel.saveNotes(updated)
                                },
                                onDelete = {
                                    val updated = notes.filter { it.id != note.id }
                                    viewModel.saveNotes(updated)
                                },
                                onClick = {
                                    selectedNoteToEdit = note
                                    showEditorSheet = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        EditNoteScreen(
            note = selectedNoteToEdit,
            folders = folders,
            onSaveNote = { t, c, tagList, pinned, fId ->
                val updatedList = if (selectedNoteToEdit == null) {
                    val newNote = CatNote(
                        title = t,
                        content = c,
                        tags = tagList,
                        isPinned = pinned,
                        folderId = fId,
                        timestamp = System.currentTimeMillis()
                    )
                    notes + newNote
                } else {
                    val editingId = selectedNoteToEdit?.id
                    notes.map {
                        if (it.id == editingId) {
                            it.copy(title = t, content = c, tags = tagList, isPinned = pinned, folderId = fId, timestamp = System.currentTimeMillis())
                        } else it
                    }
                }
                viewModel.saveNotes(updatedList)
                showEditorSheet = false
                selectedNoteToEdit = null
            },
            onDismiss = {
                showEditorSheet = false
                selectedNoteToEdit = null
            }
        )
    }

    // Add Folder Dialog
    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Folder Baru", color = NoteColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text("Nama Folder...") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NoteColors.Accent,
                        focusedTextColor = NoteColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            viewModel.insertNoteFolder(newFolderName.trim())
                            newFolderName = ""
                            showFolderDialog = false
                        }
                    }
                ) {
                    Text("Tambah", color = NoteColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) {
                    Text("Batal", color = NoteColors.TextSecondary)
                }
            },
            containerColor = NoteColors.SurfaceCard
        )
    }
}
