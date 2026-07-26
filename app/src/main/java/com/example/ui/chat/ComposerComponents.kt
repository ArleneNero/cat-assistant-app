package com.example.ui.chat

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.chat.components.gradientColors
import com.example.ui.chat.components.gradientGlow
import com.example.ui.chat.components.drawAnimatedBorder
import com.example.ui.theme.*
import com.example.data.local.Wallet
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun MiniCalendarPopup(
    selectedDate: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            border = BorderStroke(1.dp, ProfessionalBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .width(280.dp)
                .padding(10.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Pilih Tanggal 📅",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                val cal = Calendar.getInstance()
                val todayMs = cal.timeInMillis
                
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onDateSelected(todayMs) },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfessionalPrimary),
                            modifier = Modifier.weight(1f).height(32.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Hari Ini", color = ProfessionalOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        val yesterdayMs = todayMs - 24 * 60 * 60 * 1000L
                        Button(
                            onClick = { onDateSelected(yesterdayMs) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2B2B)),
                            modifier = Modifier.weight(1f).height(32.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Kemarin", color = Color.White, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Hari Terdekat:", color = Color.Gray, fontSize = 11.sp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val dayFormat = SimpleDateFormat("dd", Locale.US)
                        val nameFormat = SimpleDateFormat("EEE", Locale.US)
                        
                        for (i in -2..2) {
                            val targetCal = Calendar.getInstance()
                            targetCal.add(Calendar.DAY_OF_YEAR, i)
                            val targetMs = targetCal.timeInMillis
                            
                            val dayNum = dayFormat.format(targetCal.time)
                            val dayName = nameFormat.format(targetCal.time)
                            val isSelected = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(selectedDate)) == SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(targetMs))

                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) ProfessionalPrimary else Color(0xFF262626))
                                    .border(1.dp, if (isSelected) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { onDateSelected(targetMs) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(dayName, color = if (isSelected) ProfessionalOnPrimary else Color.Gray, fontSize = 10.sp)
                                Text(dayNum, color = if (isSelected) ProfessionalOnPrimary else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GhostComposerChip(
    leadingIcon: ImageVector,
    label: String,
    tooltipText: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()
    val isPressed by interaction.collectIsPressedAsState()
    val showContainer = isHovered || isPressed
    
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = Color(0xFF202020),
                contentColor = Color.White
            ) {
                Text(tooltipText, fontSize = 12.sp)
            }
        },
        state = rememberTooltipState()
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            shape = RoundedCornerShape(10.dp),
            color = if (showContainer) Color(0xFF2A2A2A) else Color.Transparent,
            border = if (showContainer) BorderStroke(1.dp, Color(0xFF3A3A3A)) else null,
            modifier = Modifier.height(34.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp),
            ) {
                Icon(leadingIcon, null, tint = Color(0xFFCFCFCF), modifier = Modifier.size(16.dp))
                Text(label, color = Color(0xFFF2F2F2), fontSize = 13.sp, maxLines = 1)
                Icon(Icons.Default.ArrowDropDown, null, tint = Color(0xFF8A8A8A), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun WalletDropdown(
    expanded: Boolean,
    wallets: List<Wallet>,
    onSelect: (Wallet) -> Unit,
    onDismiss: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, (-8).dp),
        modifier = Modifier.background(Color(0xFF202020)),
    ) {
        wallets.forEach { w ->
            DropdownMenuItem(
                text = { Text(w.name, color = Color(0xFFF2F2F2)) },
                leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, null, tint = Color(0xFFCFCFCF)) },
                onClick = {
                    onSelect(w)
                    onDismiss()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatAssistantDatePickerDialog(
    initialDateMillis: Long?,
    onAccept: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onAccept(state.selectedDateMillis) }) { Text("Pilih") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    ) {
        DatePicker(state = state, showModeToggle = false, title = null)
    }
}

data class MentionOption(
    val insertText: String,
    val displayText: String,
    val description: String,
    val role: String,
    val searchKeys: List<String>
)

@Composable
fun GeminiComposer(
    text: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholderText: String = "Lakukan apa saja dengan AI...",
    catsWithRoles: List<Pair<String, String>> = emptyList(),
    leftActionGroup: @Composable RowScope.() -> Unit,
    rightActionGroup: @Composable RowScope.() -> Unit,
) {
    val composerShape = RoundedCornerShape(28.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = text, selection = TextRange(text.length)))
    }

    LaunchedEffect(text) {
        if (text != textFieldValue.text) {
            textFieldValue = textFieldValue.copy(
                text = text,
                selection = TextRange(text.length)
            )
        }
    }

    val cursorPosition = textFieldValue.selection.start
    val textBeforeCursor = textFieldValue.text.substring(0, cursorPosition)
    val lastAtIndexBeforeCursor = textBeforeCursor.lastIndexOf('@')
    val isMentionDropdownVisible = lastAtIndexBeforeCursor != -1 && 
            (lastAtIndexBeforeCursor == 0 || textBeforeCursor[lastAtIndexBeforeCursor - 1] == ' ') && 
            !textBeforeCursor.substring(lastAtIndexBeforeCursor).contains(' ')
            
    val mentionQuery = if (isMentionDropdownVisible) {
        textBeforeCursor.substring(lastAtIndexBeforeCursor + 1)
    } else {
        ""
    }

    val mentionOptions = remember(catsWithRoles) {
        val list = mutableListOf<MentionOption>()
        catsWithRoles.forEach { (catName, role) ->
            val roleEnglish = when (role) {
                "Keuangan" -> "Finance"
                "To-do" -> "To-do"
                "Event" -> "Event"
                "Catatan" -> "Notes"
                else -> role
            }
            list.add(
                MentionOption(
                    insertText = catName,
                    displayText = "@$catName",
                    description = "$catName ($roleEnglish)",
                    role = role,
                    searchKeys = listOf(catName.lowercase(Locale.ROOT), role.lowercase(Locale.ROOT), roleEnglish.lowercase(Locale.ROOT))
                )
            )
        }
        list.distinctBy { it.displayText }
    }

    val filteredOptions = if (isMentionDropdownVisible) {
        val queryClean = mentionQuery.lowercase(Locale.ROOT)
        mentionOptions.filter { opt ->
            opt.searchKeys.any { it.contains(queryClean) }
        }
    } else {
        emptyList()
    }

    val showDropdown = isMentionDropdownVisible && filteredOptions.isNotEmpty()
    var selectedIndex by remember(filteredOptions) { mutableStateOf(0) }

    val insertMention: (String) -> Unit = { insertText ->
        val beforeAt = textFieldValue.text.substring(0, lastAtIndexBeforeCursor)
        val afterCursor = textFieldValue.text.substring(cursorPosition)
        val replacement = "@$insertText "
        val newText = beforeAt + replacement + afterCursor
        val newCursorPosition = lastAtIndexBeforeCursor + replacement.length
        val newSelection = TextRange(newCursorPosition)
        
        val newValue = TextFieldValue(text = newText, selection = newSelection)
        textFieldValue = newValue
        onValueChange(newValue.text)
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (showDropdown) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(x = 16, y = -220),
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                Card(
                    modifier = Modifier
                        .width(280.dp)
                        .border(1.dp, Color(0xFF2C2C2C), RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F20)),
                    elevation = CardDefaults.cardElevation(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        filteredOptions.forEachIndexed { idx, opt ->
                            val isSelected = idx == selectedIndex
                            val displayText = opt.displayText
                            val description = opt.description
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                    .clickable {
                                        insertMention(opt.insertText)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val actualCatName = catsWithRoles.firstOrNull { it.second == opt.role }?.first ?: opt.insertText
                                CatAvatar(
                                    catName = actualCatName,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = displayText,
                                        color = if (isSelected) Color.White else Color(0xFFCCCCCC),
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = description,
                                        color = Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .gradientGlow(
                    colors = gradientColors,
                    blurRadius = 22.dp,
                    cornerRadius = 28.dp,
                    alpha = 0.45f
                )
        )

        val borderBrush = remember {
            Brush.sweepGradient(gradientColors)
        }

        val hasText = text.isNotBlank()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (hasText) {
                        Modifier.drawAnimatedBorder(
                            strokeWidth = 1.5.dp,
                            shape = composerShape,
                            brush = borderBrush,
                            durationMillis = 4000
                        )
                    } else {
                        Modifier.border(1.5.dp, Color.White.copy(alpha = 0.08f), composerShape)
                    }
                )
                .clip(composerShape)
                .background(Color(0xFF1E1F20))
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        textFieldValue = newValue
                        onValueChange(newValue.text)
                    },
                    interactionSource = interactionSource,
                    textStyle = TextStyle(color = Color(0xFFE3E3E3), fontSize = 16.sp, lineHeight = 22.sp),
                    cursorBrush = SolidColor(Color.White),
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp)
                        .testTag("composer_text_input")
                        .onPreviewKeyEvent { keyEvent ->
                            if (showDropdown) {
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    when (keyEvent.key) {
                                        Key.DirectionDown -> {
                                            selectedIndex = (selectedIndex + 1) % filteredOptions.size
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            selectedIndex = (selectedIndex - 1 + filteredOptions.size) % filteredOptions.size
                                            true
                                        }
                                        Key.Enter, Key.Tab -> {
                                            insertMention(filteredOptions[selectedIndex].insertText)
                                            true
                                        }
                                        Key.Escape -> {
                                            onValueChange(text + " ")
                                            true
                                        }
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            } else {
                                    false
                            }
                        },
                    decorationBox = { inner ->
                        if (text.isEmpty()) {
                            Text(
                                text = placeholderText,
                                color = Color(0xFF9AA0A6),
                                fontSize = 16.sp
                            )
                        }
                        inner()
                    },
                )
                
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        leftActionGroup()
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rightActionGroup()
                    }
                }
            }
        }
    }
}
