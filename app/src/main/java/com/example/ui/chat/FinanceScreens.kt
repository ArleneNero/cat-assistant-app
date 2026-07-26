package com.example.ui.chat

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalContext

@Composable
fun KeuanganDashboardScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf("Ringkasan") }

    // Interactive visual states for Laporan & Grafik as requested by guidelines
    var reportPeriod by remember { mutableStateOf("Bulanan") }
    var reportState by remember { mutableStateOf("Normal") }
    var reportSubTab by remember { mutableStateOf("Alokasi Kategori") }

    // Dialog State for CSV Export
    var showExportCsvDialog by remember { mutableStateOf(false) }

    // Dialog States for Budget
    var showAddBudgetDialog by remember { mutableStateOf(false) }
    var selectedCategoryIdForBudget by remember { mutableStateOf<Int?>(null) } // null = Total
    var selectedWalletIdForBudget by remember { mutableStateOf<Int?>(null) } // null = All wallets
    var budgetAmountInput by remember { mutableStateOf("") }
    var budgetPeriodInput by remember { mutableStateOf("Monthly") }
    var budgetWarningThresholdInput by remember { mutableStateOf("80") }

    // Dialog States for Savings contribution
    var showSavingsContributionDialog by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributionAmountInput by remember { mutableStateOf("") }
    var sourceWalletIdForContribution by remember { mutableStateOf(state.wallets.firstOrNull()?.id ?: 0) }

    // Dialog States for Debt payment
    var showDebtPaymentDialog by remember { mutableStateOf<Debt?>(null) }
    var debtPaymentAmountInput by remember { mutableStateOf("") }
    var sourceWalletIdForDebtPayment by remember { mutableStateOf(state.wallets.firstOrNull()?.id ?: 0) }

    // Google Calendar & Sync States
    val isGoogleCalendarEnabled by viewModel.googleCalendarEnabled.collectAsState()
    val googleCalendarToken by viewModel.googleCalendarToken.collectAsState()
    val firebaseEmail by viewModel.firebaseEmail.collectAsState()
    val isGoogleCalendarConnected = isGoogleCalendarEnabled || googleCalendarToken.isNotBlank()

    // Recent undo state
    val lastAddedTx by viewModel.lastAddedTransaction.collectAsState()

    // Search and filter states for transaction history
    var txSearchQuery by remember { mutableStateOf("") }
    var txTypeFilter by remember { mutableStateOf("Semua") }
    var showAllTxs by remember { mutableStateOf(false) }

    // Aggregate transactions for active room
    val txList = remember(state.activeRoom.id, state.allBudgets, state.allDebts, state.allSavingsGoals) {
        viewModel.getTransactionsForRoom(state.activeRoom.id)
    }

    val filteredTxs = remember(txList, txSearchQuery, txTypeFilter, state.categories, state.wallets) {
        txList.filter { tx ->
            val matchesType = when (txTypeFilter) {
                "Pengeluaran" -> tx.type == "Pengeluaran"
                "Pemasukan" -> tx.type == "Pemasukan"
                "Transfer" -> tx.type == "Transfer"
                else -> true
            }

            val catName = state.categories.firstOrNull { it.id == tx.categoryId }?.name ?: ""
            val walName = state.wallets.firstOrNull { it.id == tx.walletId }?.name ?: ""

            val matchesQuery = txSearchQuery.isBlank() ||
                tx.description.contains(txSearchQuery, ignoreCase = true) ||
                catName.contains(txSearchQuery, ignoreCase = true) ||
                walName.contains(txSearchQuery, ignoreCase = true) ||
                tx.amount.toString().contains(txSearchQuery)

            matchesType && matchesQuery
        }
    }

    val walletBudgetWarnings = remember(txList, state.allBudgets, state.wallets, state.categories) {
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)

        val currentMonthTxs = txList.filter { tx ->
            tx.type == "Pengeluaran" && Calendar.getInstance().apply { timeInMillis = tx.timestamp }.run {
                get(Calendar.MONTH) == currentMonth && get(Calendar.YEAR) == currentYear
            }
        }

        state.allBudgets.mapNotNull { budget ->
            val spent = currentMonthTxs.filter { tx ->
                (budget.categoryId == null || tx.categoryId == budget.categoryId) &&
                (budget.walletId == null || tx.walletId == budget.walletId)
            }.sumOf { it.amount }

            val percentUsed = if (budget.amount > 0) ((spent.toDouble() / budget.amount.toDouble()) * 100).toInt() else 0

            if (percentUsed >= budget.warningThresholdPercent && budget.amount > 0) {
                val wal = state.wallets.firstOrNull { it.id == budget.walletId }
                val cat = state.categories.firstOrNull { it.id == budget.categoryId }
                val title = when {
                    wal != null && cat != null -> "${wal.name} (${cat.name})"
                    wal != null -> wal.name
                    cat != null -> cat.name
                    else -> "Keseluruhan Dompet"
                }
                BudgetWarningData(title, spent, budget.amount, percentUsed, budget.warningThresholdPercent)
            } else null
        }
    }

    val totalIncome = remember(txList) { txList.filter { it.type == "Pemasukan" }.sumOf { it.amount } }
    val totalExpense = remember(txList) { txList.filter { it.type == "Pengeluaran" }.sumOf { it.amount } }
    val netCashFlow = totalIncome - totalExpense
    val totalBalance = remember(state.wallets) { state.wallets.sumOf { it.balance } }

    val expensesByCategory = remember(txList) {
        txList.filter { it.type == "Pengeluaran" && it.categoryId != null }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }
    val totalExp = remember(expensesByCategory) { expensesByCategory.values.sum() }
    val slices = remember(expensesByCategory, totalExp) {
        var colorIndex = 0
        val colors = listOf(
            Color(0xFFFF7043), // Orange
            Color(0xFF26A69A), // Teal
            Color(0xFF42A5F5), // Blue
            Color(0xFFAB47BC), // Purple
            Color(0xFFFFCA28), // Yellow
            Color(0xFFEC407A)  // Pink
        )
        expensesByCategory.map { (catId, amt) ->
            val cat = state.categories.firstOrNull { it.id == catId }
            val pct = if (totalExp > 0) (amt / totalExp) * 100.0 else 0.0
            val col = colors[colorIndex % colors.size]
            colorIndex++
            SliceData(cat?.name ?: "Lainnya", amt.toDouble(), pct.toFloat(), col)
        }.sortedByDescending { it.amount }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfessionalBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Laporan & Dashboard",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Custom Navigation Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Ringkasan", "Anggaran", "Target & Utang", "Berulang", "Laporan & Grafik").forEach { tab ->
                val isSelected = activeTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) ProfessionalPrimary else Color.DarkGray)
                        .clickable { activeTab = tab }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = tab,
                        color = if (isSelected) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            when (activeTab) {
                "Ringkasan" -> {
                    // Total Balance Card
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                            border = BorderStroke(1.5.dp, ProfessionalPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(text = "Total Saldo (Semua Dompet)", color = Color.Gray, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                 Text(
                                    text = "Rp " + String.format(Locale.US, "%,.0f", totalBalance.toDouble()).replace(",", "."),
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Google Calendar Connection Status Visual Indicator Card
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C1E)),
                            border = BorderStroke(1.dp, if (isGoogleCalendarConnected) Color(0xFF30D158) else Color(0xFF3A3A3C)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(
                                                if (isGoogleCalendarConnected) Color(0xFF30D158) else Color(0xFFFF453A),
                                                CircleShape
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Google Calendar",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(
                                                        if (isGoogleCalendarConnected) Color(0xFF1B3822) else Color(0xFF3A1E1E)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (isGoogleCalendarConnected) "Terhubung" else "Terputus",
                                                    color = if (isGoogleCalendarConnected) Color(0xFF30D158) else Color(0xFFFF453A),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (isGoogleCalendarConnected)
                                                "Sinkronisasi otomatis pengingat keuangan aktif${if (firebaseEmail.isNotBlank()) " ($firebaseEmail)" else ""}"
                                            else
                                                "Aktifkan untuk sinkronkan pengingat jadwal keuangan ke Google Calendar",
                                            color = Color.Gray,
                                            fontSize = 11.sp,
                                            maxLines = 2
                                        )
                                    }
                                }
                                Switch(
                                    checked = isGoogleCalendarConnected,
                                    onCheckedChange = { enabled ->
                                        viewModel.setGoogleCalendarEnabled(enabled)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color(0xFF30D158),
                                        uncheckedThumbColor = Color.LightGray,
                                        uncheckedTrackColor = Color(0xFF2C2C2E)
                                    )
                                )
                            }
                        }
                    }

                    // Cash Flow Summary Cards
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                                border = BorderStroke(1.dp, ProfessionalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(text = "Pemasukan", color = Color.Gray, fontSize = 11.sp)
                                    Text(
                                        text = "+ Rp " + String.format(Locale.US, "%,.0f", totalIncome.toDouble()).replace(",", "."),
                                        color = Color(0xFF4CAF50),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                                border = BorderStroke(1.dp, ProfessionalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(text = "Pengeluaran", color = Color.Gray, fontSize = 11.sp)
                                    Text(
                                        text = "- Rp " + String.format(Locale.US, "%,.0f", totalExpense.toDouble()).replace(",", "."),
                                        color = Color(0xFFFF8A80),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                            border = BorderStroke(1.dp, ProfessionalBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Arus Kas Bersih:", color = Color.LightGray, fontSize = 13.sp)
                                Text(
                                    text = (if (netCashFlow >= 0) "+ " else "") + "Rp " + String.format(Locale.US, "%,.0f", netCashFlow.toDouble()).replace(",", "."),
                                    color = if (netCashFlow >= 0) Color(0xFF4CAF50) else Color(0xFFFF8A80),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    // Recent Undo Banner
                    if (lastAddedTx != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2214)),
                                border = BorderStroke(1.dp, Color(0xFFFFB300)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(Color(0xFFFFB300), CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Transaksi Baru Ditambahkan",
                                                color = Color(0xFFFFB300),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${lastAddedTx?.description} • Rp ${String.format(Locale.US, "%,d", lastAddedTx?.amount ?: 0L).replace(",", ".")}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Button(
                                            onClick = { viewModel.undoLastTransaction() },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Default.Undo, contentDescription = "Urungkan", tint = Color.Black, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Urungkan", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                        IconButton(onClick = { viewModel.dismissLastTransactionUndo() }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Budget Threshold Warning Card
                    if (walletBudgetWarnings.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF2E1313)),
                                border = BorderStroke(1.dp, Color(0xFFFF453A)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = "Peringatan",
                                            tint = Color(0xFFFF453A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Peringatan Ambang Batas Anggaran Bulanan (${walletBudgetWarnings.size})",
                                            color = Color(0xFFFF453A),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    walletBudgetWarnings.forEach { warn ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Target: ${warn.title}",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Pengeluaran: Rp ${String.format(Locale.US, "%,d", warn.spent).replace(",", ".")} / Batas: Rp ${String.format(Locale.US, "%,d", warn.limit).replace(",", ".")}",
                                                    color = Color.LightGray,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFFFF453A))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "${warn.percent}%",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Local Insights Card (Dynamic based on expense/income)
                    item {
                        val topCategory = remember(txList) {
                            val expensesByCategory = txList.filter { it.type == "Pengeluaran" && it.categoryId != null }
                                .groupBy { it.categoryId }
                                .mapValues { entry -> entry.value.sumOf { it.amount } }
                            val topCatId = expensesByCategory.maxByOrNull { it.value }?.key
                            state.categories.firstOrNull { it.id == topCatId }
                        }

                        val insightMessage = if (totalExpense == 0L) {
                            "Meow! Belum ada pengeluaran dicatat di ruangan ini. Ayo kelola keuanganmu dengan bijak! 🐾"
                        } else {
                            val topCatName = topCategory?.name ?: "Lainnya"
                            "Meow! Total pengeluaran ruangan ini sebesar Rp ${String.format(Locale.US, "%,.0f", totalExpense.toDouble()).replace(",", ".")}. Pengeluaran terbanyak ada pada kategori '$topCatName'. Coba kurangi ya! 🐾"
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "Cat Assistant Insight", color = ProfessionalPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                            border = BorderStroke(1.dp, Color(0xFF333333)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = com.example.R.drawable.kucing_peace),
                                    contentDescription = "Asisten Kucing",
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = insightMessage,
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    // Daily Expense Summaries Bar Chart (Recharts style)
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        DailyExpenseBarChart(transactions = txList)
                    }

                    // Recent Transactions & Local Search Filter
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Riwayat & Cari Transaksi", color = ProfessionalPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { showExportCsvDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C2E), contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "Ekspor CSV", modifier = Modifier.size(14.dp), tint = ProfessionalPrimary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ekspor CSV", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Local Search Filter Input
                        OutlinedTextField(
                            value = txSearchQuery,
                            onValueChange = { txSearchQuery = it },
                            placeholder = { Text("Cari berdasarkan kategori, deskripsi, atau nominal...", color = Color.Gray, fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Cari", tint = ProfessionalPrimary, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (txSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { txSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Hapus", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = ProfessionalPrimary,
                                unfocusedBorderColor = Color.DarkGray,
                                focusedContainerColor = Color(0xFF18181A),
                                unfocusedContainerColor = Color(0xFF18181A)
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Semua", "Pengeluaran", "Pemasukan", "Transfer").forEach { typeFilter ->
                                val isSelected = txTypeFilter == typeFilter
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isSelected) ProfessionalPrimary else Color(0xFF2C2C2E))
                                        .clickable { txTypeFilter = typeFilter }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = typeFilter,
                                        color = if (isSelected) Color.Black else Color.LightGray,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    val displayTxs = if (showAllTxs || txSearchQuery.isNotBlank() || txTypeFilter != "Semua") filteredTxs else filteredTxs.take(5)
                    if (filteredTxs.isEmpty()) {
                        item {
                            Text(
                                text = if (txSearchQuery.isNotBlank() || txTypeFilter != "Semua") "Tidak ada transaksi yang cocok dengan pencarian/filter." else "Belum ada transaksi di ruangan ini.",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(displayTxs) { tx ->
                            val cat = state.categories.firstOrNull { it.id == tx.categoryId }
                            val wal = state.wallets.firstOrNull { it.id == tx.walletId }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                                border = BorderStroke(0.5.dp, Color.DarkGray),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(text = tx.description, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text(
                                            text = "${cat?.name ?: "Transfer/Lainnya"} • ${wal?.name ?: "Dompet"}",
                                            color = Color.Gray,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = (if (tx.type == "Pemasukan") "+" else "-") + " Rp " + String.format(Locale.US, "%,.0f", tx.amount.toDouble()).replace(",", "."),
                                        color = if (tx.type == "Pemasukan") Color(0xFF4CAF50) else Color(0xFFFF8A80),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        if (!showAllTxs && filteredTxs.size > 5 && txSearchQuery.isBlank() && txTypeFilter == "Semua") {
                            item {
                                TextButton(
                                    onClick = { showAllTxs = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Tampilkan Semua (${filteredTxs.size} Transaksi)", color = ProfessionalPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                "Anggaran" -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Rencana Anggaran (Budget)", color = ProfessionalPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { showAddBudgetDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Atur Anggaran", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (state.allBudgets.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                                border = BorderStroke(1.dp, ProfessionalBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Belum ada anggaran diatur meow!", color = Color.Gray, fontSize = 13.sp)
                                }
                            }
                        }
                    } else {
                        items(state.allBudgets) { budget ->
                            val matchedCat = state.categories.firstOrNull { it.id == budget.categoryId }
                            val matchedWallet = state.wallets.firstOrNull { it.id == budget.walletId }
                            
                            // Calculate actual spending for this budget in this room
                            val budgetSpent = remember(txList) {
                                txList.filter { tx ->
                                    tx.type == "Pengeluaran" &&
                                    (budget.categoryId == null || tx.categoryId == budget.categoryId) &&
                                    (budget.walletId == null || tx.walletId == budget.walletId)
                                }.sumOf { it.amount }
                            }

                            val progress = if (budget.amount > 0) {
                                (budgetSpent.toDouble() / budget.amount.toDouble()).coerceIn(0.0, 1.0).toFloat()
                            } else 0f

                            val percentUsed = if (budget.amount > 0) {
                                (budgetSpent.toDouble() / budget.amount.toDouble()) * 100.0
                            } else 0.0

                            val isOverLimit = percentUsed >= budget.warningThresholdPercent

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isOverLimit) Color(0xFF2D1616) else ProfessionalSurface
                                ),
                                border = BorderStroke(1.dp, if (isOverLimit) Color(0xFFFF5252) else ProfessionalBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column {
                                            Text(
                                                text = if (matchedCat != null) "Kategori: ${matchedCat.name}" else "Anggaran Total Keseluruhan",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Dompet: ${matchedWallet?.name ?: "Semua"} • Periode: ${budget.period}",
                                                color = Color.Gray,
                                                fontSize = 11.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.onDeleteBudget(budget) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = if (isOverLimit) Color(0xFFFF5252) else ProfessionalPrimary,
                                        trackColor = Color.DarkGray,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Terpakai: Rp ${String.format(Locale.US, "%,.0f", budgetSpent.toDouble()).replace(",", ".")} (${String.format(Locale.US, "%.1f", percentUsed)}%)",
                                            color = if (isOverLimit) Color(0xFFFF5252) else Color.LightGray,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = "Batas: Rp ${String.format(Locale.US, "%,.0f", budget.amount.toDouble()).replace(",", ".")}",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (isOverLimit) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "⚠️ MELEBIHI BATAS AMBANG (${budget.warningThresholdPercent}%)!",
                                                color = Color(0xFFFF5252),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "Target & Utang" -> {
                    // TABUNGAN / SAVINGS
                    item {
                        Text(
                            text = "Target Tabungan (Savings Goals)",
                            color = ProfessionalPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    if (state.allSavingsGoals.isEmpty()) {
                        item {
                            Text("Belum ada target tabungan.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    } else {
                        items(state.allSavingsGoals) { goal ->
                            val matchedW = state.wallets.firstOrNull { it.id == goal.savingsWalletId }
                            val saved = matchedW?.balance ?: 0L
                            val progress = if (goal.targetAmount > 0) {
                                (saved.toDouble() / goal.targetAmount.toDouble()).coerceIn(0.0, 1.0).toFloat()
                            } else 0f

                            Card(
                                colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                                border = BorderStroke(1.dp, ProfessionalBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(text = goal.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(text = "Dompet Tabungan: ${matchedW?.name ?: "N/A"}", color = Color.Gray, fontSize = 11.sp)
                                        }
                                        Button(
                                            onClick = { showSavingsContributionDialog = goal },
                                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Menabung", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = ProfessionalPrimary,
                                        trackColor = Color.DarkGray,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = "Terkumpul: Rp ${String.format(Locale.US, "%,.0f", saved.toDouble()).replace(",", ".")}", color = Color.LightGray, fontSize = 11.sp)
                                        Text(text = "Target: Rp ${String.format(Locale.US, "%,.0f", goal.targetAmount.toDouble()).replace(",", ".")}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // UTANG / DEBTS
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Daftar Utang & Cicilan (Debts)",
                            color = ProfessionalPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    if (state.allDebts.isEmpty()) {
                        item {
                            Text("Belum ada utang dicatat.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    } else {
                        items(state.allDebts) { debt ->
                            val sisa = debt.totalBill - debt.paidSoFar
                            val pctPaid = if (debt.totalBill > 0) (debt.paidSoFar / debt.totalBill) * 100.0 else 0.0

                            Card(
                                colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                                border = BorderStroke(1.dp, ProfessionalBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = debt.name,
                                                color = if (debt.isPaidOff) Color.Gray else Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Cicilan Bulanan: Rp ${String.format(Locale.US, "%,.0f", debt.monthlyInstallment.toDouble()).replace(",", ".")} • Jatuh Tempo Hari ${debt.dueDay}",
                                                color = Color.Gray,
                                                fontSize = 11.sp
                                            )
                                        }
                                        if (!debt.isPaidOff) {
                                            Button(
                                                onClick = { showDebtPaymentDialog = debt },
                                                colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Bayar", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xFF1B5E20), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text("LUNAS", color = Color.Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { (pctPaid / 100.0).coerceIn(0.0, 1.0).toFloat() },
                                        color = Color(0xFF4CAF50),
                                        trackColor = Color.DarkGray,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = "Telah Dibayar: Rp ${String.format(Locale.US, "%,.0f", debt.paidSoFar.toDouble()).replace(",", ".")} (${String.format(Locale.US, "%.1f", pctPaid)}%)", color = Color.LightGray, fontSize = 11.sp)
                                        Text(text = "Sisa: Rp ${String.format(Locale.US, "%,.0f", sisa.toDouble()).replace(",", ".")}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                "Berulang" -> {
                    item {
                        Text(
                            text = "Transaksi Berulang (Recurring)",
                            color = ProfessionalPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    if (state.allRecurring.isEmpty()) {
                        item {
                            Text("Belum ada transaksi berulang.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    } else {
                        items(state.allRecurring) { rec ->
                            val matchedCat = state.categories.firstOrNull { it.id == rec.categoryId }
                            val matchedWallet = state.wallets.firstOrNull { it.id == rec.walletId }
                            val lastTriggerStr = if (rec.lastTriggeredTimestamp > 0L) {
                                SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(Date(rec.lastTriggeredTimestamp))
                            } else "Belum Pernah"

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (rec.isPaused) Color(0xFF242424) else ProfessionalSurface
                                ),
                                border = BorderStroke(1.dp, ProfessionalBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = rec.description,
                                                color = if (rec.isPaused) Color.Gray else Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Kategori: ${matchedCat?.name ?: "N/A"} • Dompet: ${matchedWallet?.name ?: "N/A"}",
                                                color = Color.Gray,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = "Setiap ${rec.frequencyDays} Hari • Terakhir: $lastTriggerStr",
                                                color = Color.LightGray,
                                                fontSize = 11.sp
                                            )
                                        }
                                        Text(
                                            text = (if (rec.type == "Pemasukan") "+" else "-") + " Rp " + String.format(Locale.US, "%,.0f", rec.amount.toDouble()).replace(",", "."),
                                            color = if (rec.isPaused) Color.Gray else (if (rec.type == "Pemasukan") Color(0xFF4CAF50) else Color(0xFFFF8A80)),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { viewModel.onToggleRecurringPaused(rec) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(if (rec.isPaused) "Aktifkan" else "Jeda", color = Color.LightGray, fontSize = 11.sp)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = { viewModel.onTriggerRecurringManual(rec) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Trigger Sekarang", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "Laporan & Grafik" -> {
                    item {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            Text(
                                text = "Laporan & Analisis Lanjutan 🐾",
                                color = ProfessionalPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            // Period Selector (Harian, Mingguan, Bulanan, Custom)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Harian", "Mingguan", "Bulanan", "Custom").forEach { per ->
                                    val isSelected = reportPeriod == per
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isSelected) Color.White else Color(0xFF1E1E1E))
                                            .clickable { reportPeriod = per }
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = per,
                                            color = if (isSelected) Color.Black else Color.LightGray,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            // State Simulator (For visual QA of empty/loading/error/insufficient-data)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("QA State:", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                listOf("Normal", "Empty", "Loading", "Error", "Insufficient Data").forEach { st ->
                                    val isSelected = reportState == st
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isSelected) Color(0xFFFF9800) else Color(0xFF2C2C2E))
                                            .clickable { reportState = st }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = st,
                                            color = if (isSelected) Color.Black else Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = Color(0xFF2C2C2E))
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            // Sub-tabs row
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Alokasi Kategori", "Grafik Batang Harian", "Tren Arus Kas", "Perbandingan", "Budget & Target").forEach { tab ->
                                    val isSelected = reportSubTab == tab
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) Color(0xFFFFB300) else Color.Transparent)
                                            .clickable { reportSubTab = tab }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = tab,
                                            color = if (isSelected) Color.Black else Color.Gray,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (reportState) {
                        "Loading" -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = Color(0xFFFFB300))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("Memuat analisis meow...", color = Color.Gray, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        "Empty" -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Icon(Icons.Default.Inbox, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("Meow! Belum ada data transaksi untuk periode ini.", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        "Error" -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF311B1B)),
                                        border = BorderStroke(1.dp, Color(0xFFFF453A)),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("Gagal Memuat Laporan meow!", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text("Koneksi bermasalah atau data terkorupsi.", color = Color.LightGray, fontSize = 12.sp, textAlign = TextAlign.Center)
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Button(
                                                onClick = { reportState = "Normal" },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A))
                                            ) {
                                                Text("Coba Lagi 🐾", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "Insufficient Data" -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(250.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(48.dp))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("Data Kurang Meow!", color = Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text("Silakan tambahkan minimal 3 transaksi pengeluaran berbeda untuk mengaktifkan grafik.", color = Color.Gray, fontSize = 12.sp, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        else -> { // Normal
                            when (reportSubTab) {
                                "Alokasi Kategori" -> {
                                    if (expensesByCategory.isEmpty()) {
                                        item {
                                            Text(
                                                text = "Belum ada data pengeluaran untuk dianalisis.",
                                                color = Color.Gray,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(vertical = 12.dp)
                                            )
                                        }
                                    } else {
                                        item {
                                            // Canvas Pie Chart Drawing
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(200.dp)
                                                    .padding(vertical = 16.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Canvas(modifier = Modifier.size(160.dp)) {
                                                    var currentAngle = 0f
                                                    slices.forEach { slice ->
                                                        val sweep = (slice.percent / 100f) * 360f
                                                        drawArc(
                                                            color = slice.color,
                                                            startAngle = currentAngle,
                                                            sweepAngle = sweep,
                                                            useCenter = false,
                                                            style = Stroke(width = 30.dp.toPx())
                                                        )
                                                        currentAngle += sweep
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text("TOTAL EXPENSE", color = Color.Gray, fontSize = 10.sp)
                                                    Text(
                                                        "Rp " + String.format(Locale.US, "%,.0f", totalExp.toDouble()).replace(",", "."),
                                                        color = Color.White,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        // Legends List
                                        items(slices) { slice ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(12.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(slice.color)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(text = slice.name, color = Color.White, fontSize = 13.sp)
                                                }
                                                Text(
                                                    text = "Rp ${String.format(Locale.US, "%,.0f", slice.amount.toDouble()).replace(",", ".")} (${String.format(Locale.US, "%.1f", slice.percent)}%)",
                                                    color = Color.LightGray,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                "Grafik Batang Harian" -> {
                                    item {
                                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                            DailyExpenseBarChart(transactions = txList)
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E20)),
                                                border = BorderStroke(1.dp, Color.DarkGray),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("Unduh Riwayat Data Laporan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                        Text("Simpan seluruh transaksi dalam berkas CSV untuk Excel atau Google Sheets", color = Color.Gray, fontSize = 11.sp)
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Button(
                                                        onClick = { showExportCsvDialog = true },
                                                        colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary)
                                                    ) {
                                                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Ekspor CSV", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                "Tren Arus Kas" -> {
                                    item {
                                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                            Text("Tren Pemasukan vs Pengeluaran (${reportPeriod})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            
                                            // Render custom drawn Cash Flow Line/Bar chart
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(180.dp)
                                                    .background(Color(0xFF1E1E1E), RoundedCornerShape(12.dp))
                                                    .padding(16.dp)
                                            ) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    val width = size.width
                                                    val height = size.height
                                                    
                                                    // Draw simple grid lines
                                                    val gridLines = 4
                                                    for (i in 0..gridLines) {
                                                        val y = (height / gridLines) * i
                                                        drawLine(
                                                            color = Color.DarkGray,
                                                            start = androidx.compose.ui.geometry.Offset(0f, y),
                                                            end = androidx.compose.ui.geometry.Offset(width, y),
                                                            strokeWidth = 1f
                                                        )
                                                    }
                                                    
                                                    // Draw Income Line (Green)
                                                    val incomePoints = listOf(0.2f, 0.4f, 0.35f, 0.7f, 0.6f, 0.85f)
                                                    val incomePath = androidx.compose.ui.graphics.Path().apply {
                                                        moveTo(0f, height * (1f - incomePoints[0]))
                                                        for (i in 1 until incomePoints.size) {
                                                            val x = (width / (incomePoints.size - 1)) * i
                                                            lineTo(x, height * (1f - incomePoints[i]))
                                                        }
                                                    }
                                                    drawPath(
                                                        path = incomePath,
                                                        color = Color(0xFF30D158),
                                                        style = Stroke(width = 4f)
                                                    )
                                                    
                                                    // Draw Expense Line (Red)
                                                    val expensePoints = listOf(0.1f, 0.3f, 0.25f, 0.5f, 0.4f, 0.45f)
                                                    val expensePath = androidx.compose.ui.graphics.Path().apply {
                                                        moveTo(0f, height * (1f - expensePoints[0]))
                                                        for (i in 1 until expensePoints.size) {
                                                            val x = (width / (expensePoints.size - 1)) * i
                                                            lineTo(x, height * (1f - expensePoints[i]))
                                                        }
                                                    }
                                                    drawPath(
                                                        path = expensePath,
                                                        color = Color(0xFFFF453A),
                                                        style = Stroke(width = 4f)
                                                    )
                                                }
                                            }
                                            
                                            Spacer(modifier = Modifier.height(10.dp))
                                            
                                            // Legend for Cash Flow Trend
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF30D158), CircleShape))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Pemasukan", color = Color.LightGray, fontSize = 11.sp)
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(modifier = Modifier.size(10.dp).background(Color(0xFFFF453A), CircleShape))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Pengeluaran", color = Color.LightGray, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                                "Perbandingan" -> {
                                    item {
                                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                            Text("Perbandingan Periode Ini vs Periode Lalu", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                                            ) {
                                                Card(
                                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                                                    modifier = Modifier.weight(1f).border(1.dp, Color.DarkGray, RoundedCornerShape(8.dp))
                                                ) {
                                                    Column(modifier = Modifier.padding(12.dp)) {
                                                        Text("Periode Lalu", color = Color.Gray, fontSize = 10.sp)
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Rp 2.450.000", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text("Net Flow: +Rp 450.000", color = Color(0xFF30D158), fontSize = 10.sp)
                                                    }
                                                }
                                                Card(
                                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                                                    modifier = Modifier.weight(1f).border(1.dp, Color(0xFFFFB300), RoundedCornerShape(8.dp))
                                                ) {
                                                    Column(modifier = Modifier.padding(12.dp)) {
                                                        Text("Periode Ini", color = Color(0xFFFFB300), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Rp " + String.format(Locale.US, "%,.0f", totalExpense.toDouble()).replace(",", "."), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        val flowColor = if (netCashFlow >= 0) Color(0xFF30D158) else Color(0xFFFF453A)
                                                        Text("Net Flow: " + (if (netCashFlow >= 0) "+" else "") + "Rp " + String.format(Locale.US, "%,.0f", netCashFlow.toDouble()).replace(",", "."), color = flowColor, fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                "Budget & Target" -> {
                                    item {
                                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                            Text("Persentase Ketercapaian Alokasi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                ProgressItem(title = "Rencana Anggaran (Budget)", current = totalExpense.toDouble(), total = 5000000.0, progressColor = Color(0xFFFFB300))
                                                ProgressItem(title = "Target Tabungan (Savings Goals)", current = totalBalance.toDouble(), total = 10000000.0, progressColor = Color(0xFF0A84FF))
                                                ProgressItem(title = "Pelunasan Utang (Debt Payments)", current = totalIncome.toDouble(), total = 15000000.0, progressColor = Color(0xFFBF5AF2))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- DIALOGS ---

    // Add Budget Dialog
    if (showAddBudgetDialog) {
        AlertDialog(
            onDismissRequest = { showAddBudgetDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Atur Anggaran Baru", color = Color.White) },
            text = {
                Column {
                    Text("Pilih Kategori:", color = Color.LightGray, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Null option
                        Button(
                            onClick = { selectedCategoryIdForBudget = null },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedCategoryIdForBudget == null) ProfessionalPrimary else Color.DarkGray
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Total", color = if (selectedCategoryIdForBudget == null) Color.Black else Color.White, fontSize = 11.sp)
                        }
                        state.categories.forEach { cat ->
                            Button(
                                onClick = { selectedCategoryIdForBudget = cat.id },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedCategoryIdForBudget == cat.id) ProfessionalPrimary else Color.DarkGray
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(cat.name, color = if (selectedCategoryIdForBudget == cat.id) Color.Black else Color.White, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Pilih Dompet:", color = Color.LightGray, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { selectedWalletIdForBudget = null },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedWalletIdForBudget == null) ProfessionalPrimary else Color.DarkGray
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Semua", color = if (selectedWalletIdForBudget == null) Color.Black else Color.White, fontSize = 11.sp)
                        }
                        state.wallets.forEach { w ->
                            Button(
                                onClick = { selectedWalletIdForBudget = w.id },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedWalletIdForBudget == w.id) ProfessionalPrimary else Color.DarkGray
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(w.name, color = if (selectedWalletIdForBudget == w.id) Color.Black else Color.White, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = budgetAmountInput,
                        onValueChange = { budgetAmountInput = it },
                        label = { Text("Nominal Anggaran", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Pilih Periode Anggaran:", color = Color.LightGray, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Daily", "Weekly", "Monthly").forEach { p ->
                            Button(
                                onClick = { budgetPeriodInput = p },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (budgetPeriodInput == p) ProfessionalPrimary else Color.DarkGray
                                ),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(p, color = if (budgetPeriodInput == p) Color.Black else Color.White, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = budgetWarningThresholdInput,
                        onValueChange = { budgetWarningThresholdInput = it },
                        label = { Text("Batas Peringatan % (cth: 80)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val amt = budgetAmountInput.toDoubleOrNull() ?: 0.0
                        val warn = budgetWarningThresholdInput.toIntOrNull() ?: 80
                        if (amt > 0) {
                            viewModel.onInsertBudget(
                                Budget(
                                    categoryId = selectedCategoryIdForBudget,
                                    walletId = selectedWalletIdForBudget,
                                    amount = amt.toLong(),
                                    period = budgetPeriodInput,
                                    warningThresholdPercent = warn
                                )
                            )
                            budgetAmountInput = ""
                            showAddBudgetDialog = false
                        }
                    }
                ) {
                    Text("Simpan", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBudgetDialog = false }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }

    // Savings Contribution Dialog
    showSavingsContributionDialog?.let { goal ->
        AlertDialog(
            onDismissRequest = { showSavingsContributionDialog = null },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Menabung: ${goal.name}", color = Color.White) },
            text = {
                Column {
                    Text("Pilih Dompet Sumber Dana:", color = Color.LightGray, fontSize = 12.sp)
                    state.wallets.filter { it.id != goal.savingsWalletId }.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { sourceWalletIdForContribution = w.id }
                                .background(if (sourceWalletIdForContribution == w.id) Color(0xFF333333) else Color.Transparent)
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = (sourceWalletIdForContribution == w.id), onClick = { sourceWalletIdForContribution = w.id })
                            Text(text = "${w.name} (Rp ${String.format(Locale.US, "%,.0f", w.balance.toDouble()).replace(",", ".")})", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = contributionAmountInput,
                        onValueChange = { contributionAmountInput = it },
                        label = { Text("Nominal Menabung", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val srcW = state.wallets.firstOrNull { it.id == sourceWalletIdForContribution }
                        val amt = contributionAmountInput.toDoubleOrNull() ?: 0.0
                        if (srcW != null && amt > 0) {
                            viewModel.onAddSavingsContribution(goal, srcW, amt.toLong())
                            contributionAmountInput = ""
                            showSavingsContributionDialog = null
                        }
                    }
                ) {
                    Text("Tabung", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavingsContributionDialog = null }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }

    // Debt Payment Dialog
    showDebtPaymentDialog?.let { debt ->
        AlertDialog(
            onDismissRequest = { showDebtPaymentDialog = null },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Bayar Utang: ${debt.name}", color = Color.White) },
            text = {
                Column {
                    Text("Pilih Dompet Sumber Dana:", color = Color.LightGray, fontSize = 12.sp)
                    state.wallets.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { sourceWalletIdForDebtPayment = w.id }
                                .background(if (sourceWalletIdForDebtPayment == w.id) Color(0xFF333333) else Color.Transparent)
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = (sourceWalletIdForDebtPayment == w.id), onClick = { sourceWalletIdForDebtPayment = w.id })
                            Text(text = "${w.name} (Rp ${String.format(Locale.US, "%,.0f", w.balance.toDouble()).replace(",", ".")})", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = debtPaymentAmountInput,
                        onValueChange = { debtPaymentAmountInput = it },
                        label = { Text("Nominal Pembayaran", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val srcW = state.wallets.firstOrNull { it.id == sourceWalletIdForDebtPayment }
                        val amt = debtPaymentAmountInput.toDoubleOrNull() ?: 0.0
                        if (srcW != null && amt > 0) {
                            viewModel.onRecordDebtPayment(debt, srcW, amt.toLong())
                            debtPaymentAmountInput = ""
                            showDebtPaymentDialog = null
                        }
                    }
                ) {
                    Text("Bayar", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDebtPaymentDialog = null }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }

    if (showExportCsvDialog) {
        ExportCsvDialog(
            transactions = txList,
            categories = state.categories,
            wallets = state.wallets,
            onDismiss = { showExportCsvDialog = false }
        )
    }
}

data class SliceData(val name: String, val amount: Double, val percent: Float, val color: Color)

@Composable
fun OldWalletManagerScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showReconcileDialog by remember { mutableStateOf<Wallet?>(null) }
    
    var walletName by remember { mutableStateOf("") }
    var walletType by remember { mutableStateOf("Cash") }
    var walletPercent by remember { mutableStateOf("0") }

    var transferAmount by remember { mutableStateOf("") }
    var transferNotes by remember { mutableStateOf("") }
    var sourceWalletId by remember { mutableStateOf(state.wallets.firstOrNull()?.id ?: 0) }
    var destWalletId by remember { mutableStateOf(state.wallets.getOrNull(1)?.id ?: state.wallets.firstOrNull()?.id ?: 0) }

    var reconcileBalance by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfessionalBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Manajemen Dompet",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row {
                IconButton(onClick = { showTransferDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Transfer Antar Dompet",
                        tint = ProfessionalPrimary
                    )
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Tambah Dompet",
                        tint = ProfessionalPrimary
                    )
                }
            }
        }

        val sortedWallets = state.wallets.sortedBy { it.position }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            itemsIndexed(sortedWallets) { index, wallet ->
                val isArchived = wallet.name.startsWith("[Arsip]")
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isArchived) Color(0xFF1F1F1F) else ProfessionalSurface),
                    border = BorderStroke(1.dp, if (isArchived) Color.DarkGray else ProfessionalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wallet.name,
                                    color = if (isArchived) Color.Gray else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(text = "Tipe: ${wallet.type}", color = Color.Gray, fontSize = 12.sp)
                                if (wallet.type == "Savings") {
                                    Text(text = "Auto-Save dari Pendapatan: ${wallet.savingsGoalPercent}%", color = Color(0xFF4CAF50), fontSize = 12.sp)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Rp " + String.format(java.util.Locale.US, "%,.0f", wallet.balance.toDouble()).replace(",", "."),
                                    color = if (isArchived) Color.Gray else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = { viewModel.onDeleteWallet(wallet) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Hapus Dompet",
                                        tint = Color(0xFFFF8A80),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        
                        HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { 
                                        reconcileBalance = String.format(Locale.US, "%.0f", wallet.balance)
                                        showReconcileDialog = wallet 
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Rekonsiliasi", color = ProfessionalPrimary, fontSize = 12.sp)
                                }
                                
                                TextButton(
                                    onClick = {
                                        val newName = if (isArchived) {
                                            wallet.name.replace("[Arsip] ", "").replace("[Arsip]", "").trim()
                                        } else {
                                            "[Arsip] ${wallet.name}"
                                        }
                                        viewModel.onUpdateWallet(wallet.copy(name = newName))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(if (isArchived) "Puluhkan" else "Arsip", color = Color.LightGray, fontSize = 12.sp)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val prevWallet = sortedWallets[index - 1]
                                            viewModel.onUpdateWallet(wallet.copy(position = prevWallet.position))
                                            viewModel.onUpdateWallet(prevWallet.copy(position = wallet.position))
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = "Naik",
                                        tint = if (index > 0) Color.LightGray else Color.DarkGray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < sortedWallets.size - 1) {
                                            val nextWallet = sortedWallets[index + 1]
                                            viewModel.onUpdateWallet(wallet.copy(position = nextWallet.position))
                                            viewModel.onUpdateWallet(nextWallet.copy(position = wallet.position))
                                        }
                                    },
                                    enabled = index < sortedWallets.size - 1,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = "Turun",
                                        tint = if (index < sortedWallets.size - 1) Color.LightGray else Color.DarkGray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Tambah Dompet Baru", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(
                        value = walletName,
                        onValueChange = { walletName = it },
                        label = { Text("Nama Dompet", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Pilih Tipe Dompet:", color = Color.LightGray, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Cash", "ATM", "Savings").forEach { type ->
                            Button(
                                onClick = { walletType = type },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (walletType == type) ProfessionalPrimary else Color.DarkGray
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(type, color = if (walletType == type) Color.Black else Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                    if (walletType == "Savings") {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = walletPercent,
                            onValueChange = { walletPercent = it },
                            label = { Text("Auto-Save % (cth: 10)", color = Color.LightGray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = ProfessionalPrimary,
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (walletName.isNotEmpty()) {
                            val pct = walletPercent.toFloatOrNull() ?: 0f
                            val maxPos = state.wallets.maxOfOrNull { it.position } ?: 0
                            viewModel.onInsertWallet(
                                Wallet(
                                    name = walletName,
                                    type = walletType,
                                    balance = 0L,
                                    savingsGoalPercent = pct,
                                    position = maxPos + 1
                                )
                            )
                            walletName = ""
                            walletPercent = "0"
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Simpan", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }

    if (showTransferDialog) {
        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Transfer Antar Dompet", color = Color.White) },
            text = {
                Column {
                    Text("Pilih Dompet Sumber:", color = Color.LightGray, fontSize = 12.sp)
                    state.wallets.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { sourceWalletId = w.id }
                                .background(if (sourceWalletId == w.id) Color(0xFF333333) else Color.Transparent)
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = (sourceWalletId == w.id), onClick = { sourceWalletId = w.id })
                            Text(text = "${w.name} (Rp ${String.format(java.util.Locale.US, "%,.0f", w.balance.toDouble()).replace(",", ".")})", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Pilih Dompet Tujuan:", color = Color.LightGray, fontSize = 12.sp)
                    state.wallets.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { destWalletId = w.id }
                                .background(if (destWalletId == w.id) Color(0xFF333333) else Color.Transparent)
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = (destWalletId == w.id), onClick = { destWalletId = w.id })
                            Text(text = w.name, color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = transferAmount,
                        onValueChange = { transferAmount = it },
                        label = { Text("Nominal Transfer", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = transferNotes,
                        onValueChange = { transferNotes = it },
                        label = { Text("Keterangan/Catatan", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val fromW = state.wallets.firstOrNull { it.id == sourceWalletId }
                        val toW = state.wallets.firstOrNull { it.id == destWalletId }
                        val amt = transferAmount.toDoubleOrNull() ?: 0.0
                        if (fromW != null && toW != null && fromW.id != toW.id && amt > 0) {
                            viewModel.onTransfer(fromW, toW, amt.toLong(), transferNotes)
                            transferAmount = ""
                            transferNotes = ""
                            showTransferDialog = false
                        }
                    }
                ) {
                    Text("Transfer", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferDialog = false }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }

    showReconcileDialog?.let { wallet ->
        AlertDialog(
            onDismissRequest = { showReconcileDialog = null },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Rekonsiliasi Saldo: ${wallet.name}", color = Color.White) },
            text = {
                Column {
                    Text("Masukkan saldo fisik / riil saat ini. Selisih akan dicatat sebagai penyesuaian otomatis.", color = Color.LightGray, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = reconcileBalance,
                        onValueChange = { reconcileBalance = it },
                        label = { Text("Saldo Riil", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bal = reconcileBalance.toDoubleOrNull()
                        if (bal != null) {
                            viewModel.onReconcile(wallet, bal.toLong())
                            showReconcileDialog = null
                        }
                    }
                ) {
                    Text("Sesuaikan", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReconcileDialog = null }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
fun SavingsGoalScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var goalName by remember { mutableStateOf("") }
    var targetAmount by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf(state.wallets.firstOrNull()?.id ?: 0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfessionalBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Target Tabungan",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Target",
                    tint = ProfessionalPrimary
                )
            }
        }

        FinanceWorkspaceHero(
            icon = Icons.Default.Savings,
            title = "Menabung dengan arah yang jelas",
            subtitle = if (state.allSavingsGoals.isEmpty()) "Buat target pertama untuk memantau progres tabungan." else "${state.allSavingsGoals.size} target aktif · saldo wallet diperbarui otomatis.",
            accent = Color(0xFF34C759),
            actionLabel = "Target baru",
            onAction = { showAddDialog = true }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            if (state.allSavingsGoals.isEmpty()) item {
                FinanceEmptyState(Icons.Default.Savings, "Belum ada target", "Tambahkan tujuan seperti dana darurat atau liburan agar progres terlihat jelas.") { showAddDialog = true }
            }
            items(state.allSavingsGoals) { goal ->
                val matchingWallet = state.wallets.firstOrNull { it.id == goal.savingsWalletId }
                val currentSavings = matchingWallet?.balance ?: 0L
                val progress = if (goal.targetAmount > 0) {
                    (currentSavings.toDouble() / goal.targetAmount.toDouble()).coerceIn(0.0, 1.0).toFloat()
                } else 0f

                Card(
                    colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                    border = BorderStroke(1.dp, ProfessionalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = goal.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(text = "Dompet Terkait: ${matchingWallet?.name ?: "Tidak Ada"}", color = Color.Gray, fontSize = 12.sp)
                            }
                            IconButton(onClick = { viewModel.onDeleteSavingsGoal(goal) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Hapus Target",
                                    tint = Color(0xFFFF8A80),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = ProfessionalPrimary,
                            trackColor = Color.DarkGray,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Terkumpul: Rp " + String.format(java.util.Locale.US, "%,.0f", currentSavings.toDouble()).replace(",", "."),
                                color = Color.LightGray,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Target: Rp " + String.format(java.util.Locale.US, "%,.0f", goal.targetAmount.toDouble()).replace(",", "."),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSavingsTargetSheet(
            wallets = state.wallets,
            onDismiss = { showAddDialog = false },
            onSave = { name, amount, walletId, colorHex ->
                viewModel.onInsertSavingsGoalAndWallet(name, amount.toLong())
                showAddDialog = false
            }
        )
    }
}

@Composable
fun RecurringScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("30") }
    var selectedWalletId by remember { mutableStateOf(state.wallets.firstOrNull()?.id ?: 0) }
    var selectedCategoryId by remember { mutableStateOf(state.categories.firstOrNull()?.id ?: 0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfessionalBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Transaksi Berulang",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Transaksi Berulang",
                    tint = ProfessionalPrimary
                )
            }
        }

        val activeRecurring = state.allRecurring.count { !it.isPaused }
        FinanceWorkspaceHero(
            icon = Icons.Default.Autorenew,
            title = "Otomasi pengeluaran rutin",
            subtitle = "$activeRecurring aktif dari ${state.allRecurring.size} aturan · jeda kapan saja tanpa menghapus histori.",
            accent = Color(0xFF0A84FF),
            actionLabel = "Aturan baru",
            onAction = { showAddDialog = true }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            if (state.allRecurring.isEmpty()) item {
                FinanceEmptyState(Icons.Default.Autorenew, "Belum ada transaksi rutin", "Tambahkan langganan, tagihan, atau setoran otomatis.") { showAddDialog = true }
            }
            items(state.allRecurring) { rec ->
                val matchingWallet = state.wallets.firstOrNull { it.id == rec.walletId }
                val matchingCategory = state.categories.firstOrNull { it.id == rec.categoryId }

                Card(
                    colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                    border = BorderStroke(1.dp, ProfessionalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = rec.description, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(text = "Kategori: ${matchingCategory?.name ?: "Lainnya"}", color = Color.Gray, fontSize = 12.sp)
                            Text(text = "Dompet: ${matchingWallet?.name ?: "Lainnya"}", color = Color.Gray, fontSize = 12.sp)
                            AssistChip(
                                onClick = { viewModel.onToggleRecurringPaused(rec) },
                                label = { Text(if (rec.isPaused) "Dijeda" else "Aktif") },
                                leadingIcon = { Icon(if (rec.isPaused) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(14.dp)) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (rec.isPaused) Color(0xFF3A3A3C) else Color(0xFF0A84FF).copy(alpha = .18f),
                                    labelColor = if (rec.isPaused) Color.LightGray else Color(0xFF64B5F6)
                                )
                            )
                            Text(text = "Setiap ${rec.frequencyDays} hari", color = ProfessionalPrimary, fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Rp " + String.format(java.util.Locale.US, "%,.0f", rec.amount.toDouble()).replace(",", "."),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = { viewModel.onTriggerRecurringManual(rec) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Jalankan sekarang", tint = ProfessionalPrimary, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { viewModel.onDeleteRecurring(rec) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Hapus Transaksi Berulang",
                                    tint = Color(0xFFFF8A80),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Tambah Transaksi Berulang", color = Color.White) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Deskripsi (cth: Langganan Netflix)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Nominal (cth: 150000)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = frequency,
                        onValueChange = { frequency = it },
                        label = { Text("Frekuensi Hari (cth: 30)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Pilih Dompet:", color = Color.LightGray, fontSize = 12.sp)
                    state.wallets.forEach { wallet ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedWalletId = wallet.id }
                                .background(if (selectedWalletId == wallet.id) Color(0xFF333333) else Color.Transparent)
                                .padding(vertical = 4.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (selectedWalletId == wallet.id),
                                onClick = { selectedWalletId = wallet.id },
                                colors = RadioButtonDefaults.colors(selectedColor = ProfessionalPrimary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = wallet.name, color = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Pilih Kategori:", color = Color.LightGray, fontSize = 12.sp)
                    state.categories.forEach { category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCategoryId = category.id }
                                .background(if (selectedCategoryId == category.id) Color(0xFF333333) else Color.Transparent)
                                .padding(vertical = 4.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (selectedCategoryId == category.id),
                                onClick = { selectedCategoryId = category.id },
                                colors = RadioButtonDefaults.colors(selectedColor = ProfessionalPrimary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = category.name, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: 0.0
                        val freq = frequency.toIntOrNull() ?: 30
                        if (desc.isNotEmpty() && amt > 0) {
                            viewModel.onInsertRecurring(
                                RecurringTransaction(
                                    type = "Pengeluaran",
                                    walletId = selectedWalletId,
                                    categoryId = selectedCategoryId,
                                    amount = amt.toLong(),
                                    description = desc,
                                    frequencyDays = freq
                                )
                            )
                            desc = ""
                            amount = ""
                            frequency = "30"
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Simpan", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
fun DebtScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var billAmount by remember { mutableStateOf("") }
    var installment by remember { mutableStateOf("") }
    var dueDay by remember { mutableStateOf("15") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfessionalBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Utang & Cicilan",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Cicilan",
                    tint = ProfessionalPrimary
                )
            }
        }

        val outstandingDebt = state.allDebts.sumOf { (it.totalBill - it.paidSoFar).coerceAtLeast(0L) }
        FinanceWorkspaceHero(
            icon = Icons.Default.CreditCard,
            title = "Kendalikan cicilan",
            subtitle = "Sisa total ${formatFinanceRupiah(outstandingDebt)} · tenggat dan prediksi pelunasan selalu terlihat.",
            accent = Color(0xFFFF9F0A),
            actionLabel = "Tambah cicilan",
            onAction = { showAddDialog = true }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            if (state.allDebts.isEmpty()) item {
                FinanceEmptyState(Icons.Default.CreditCard, "Tidak ada utang aktif", "Catat cicilan untuk memantau sisa tagihan dan estimasi pelunasan.") { showAddDialog = true }
            }
            items(state.allDebts) { debt ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
                    border = BorderStroke(1.dp, ProfessionalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = debt.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            IconButton(onClick = { viewModel.onDeleteDebt(debt) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Hapus Cicilan",
                                    tint = Color(0xFFFF8A80),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        val remaining = (debt.totalBill - debt.paidSoFar).coerceAtLeast(0L)
                        LinearProgressIndicator(
                            progress = { if (debt.totalBill > 0) (debt.paidSoFar.toFloat() / debt.totalBill).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            color = Color(0xFFFF9F0A), trackColor = Color.DarkGray
                        )
                        Text(text = "Sisa Tagihan: ${formatFinanceRupiah(remaining)}", color = Color.LightGray, fontSize = 13.sp)
                        Text(text = "Cicilan Bulanan: Rp " + String.format(java.util.Locale.US, "%,.0f", debt.monthlyInstallment.toDouble()).replace(",", "."), color = Color.Gray, fontSize = 12.sp)
                        Text(text = "Jatuh Tempo: Setiap tanggal ${debt.dueDay}", color = ProfessionalPrimary, fontSize = 12.sp)
                        
                        val monthsRemaining = if (debt.monthlyInstallment > 0) {
                            Math.ceil((debt.totalBill - debt.paidSoFar).toDouble() / debt.monthlyInstallment.toDouble()).toInt()
                        } else 1
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Prediksi Lunas: $monthsRemaining Bulan lagi meow!",
                            color = Color(0xFF4CAF50),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Tambah Utang & Cicilan", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Utang (cth: Cicilan Laptop)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = billAmount,
                        onValueChange = { billAmount = it },
                        label = { Text("Total Tagihan (cth: 12000000)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = installment,
                        onValueChange = { installment = it },
                        label = { Text("Cicilan Bulanan (cth: 1000000)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { dueDay = it },
                        label = { Text("Tanggal Jatuh Tempo (1..31)", color = Color.LightGray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ProfessionalPrimary,
                            unfocusedBorderColor = Color.Gray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val billAmt = billAmount.toDoubleOrNull() ?: 0.0
                        val inst = installment.toDoubleOrNull() ?: 0.0
                        val day = dueDay.toIntOrNull() ?: 15
                        if (name.isNotEmpty() && billAmt > 0) {
                            viewModel.onInsertDebt(
                                Debt(
                                    name = name,
                                    icon = "credit_card",
                                    totalBill = billAmt.toLong(),
                                    monthlyInstallment = inst.toLong(),
                                    dueDay = day
                                )
                            )
                            name = ""
                            billAmount = ""
                            installment = ""
                            dueDay = "15"
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Simpan", color = ProfessionalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
fun ProgressItem(title: String, current: Double, total: Double, progressColor: Color) {
    val pct = if (total > 0) (current / total).coerceIn(0.0, 1.0).toFloat() else 0f
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, color = Color.LightGray, fontSize = 12.sp)
            Text(
                text = "${String.format(java.util.Locale.US, "%,.0f", current).replace(",", ".")} / ${String.format(java.util.Locale.US, "%,.0f", total).replace(",", ".")} (${String.format(java.util.Locale.US, "%.0f", pct * 100)}%)",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { pct },
            color = progressColor,
            trackColor = Color.DarkGray,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

private fun formatFinanceRupiah(value: Long): String =
    "Rp " + String.format(Locale.US, "%,.0f", value.toDouble()).replace(",", ".")

@Composable
private fun FinanceWorkspaceHero(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = .14f)),
        border = BorderStroke(1.dp, accent.copy(alpha = .45f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = accent.copy(alpha = .22f), shape = CircleShape) {
                Icon(icon, null, tint = accent, modifier = Modifier.padding(11.dp).size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = Color.LightGray, fontSize = 12.sp, lineHeight = 17.sp)
            }
            TextButton(onClick = onAction) { Text(actionLabel, color = accent, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun FinanceEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 44.dp, start = 28.dp, end = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(color = ProfessionalPrimary.copy(alpha = .14f), shape = CircleShape) {
            Icon(icon, null, tint = ProfessionalPrimary, modifier = Modifier.padding(16.dp).size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        Text(description, color = Color.Gray, textAlign = TextAlign.Center, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary, contentColor = Color.Black)) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tambahkan", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun DailyExpenseBarChart(
    transactions: List<TransactionEntity>,
    modifier: Modifier = Modifier
) {
    var selectedRange by remember { mutableStateOf("7 Hari") }
    var selectedBarIndex by remember { mutableStateOf<Int?>(null) }

    val daysCount = when (selectedRange) {
        "7 Hari" -> 7
        "14 Hari" -> 14
        "30 Hari" -> 30
        else -> 7
    }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val labelFormat = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    val fullDateFormat = remember { SimpleDateFormat("d MMMM yyyy", Locale("id", "ID")) }

    val expenseTxs = remember(transactions) {
        transactions.filter { it.type == "Pengeluaran" }
    }

    val dailyData = remember(expenseTxs, daysCount) {
        val now = System.currentTimeMillis()
        val result = mutableListOf<DailyExpenseData>()

        for (i in (daysCount - 1) downTo 0) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -i)
            }
            val dateStr = dateFormat.format(cal.time)
            val displayLabel = labelFormat.format(cal.time)
            val fullDateLabel = fullDateFormat.format(cal.time)

            val dayTxs = expenseTxs.filter { tx ->
                dateFormat.format(Date(tx.timestamp)) == dateStr
            }
            val sum = dayTxs.sumOf { it.amount }
            result.add(
                DailyExpenseData(
                    dateStr = dateStr,
                    label = displayLabel,
                    fullDateLabel = fullDateLabel,
                    amount = sum,
                    count = dayTxs.size
                )
            )
        }
        result
    }

    val maxAmount = remember(dailyData) {
        val max = dailyData.maxOfOrNull { it.amount } ?: 0L
        if (max == 0L) 100000L else max
    }
    val totalPeriodExpense = remember(dailyData) { dailyData.sumOf { it.amount } }
    val avgDailyExpense = remember(dailyData, totalPeriodExpense) {
        if (dailyData.isNotEmpty()) totalPeriodExpense / dailyData.size else 0L
    }
    val peakDay = remember(dailyData) { dailyData.maxByOrNull { it.amount } }

    Card(
        colors = CardDefaults.cardColors(containerColor = ProfessionalSurface),
        border = BorderStroke(1.dp, ProfessionalBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Ringkasan Pengeluaran Harian",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Grafik batang harian (Recharts style)",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("7 Hari", "14 Hari", "30 Hari").forEach { range ->
                        val isSelected = selectedRange == range
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) ProfessionalPrimary else Color(0xFF2C2C2E))
                                .clickable {
                                    selectedRange = range
                                    selectedBarIndex = null
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = range,
                                color = if (isSelected) Color.Black else Color.LightGray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Summary Stats Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF252528), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Column {
                        Text("Total Periode", color = Color.Gray, fontSize = 10.sp)
                        Text(
                            "Rp ${formatRupiahShort(totalPeriodExpense)}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF252528), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Column {
                        Text("Rata-rata/Hari", color = Color.Gray, fontSize = 10.sp)
                        Text(
                            "Rp ${formatRupiahShort(avgDailyExpense)}",
                            color = Color(0xFFFFB300),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF252528), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Column {
                        Text("Puncak Harian", color = Color.Gray, fontSize = 10.sp)
                        Text(
                            "Rp ${formatRupiahShort(peakDay?.amount ?: 0L)}",
                            color = Color(0xFFFF453A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Active Tooltip Card
            val activeItem = selectedBarIndex?.let { dailyData.getOrNull(it) }
            if (activeItem != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2C2E)),
                    border = BorderStroke(1.dp, ProfessionalPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(activeItem.fullDateLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("${activeItem.count} transaksi pengeluaran", color = Color.Gray, fontSize = 10.sp)
                        }
                        Text(
                            "Rp ${String.format(Locale.US, "%,d", activeItem.amount).replace(",", ".")}",
                            color = ProfessionalPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // Recharts-style Bar Chart Component
            if (totalPeriodExpense == 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(Color(0xFF1E1E20), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Belum ada pengeluaran pada rentang $selectedRange",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(Color(0xFF1C1C1E), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    // Y-Axis Gridlines
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(1.0f, 0.66f, 0.33f, 0.0f).forEach { ratio ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatRupiahShort((maxAmount * ratio).toLong()),
                                    color = Color.DarkGray,
                                    fontSize = 8.sp,
                                    modifier = Modifier.width(36.dp)
                                )
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = Color(0xFF2C2C2E),
                                    thickness = 0.8.dp
                                )
                            }
                        }
                    }

                    // Bars Container
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 38.dp, bottom = 20.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        dailyData.forEachIndexed { index, item ->
                            val isSelected = selectedBarIndex == index
                            val barRatio = (item.amount.toFloat() / maxAmount.toFloat()).coerceIn(0.02f, 1f)
                            val isPeak = peakDay?.dateStr == item.dateStr && item.amount > 0

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable {
                                        selectedBarIndex = if (selectedBarIndex == index) null else index
                                    },
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (isPeak && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .background(Color(0xFFFF453A), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (daysCount > 14) 0.6f else 0.5f)
                                        .fillMaxHeight(barRatio)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            when {
                                                isSelected -> ProfessionalPrimary
                                                isPeak -> Color(0xFFFF5252)
                                                item.amount > 0 -> Color(0xFFFF8A80)
                                                else -> Color(0xFF2A2A2D)
                                            }
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.dp,
                                            color = if (isSelected) Color.White else Color.Transparent,
                                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                        )
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = item.label,
                                    color = if (isSelected) ProfessionalPrimary else Color.Gray,
                                    fontSize = if (daysCount > 14) 8.sp else 9.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

data class DailyExpenseData(
    val dateStr: String,
    val label: String,
    val fullDateLabel: String,
    val amount: Long,
    val count: Int
)

fun formatRupiahShort(amount: Long): String {
    return when {
        amount >= 1_000_000_000 -> String.format(Locale.US, "%.1fB", amount / 1_000_000_000.0)
        amount >= 1_000_000 -> String.format(Locale.US, "%.1fJt", amount / 1_000_000.0)
        amount >= 1_000 -> String.format(Locale.US, "%.0fRb", amount / 1_000.0)
        else -> amount.toString()
    }
}

@Composable
fun ExportCsvDialog(
    transactions: List<TransactionEntity>,
    categories: List<Category>,
    wallets: List<Wallet>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }

    val csvText = remember(transactions, categories, wallets) {
        val catMap = categories.associateBy { it.id }
        val walMap = wallets.associateBy { it.id }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        val sb = java.lang.StringBuilder()
        sb.append("ID,Tanggal,Jam,Tipe,Deskripsi,Jumlah (Rp),Kategori,Dompet,Catatan\n")

        transactions.forEach { tx ->
            val date = Date(tx.timestamp)
            val dateStr = dateFormat.format(date)
            val timeStr = timeFormat.format(date)
            val catName = catMap[tx.categoryId]?.name ?: "Lainnya"
            val walName = walMap[tx.walletId]?.name ?: "Dompet"
            val descClean = tx.description.replace("\"", "\"\"")

            sb.append("\"${tx.id}\",")
                .append("\"$dateStr\",")
                .append("\"$timeStr\",")
                .append("\"${tx.type}\",")
                .append("\"$descClean\",")
                .append("${tx.amount},")
                .append("\"$catName\",")
                .append("\"$walName\",")
                .append("\"${tx.quantity}\"\n")
        }
        sb.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E20),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Download, contentDescription = null, tint = ProfessionalPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ekspor Riwayat Transaksi (CSV)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Total ${transactions.size} data transaksi siap diekspor ke format CSV untuk catatan pribadi atau analisis Excel/Google Sheets.",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("Pratinjau Format CSV:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(Color(0xFF141416), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = csvText.take(1000) + (if (csvText.length > 1000) "\n... [${csvText.length - 1000} karakter lainnya]" else ""),
                        color = Color(0xFF30D158),
                        fontSize = 10.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }

                if (exportStatusMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = exportStatusMessage!!,
                        color = ProfessionalPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val sendIntent = android.content.Intent().apply {
                                action = android.content.Intent.ACTION_SEND
                                putExtra(android.content.Intent.EXTRA_TEXT, csvText)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Ekspor Transaksi Keuangan.csv")
                                type = "text/csv"
                            }
                            val shareIntent = android.content.Intent.createChooser(sendIntent, "Bagikan Data CSV")
                            context.startActivity(shareIntent)
                            exportStatusMessage = "Membuka menu kirim/bagikan file CSV..."
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan / Kirim File CSV", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Transaction CSV", csvText)
                            clipboard.setPrimaryClip(clip)
                            android.widget.Toast.makeText(context, "Data CSV berhasil disalin ke Clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                            exportStatusMessage = "Data CSV disalin ke clipboard! Siap dipaste ke Excel."
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.Gray),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Salin Teks CSV ke Clipboard", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = Color.LightGray)
            }
        }
    )
}

data class BudgetWarningData(
    val title: String,
    val spent: Long,
    val limit: Long,
    val percent: Int,
    val warningThreshold: Int
)
