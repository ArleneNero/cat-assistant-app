package com.example.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import com.example.data.local.Wallet
import com.example.data.local.TransactionEntity
import com.example.data.local.Category
import com.example.data.local.SavingsGoal
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FinanceColors {
    val background = Color(0xFF000000)
    val surface = Color(0xFF1C1C1E)
    val surfaceHigh = Color(0xFF2C2C2E)
    val divider = Color(0xFF3A3A3C)
    val textPrimary = Color(0xFFFFFFFF)
    val textSecondary = Color(0xFF8E8E93)
    val accent = Color(0xFFFF8C00) // oranye Cat Assistant
    val income = Color(0xFF30D158) // hijau
    val expense = Color(0xFFFF453A) // merah
    val savings = Color(0xFF0A84FF) // biru
    val investment = Color(0xFFBF5AF2) // ungu
}

enum class WalletType(val color: Color, val label: String) {
    CASH(FinanceColors.income, "Cash"),
    ATM(FinanceColors.savings, "ATM"),
    E_WALLET(FinanceColors.accent, "E-Wallet"),
    SAVINGS(FinanceColors.savings, "Savings"),
    INVESTMENT(FinanceColors.investment, "Investasi");

    companion object {
        fun fromString(type: String): WalletType {
            return when (type.lowercase(Locale.US)) {
                "cash" -> CASH
                "atm" -> ATM
                "e-wallet", "ewallet" -> E_WALLET
                "savings", "tabungan" -> SAVINGS
                "investment", "investasi" -> INVESTMENT
                else -> CASH
            }
        }
    }
}

fun getCategoryEmoji(categoryName: String): String {
    return when (categoryName.lowercase(Locale.US)) {
        "makanan", "minuman", "food", "beverage" -> "🍔"
        "transportasi", "transport", "ojek" -> "🚗"
        "belanja", "shopping", "baju" -> "🛍️"
        "hiburan", "entertainment", "rekreasi" -> "🎬"
        "kesehatan", "health", "obat" -> "💊"
        "tagihan", "bills", "listrik", "air" -> "💵"
        "investasi", "investment" -> "📈"
        "tabungan", "savings" -> "🐷"
        "gaji", "salary", "pendapatan", "income" -> "💰"
        else -> "🐾"
    }
}

fun getGroupedDateString(timestamp: Long): String {
    val sdf = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))
    return sdf.format(Date(timestamp))
}

@Composable
fun WalletCard(
    wallet: Wallet,
    onClick: () -> Unit
) {
    val walletType = WalletType.fromString(wallet.type)
    val gradient = Brush.horizontalGradient(
        colors = listOf(walletType.color, walletType.color.copy(alpha = 0.6f))
    )
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .testTag("wallet_card_${wallet.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(gradient)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = wallet.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = FinanceColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Text(
                    text = "Rp " + String.format(Locale.US, "%,.0f", wallet.balance.toDouble()).replace(",", "."),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = FinanceColors.textPrimary
                )
                
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(walletType.color.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = walletType.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = walletType.color,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun AddWalletCard(
    onClick: () -> Unit
) {
    val strokePattern = remember {
        Stroke(
            width = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )
    }
    val dividerColor = FinanceColors.divider
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Transparent)
            .drawBehind {
                drawRoundRect(
                    color = dividerColor,
                    style = strokePattern,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                )
            }
            .clickable(onClick = onClick)
            .testTag("add_wallet_card"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Tambah Pocket",
                tint = FinanceColors.textSecondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tambah",
                style = MaterialTheme.typography.labelMedium,
                color = FinanceColors.textSecondary
            )
        }
    }
}

@Composable
fun WalletGrid(
    wallets: List<Wallet>,
    onWalletClick: (Wallet) -> Unit,
    onAddWalletClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(wallets) { wallet ->
            WalletCard(wallet = wallet, onClick = { onWalletClick(wallet) })
        }
        item {
            AddWalletCard(onClick = onAddWalletClick)
        }
    }
}

