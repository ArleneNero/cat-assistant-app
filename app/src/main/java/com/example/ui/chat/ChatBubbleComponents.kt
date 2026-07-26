package com.example.ui.chat

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import com.example.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserBubble(
    message: ChatMessage,
    onEdit: (String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                    .background(Color(0xFF1E1F20))
                    .combinedClickable(
                        onLongClick = { showMenu = true },
                        onClick = { showMenu = true }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    color = Color(0xFFE3E3E3),
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = message.timestamp,
                color = Color(0xFF8A8A8A),
                fontSize = 11.sp,
                modifier = Modifier.padding(end = 4.dp)
            )

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Salin Teks") },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = "Salin") },
                    onClick = {
                        clipboardManager.setText(AnnotatedString(message.text))
                        showMenu = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("Edit") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = "Edit") },
                    onClick = {
                        onEdit(message.id, message.text)
                        showMenu = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hapus") },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = "Hapus") },
                    onClick = {
                        onDelete(message.id)
                        showMenu = false
                    }
                )
            }
        }
    }
}

data class QuizController(
    val activeQuiz: ActiveQuizState?,
    val onFinished: (List<QuizAnswer>) -> Unit,
    val onDismiss: () -> Unit
)

val LocalQuizController = staticCompositionLocalOf<QuizController?> { null }

