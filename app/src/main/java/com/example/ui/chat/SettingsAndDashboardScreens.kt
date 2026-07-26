package com.example.ui.chat

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val activeRole by viewModel.activeAssistantRole.collectAsState()
    val dashboard = DashboardRegistry.getDashboardForRole(activeRole)
    dashboard.Content(state, viewModel, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val activeRole by viewModel.activeAssistantRole.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var notificationGranted by remember {
        mutableStateOf(
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> notificationGranted = granted }
    val settingsScroll = rememberScrollState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Pengaturan", fontWeight = FontWeight.Bold)
                        Text("Cat Assistant", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(settingsScroll)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("UMUM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            SettingsSectionCard(Icons.Default.NotificationsActive, "Notifikasi") {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Izinkan notifikasi perangkat", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (notificationGranted) "Aktif · pengingat kalender dan tugas dapat dikirim" else "Nonaktif · aktifkan agar reminder tidak terlewat",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = notificationGranted,
                        onCheckedChange = { enabled ->
                            if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }

            SettingsSectionCard(Icons.Default.Pets, "Asisten aktif") {
                Text(activeRole, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    when (activeRole) {
                        "Keuangan" -> "Peringatan saldo, anggaran, dan transaksi."
                        "To-do" -> "Tenggat tugas dan reminder produktivitas."
                        "Event" -> "Kalender, konflik jadwal, serta reminder H-1/12 jam/1 jam."
                        "Catatan" -> "Folder, pencarian, pin, dan arsip catatan."
                        else -> "Pengaturan khusus asisten."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Text("AI & INTEGRASI", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            SettingsSectionCard(Icons.Default.AutoAwesome, "Asisten AI") {
                AiSettingsForm(viewModel = viewModel)
            }
            SyncIntegrationCard(viewModel = viewModel, onTokenFocus = { settingsScroll.animateScrollTo(settingsScroll.maxValue) })
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(9.dp).size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SyncIntegrationCard(viewModel: ChatViewModel, onTokenFocus: suspend () -> Unit = {}) {
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    var googleToken by remember {
        mutableStateOf(viewModel.getGoogleCalendarToken())
    }
    var firebaseEmail by remember { mutableStateOf(viewModel.getFirebaseEmail()) }
    var syncStatus by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val tokenRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    Card(
        colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
        border = BorderStroke(1.dp, ProfessionalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val calEnabled by viewModel.googleCalendarEnabled.collectAsState()
            val calToken by viewModel.googleCalendarToken.collectAsState()
            val isConnected = calEnabled || calToken.isNotBlank()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Integrasi Google & Firebase",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(if (isConnected) Color(0xFF30D158) else Color(0xFFFF453A), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isConnected) "Terhubung" else "Terputus",
                        color = if (isConnected) Color(0xFF30D158) else Color(0xFFFF453A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Google Token
            Text(
                text = "Google Access Token (Google Calendar)",
                color = Color.LightGray,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = googleToken,
                onValueChange = {
                    googleToken = it
                    viewModel.setGoogleCalendarToken(it)
                },
                placeholder = { Text("Masukkan token Google OAuth...", color = Color.Gray) },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(tokenRequester)
                    .onFocusEvent { if (it.isFocused) scope.launch { tokenRequester.bringIntoView(); onTokenFocus() } },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ProfessionalPrimary,
                    unfocusedBorderColor = ProfessionalBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = firebaseEmail,
                onValueChange = {
                    firebaseEmail = it.trim()
                    viewModel.setFirebaseEmail(firebaseEmail)
                },
                label = { Text("Email akun Firebase yang sedang login") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Sync Status
            if (syncStatus.isNotEmpty()) {
                Text(
                    text = syncStatus,
                    color = ProfessionalPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (isLoading) return@Button
                        isLoading = true
                        syncStatus = "Sinkronisasi ke Firebase..."
                        coroutineScope.launch {
                            val success = com.example.data.remote.FirebaseSyncService.syncToFirebase(
                                context,
                                viewModel.db,
                                firebaseEmail
                            )
                            syncStatus = if (success) "Berhasil unggah ke Firebase!" else "Gagal unggah ke Firebase."
                            isLoading = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                    enabled = !isLoading
                ) {
                    Text("Unggah", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        if (isLoading) return@Button
                        isLoading = true
                        syncStatus = "Sinkronisasi dari Firebase..."
                        coroutineScope.launch {
                            val success = com.example.data.remote.FirebaseSyncService.syncFromFirebase(
                                context,
                                viewModel.db,
                                firebaseEmail
                            )
                            syncStatus = if (success) "Berhasil unduh dari Firebase!" else "Gagal unduh dari Firebase."
                            isLoading = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                    enabled = !isLoading
                ) {
                    Text("Unduh", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        if (isLoading) return@Button
                        isLoading = true
                        syncStatus = "Menghapus data dummy..."
                        coroutineScope.launch {
                            com.example.data.remote.FirebaseSyncService.clearLocalInputData(viewModel.db)
                            syncStatus = "Data dummy berhasil dibersihkan!"
                            isLoading = false
                        }
                    },
                    modifier = Modifier.weight(1.2f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A)),
                    enabled = !isLoading
                ) {
                    Text("Bersihkan", fontSize = 11.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun SidebarShortcutItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ProfessionalPrimary.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = ProfessionalPrimary.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
