package com.example.ui.finance.wallet

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.Wallet
import com.example.data.local.TransactionEntity
import com.example.ui.chat.ChatUiState
import com.example.ui.chat.ChatViewModel
import java.text.SimpleDateFormat
import java.util.*

// Destinations for the nested Pockets/Wallet flow
sealed interface WalletDestination {
    object List : WalletDestination
    data class Detail(val walletId: Int) : WalletDestination
    data class Personalize(val isEdit: Boolean, val walletId: Int? = null) : WalletDestination
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletManagerScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    // Local navigation state
    var currentDestination by remember { mutableStateOf<WalletDestination>(WalletDestination.List) }
    
    // Global pocket visibility state
    var hideAllBalances by remember { mutableStateOf(false) }

    // Bottom sheet dialog states
    var showOptionsMenuForWallet by remember { mutableStateOf<Wallet?>(null) }
    var showAddMoneySheetForWallet by remember { mutableStateOf<Wallet?>(null) }
    var showMoveMoneySheetForWallet by remember { mutableStateOf<Wallet?>(null) }
    var showTransferPaySheetForWallet by remember { mutableStateOf<Wallet?>(null) }
    
    // Delete Confirmation State
    var walletToDelete by remember { mutableStateOf<Wallet?>(null) }

    // Nested screen router
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F0F0F))
    ) {
        when (val dest = currentDestination) {
            is WalletDestination.List -> {
                PocketListScreen(
                    state = state,
                    viewModel = viewModel,
                    hideBalances = hideAllBalances,
                    onToggleHideBalances = { hideAllBalances = !hideAllBalances },
                    onWalletClick = { currentDestination = WalletDestination.Detail(it.id) },
                    onCreatePocketClick = { currentDestination = WalletDestination.Personalize(isEdit = false) },
                    onBack = onBack
                )
            }
            is WalletDestination.Detail -> {
                val wallet = state.wallets.firstOrNull { it.id == dest.walletId }
                if (wallet == null) {
                    currentDestination = WalletDestination.List
                } else {
                    PocketDetailScreen(
                        wallet = wallet,
                        state = state,
                        viewModel = viewModel,
                        hideBalances = hideAllBalances,
                        onBack = { currentDestination = WalletDestination.List },
                        onOpenMenu = { showOptionsMenuForWallet = wallet },
                        onAddMoney = { showAddMoneySheetForWallet = wallet },
                        onMoveMoney = { showMoveMoneySheetForWallet = wallet },
                        onTransferPay = { showTransferPaySheetForWallet = wallet }
                    )
                }
            }
            is WalletDestination.Personalize -> {
                val wallet = dest.walletId?.let { id -> state.wallets.firstOrNull { it.id == id } }
                PocketPersonalizeScreen(
                    wallet = wallet,
                    isEdit = dest.isEdit,
                    state = state,
                    viewModel = viewModel,
                    onBack = {
                        currentDestination = if (dest.isEdit && dest.walletId != null) {
                            WalletDestination.Detail(dest.walletId)
                        } else {
                            WalletDestination.List
                        }
                    },
                    onSaved = {
                        currentDestination = WalletDestination.List
                    }
                )
            }
        }

        // Bottom Sheet: Options Menu (Screenshot 06)
        val optionsWalletSnapshot = showOptionsMenuForWallet
        if (optionsWalletSnapshot != null) {
            val wallet = optionsWalletSnapshot
            ModalBottomSheet(
                onDismissRequest = { showOptionsMenuForWallet = null },
                containerColor = Color(0xFF1C1C1E),
                dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .navigationBarsPadding()
                ) {
                    Text(
                        text = "Pocket Options",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                    OptionItem(icon = Icons.Default.Info, label = "About this Pocket", onClick = {
                        showOptionsMenuForWallet = null
                    })
                    OptionItem(icon = Icons.Default.Download, label = "Download transaction history", onClick = {
                        showOptionsMenuForWallet = null
                    }, enabled = false)
                    OptionItem(icon = Icons.Default.SwapCalls, label = "Change Pocket purpose", onClick = {
                        showOptionsMenuForWallet = null
                    })
                    OptionItem(icon = Icons.Default.Edit, label = "Personalize Pocket", onClick = {
                        showOptionsMenuForWallet = null
                        currentDestination = WalletDestination.Personalize(isEdit = true, walletId = wallet.id)
                    })
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color(0xFF2C2C2E))
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OptionItem(
                        icon = Icons.Default.Delete,
                        label = "Close Pocket",
                        textColor = Color(0xFFFF453A),
                        onClick = {
                            showOptionsMenuForWallet = null
                            walletToDelete = wallet
                        }
                    )
                }
            }
        }

        // Add Money Bottom Sheet (Half-screen format with 4 inputs max)
        val addMoneyWalletSnapshot = showAddMoneySheetForWallet
        if (addMoneyWalletSnapshot != null) {
            val destWallet = addMoneyWalletSnapshot
            AddMoneyBottomSheet(
                destWallet = destWallet,
                wallets = state.wallets,
                onDismiss = { showAddMoneySheetForWallet = null },
                onConfirm = { sourceWalletId, amount, notes ->
                    val sourceWallet = state.wallets.firstOrNull { it.id == sourceWalletId }
                    if (sourceWallet != null) {
                        // Transfer from source wallet to destination pocket
                        viewModel.onTransfer(sourceWallet, destWallet, amount.toLong(), notes.ifBlank { "Tambah Uang" })
                    } else {
                        // External source top-up
                        viewModel.onInsertTransaction(destWallet, "Pemasukan", amount.toLong(), notes.ifBlank { "Tambah Uang" })
                    }
                    showAddMoneySheetForWallet = null
                }
            )
        }

        // Move Money Bottom Sheet (Half-screen format with 4 inputs max)
        val moveMoneyWalletSnapshot = showMoveMoneySheetForWallet
        if (moveMoneyWalletSnapshot != null) {
            val sourceWallet = moveMoneyWalletSnapshot
            MoveMoneyBottomSheet(
                sourceWallet = sourceWallet,
                wallets = state.wallets,
                onDismiss = { showMoveMoneySheetForWallet = null },
                onConfirm = { destWalletId, amount, notes ->
                    val destWallet = state.wallets.firstOrNull { it.id == destWalletId }
                    if (destWallet != null) {
                        viewModel.onTransfer(sourceWallet, destWallet, amount.toLong(), notes.ifBlank { "Pindah Uang" })
                    }
                    showMoveMoneySheetForWallet = null
                }
            )
        }

        // Transfer & Pay Bottom Sheet (Half-screen format with 4 inputs max)
        val transferWalletSnapshot = showTransferPaySheetForWallet
        if (transferWalletSnapshot != null) {
            val sourceWallet = transferWalletSnapshot
            TransferPayBottomSheet(
                sourceWallet = sourceWallet,
                categories = state.categories,
                onDismiss = { showTransferPaySheetForWallet = null },
                onConfirm = { destName, amount, categoryId, notes ->
                    viewModel.onInsertTransaction(
                        wallet = sourceWallet,
                        type = "Pengeluaran",
                        amount = amount.toLong(),
                        description = "Transfer & Bayar ke $destName: ${notes.ifBlank { "Bayar" }}"
                    )
                    showTransferPaySheetForWallet = null
                }
            )
        }

        // AlertDialog for Close Pocket confirmation (Screenshot 06)
        val deleteWalletSnapshot = walletToDelete
        if (deleteWalletSnapshot != null) {
            val wallet = deleteWalletSnapshot
            AlertDialog(
                onDismissRequest = { walletToDelete = null },
                containerColor = Color(0xFF1E1E1E),
                title = {
                    Text(text = "Tutup Pocket?", color = Color.White, fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        text = "Apakah Anda yakin ingin menutup Pocket '${wallet.name}' meow? Semua saldo tersisa sebesar Rp ${formatCurrency(wallet.balance)} harus dipindahkan terlebih dahulu.",
                        color = Color.LightGray
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.onDeleteWallet(wallet)
                            walletToDelete = null
                            currentDestination = WalletDestination.List
                        }
                    ) {
                        Text(text = "Tutup", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { walletToDelete = null }) {
                        Text(text = "Batal", color = Color.Gray)
                    }
                }
            )
        }
    }
}

