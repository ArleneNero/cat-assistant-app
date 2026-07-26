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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*

@Composable
fun EventDashboardScreen(
    state: ChatUiState.Success,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    EventDashboardScreenNew(viewModel, onBack)
    return
}

@Composable
fun CatEventRow(
    event: CatEvent,
    isConflicted: Boolean,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF121212)),
        border = BorderStroke(1.dp, if (isConflicted) Color(0xFFFF5252) else Color(0xFF2C2C2C))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(if (isConflicted) Color(0xFFFF5252).copy(alpha = 0.15f) else Color(0xFFE2E8F0).copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = if (isConflicted) Color(0xFFFF5252) else Color(0xFFE2E8F0)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isConflicted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFF5252), RoundedCornerShape(4.dp))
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
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "Tanggal: ${event.date} | Jam: ${event.time}", color = Color.LightGray, fontSize = 11.sp)
                Text(text = "Lokasi: ${event.location}", color = Color.Gray, fontSize = 11.sp)
                if (event.sourceRoleId != null && event.sourceRoomId != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Acara ini dibuat dari obrolan asisten ${event.sourceRoleId} @Room-${event.sourceRoomId}",
                        color = Color(0xFF64B5F6),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Hapus event", tint = Color.Gray, modifier = Modifier.size(18.dp))
            }
        }
    }
}