@Composable
fun InlineQuizBubble(
    catName: String
) {
    val quizController = LocalQuizController.current ?: return
    val quiz = quizController.activeQuiz ?: return
    val role = quiz.role
    val questions = quiz.questions
    val contextText = quiz.contextText
    val onFinished = quizController.onFinished
    val onDismiss = quizController.onDismiss

    var stepIndex by remember(questions) { mutableStateOf(0) }
    val answers = remember(questions) { mutableStateListOf<QuizAnswer>() }

    val current = questions[stepIndex]
    val total = questions.size
    val isLast = stepIndex == total - 1

    val previousAnswer = answers.firstOrNull { it.slot == current.slot }?.value
    var selectedIndex by remember(stepIndex, previousAnswer) {
        mutableStateOf(
            if (previousAnswer != null) {
                val optIndex = current.options.indexOf(previousAnswer)
                if (optIndex != -1) {
                    optIndex
                } else if (current.allowFreeText) {
                    current.options.size
                } else {
                    -1
                }
            } else {
                -1
            }
        )
    }
    var freeText by remember(stepIndex, previousAnswer) {
        mutableStateOf(
            if (previousAnswer != null && !current.options.contains(previousAnswer)) {
                previousAnswer
            } else {
                ""
            }
        )
    }

    val freeIndex = current.options.size
    val isFreeSelected = current.allowFreeText && selectedIndex == freeIndex
    val answerValue = when {
        isFreeSelected -> freeText.trim()
        selectedIndex in current.options.indices -> current.options[selectedIndex]
        else -> ""
    }
    val canProceed = answerValue.isNotEmpty()

    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(questions, stepIndex, keyboardController) {
        keyboardController?.hide()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        ) {
            CatAvatar(
                catName = catName,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = catName,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF171717)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF262626)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (stepIndex > 0) {
                        IconButton(
                            onClick = { stepIndex-- },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = Color.LightGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    
                    val roleLabel = when (role) {
                        "Keuangan" -> "Keuangan"
                        "To-do" -> "To-do"
                        "Event" -> "Acara"
                        "Catatan" -> "Catatan"
                        else -> role
                    }
                    val itemLabelText = if (!contextText.isNullOrBlank()) " \"$contextText\"" else ""
                    val annotatedTitle = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                            append("[$roleLabel]")
                        }
                        if (itemLabelText.isNotEmpty()) {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                                append(itemLabelText)
                            }
                        }
                        append(" — ${current.title}")
                    }

                    Text(
                        text = annotatedTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.LightGray,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (stepIndex > 0) 0.dp else 4.dp)
                    )
                    
                    Spacer(Modifier.width(8.dp))
                    
                    Text(
                        text = "${stepIndex + 1}/$total",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.Gray,
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    Spacer(Modifier.width(8.dp))
                    
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .selectableGroup()
                        .padding(vertical = 4.dp)
                ) {
                    current.options.forEachIndexed { i, option ->
                        val isSelected = selectedIndex == i
                        OptionRow(
                            selected = isSelected,
                            onClick = {
                                    selectedIndex = i
                                    freeText = ""
                            }
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) Color.White else Color.LightGray
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    if (current.allowFreeText) {
                        OptionRow(
                            selected = isFreeSelected,
                            onClick = { selectedIndex = freeIndex }
                        ) {
                            if (isFreeSelected) {
                                BasicTextField(
                                    value = freeText,
                                    onValueChange = { freeText = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                    modifier = Modifier.fillMaxWidth(),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                                    decorationBox = { innerTextField ->
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            if (freeText.isEmpty()) {
                                                Text(
                                                    text = current.freeTextHint.ifEmpty { "Atau, jelaskan…" },
                                                    color = Color.Gray,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                )
                            } else {
                                Text(
                                    text = current.freeTextHint.ifEmpty { "Atau, jelaskan…" },
                                    color = Color.Gray,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = { },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah",
                            tint = Color.LightGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Setelan",
                            tint = Color.LightGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            answers.removeAll { it.slot == current.slot }
                            answers.add(QuizAnswer(current.slot, answerValue))
                            if (isLast) onFinished(answers.toList()) else stepIndex++
                        },
                        enabled = canProceed,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLast) Color(0xFF4CAF50) else ProfessionalPrimary,
                            contentColor = if (isLast) Color.White else ProfessionalOnPrimary,
                            disabledContainerColor = Color(0xFF262626),
                            disabledContentColor = Color.Gray
                        )
                    ) {
                        Text(
                            text = if (isLast) "Selesai" else "Berikutnya",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .background(
                if (selected) Color(0xFF222222) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                1.dp,
                if (selected) Color(0xFF333333) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = Color.White,
                unselectedColor = Color.Gray
            ),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizChips(
    options: List<Option>,
    enabled: Boolean,
    onPick: (Option) -> Unit
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { opt ->
            SuggestionChip(
                enabled = enabled,
                onClick = { onPick(opt) },
                label = { Text(opt.label, fontSize = 13.sp) },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = Color(0xFF1E1F20),
                    labelColor = Color(0xFFE3E3E3),
                    disabledContainerColor = Color(0xFF151617),
                    disabledLabelColor = Color(0xFF555555)
                )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AiFlatMessage(
    message: ChatMessage,
    catName: String,
    onQuizTap: (Slot, Option) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }
    val hasTx = message.transactionId != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        CatAvatar(
            catName = catName,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = catName,
                color = Color(0xFF9AA0A6),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            if (message.drawableResId != null) {
                Image(
                    painter = painterResource(id = message.drawableResId),
                    contentDescription = "Cat Sticker",
                    modifier = Modifier.size(96.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (message.text.isNotEmpty()) {
                val isRecap = message.text.contains("Sip saya catat") || message.text.contains("Kategori:")
                Box {
                    if (isRecap) {
                        val lines = message.text.lines()
                        Column(
                            modifier = if (hasTx) Modifier.combinedClickable(
                                onLongClick = { showMenu = true },
                                onClick = { showMenu = true }
                            ) else Modifier
                        ) {
                            lines.forEachIndexed { index, line ->
                                val trimmed = line.trim()
                                if (trimmed.isNotEmpty()) {
                                    if (index == 0) {
                                        Text(
                                            text = trimmed,
                                            color = Color(0xFFF2F2F2),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            lineHeight = 22.sp,
                                            modifier = Modifier.padding(bottom = 2.dp)
                                        )
                                    } else if (index == 1) {
                                        Text(
                                            text = trimmed,
                                            color = Color(0xFF8A8A8A),
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    } else {
                                        val parts = trimmed.split(":", limit = 2)
                                        if (parts.size == 2) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 1.dp),
                                                horizontalArrangement = Arrangement.Start
                                            ) {
                                                Text(
                                                    text = parts[0] + ": ",
                                                    color = Color(0xFF8A8A8A),
                                                    fontSize = 14.sp
                                                )
                                                Text(
                                                    text = parts[1].trim(),
                                                    color = Color(0xFFE3E3E3),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = trimmed,
                                                color = Color(0xFFE3E3E3),
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp,
                                                modifier = Modifier.padding(vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = message.text,
                            color = Color(0xFFE3E3E3),
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            modifier = if (hasTx) Modifier.combinedClickable(
                                onLongClick = { showMenu = true },
                                onClick = { showMenu = true }
                            ) else Modifier
                        )
                    }

                    if (hasTx) {
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Salin teks") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = "Salin") },
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(message.text))
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Salin ID Transaksi") },
                                leadingIcon = { Icon(Icons.Default.Tag, contentDescription = "Salin ID") },
                                onClick = {
                                    clipboardManager.setText(AnnotatedString("@" + message.transactionId))
                                    showMenu = false
                                }
                            )
                        }
                    }
                }
            }

            if (hasTx) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ID: ${message.transactionId}",
                    color = Color(0xFF8A8A8A),
                    fontSize = 11.sp
                )
            }

            if (message.options.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                QuizChips(
                    options = message.options,
                    enabled = !message.answered,
                    onPick = { opt -> message.slot?.let { onQuizTap(it, opt) } }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = message.timestamp,
                color = Color(0xFF8A8A8A),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun ChatMessageItem(
    message: ChatMessage,
    catName: String,
    onEdit: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onQuizTap: (Slot, Option) -> Unit
) {
    if (message.type == MessageType.USER_TEXT) {
        UserBubble(
            message = message,
            onEdit = onEdit,
            onDelete = onDelete
        )
    } else {
        AiFlatMessage(
            message = message,
            catName = catName,
            onQuizTap = onQuizTap
        )
    }
}

@Composable
fun TransactionDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = Color.Gray, fontSize = 13.sp)
        Text(text = value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