// ------------------- SCREEN 1: LIST POCKETS -------------------
@Composable
fun PocketListScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    hideBalances: Boolean,
    onToggleHideBalances: () -> Unit,
    onWalletClick: (Wallet) -> Unit,
    onCreatePocketClick: () -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Semua") }

    val filteredWallets = remember(state.wallets, searchQuery, selectedFilter) {
        state.wallets.filter { wallet ->
            // Search filter
            val matchesSearch = wallet.name.contains(searchQuery, ignoreCase = true) ||
                    wallet.type.contains(searchQuery, ignoreCase = true)
            
            // Category filter
            val matchesFilter = when (selectedFilter) {
                "Pocket Saya" -> wallet.type.lowercase() != "savings"
                "Tabungan" -> wallet.type.lowercase() == "savings" || wallet.name.contains("simpanan", ignoreCase = true) || wallet.name.contains("tabungan", ignoreCase = true)
                "Pengeluaran" -> wallet.type.lowercase() != "savings" && !wallet.name.contains("simpanan", ignoreCase = true)
                else -> true // Semua
            }
            matchesSearch && matchesFilter
        }
    }

    val totalAssets = remember(state.wallets) { state.wallets.sumOf { it.balance } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke Chat",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Pockets",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Row {
                IconButton(onClick = {}) {
                    Icon(imageVector = Icons.Default.MoreHoriz, contentDescription = "Menu", tint = Color.White)
                }
                IconButton(onClick = {}) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "History", tint = Color.White)
                }
            }
        }

        // Search Bar (Screenshot 01)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Find Pockets", color = Color(0xFF8E8E93)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF1C1C1E),
                unfocusedContainerColor = Color(0xFF1C1C1E),
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("search_pockets_input")
        )

        // Filters horizontal row with plus button at the end (Screenshot 01)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Semua", "Pocket Saya", "Tabungan", "Pengeluaran").forEach { filter ->
                val isSelected = selectedFilter == filter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) Color.White else Color(0xFF2C2C2E))
                        .clickable { selectedFilter = filter }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = filter,
                        color = if (isSelected) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            // Small circular Plus button at end of filter row (Screenshot 01)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2C2C2E))
                    .clickable { onCreatePocketClick() }
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Create Pocket", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        // Total Assets Card (Screenshot 01)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "My Assets",
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFB300))
                    ) {
                        Text("i", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (hideBalances) "Rp - - -" else "Rp ${formatCurrency(totalAssets)}",
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onToggleHideBalances,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (hideBalances) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Hide",
                            tint = Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Pocket grid (Screenshot 02)
        if (filteredWallets.isEmpty() && searchQuery.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text("No pockets match your search meow.", color = Color.Gray)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(filteredWallets) { wallet ->
                    val uiItem = PocketThemeMapper.mapToUi(wallet)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = uiItem.color),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clickable { onWalletClick(wallet) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                // Rounded background for Icon
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.6f))
                                ) {
                                    Text(uiItem.iconEmoji, fontSize = 18.sp)
                                }

                                if (uiItem.badgeText != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFFE0F7FA))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = uiItem.badgeText,
                                            fontSize = 8.sp,
                                            color = Color(0xFF006064),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = wallet.name,
                                    color = uiItem.textColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (hideBalances) "Rp - - -" else "Rp ${formatCurrency(wallet.balance)}",
                                    color = uiItem.textColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = when (wallet.type.lowercase()) {
                                        "savings" -> "Savings Pocket"
                                        "cash" -> "Cash Pocket"
                                        "atm" -> "Spending Pocket"
                                        else -> "Spending Pocket"
                                    },
                                    color = uiItem.secondaryTextColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Create Pocket Card at the end of the grid (Screenshot 02)
                item {
                    val dashedColor = Color(0xFFFFA726)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .drawBehind {
                                drawRoundRect(
                                    color = dashedColor,
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                    ),
                                    cornerRadius = CornerRadius(16.dp.toPx())
                                )
                            }
                            .clickable { onCreatePocketClick() }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFB74D))
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = Color.White)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Create Pocket",
                                color = Color(0xFFE65100),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------- SCREEN 2: POCKET DETAIL -------------------
