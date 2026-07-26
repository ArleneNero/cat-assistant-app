package com.example.ui.chat

import com.example.ui.finance.wallet.WalletManagerScreen
import com.example.ui.chat.components.CompactIcon
import com.example.ui.chat.components.aiGlow
import com.example.ui.chat.components.gradientGlow
import com.example.ui.chat.components.drawAnimatedBorder
import com.example.ui.chat.components.GlowingBorderBox
import com.example.ui.chat.components.BloomContainer
import com.example.ui.chat.components.gradientColors
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.IconToggleButton
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import androidx.compose.foundation.Canvas
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.toArgb

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    isDark: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ProfessionalBackground = MaterialTheme.colorScheme.background
    val ProfessionalSurface = MaterialTheme.colorScheme.surface
    val ProfessionalBorder = MaterialTheme.colorScheme.outline

    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // Popup and full-screen states (no bottom sheets)
    var showAddRoomDialog by remember { mutableStateOf(false) }
    var activeViewBySidebar by remember { mutableStateOf<String?>(null) }
    var showTransactionSettingsPopup by remember { mutableStateOf(false) }
    var showApiKey by remember { mutableStateOf(false) }
    var showWalletPopup by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var showRoomDropdown by remember { mutableStateOf(false) }
    var showTransactionTypeDropdown by remember { mutableStateOf(false) }
    var showMediaUploadDropdown by remember { mutableStateOf(false) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importAttachment(uri)
    }
    var showDatePickerPopup by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showQtyPicker by remember { mutableStateOf(false) }
    var showDescriptionPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showNotesPicker by remember { mutableStateOf(false) }
    var showClearChatConfirmation by remember { mutableStateOf(false) }
    var showDeleteRoomConfirmation by remember { mutableStateOf<RoomEntity?>(null) }
    var showRenameRoomDialog by remember { mutableStateOf<RoomEntity?>(null) }
    
    var showRagInspector by remember { mutableStateOf(false) }
    val ragDebugState by viewModel.ragDebugState.collectAsState()
    val pendingDbOperation by viewModel.pendingDbOperation.collectAsState()
    
    var showTodoProjectsDropdown by remember { mutableStateOf(false) }
    var showEventCalendarsDropdown by remember { mutableStateOf(false) }
    var showNoteFoldersDropdown by remember { mutableStateOf(false) }
    
    val globalNotifications by viewModel.globalNotifications.collectAsState()
    val globalNotificationsCount = globalNotifications.size
    var showNotificationsDialog by remember { mutableStateOf(false) }

    // Predictive/system back follows the visible hierarchy: close the drawer,
    // then leave the current full-screen destination, and only exit at root.
    BackHandler(enabled = drawerState.isOpen || activeViewBySidebar != null) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            activeViewBySidebar != null -> activeViewBySidebar = null
        }
    }

    when (val state = uiState) {
        is ChatUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ProfessionalBackground),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is ChatUiState.Success -> {
            val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsState()
            if (!hasCompletedOnboarding) {
                OnboardingScreen(viewModel = viewModel, onComplete = {
                    scope.launch {
                        viewModel.updateActiveAssistantRole("Keuangan")
                    }
                })
                return
            }
            val catKeuangan by viewModel.roleKeuanganCat.collectAsState()
            val catTodo by viewModel.roleTodoCat.collectAsState()
            val catEvent by viewModel.roleEventCat.collectAsState()
            val catCatatan by viewModel.roleCatatanCat.collectAsState()
            val activeRole by viewModel.activeAssistantRole.collectAsState()
            val activeRoleSpec by viewModel.activeRoleSpec.collectAsState()

            val activeQuiz by viewModel.activeQuiz.collectAsState()

            CompositionLocalProvider(
                LocalQuizController provides QuizController(
                    activeQuiz = activeQuiz,
                    onFinished = { answers -> viewModel.onQuizFinished(answers) },
                    onDismiss = { viewModel.dismissQuiz() }
                )
            ) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = ProfessionalSurface,
                        modifier = Modifier.width(300.dp)
                    ) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pets,
                                contentDescription = "Logo",
                                tint = ProfessionalOrange,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Cat Assistant",
                                color = ProfessionalPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // "Cat Assistant" Section in Sidebar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "CAT ASSISTANTS",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { activeViewBySidebar = "config_assistants" },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Konfigurasi asisten baru",
                                    tint = ProfessionalOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Horizontal list of 4 active assistants
                        val assistants = listOf(
                            "Keuangan" to catKeuangan,
                            "To-do" to catTodo,
                            "Event" to catEvent,
                            "Catatan" to catCatatan
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            assistants.forEach { (role, catName) ->
                                val isSelected = activeRole == role
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.updateActiveAssistantRole(role)
                                        }
                                        .padding(2.dp)
                                ) {
                                    BloomContainer(isActive = isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) Color(0xFFFFFFFF) else Color(0xFF2C2C2C),
                                                    shape = CircleShape
                                                )
                                                .padding(if (isSelected) 2.dp else 0.dp)
                                        ) {
                                            CatAvatar(
                                                catName = catName,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = catName,
                                        color = if (isSelected) Color(0xFFFFFFFF) else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = role,
                                        color = if (isSelected) Color(0xFFCBD5E1) else Color.Gray,
                                        fontSize = 9.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "ROOMS",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )

                        // Room List
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            items(state.rooms, key = { it.id }) { room ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            viewModel.onRoomSelected(room)
                                            scope.launch { drawerState.close() }
                                        }
                                        .background(if (room.id == state.activeRoom.id) ProfessionalBorder else Color.Transparent)
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (room.isPinned) Icons.Default.PushPin else Icons.Default.ChatBubbleOutline,
                                        contentDescription = "Room",
                                        tint = if (room.isPinned) ProfessionalOrange else Color.LightGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = room.name,
                                        color = ProfessionalPrimary,
                                        fontSize = 15.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { showRenameRoomDialog = room },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Ubah nama room",
                                            tint = ProfessionalTextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.onPinRoom(room) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (room.isPinned) Icons.Default.PushPin else Icons.Default.PushPin,
                                            contentDescription = if (room.isPinned) "Lepas sematan" else "Sematkan",
                                            tint = if (room.isPinned) ProfessionalOrange else Color.DarkGray,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    if (state.rooms.size > 1) {
                                        IconButton(
                                            onClick = { showDeleteRoomConfirmation = room },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Hapus",
                                                tint = ProfessionalTextSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showAddRoomDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Tambah Room",
                                        tint = ProfessionalOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Room Baru",
                                        color = ProfessionalOrange,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = ProfessionalBorder)

                        // Sidebar shortcuts
                        Text(
                            text = "UTILITIES",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )

                        activeRoleSpec.sidebarItems.forEach { item ->
                            @Suppress("DEPRECATION")
                            val icon = when (item.route) {
                                "dashboard_finance" -> androidx.compose.material.icons.Icons.Default.BarChart
                                "wallet_finance" -> androidx.compose.material.icons.Icons.Default.AccountBalanceWallet
                                "goals_finance" -> androidx.compose.material.icons.Icons.Default.Flag
                                "recurring_finance" -> androidx.compose.material.icons.Icons.Default.Autorenew
                                "debt_finance" -> androidx.compose.material.icons.Icons.AutoMirrored.Filled.ReceiptLong
                                "today_todo" -> androidx.compose.material.icons.Icons.Default.CheckCircle
                                "upcoming_todo" -> androidx.compose.material.icons.Icons.Default.CalendarToday
                                "inbox_todo" -> androidx.compose.material.icons.Icons.Default.Inbox
                                "agenda_event" -> androidx.compose.material.icons.Icons.Default.EventNote
                                "calendar_event" -> androidx.compose.material.icons.Icons.Default.CalendarMonth
                                "all_notes" -> androidx.compose.material.icons.Icons.Default.FolderOpen
                                "pinned_notes" -> androidx.compose.material.icons.Icons.Default.PushPin
                                else -> null
                            }
                            val hasImplementation = when (item.route) {
                                "dashboard_finance", "wallet_finance", "goals_finance", "recurring_finance", "debt_finance",
                                "today_todo", "upcoming_todo", "inbox_todo",
                                "agenda_event", "calendar_event",
                                "all_notes", "pinned_notes" -> true
                                else -> false
                            }

                            if (hasImplementation && icon != null) {
                                SidebarShortcutItem(
                                    icon = icon,
                                    label = item.label,
                                    onClick = {
                                        activeViewBySidebar = when (item.route) {
                                            "wallet_finance" -> "wallet"
                                            "goals_finance" -> "goal"
                                            "recurring_finance" -> "recurring"
                                            "debt_finance" -> "debt"
                                            "agenda_event" -> "event_agenda"
                                            "calendar_event" -> "event_calendar"
                                            else -> "dashboard"
                                        }
                                        viewModel.setActiveSidebarRoute(item.route)
                                        scope.launch { drawerState.close() }
                                    }
                                )
                            }
                        }

                        SidebarShortcutItem(
                            icon = androidx.compose.material.icons.Icons.Default.Settings,
                            label = "Pengaturan",
                            onClick = {
                                activeViewBySidebar = "settings"
                                scope.launch { drawerState.close() }
                            }
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            ) {
                Scaffold(
                    modifier = modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets(0.dp)
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ProfessionalBackground)
                            .padding(innerPadding)
                    ) {
                        if (activeViewBySidebar != null) {
                            val successState = state
                            when (activeViewBySidebar) {
                                "dashboard" -> DashboardScreen(successState, viewModel) { activeViewBySidebar = null }
                                "wallet" -> WalletManagerScreen(successState, viewModel) { activeViewBySidebar = null }
                                "goal" -> SavingsGoalScreen(successState, viewModel) { activeViewBySidebar = null }
                                "recurring" -> RecurringScreen(successState, viewModel) { activeViewBySidebar = null }
                                "debt" -> DebtScreen(successState, viewModel) { activeViewBySidebar = null }
                                "event_agenda" -> EventDashboardScreenNew(viewModel, { activeViewBySidebar = null }, EventWorkspaceMode.AGENDA)
                                "event_calendar" -> EventDashboardScreenNew(viewModel, { activeViewBySidebar = null }, EventWorkspaceMode.CALENDAR)
                                "settings" -> SettingsScreen(successState, viewModel) { activeViewBySidebar = null }
                                "config_assistants" -> CatAssistantSpecialistScreen(viewModel) { activeViewBySidebar = null }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                            // --- GEMINI-STYLE COMPACT TOP BAR ---
                            CatAssistantTopBar(
                                roomName = state.activeRoom.name,
                                typeLabel = state.transactionType,
                                catName = viewModel.getCatForRole(viewModel.getActiveAssistantRole()),
                                activeRole = activeRole,
                                currentMode = state.interactionMode,
                                onModeChanged = { viewModel.setInteractionMode(it) },
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onOpenTypeDropdown = { 
                                    if (activeRole == "Keuangan") {
                                        showTransactionTypeDropdown = true 
                                    }
                                },
                                onOpenProfile = { showClearChatConfirmation = true },
                                globalNotificationsCount = globalNotificationsCount,
                                onOpenNotifications = { showNotificationsDialog = true },
                                showTransactionTypeDropdown = showTransactionTypeDropdown,
                                onDismissTypeDropdown = { showTransactionTypeDropdown = false },
                                onTypeSelected = {
                                    viewModel.onTransactionTypeChanged(it)
                                    showTransactionTypeDropdown = false
                                },
                                onOpenRagInspector = {
                                    showRagInspector = true
                                }
                            )

                            // Chat Message List
                            val activeCatName = viewModel.getCatForRole(activeRole)
                            val qController = LocalQuizController.current
                            val activeQuiz = qController?.activeQuiz

                            val listState = rememberLazyListState()
                            val showJumpToLatest by remember {
                                derivedStateOf {
                                    val layoutInfo = listState.layoutInfo
                                    val totalItemsCount = layoutInfo.totalItemsCount
                                    if (totalItemsCount == 0) {
                                        false
                                    } else {
                                        val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()
                                        lastVisibleItem != null && lastVisibleItem.index < totalItemsCount - 1
                                    }
                                }
                            }

                            // Auto-scroll on new message or when AI starts thinking
                            LaunchedEffect(state.messages.size, state.isThinking) {
                                val targetIndex = state.messages.size + (if (state.isThinking) 1 else 0)
                                if (targetIndex > 0) {
                                    listState.scrollToItem(targetIndex - 1)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    reverseLayout = false
                                ) {
                                    items(
                                        items = state.messages,
                                        key = { it.id }
                                    ) { message ->
                                        val messageCatName = if (message.authorRoleId != null) {
                                            viewModel.getCatForRole(message.authorRoleId)
                                        } else {
                                            activeCatName
                                        }
                                        ChatMessageItem(
                                            message = message,
                                            catName = messageCatName,
                                            onEdit = { id, text -> viewModel.onStartEditMessage(id, text) },
                                            onDelete = { id -> viewModel.onDeleteMessage(id) },
                                            onQuizTap = { slot, option -> viewModel.onQuizTap(slot, option) }
                                        )
                                    }
                                    
                                    // Thinking animation representation
                                    if (state.isThinking) {
                                        item {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CatAvatar(
                                                    catName = activeCatName,
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(ProfessionalBubbleCat)
                                                        .padding(12.dp)
                                                ) {
                                                    Text(
                                                        text = "Meow... Sedang berpikir keras...",
                                                        color = Color.LightGray,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Jump to Latest Floating Button
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showJumpToLatest,
                                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 12.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val targetIndex = state.messages.size + (if (state.isThinking) 1 else 0)
                                                if (targetIndex > 0) {
                                                    listState.animateScrollToItem(targetIndex - 1)
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        shape = RoundedCornerShape(20.dp),
                                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = "Jump to Latest",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Jump to Latest",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (activeQuiz != null) {
                                InlineQuizBubble(
                                    catName = activeCatName
                                )
                            }



                            // Redesigned seamless full-width composer with optional glowing animated gradient border ("Gemini glow")
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .imePadding()
                                    .navigationBarsPadding()
                                    .background(ProfessionalBackground)
                                    .padding(start = 10.dp, end = 10.dp, bottom = 6.dp), // Sits lower (6.dp gap)
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                val placeholder = when (state.interactionMode) {
                                    InteractionMode.INPUT -> "Ketik data untuk disimpan..."
                                    InteractionMode.ASK -> "Tanyakan data kamu..."
                                }
                                // GeminiComposer Card on top
                                GeminiComposer(
                                    text = state.inputField,
                                    onValueChange = { viewModel.onComposerTextChanged(it) },
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                    placeholderText = placeholder,
                                    catsWithRoles = listOf(
                                        viewModel.getCatForRole("Keuangan") to "Keuangan",
                                        viewModel.getCatForRole("To-do") to "To-do",
                                        viewModel.getCatForRole("Event") to "Event",
                                        viewModel.getCatForRole("Catatan") to "Catatan"
                                    ),
                                    leftActionGroup = {
                                        Box {
                                            CompactIcon(Icons.Default.Add) { showMediaUploadDropdown = true }        // "+"
                                            DropdownMenu(
                                                expanded = showMediaUploadDropdown,
                                                onDismissRequest = { showMediaUploadDropdown = false },
                                                offset = DpOffset(0.dp, (-8).dp),
                                                modifier = Modifier.background(Color(0xFF202020)),
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Tambahkan foto & file", color = Color(0xFFF2F2F2)) },
                                                    leadingIcon = { Icon(Icons.Default.AttachFile, null, tint = Color(0xFFCFCFCF)) },
                                                    onClick = {
                                                        showMediaUploadDropdown = false
                                                        attachmentPicker.launch("*/*")
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("@Sebut cat assistant", color = Color(0xFFF2F2F2)) },
                                                    leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = Color(0xFFCFCFCF)) },
                                                    onClick = {
                                                        showMediaUploadDropdown = false
                                                        val mentionText = when {
                                                            state.inputField.isBlank() -> "@"
                                                            state.inputField.endsWith(" ") -> "${state.inputField}@"
                                                            else -> "${state.inputField} @"
                                                        }
                                                        viewModel.onComposerTextChanged(mentionText)
                                                    }
                                                )
                                            }
                                        }
                                        
                                        Box {
                                            CompactIcon(Icons.Default.Tune) { showTransactionSettingsPopup = true }
                                            DropdownMenu(
                                                expanded = showTransactionSettingsPopup,
                                                onDismissRequest = { 
                                                    showTransactionSettingsPopup = false
                                                    viewModel.resetConnectionTest()
                                                },
                                                offset = DpOffset(0.dp, (-8).dp),
                                                modifier = Modifier
                                                    .width(320.dp)
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                                    .padding(16.dp)
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                                ) {
                                                    Text(
                                                        text = "Setelan Tune 🐾",
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 18.sp
                                                    )

                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(1.dp)
                                                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                                    )

                                                    // 1. TANGGAL
                                                    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("id-ID"))
                                                    val formattedDate = sdf.format(Date(state.selectedDate))
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "Tanggal Transaksi",
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.SemiBold,
                                                                fontSize = 14.sp
                                                            )
                                                            Text(
                                                                text = formattedDate,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontSize = 12.sp
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                showDatePickerDialog = true
                                                                showTransactionSettingsPopup = false
                                                            }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.CalendarMonth,
                                                                contentDescription = "Pilih Tanggal",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }

                                                    // 2. TOGGLE ASISTEN AI + API SETTINGS
                                                    AiSettingsForm(viewModel = viewModel)

                                                    // 3. TOGGLE TEMA (TERANG/GELAP)
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "Tema Aplikasi",
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.SemiBold,
                                                                fontSize = 14.sp
                                                            )
                                                            Text(
                                                                text = if (isDark) "Mode Gelap" else "Mode Terang",
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontSize = 12.sp
                                                            )
                                                        }
                                                        IconToggleButton(
                                                            checked = isDark,
                                                            onCheckedChange = onToggleTheme
                                                        ) {
                                                            AnimatedContent(targetState = isDark, label = "themeIcon") { dark ->
                                                                Icon(
                                                                    imageVector = if (dark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                                                    contentDescription = if (dark) "Mode Gelap" else "Mode Terang",
                                                                    tint = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(4.dp))

                                                    // TUTUP BUTTON
                                                    Button(
                                                        onClick = { showTransactionSettingsPopup = false },
                                                        modifier = Modifier.align(Alignment.End)
                                                    ) {
                                                        Text("Tutup", color = MaterialTheme.colorScheme.onPrimary)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    rightActionGroup = {
                                        activeRoleSpec.composerActions.forEach { action ->
                                            when (action.name) {
                                                "Wallet" -> {
                                                    Box { // Wallet chip + its dropdown anchored here
                                                        val walletName = state.selectedWallet?.name ?: "Wallet"
                                                        GhostComposerChip(
                                                            leadingIcon = Icons.Default.AccountBalanceWallet,
                                                            label = walletName,
                                                            tooltipText = "Ubah Dompet",
                                                            onClick = { showWalletPopup = true }
                                                        )
                                                        WalletDropdown(
                                                            expanded = showWalletPopup,
                                                            wallets = state.wallets,
                                                            onSelect = { viewModel.onWalletSelected(it) },
                                                            onDismiss = { showWalletPopup = false }
                                                        )
                                                    }
                                                }
                                                "List/Proyek" -> {
                                                    val todoProjects by viewModel.todoProjects.collectAsState()
                                                    Box {
                                                        val labelText = state.selectedProject?.let { "Proyek: ${it.name}" } ?: "List/Proyek"
                                                        GhostComposerChip(
                                                            leadingIcon = Icons.Default.CheckCircle,
                                                            label = labelText,
                                                            tooltipText = "Pilih List/Proyek",
                                                            onClick = { showTodoProjectsDropdown = true }
                                                        )
                                                        DropdownMenu(
                                                            expanded = showTodoProjectsDropdown,
                                                            onDismissRequest = { showTodoProjectsDropdown = false },
                                                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                                        ) {
                                                            DropdownMenuItem(
                                                                text = { Text("Semua Proyek", color = MaterialTheme.colorScheme.onSurface) },
                                                                onClick = {
                                                                    viewModel.onProjectSelected(null)
                                                                    showTodoProjectsDropdown = false
                                                                }
                                                            )
                                                            if (todoProjects.isNotEmpty()) {
                                                                todoProjects.forEach { proj ->
                                                                    DropdownMenuItem(
                                                                        text = { Text(proj.name, color = MaterialTheme.colorScheme.onSurface) },
                                                                        onClick = {
                                                                            viewModel.onProjectSelected(proj)
                                                                            showTodoProjectsDropdown = false
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                "Kalender" -> {
                                                    val todoCalendars by viewModel.todoCalendars.collectAsState()
                                                    Box {
                                                        val labelText = state.selectedCalendar?.let { "Kalender: ${it.name}" } ?: "Kalender"
                                                        GhostComposerChip(
                                                            leadingIcon = Icons.Default.CalendarMonth,
                                                            label = labelText,
                                                            tooltipText = "Pilih Kalender",
                                                            onClick = { showEventCalendarsDropdown = true }
                                                        )
                                                        DropdownMenu(
                                                            expanded = showEventCalendarsDropdown,
                                                            onDismissRequest = { showEventCalendarsDropdown = false },
                                                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                                        ) {
                                                            DropdownMenuItem(
                                                                text = { Text("Semua Kalender", color = MaterialTheme.colorScheme.onSurface) },
                                                                onClick = {
                                                                    viewModel.onCalendarSelected(null)
                                                                    showEventCalendarsDropdown = false
                                                                }
                                                            )
                                                            if (todoCalendars.isNotEmpty()) {
                                                                todoCalendars.forEach { cal ->
                                                                    DropdownMenuItem(
                                                                        text = { Text(cal.name, color = MaterialTheme.colorScheme.onSurface) },
                                                                        onClick = {
                                                                            viewModel.onCalendarSelected(cal)
                                                                            showEventCalendarsDropdown = false
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                "Folder" -> {
                                                    val noteFolders by viewModel.noteFolders.collectAsState()
                                                    Box {
                                                        val labelText = state.selectedFolder?.let { "Folder: ${it.name}" } ?: "Folder"
                                                        GhostComposerChip(
                                                            leadingIcon = Icons.Default.FolderOpen,
                                                            label = labelText,
                                                            tooltipText = "Pilih Folder",
                                                            onClick = { showNoteFoldersDropdown = true }
                                                        )
                                                        DropdownMenu(
                                                            expanded = showNoteFoldersDropdown,
                                                            onDismissRequest = { showNoteFoldersDropdown = false },
                                                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                                        ) {
                                                            DropdownMenuItem(
                                                                text = { Text("Semua Folder", color = MaterialTheme.colorScheme.onSurface) },
                                                                onClick = {
                                                                    viewModel.onFolderSelected(null)
                                                                    showNoteFoldersDropdown = false
                                                                }
                                                            )
                                                            if (noteFolders.isNotEmpty()) {
                                                                noteFolders.forEach { folder ->
                                                                    DropdownMenuItem(
                                                                        text = { Text(folder.name, color = MaterialTheme.colorScheme.onSurface) },
                                                                        onClick = {
                                                                            viewModel.onFolderSelected(folder)
                                                                            showNoteFoldersDropdown = false
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        
                                        // Plain Send Button only (compact, solid color, white send arrow)
                                        val isInputBlank = state.inputField.isBlank()
                                        val bg = if (!isInputBlank) Color.White else Color(0xFF5F6368)
                                        val fg = if (!isInputBlank) Color(0xFF1E1F20) else Color(0xFF202124)
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(bg)
                                                .clickable(enabled = !isInputBlank) { viewModel.onSendMessage() }
                                                .testTag("send_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Kirim",
                                                tint = fg,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

    // --- DIALOGS & SHEET IMPLEMENTATIONS ---

    // 1. Add Room Dialog (Google Tasks style quick-add BottomSheet)
    if (showAddRoomDialog) {
        var roomName by remember { mutableStateOf("") }
        var showOpsiLainnya by remember { mutableStateOf(false) }
        var budgetSetting by remember { mutableStateOf("") }
        val focusRequester = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        ModalBottomSheet(
            onDismissRequest = { showAddRoomDialog = false },
            containerColor = Color(0xFF1C1C1E),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF2C2C2E)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Room baru",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = roomName,
                    onValueChange = { if (it.length <= 40) roomName = it },
                    placeholder = { Text("Nama Room, contoh: Liburan", color = Color.Gray) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ProfessionalOrange,
                        unfocusedBorderColor = Color(0xFF2C2C2E),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (roomName.trim().isNotEmpty()) {
                                viewModel.onCreateRoom(roomName.trim())
                                showAddRoomDialog = false
                            }
                        }
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Opsi lainnya row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showOpsiLainnya = !showOpsiLainnya }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (showOpsiLainnya) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Opsi lainnya", color = Color.Gray, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                if (showOpsiLainnya) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = budgetSetting,
                        onValueChange = { budgetSetting = it },
                        placeholder = { Text("Atur Anggaran (Opsional)", color = Color.Gray) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ProfessionalOrange,
                            unfocusedBorderColor = Color(0xFF2C2C2E),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (roomName.trim().isNotEmpty()) {
                            viewModel.onCreateRoom(roomName.trim())
                            showAddRoomDialog = false
                        }
                    },
                    enabled = roomName.trim().isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfessionalOrange,
                        contentColor = Color.Black,
                        disabledContainerColor = Color(0xFF2C2C2E),
                        disabledContentColor = Color.Gray
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Buat room", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    val renameRoomSnapshot = showRenameRoomDialog
    if (renameRoomSnapshot != null) {
        val roomToRename = renameRoomSnapshot
        var renamedRoom by remember(roomToRename.id) { mutableStateOf(roomToRename.name) }
        AlertDialog(
            onDismissRequest = { showRenameRoomDialog = null },
            containerColor = Color(0xFF1C1C1E),
            icon = {
                Icon(Icons.Default.Edit, contentDescription = null, tint = ProfessionalOrange)
            },
            title = {
                Text("Ubah nama room", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = renamedRoom,
                    onValueChange = { if (it.length <= 40) renamedRoom = it },
                    label = { Text("Nama room") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ProfessionalOrange,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (renamedRoom.trim().isNotEmpty()) {
                            viewModel.onRenameRoom(roomToRename, renamedRoom)
                            showRenameRoomDialog = null
                        }
                    })
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.onRenameRoom(roomToRename, renamedRoom)
                        showRenameRoomDialog = null
                    },
                    enabled = renamedRoom.trim().isNotEmpty() && renamedRoom.trim() != roomToRename.name,
                    colors = ButtonDefaults.buttonColors(containerColor = ProfessionalOrange)
                ) {
                    Text("Simpan", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameRoomDialog = null }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }

    // Destructive Confirmation Dialog Composable Helper
    @Composable
    fun DestructiveConfirmationDialog(
        title: String,
        message: String,
        confirmLabel: String,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Color(0xFF1E1E1E),
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.kucing_tanya),
                        contentDescription = "Kucing Tanya",
                        modifier = Modifier.size(100.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Text(
                    text = message,
                    color = Color.LightGray,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfirm()
                        onDismiss()
                    }
                ) {
                    Text(confirmLabel, color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = Color.White)
                }
            }
        )
    }

    // 2. Destructive Confirmation for Clearing Chat
    if (showClearChatConfirmation) {
        val state = uiState as? ChatUiState.Success
        if (state != null) {
            DestructiveConfirmationDialog(
                title = "Hapus Riwayat Chat?",
                message = "Meow? Kamu yakin mau menghapus semua catatan transaksi di room ini? Tindakan ini tidak bisa dibatalkan!",
                confirmLabel = "Ya, Hapus",
                onConfirm = { viewModel.onClearChat(state.activeRoom.id) },
                onDismiss = { showClearChatConfirmation = false }
            )
        }
    }

    // 2c. RAG Inspector Dialog
    RagInspector(
        show = showRagInspector,
        ragDebugState = ragDebugState,
        onDismiss = { showRagInspector = false }
    )

    // 2d. Pending Database Operation Confirmation Dialog
    val pendingOperationSnapshot = pendingDbOperation
    if (pendingOperationSnapshot != null) {
        val op = pendingOperationSnapshot
        AlertDialog(
            onDismissRequest = { viewModel.cancelPendingDbOperation() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Konfirmasi Tindakan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = op.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            text = {
                Text(
                    text = "${op.detailText}\n\nApakah kamu setuju untuk menyimpan data ini meow? 🐾",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmPendingDbOperation()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Setuju", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.cancelPendingDbOperation() }
                ) {
                    Text("Batal", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF1C1C1E)
        )
    }

    // 2b. Global Notification Dialog
    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            tonalElevation = 6.dp,
            containerColor = Color(0xFF1C1C1E),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFF8C00),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pusat Notifikasi meow!",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { showNotificationsDialog = false },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = Color(0xFF8E8E93),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pengingat otomatis lintas asisten agar meow-mu tetap terjadwal dan aman!",
                        color = Color(0xFF8E8E93),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    if (globalNotifications.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = Color(0xFF8E8E93),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Semua beres! Tidak ada notifikasi baru.",
                                    color = Color(0xFF8E8E93),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 350.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(globalNotifications, key = { it.id }) { notif ->
                                val roleColor = when (notif.role) {
                                    "Keuangan" -> Color(0xFFFF8C00) // orange
                                    "To-do" -> Color(0xFF30D158) // green
                                    "Event" -> Color(0xFF0A84FF) // blue
                                    "Catatan" -> Color(0xFFBF5AF2) // purple
                                    else -> Color.White
                                }
                                val roleIcon = when (notif.role) {
                                    "Keuangan" -> Icons.Default.AccountBalanceWallet
                                    "To-do" -> Icons.Default.TaskAlt
                                    "Event" -> Icons.Default.Event
                                    "Catatan" -> Icons.Default.StickyNote2
                                    else -> Icons.Default.Notifications
                                }
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        if (value != SwipeToDismissBoxValue.Settled) {
                                            viewModel.dismissGlobalNotification(notif.id)
                                            true
                                        } else false
                                    }
                                )

                                SwipeToDismissBox(
                                    state = dismissState,
                                    backgroundContent = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xFF214A2B), RoundedCornerShape(12.dp))
                                                .padding(horizontal = 18.dp),
                                            contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.DoneAll, contentDescription = null, tint = Color.White)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Sudah dilihat", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                ) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2C2E)),
                                        border = BorderStroke(1.dp, Color(0xFF3A3A3C))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(roleIcon, contentDescription = notif.role, tint = roleColor, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(7.dp))
                                                    Text(
                                                        text = notif.role.uppercase(),
                                                        color = roleColor,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = "Baru",
                                                    color = Color(0xFFFF8C00),
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .background(Color(0xFF2C1E12), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = notif.title,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = notif.message,
                                                color = Color(0xFFE5E5EA),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showNotificationsDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8C00)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mengerti meow!", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // 3. Destructive Confirmation for Deleting Room
    val deleteRoomSnapshot = showDeleteRoomConfirmation
    if (deleteRoomSnapshot != null) {
        val roomToDelete = deleteRoomSnapshot
        DestructiveConfirmationDialog(
            title = "Hapus Room ${roomToDelete.name}?",
            message = "Meow? Kamu yakin ingin menghapus room ini beserta percakapan dan data yang tersimpan di dalamnya?",
            confirmLabel = "Hapus Room",
            onConfirm = { viewModel.onDeleteRoom(roomToDelete.id) },
            onDismiss = { showDeleteRoomConfirmation = null }
        )
    }

    val successState = uiState as? ChatUiState.Success
    if (successState != null) {
        if (showDatePickerDialog) {
            CatAssistantDatePickerDialog(
                initialDateMillis = successState.selectedDate,
                onAccept = { selectedMillis ->
                    if (selectedMillis != null) {
                        viewModel.onDateSelected(selectedMillis)
                    }
                    showDatePickerDialog = false
                },
                onDismiss = { showDatePickerDialog = false }
            )
        }

        // 1. Kategori Picker Dialog
        if (showCategoryPicker) {
            Dialog(onDismissRequest = { showCategoryPicker = false }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202020)),
                    border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(300.dp).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Pilih Kategori",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        
                        Column(
                            modifier = Modifier
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            successState.categories.forEach { cat ->
                                val isSelected = successState.selectedCategory?.id == cat.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) ProfessionalPrimary else Color(0xFF2B2B2B))
                                        .clickable {
                                            viewModel.onCategorySelected(cat)
                                            showCategoryPicker = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cat.name,
                                        color = if (isSelected) ProfessionalOnPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                        
                        Button(
                            onClick = { showCategoryPicker = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tutup", color = ProfessionalOnPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Qty Picker Dialog
        if (showQtyPicker) {
            Dialog(onDismissRequest = { showQtyPicker = false }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202020)),
                    border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(300.dp).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Pilih Kuantitas (Qty)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("-", "1", "2", "3", "5").forEach { q ->
                                val isSelected = successState.quantity == q
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) ProfessionalPrimary else Color(0xFF2B2B2B))
                                        .clickable {
                                            viewModel.onQtyChanged(q)
                                            showQtyPicker = false
                                        }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = q,
                                        color = if (isSelected) ProfessionalOnPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        
                        Button(
                            onClick = { showQtyPicker = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tutup", color = ProfessionalOnPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. Deskripsi Picker Dialog
        if (showDescriptionPicker) {
            Dialog(onDismissRequest = { showDescriptionPicker = false }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202020)),
                    border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(300.dp).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Deskripsi",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        
                        BasicTextField(
                            value = successState.notes,
                            onValueChange = { viewModel.onNotesChanged(it) },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF2B2B2B), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            decorationBox = { innerTextField ->
                                if (successState.notes.isEmpty()) {
                                    Text("Tulis deskripsi...", color = Color.Gray, fontSize = 14.sp)
                                }
                                innerTextField()
                            }
                        )
                        
                        Button(
                            onClick = { showDescriptionPicker = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Selesai", color = ProfessionalOnPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 4. Tag Picker Dialog
        if (showTagPicker) {
            Dialog(onDismissRequest = { showTagPicker = false }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202020)),
                    border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(300.dp).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Ubah Tag",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        
                        BasicTextField(
                            value = successState.tags,
                            onValueChange = { viewModel.onTagsChanged(it) },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF2B2B2B), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            decorationBox = { innerTextField ->
                                if (successState.tags.isEmpty()) {
                                    Text("Contoh: jajan, kopi...", color = Color.Gray, fontSize = 14.sp)
                                }
                                innerTextField()
                            }
                        )
                        
                        Button(
                            onClick = { showTagPicker = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Selesai", color = ProfessionalOnPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 5. Catatan Picker Dialog
        if (showNotesPicker) {
            Dialog(onDismissRequest = { showNotesPicker = false }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202020)),
                    border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(300.dp).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Ubah Catatan",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        
                        BasicTextField(
                            value = successState.notes,
                            onValueChange = { viewModel.onNotesChanged(it) },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF2B2B2B), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            decorationBox = { innerTextField ->
                                if (successState.notes.isEmpty()) {
                                    Text("Tulis catatan...", color = Color.Gray, fontSize = 14.sp)
                                }
                                innerTextField()
                            }
                        )
                        
                        Button(
                            onClick = { showNotesPicker = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Selesai", color = ProfessionalOnPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun CatAssistantTopBar(
    roomName: String,
    typeLabel: String,
    catName: String,
    activeRole: String,
    currentMode: InteractionMode,
    onModeChanged: (InteractionMode) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenTypeDropdown: () -> Unit,
    onOpenProfile: () -> Unit,
    globalNotificationsCount: Int,
    onOpenNotifications: () -> Unit,
    showTransactionTypeDropdown: Boolean,
    onDismissTypeDropdown: () -> Unit,
    onTypeSelected: (String) -> Unit,
    onOpenRagInspector: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .background(Color(0xFF000000))
            .padding(horizontal = 8.dp),
    ) {
        // LEFT: Menu/Drawer
        IconButton(
            onClick = onOpenDrawer,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(44.dp)
                .testTag("menu_button"),
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Menu",
                tint = Color(0xFFE3E3E3),
                modifier = Modifier.size(26.dp),
            )
        }

        // CENTER: Room name (top) + Dropdown (bottom)
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = roomName,
                color = Color(0xFFF2F2F2),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (activeRole == "Keuangan") {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenTypeDropdown() }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = typeLabel,
                            color = Color(0xFF9AA0A6),
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Ganti tipe",
                            tint = Color(0xFF9AA0A6),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showTransactionTypeDropdown,
                        onDismissRequest = onDismissTypeDropdown,
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Pengeluaran", color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold) },
                            onClick = {
                                onTypeSelected("Pengeluaran")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Pemasukan", color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold) },
                            onClick = {
                                onTypeSelected("Pemasukan")
                            }
                        )
                    }
                }
            } else {
                Text(
                    text = activeRole,
                    color = Color(0xFF9AA0A6),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // RIGHT: Notification Bell + Round Cat Avatar
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeRole == "Catatan" && onOpenRagInspector != null) {
                IconButton(
                    onClick = onOpenRagInspector,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("rag_inspector_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "RAG Inspector",
                        tint = Color(0xFFE3E3E3),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            Box {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("notification_bell_button")
                ) {
                    Icon(
                        imageVector = if (globalNotificationsCount > 0) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                        contentDescription = "Notifikasi",
                        tint = if (globalNotificationsCount > 0) Color(0xFFFF8C00) else Color(0xFFE3E3E3),
                        modifier = Modifier.size(24.dp)
                    )
                }
                if (globalNotificationsCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-2).dp, y = 2.dp)
                            .size(16.dp)
                            .background(Color(0xFFFF453A), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = globalNotificationsCount.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(8.dp))

            var showProfileDropdown by remember { mutableStateOf(false) }

            Box {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color(0xFFE2E8F0), CircleShape)
                        .clickable { showProfileDropdown = true }
                        .testTag("profile_avatar_button"),
                    contentAlignment = Alignment.Center
                ) {
                    CatAvatar(
                        catName = catName,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                DropdownMenu(
                    expanded = showProfileDropdown,
                    onDismissRequest = { showProfileDropdown = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                ) {
                    DropdownMenuItem(
                        text = { Text("Input") },
                        onClick = {
                            onModeChanged(InteractionMode.INPUT)
                            showProfileDropdown = false
                        },
                        trailingIcon = {
                            if (currentMode == InteractionMode.INPUT) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Tanya") },
                        onClick = {
                            onModeChanged(InteractionMode.ASK)
                            showProfileDropdown = false
                        },
                        trailingIcon = {
                            if (currentMode == InteractionMode.ASK) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = { Text("Hapus chat") },
                        onClick = {
                            showProfileDropdown = false
                            onOpenProfile()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun RagInspector(
    show: Boolean,
    ragDebugState: com.example.ui.chat.RagDebugInfo?,
    onDismiss: () -> Unit
) {
    if (!show) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "RAG Inspector",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "RAG Pipeline Inspector",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        },
        text = {
            if (ragDebugState == null) {
                Text(
                    text = "Belum ada data retrieval RAG aktif meow. Silakan kirim pesan ke Joy (Catatan) untuk menguji pipeline RAG!",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2C2E)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Informasi Query & Parameter", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Query: \"${ragDebugState.query}\"", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                Text("Top-K: ${ragDebugState.topK}", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                Text("Threshold: ${ragDebugState.threshold}", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                Text("Model: ${ragDebugState.embeddingModel}", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                Text("State: ${ragDebugState.retrievalState}", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                Text("Waktu Retrieval: ${ragDebugState.retrievalTimeMs} ms", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                if (ragDebugState.error != null) {
                                    Text("Error: ${ragDebugState.error}", color = Color.Red, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Chunks retrieved (${ragDebugState.candidates.size})",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    val candidates = ragDebugState.candidates
                    if (candidates.isEmpty()) {
                        item {
                            Text(
                                text = "Tidak ada chunk yang ditemukan meow.",
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        items(candidates) { candidate ->
                            val isUsed = candidate.status == "Digunakan"
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUsed) Color(0xFF1B3D23) else Color(0xFF3D1B1B)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Source: ${candidate.sourceType} (${candidate.sourceId})",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (isUsed) Color(0xFF4CAF50) else Color(0xFFF44336),
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = candidate.status,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Cosine: ${candidate.cosine?.let { "%.4f".format(it) } ?: "n/a"} | Lexical: ${"%.4f".format(candidate.lexical)} | Hybrid: ${"%.4f".format(candidate.hybrid)}",
                                        color = Color.LightGray,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(candidate.reason, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = candidate.chunkText,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = MaterialTheme.colorScheme.primary)
            }
        },
        containerColor = Color(0xFF1C1C1E),
        titleContentColor = Color.White,
        textContentColor = Color.LightGray
    )
}