@Composable
fun QuickActionRow(
    onTransferClick: () -> Unit,
    onTopUpClick: () -> Unit,
    onPayClick: () -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickActionButton(
            icon = Icons.Default.SwapHoriz,
            label = "Transfer",
            onClick = onTransferClick
        )
        QuickActionButton(
            icon = Icons.Default.AddCard,
            label = "Top Up",
            onClick = onTopUpClick
        )
        QuickActionButton(
            icon = Icons.Default.Payment,
            label = "Bayar",
            onClick = onPayClick
        )
        QuickActionButton(
            icon = Icons.Default.History,
            label = "Riwayat",
            onClick = onHistoryClick
        )
    }
}

@Composable
fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(FinanceColors.surfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = FinanceColors.accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = FinanceColors.textSecondary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionTypeDropdown(
    selectedType: String,
    onTypeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedType,
            onValueChange = {},
            leadingIcon = {
                val color = if (selectedType == "Pemasukan") FinanceColors.income else FinanceColors.expense
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = FinanceColors.surface,
                unfocusedContainerColor = FinanceColors.surface,
                focusedBorderColor = FinanceColors.accent,
                unfocusedBorderColor = FinanceColors.divider,
                focusedTextColor = FinanceColors.textPrimary,
                unfocusedTextColor = FinanceColors.textPrimary
            ),
            modifier = Modifier
                .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryEditable, true)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(FinanceColors.surfaceHigh)
        ) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(FinanceColors.income)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pemasukan", color = FinanceColors.textPrimary)
                    }
                },
                onClick = {
                    onTypeSelected("Pemasukan")
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(FinanceColors.expense)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pengeluaran", color = FinanceColors.textPrimary)
                    }
                },
                onClick = {
                    onTypeSelected("Pengeluaran")
                    expanded = false
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSavingsTargetSheet(
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onSave: (name: String, targetAmount: Double, walletId: Int, colorHex: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetAmountInput by remember { mutableStateOf("") }
    val pickerColors = remember {
        listOf(
            FinanceColors.accent,
            FinanceColors.income,
            FinanceColors.savings,
            FinanceColors.investment,
            Color(0xFFFFD600),
            Color(0xFF00C7BE)
        )
    }
    var selectedColor by remember { mutableStateOf(pickerColors[0]) }
    var selectedWalletId by remember { mutableStateOf(wallets.firstOrNull()?.id ?: 0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = FinanceColors.surfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = FinanceColors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Target Tabungan Baru 🐾",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                label = { Text("Nama Target Pocket") },
                supportingText = { Text("${name.length}/30") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = targetAmountInput,
                onValueChange = { targetAmountInput = it.filter { char -> char.isDigit() } },
                label = { Text("Target Nominal") },
                prefix = { Text("Rp ", color = FinanceColors.textPrimary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Text(
                text = "Personalisasi Warna",
                style = MaterialTheme.typography.labelLarge,
                color = FinanceColors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pickerColors.forEach { color ->
                    val isSelected = color == selectedColor
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.dp, Color.White, CircleShape)
                                } else Modifier
                            )
                            .clickable { selectedColor = color }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val targetAmount = targetAmountInput.toDoubleOrNull() ?: 0.0
            val isValid = name.isNotBlank() && targetAmount > 0.0
            Button(
                onClick = {
                    if (isValid) {
                        val hexColor = String.format("#%06X", 0xFFFFFF and selectedColor.toArgb())
                        onSave(name, targetAmount, selectedWalletId, hexColor)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinanceColors.accent,
                    disabledContainerColor = FinanceColors.divider
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Simpan Target",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isValid) Color.Black else FinanceColors.textSecondary
                )
            }
        }
    }
}

@Composable
fun TransactionItem(
    tx: TransactionEntity,
    category: Category?,
    wallet: Wallet?,
    modifier: Modifier = Modifier
) {
    val isIncome = tx.type == "Pemasukan"
    val color = if (isIncome) FinanceColors.income else FinanceColors.expense
    val emoji = getCategoryEmoji(category?.name ?: "")
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = emoji,
                    fontSize = 20.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = FinanceColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${category?.name ?: "Transfer/Lainnya"} • ${wallet?.name ?: "Dompet"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FinanceColors.textSecondary
                )
            }
        }
        
        Text(
            text = (if (isIncome) "+Rp " else "-Rp ") + String.format(Locale.US, "%,.0f", tx.amount.toDouble()).replace(",", "."),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWalletSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, type: String, initialBalance: Double, color: Color) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var initialBalanceInput by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("Cash") }
    val pickerColors = remember {
        listOf(
            FinanceColors.income,
            FinanceColors.savings,
            FinanceColors.accent,
            FinanceColors.investment,
            Color(0xFFFFD600),
            Color(0xFF00C7BE)
        )
    }
    var selectedColor by remember { mutableStateOf(pickerColors[0]) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = FinanceColors.surfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = FinanceColors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Tambah Pocket Baru 🏦",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = FinanceColors.surface)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(selectedColor)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (name.isNotBlank()) name else "Nama Pocket",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceColors.textSecondary
                        )
                        val bal = initialBalanceInput.toDoubleOrNull() ?: 0.0
                        Text(
                            text = "Rp " + String.format(Locale.US, "%,.0f", bal).replace(",", "."),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = FinanceColors.textPrimary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                label = { Text("Nama Pocket") },
                supportingText = { Text("${name.length}/30") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = initialBalanceInput,
                onValueChange = { initialBalanceInput = it.filter { char -> char.isDigit() } },
                label = { Text("Saldo Awal") },
                prefix = { Text("Rp ", color = FinanceColors.textPrimary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Text(
                text = "Tipe Pocket",
                style = MaterialTheme.typography.labelLarge,
                color = FinanceColors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Cash", "ATM", "E-Wallet", "Savings", "Investment").forEach { type ->
                    val isSelected = selectedType == type
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) FinanceColors.accent else FinanceColors.surface)
                            .clickable { selectedType = type }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = type,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) Color.Black else FinanceColors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = "Pilih Warna Pocket",
                style = MaterialTheme.typography.labelLarge,
                color = FinanceColors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pickerColors.forEach { color ->
                    val isSelected = color == selectedColor
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.dp, Color.White, CircleShape)
                                } else Modifier
                            )
                            .clickable { selectedColor = color }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val balance = initialBalanceInput.toDoubleOrNull() ?: 0.0
            val isValid = name.isNotBlank() && initialBalanceInput.isNotBlank()
            Button(
                onClick = {
                    if (isValid) {
                        onSave(name, selectedType, balance, selectedColor)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinanceColors.accent,
                    disabledContainerColor = FinanceColors.divider
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Simpan Pocket",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isValid) Color.Black else FinanceColors.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopUpSheet(
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (Wallet, Double) -> Unit
) {
    var selectedWallet by remember { mutableStateOf(wallets.firstOrNull()) }
    var amountInput by remember { mutableStateOf("") }
    var showWalletSelect by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = FinanceColors.surfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = FinanceColors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Top Up Pocket ⚡",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )

            val selectedWalletSnapshot = selectedWallet
            if (selectedWalletSnapshot != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showWalletSelect = !showWalletSelect },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                    border = BorderStroke(1.dp, FinanceColors.divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Ke Pocket", style = MaterialTheme.typography.labelSmall, color = FinanceColors.textSecondary)
                            Text(text = selectedWalletSnapshot.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = FinanceColors.textPrimary)
                        }
                        Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "Ubah Pocket", tint = FinanceColors.textSecondary)
                    }
                }
                
                if (showWalletSelect) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                        border = BorderStroke(1.dp, FinanceColors.divider)
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            wallets.forEach { wallet ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedWallet = wallet
                                            showWalletSelect = false
                                        }
                                        .padding(12.dp)
                                ) {
                                    Text(text = wallet.name, color = FinanceColors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it.filter { char -> char.isDigit() } },
                label = { Text("Jumlah Top Up") },
                prefix = { Text("Rp ", color = FinanceColors.textPrimary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            val amount = amountInput.toDoubleOrNull() ?: 0.0
            val isValid = selectedWalletSnapshot != null && amount > 0.0
            Button(
                onClick = {
                    selectedWalletSnapshot?.takeIf { isValid }?.let { onConfirm(it, amount) }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinanceColors.accent,
                    disabledContainerColor = FinanceColors.divider
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Top Up Sekarang",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isValid) Color.Black else FinanceColors.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferSheet(
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (from: Wallet, to: Wallet, amount: Double, notes: String) -> Unit
) {
    var fromWallet by remember { mutableStateOf(wallets.firstOrNull()) }
    var toWallet by remember { mutableStateOf(wallets.getOrNull(1) ?: wallets.firstOrNull()) }
    var amountInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var showFromSelect by remember { mutableStateOf(false) }
    var showToSelect by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = FinanceColors.surfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = FinanceColors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Pindah Dana Antar Pocket 🔄",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )

            if (fromWallet != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showFromSelect = !showFromSelect },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                    border = BorderStroke(1.dp, FinanceColors.divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Dari Pocket (Sumber)", style = MaterialTheme.typography.labelSmall, color = FinanceColors.textSecondary)
                            Text(text = fromWallet?.name.orEmpty(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = FinanceColors.textPrimary)
                            Text(text = "Saldo: Rp " + String.format(Locale.US, "%,.0f", (fromWallet?.balance ?: 0L).toDouble()).replace(",", "."), style = MaterialTheme.typography.labelSmall, color = FinanceColors.accent)
                        }
                        Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "Ubah", tint = FinanceColors.textSecondary)
                    }
                }
                if (showFromSelect) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                        border = BorderStroke(1.dp, FinanceColors.divider)
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            wallets.forEach { wallet ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            fromWallet = wallet
                                            showFromSelect = false
                                        }
                                        .padding(12.dp)
                                ) {
                                    Text(text = wallet.name, color = FinanceColors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (toWallet != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showToSelect = !showToSelect },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                    border = BorderStroke(1.dp, FinanceColors.divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Ke Pocket (Tujuan)", style = MaterialTheme.typography.labelSmall, color = FinanceColors.textSecondary)
                            Text(text = toWallet?.name.orEmpty(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = FinanceColors.textPrimary)
                        }
                        Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "Ubah", tint = FinanceColors.textSecondary)
                    }
                }
                if (showToSelect) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                        border = BorderStroke(1.dp, FinanceColors.divider)
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            wallets.forEach { wallet ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            toWallet = wallet
                                            showToSelect = false
                                        }
                                        .padding(12.dp)
                                ) {
                                    Text(text = wallet.name, color = FinanceColors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it.filter { char -> char.isDigit() } },
                label = { Text("Jumlah Transfer") },
                prefix = { Text("Rp ", color = FinanceColors.textPrimary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan (Opsional)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            val amount = amountInput.toDoubleOrNull() ?: 0.0
            val sourceSnapshot = fromWallet
            val destinationSnapshot = toWallet
            val isValid = sourceSnapshot != null && destinationSnapshot != null && sourceSnapshot.id != destinationSnapshot.id && amount > 0.0 && amount <= sourceSnapshot.balance
            Button(
                onClick = {
                    if (isValid && sourceSnapshot != null && destinationSnapshot != null) {
                        onConfirm(sourceSnapshot, destinationSnapshot, amount, notes)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinanceColors.accent,
                    disabledContainerColor = FinanceColors.divider
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Kirim Sekarang",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isValid) Color.Black else FinanceColors.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaySheet(
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (Wallet, Double, String) -> Unit
) {
    var selectedWallet by remember { mutableStateOf(wallets.firstOrNull()) }
    var amountInput by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showWalletSelect by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = FinanceColors.surfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = FinanceColors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Bayar / Pengeluaran 💸",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )

            val paymentWalletSnapshot = selectedWallet
            if (paymentWalletSnapshot != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showWalletSelect = !showWalletSelect },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                    border = BorderStroke(1.dp, FinanceColors.divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Bayar Menggunakan Pocket", style = MaterialTheme.typography.labelSmall, color = FinanceColors.textSecondary)
                            Text(text = paymentWalletSnapshot.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = FinanceColors.textPrimary)
                            Text(text = "Saldo: Rp " + String.format(Locale.US, "%,.0f", paymentWalletSnapshot.balance.toDouble()).replace(",", "."), style = MaterialTheme.typography.labelSmall, color = FinanceColors.accent)
                        }
                        Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "Ubah Pocket", tint = FinanceColors.textSecondary)
                    }
                }
                if (showWalletSelect) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                        border = BorderStroke(1.dp, FinanceColors.divider)
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            wallets.forEach { wallet ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedWallet = wallet
                                            showWalletSelect = false
                                        }
                                        .padding(12.dp)
                                ) {
                                    Text(text = wallet.name, color = FinanceColors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Keperluan / Pembayaran") },
                placeholder = { Text("Contoh: Bayar listrik, belanja bulanan") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it.filter { char -> char.isDigit() } },
                label = { Text("Jumlah Nominal") },
                prefix = { Text("Rp ", color = FinanceColors.textPrimary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FinanceColors.accent,
                    unfocusedBorderColor = FinanceColors.divider,
                    focusedLabelColor = FinanceColors.accent,
                    unfocusedLabelColor = FinanceColors.textSecondary,
                    focusedTextColor = FinanceColors.textPrimary,
                    unfocusedTextColor = FinanceColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            val amount = amountInput.toDoubleOrNull() ?: 0.0
            val isValid = paymentWalletSnapshot != null && description.isNotBlank() && amount > 0.0 && amount <= paymentWalletSnapshot.balance
            Button(
                onClick = {
                    paymentWalletSnapshot?.takeIf { isValid }?.let { onConfirm(it, amount, description) }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FinanceColors.accent,
                    disabledContainerColor = FinanceColors.divider
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Simpan Pengeluaran",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isValid) Color.Black else FinanceColors.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletDetailSheet(
    wallet: Wallet,
    onDismiss: () -> Unit,
    onAddMoney: () -> Unit,
    onMoveMoney: () -> Unit,
    onTransferPay: () -> Unit,
    onDelete: () -> Unit
) {
    val walletType = WalletType.fromString(wallet.type)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = FinanceColors.surfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = FinanceColors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(walletType.color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = null,
                    tint = walletType.color,
                    modifier = Modifier.size(28.dp)
                )
            }
            
            Text(
                text = wallet.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )
            
            Text(
                text = "Tipe Pocket: ${walletType.label}",
                style = MaterialTheme.typography.bodyMedium,
                color = FinanceColors.textSecondary
            )
            
            Text(
                text = "Rp " + String.format(Locale.US, "%,.0f", wallet.balance.toDouble()).replace(",", "."),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = FinanceColors.textPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickActionButton(
                    icon = Icons.Default.AddCard,
                    label = "Add Money",
                    onClick = onAddMoney
                )
                QuickActionButton(
                    icon = Icons.Default.SwapHoriz,
                    label = "Move Money",
                    onClick = onMoveMoney
                )
                QuickActionButton(
                    icon = Icons.Default.Payment,
                    label = "Transfer & Pay",
                    onClick = onTransferPay
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.expense),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Hapus Pocket", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    var showAddWalletSheet by remember { mutableStateOf(false) }
    var showAddSavingsSheet by remember { mutableStateOf(false) }
    var showTopUpSheet by remember { mutableStateOf(false) }
    var showTransferSheet by remember { mutableStateOf(false) }
    var showPaySheet by remember { mutableStateOf(false) }
    var showReconcileSheet by remember { mutableStateOf<Wallet?>(null) }
    var selectedDetailWallet by remember { mutableStateOf<Wallet?>(null) }

    val txList = remember(state.activeRoom.id, state.wallets, state.allBudgets, state.allDebts, state.allSavingsGoals) {
        viewModel.getTransactionsForRoom(state.activeRoom.id)
    }

    val totalBalance = remember(state.wallets) { state.wallets.sumOf { it.balance } }
    var hideBalance by remember { mutableStateOf(false) }

    val groupedTransactions = remember(txList) {
        txList.groupBy { getGroupedDateString(it.timestamp) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = FinanceColors.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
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
                                contentDescription = "Kembali",
                                tint = FinanceColors.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "My Assets 🐾",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = FinanceColors.textPrimary
                        )
                    }

                    IconButton(onClick = { hideBalance = !hideBalance }) {
                        Icon(
                            imageVector = if (hideBalance) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Sembunyikan Saldo",
                            tint = FinanceColors.textSecondary
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceColors.surface),
                    border = BorderStroke(1.dp, FinanceColors.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Total Saldo",
                            style = MaterialTheme.typography.labelMedium,
                            color = FinanceColors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (hideBalance) "Rp ••••••••" else "Rp " + String.format(Locale.US, "%,.0f", totalBalance.toDouble()).replace(",", "."),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = FinanceColors.textPrimary
                        )
                    }
                }
            }

            item {
                QuickActionRow(
                    onTransferClick = { showTransferSheet = true },
                    onTopUpClick = { showTopUpSheet = true },
                    onPayClick = { showPaySheet = true },
                    onHistoryClick = { /* No-op, visual scroll */ },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item {
                Text(
                    text = "Pockets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = FinanceColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            item {
                WalletGrid(
                    wallets = state.wallets,
                    onWalletClick = { wallet -> selectedDetailWallet = wallet },
                    onAddWalletClick = { showAddWalletSheet = true },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                Text(
                    text = "Transaksi Terakhir",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = FinanceColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                )
            }

            if (groupedTransactions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada riwayat transaksi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FinanceColors.textSecondary
                        )
                    }
                }
            } else {
                groupedTransactions.forEach { (date, transactions) ->
                    stickyHeader {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(FinanceColors.surfaceHigh)
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = date,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = FinanceColors.textSecondary
                            )
                        }
                    }
                    items(transactions) { tx ->
                        val category = state.categories.firstOrNull { it.id == tx.categoryId }
                        val wallet = state.wallets.firstOrNull { it.id == tx.walletId }
                        TransactionItem(
                            tx = tx,
                            category = category,
                            wallet = wallet,
                            modifier = Modifier.background(FinanceColors.background)
                        )
                    }
                }
            }
        }
    }

    if (showAddWalletSheet) {
        AddWalletSheet(
            onDismiss = { showAddWalletSheet = false },
            onSave = { name, type, initialBalance, color ->
                viewModel.onInsertWallet(
                    Wallet(
                        name = name,
                        type = type,
                        balance = initialBalance.toLong()
                    )
                )
                showAddWalletSheet = false
            }
        )
    }

    if (showAddSavingsSheet) {
        AddSavingsTargetSheet(
            wallets = state.wallets,
            onDismiss = { showAddSavingsSheet = false },
            onSave = { name, targetAmount, walletId, colorHex ->
                viewModel.onInsertSavingsGoalAndWallet(name, targetAmount.toLong())
                showAddSavingsSheet = false
            }
        )
    }

    if (showTopUpSheet) {
        TopUpSheet(
            wallets = state.wallets,
            onDismiss = { showTopUpSheet = false },
            onConfirm = { wallet, amount ->
                viewModel.onInsertTransaction(
                    wallet = wallet,
                    type = "Pemasukan",
                    amount = amount.toLong(),
                    description = "Top Up ke ${wallet.name}"
                )
                showTopUpSheet = false
            }
        )
    }

    if (showTransferSheet) {
        TransferSheet(
            wallets = state.wallets,
            onDismiss = { showTransferSheet = false },
            onConfirm = { from, to, amount, notes ->
                viewModel.onTransfer(from, to, amount.toLong(), notes)
                showTransferSheet = false
            }
        )
    }

    if (showPaySheet) {
        PaySheet(
            wallets = state.wallets,
            onDismiss = { showPaySheet = false },
            onConfirm = { wallet, amount, desc ->
                viewModel.onInsertTransaction(
                    wallet = wallet,
                    type = "Pengeluaran",
                    amount = amount.toLong(),
                    description = desc
                )
                showPaySheet = false
            }
        )
    }

    val detailWalletSnapshot = selectedDetailWallet
    if (detailWalletSnapshot != null) {
        WalletDetailSheet(
            wallet = detailWalletSnapshot,
            onDismiss = { selectedDetailWallet = null },
            onAddMoney = {
                showTopUpSheet = true
                selectedDetailWallet = null
            },
            onMoveMoney = {
                showTransferSheet = true
                selectedDetailWallet = null
            },
            onTransferPay = {
                showPaySheet = true
                selectedDetailWallet = null
            },
            onDelete = {
                viewModel.onDeleteWallet(detailWalletSnapshot)
                selectedDetailWallet = null
            }
        )
    }
}