@Composable
fun PocketDetailScreen(
    wallet: Wallet,
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    hideBalances: Boolean,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    onAddMoney: () -> Unit,
    onMoveMoney: () -> Unit,
    onTransferPay: () -> Unit
) {
    val uiItem = remember(wallet) { PocketThemeMapper.mapToUi(wallet) }
    
    // Transactions inside this pocket
    val allTx = remember(state.activeRoom.id, wallet.id, state.wallets) {
        viewModel.getTransactionsForRoom(state.activeRoom.id).filter { it.walletId == wallet.id }
    }

    var txSearchQuery by remember { mutableStateOf("") }
    val filteredTx = remember(allTx, txSearchQuery) {
        allTx.filter { it.description.contains(txSearchQuery, ignoreCase = true) }
    }

    // Stable deterministic pocket account number based on ID
    val accountNumber = remember(wallet.id) {
        val base = 1088_0000_0000L + (wallet.id * 179_248_291L)
        val raw = base.toString().take(12)
        "${raw.substring(0, 4)} ${raw.substring(4, 8)} ${raw.substring(8, 12)}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top Bar (Screenshot 03)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke List",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Pocket Details",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFFB300))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Invite",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onOpenMenu) {
                    Icon(imageVector = Icons.Default.MoreHoriz, contentDescription = "Menu", tint = Color.White)
                }
            }
        }

        // Hero Card representation (Screenshot 03)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(uiItem.color)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Large styled card representation (representing card)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(100.dp, 64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.5f))
                        .padding(8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(12.dp)
                                .background(Color.Black.copy(alpha = 0.7f))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "••••", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(text = uiItem.iconEmoji, fontSize = 16.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Account / identifier row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = accountNumber,
                        color = uiItem.secondaryTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy",
                        tint = uiItem.secondaryTextColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Pocket Name
                Text(
                    text = wallet.name,
                    color = uiItem.textColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Pocket Balance
                Text(
                    text = if (hideBalances) "Rp - - -" else "Rp ${formatCurrency(wallet.balance)}",
                    color = uiItem.textColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Row of quick action buttons (Screenshot 03)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickActionButton(
                icon = Icons.Default.Add,
                label = "Add Money",
                containerColor = Color(0xFFFFB300),
                contentColor = Color.Black,
                onClick = onAddMoney
            )
            QuickActionButton(
                icon = Icons.Default.ArrowUpward,
                label = "Move Money",
                containerColor = Color(0xFF2C2C2E),
                contentColor = Color.White,
                onClick = onMoveMoney
            )
            QuickActionButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                label = "Transfer & Pay",
                containerColor = Color(0xFF2C2C2E),
                contentColor = Color.White,
                onClick = onTransferPay
            )
        }

        // Secondary Cards: Link to Card, Set Auto-Budgeting (Screenshot 03)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecondaryActionRow(
                icon = Icons.Default.CreditCard,
                title = "Link to card",
                trailingIcon = Icons.Default.Link
            )
            SecondaryActionRow(
                icon = Icons.Default.CalendarToday,
                title = "Set Auto-Budgeting",
                trailingIcon = Icons.Default.ChevronRight
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Transaction portion Header & Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedTextField(
                value = txSearchQuery,
                onValueChange = { txSearchQuery = it },
                placeholder = { Text("Search transactions", color = Color.Gray, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF1E1E1E),
                    unfocusedContainerColor = Color(0xFF1E1E1E),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {},
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E1E1E))
            ) {
                Icon(imageVector = Icons.Default.FilterList, contentDescription = "Filter", tint = Color.White)
            }
        }

        // Transactions List OR Empty State (Screenshot 05)
        if (filteredTx.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    // Cute drawing decoration representing empty transaction list
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFECB3))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No transaction yet, You can start by adding some money",
                        color = Color.LightGray,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Large Bottom CTA Button as shown in empty state (Screenshot 05)
                    Button(
                        onClick = onAddMoney,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Add Money",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTx) { tx ->
                    val isIncome = tx.type == "Pemasukan"
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                        border = BorderStroke(1.dp, Color(0xFF2C2C2E)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formatDate(tx.timestamp),
                                    color = Color.Gray,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = (if (isIncome) "+" else "-") + " Rp ${formatCurrency(tx.amount)}",
                                color = if (isIncome) Color(0xFF30D158) else Color(0xFFFF453A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------- SCREEN 3: PERSONALIZE / CREATE POCKET -------------------
@Composable
fun PocketPersonalizeScreen(
    wallet: Wallet?,
    isEdit: Boolean,
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var pocketName by remember { mutableStateOf(wallet?.name ?: "") }
    var selectedColorIndex by remember { mutableStateOf(0) }
    var selectedIcon by remember { mutableStateOf("👛") }
    var pocketType by remember { mutableStateOf(wallet?.type ?: "Cash") }

    val colors = PocketThemeMapper.PastelColors
    val icons = listOf("👛", "💳", "💵", "🛍️", "🍔", "📈", "🔒", "📱", "📦", "💰")

    // Match existing color if editing
    LaunchedEffect(wallet) {
        if (wallet != null) {
            val idx = (wallet.id + wallet.name.length) % colors.size
            selectedColorIndex = idx
            
            // Guess icon
            selectedIcon = when {
                wallet.name.contains("gopay", ignoreCase = true) -> "📱"
                wallet.name.contains("siaga", ignoreCase = true) -> "📦"
                wallet.name.contains("simpanan", ignoreCase = true) -> "💰"
                else -> "👛"
            }
        }
    }

    val isValid = pocketName.isNotBlank() && pocketName.length <= 30

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Batal",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isEdit) "Personalize Pocket" else "Create Pocket",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = {}) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFB300))
                ) {
                    Text("?", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Preview Card (Screenshot 04)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colors[selectedColorIndex]),
                        modifier = Modifier
                            .width(220.dp)
                            .height(130.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.6f))
                            ) {
                                Text(selectedIcon, fontSize = 20.sp)
                            }
                            Column {
                                Text(
                                    text = pocketName.ifBlank { "e.g. Daily Expenses" },
                                    color = Color(0xFF1C1C1E),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Rp 0",
                                    color = Color(0xFF1C1C1E),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Tap to change the image",
                    color = Color.Gray,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            // Icons selection row
            item {
                Text("Select Icon", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    icons.forEach { icon ->
                        val isSelected = selectedIcon == icon
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color(0xFFFFB300) else Color(0xFF2C2C2E))
                                .clickable { selectedIcon = icon }
                        ) {
                            Text(icon, fontSize = 20.sp)
                        }
                    }
                }
            }

            // Colors selection row
            item {
                Text("Select Color", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    colors.forEachIndexed { index, color ->
                        val isSelected = selectedColorIndex == index
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) Color(0xFFFFB300) else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorIndex = index }
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .align(Alignment.Center)
                                )
                            }
                        }
                    }
                }
            }

            // Pocket Type Selector (ATM, Cash, E-Wallet, Savings)
            item {
                Text("Pocket Category/Type", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Cash", "ATM", "E-Wallet", "Savings").forEach { type ->
                        val isSelected = pocketType == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color(0xFFFFB300) else Color(0xFF2C2C2E))
                                .clickable { pocketType = type }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = type,
                                color = if (isSelected) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Input field (Screenshot 04)
            item {
                OutlinedTextField(
                    value = pocketName,
                    onValueChange = { if (it.length <= 30) pocketName = it },
                    label = { Text("Pocket Name", color = Color.Gray) },
                    placeholder = { Text("e.g. Daily Expenses 3", color = Color.DarkGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color(0xFF2C2C2E),
                        focusedLabelColor = Color(0xFFFFB300),
                        unfocusedLabelColor = Color.Gray,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    trailingIcon = {
                        if (pocketName.isNotEmpty()) {
                            IconButton(onClick = { pocketName = "" }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pocket_name_input")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${pocketName.length}/30",
                    color = if (pocketName.length > 30) Color.Red else Color.Gray,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
            }
        }

        // Fixed Save/Create CTA button at bottom (Screenshot 04)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Button(
                onClick = {
                    if (isValid) {
                        if (isEdit && wallet != null) {
                            viewModel.onUpdateWallet(wallet.copy(name = pocketName, type = pocketType))
                        } else {
                            viewModel.onInsertWallet(
                                Wallet(
                                    name = pocketName,
                                    type = pocketType,
                                    balance = 0L,
                                    position = state.wallets.size
                                )
                            )
                        }
                        onSaved()
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFB300),
                    disabledContainerColor = Color(0xFF2C2C2E)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_pocket_button")
            ) {
                Text(
                    text = if (isEdit) "Save Changes" else "Create Pocket",
                    color = if (isValid) Color.Black else Color.Gray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

// ------------------- QUICK / ACTION COMPONENTS -------------------
@Composable
fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(containerColor)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SecondaryActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1E1E1E))
            .clickable {}
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2C2C2E))
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Icon(imageVector = trailingIcon, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun OptionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) (if (textColor == Color.White) Color.Gray else textColor) else Color.DarkGray,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            color = if (enabled) textColor else Color.DarkGray,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp
        )
    }
}

// ------------------- HALF SCREEN BOTTOM SHEETS -------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMoneyBottomSheet(
    destWallet: Wallet,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (sourceWalletId: Int, amount: Double, notes: String) -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    
    // Source options (must not be destination pocket as requested source != destination)
    val otherWallets = remember(wallets, destWallet) { wallets.filter { it.id != destWallet.id } }
    var selectedSourceId by remember { mutableStateOf(otherWallets.firstOrNull()?.id ?: -1) }

    val amount = amountStr.toDoubleOrNull() ?: 0.0
    val isAmountValid = amount > 0.0
    
    val sourceWallet = otherWallets.firstOrNull { it.id == selectedSourceId }
    val isSourceBalanceSufficient = sourceWallet == null || sourceWallet.balance >= amount
    
    val isValid = isAmountValid && isSourceBalanceSufficient

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Add Money to ${destWallet.name}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // Source Selector
            Column {
                Text("Pilih Sumber Dana (Source)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // External account fallback if no other wallets
                    if (otherWallets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFFFB300))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Rekening Eksternal", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        otherWallets.forEach { w ->
                            val isSelected = selectedSourceId == w.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0xFFFFB300) else Color(0xFF2C2C2E))
                                    .clickable { selectedSourceId = w.id }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${w.name} (Rp ${formatCurrency(w.balance)})",
                                    color = if (isSelected) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // Labeled Destination (non-editable)
            Column {
                Text("Tujuan (Destination)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2C2C2E))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "${destWallet.name} (Rp ${formatCurrency(destWallet.balance)})",
                        color = Color.LightGray,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Amount field
            Column {
                Text("Jumlah Uang (Amount)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { char -> char.isDigit() || char == '.' } },
                    placeholder = { Text("0", color = Color.DarkGray) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isSourceBalanceSufficient) {
                    Text("Saldo sumber dana tidak mencukupi meow!", color = Color.Red, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            // Notes field
            Column {
                Text("Catatan (Notes)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("e.g. Isi saldo harian", color = Color.DarkGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // CTA Button
            Button(
                onClick = { if (isValid) onConfirm(selectedSourceId, amount, notes) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFB300),
                    disabledContainerColor = Color(0xFF2C2C2E)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Add Money",
                    color = if (isValid) Color.Black else Color.Gray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveMoneyBottomSheet(
    sourceWallet: Wallet,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (destWalletId: Int, amount: Double, notes: String) -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    
    // Destination options (must not be source pocket)
    val otherWallets = remember(wallets, sourceWallet) { wallets.filter { it.id != sourceWallet.id } }
    var selectedDestId by remember { mutableStateOf(otherWallets.firstOrNull()?.id ?: -1) }

    val amount = amountStr.toDoubleOrNull() ?: 0.0
    val isAmountValid = amount > 0.0 && amount <= sourceWallet.balance
    val isValid = isAmountValid && selectedDestId != -1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Move Money from ${sourceWallet.name}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // Source Labeled (non-editable)
            Column {
                Text("Sumber Dana (Source)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2C2C2E))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "${sourceWallet.name} (Rp ${formatCurrency(sourceWallet.balance)})",
                        color = Color.LightGray,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Destination Selector (other pockets)
            Column {
                Text("Pilih Tujuan (Destination)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                if (otherWallets.isEmpty()) {
                    Text("Belum ada Pocket lain untuk dipindahkan meow.", color = Color.Red, fontSize = 12.sp)
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        otherWallets.forEach { w ->
                            val isSelected = selectedDestId == w.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0xFFFFB300) else Color(0xFF2C2C2E))
                                    .clickable { selectedDestId = w.id }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${w.name} (Rp ${formatCurrency(w.balance)})",
                                    color = if (isSelected) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // Amount field
            Column {
                Text("Jumlah Uang (Amount)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { char -> char.isDigit() || char == '.' } },
                    placeholder = { Text("0", color = Color.DarkGray) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (amount > sourceWallet.balance) {
                    Text("Saldo pocket tidak mencukupi meow!", color = Color.Red, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            // Notes field
            Column {
                Text("Catatan (Notes)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("e.g. Alokasi tabungan", color = Color.DarkGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // CTA Button
            Button(
                onClick = { if (isValid) onConfirm(selectedDestId, amount, notes) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFB300),
                    disabledContainerColor = Color(0xFF2C2C2E)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Move Money",
                    color = if (isValid) Color.Black else Color.Gray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferPayBottomSheet(
    sourceWallet: Wallet,
    categories: List<com.example.data.local.Category>,
    onDismiss: () -> Unit,
    onConfirm: (destName: String, amount: Double, categoryId: Int?, notes: String) -> Unit
) {
    var destName by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id) }

    val amount = amountStr.toDoubleOrNull() ?: 0.0
    val isAmountValid = amount > 0.0 && amount <= sourceWallet.balance
    val isValid = isAmountValid && destName.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.Gray) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Transfer & Bayar",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // Recipient Destination Name
            Column {
                Text("Nama Penerima / No. Tagihan", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = destName,
                    onValueChange = { destName = it },
                    placeholder = { Text("e.g. Tokopedia / PLN / Kucing Sebelah", color = Color.DarkGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Amount field
            Column {
                Text("Jumlah Uang (Amount)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { char -> char.isDigit() || char == '.' } },
                    placeholder = { Text("0", color = Color.DarkGray) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (amount > sourceWallet.balance) {
                    Text("Saldo pocket tidak mencukupi meow!", color = Color.Red, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            // Category Selector
            Column {
                Text("Pilih Kategori Pengeluaran", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = selectedCategoryId == cat.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color(0xFFFFB300) else Color(0xFF2C2C2E))
                                .clickable { selectedCategoryId = cat.id }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = cat.name,
                                color = if (isSelected) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Notes field
            Column {
                Text("Keterangan Tambahan (Notes)", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("e.g. Pembelian makanan kucing harian", color = Color.DarkGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF2C2C2E),
                        unfocusedContainerColor = Color(0xFF2C2C2E),
                        focusedBorderColor = Color(0xFFFFB300),
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // CTA Button
            Button(
                onClick = { if (isValid) onConfirm(destName, amount, selectedCategoryId, notes) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFB300),
                    disabledContainerColor = Color(0xFF2C2C2E)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Transfer & Bayar",
                    color = if (isValid) Color.Black else Color.Gray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

// ------------------- FORMATTING UTILS -------------------
private fun formatCurrency(amount: Double): String {
    return String.format(Locale.US, "%,.0f", amount).replace(",", ".")
}

private fun formatCurrency(amount: Long): String {
    return String.format(Locale.US, "%,d", amount).replace(",", ".")
}

private fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
    return sdf.format(Date(timestamp))
}
