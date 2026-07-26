package com.example.ui.chat

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.chat.components.BloomContainer

data class RoleMappingItem(
    val roleTitle: String,
    val roleDesc: String,
    val currentSelected: String,
    val setSelected: (String) -> Unit
)

/**
 * R2 - Resolusi nama asset avatar.
 *
 * Nama profil boleh mengandung spasi ("Little Princess") sementara nama berkas
 * asset memakai underscore ("Little_Princess.png"). Kandidat dicoba berurutan.
 * Tidak ada perubahan komposisi visual, ukuran, bentuk, maupun placeholder.
 */
internal fun resolveCatAssetCandidates(catName: String): List<String> {
    val trimmed = catName.trim()
    if (trimmed.isEmpty()) return emptyList()
    return listOf(
        "cats/${trimmed.replace(' ', '_')}.png",
        "cats/$trimmed.png",
        "cats/${trimmed.replace(" ", "")}.png"
    ).distinct()
}

/** R2/P3 - setiap kandidat yang gagal wajib menghasilkan log; exception tidak ditelan. */
private fun loadCatBitmap(
    context: android.content.Context,
    catName: String
): android.graphics.Bitmap? {
    for (path in resolveCatAssetCandidates(catName)) {
        try {
            context.assets.open(path).use { stream ->
                val decoded = android.graphics.BitmapFactory.decodeStream(stream)
                if (decoded != null) return decoded
                android.util.Log.w("CatAvatar", "Asset terbuka tetapi gagal didecode: $path")
            }
        } catch (e: java.io.IOException) {
            android.util.Log.w("CatAvatar", "Asset tidak ditemukan: $path")
        } catch (e: Exception) {
            android.util.Log.e("CatAvatar", "Gagal decode asset: $path", e)
        }
    }
    android.util.Log.e("CatAvatar", "Semua kandidat asset gagal untuk profil: $catName")
    return null
}

@Composable
fun CatAvatar(
    catName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmapState = remember(catName) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    LaunchedEffect(catName, context) {
        bitmapState.value = loadCatBitmap(context, catName)
    }

    val bitmap = bitmapState.value
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = catName,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF2C2C2C), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (catName.isNotEmpty()) catName.take(1).uppercase() else "?",
                color = Color.LightGray,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    viewModel: ChatViewModel,
    onComplete: () -> Unit
) {
    val availableCats = listOf("Dudul", "Sumbul", "Little Princess", "Xiaomimi", "Tut", "Joy")
    
    var selectedKeuangan by remember { mutableStateOf("") }
    var selectedTodo by remember { mutableStateOf("") }
    var selectedEvent by remember { mutableStateOf("") }
    var selectedCatatan by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .statusBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        
        Icon(
            imageVector = Icons.Default.Pets,
            contentDescription = null,
            tint = Color(0xFFE2E8F0),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Pilih Cat Assistant-mu 🐾",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = "Petakan 4 asisten spesialis dengan 6 kucing menggemaskan. Setiap asisten memiliki peran dan obrolan unik!",
            color = Color.LightGray,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        val roles = listOf(
            RoleMappingItem("Kucing Keuangan", "Mengelola keuangan, dompet & anggaran.", selectedKeuangan) { selectedKeuangan = it },
            RoleMappingItem("Kucing To-do", "Mengelola daftar tugas, tenggat & prioritas.", selectedTodo) { selectedTodo = it },
            RoleMappingItem("Kucing Event", "Mengelola kalender acara & deteksi bentrok.", selectedEvent) { selectedEvent = it },
            RoleMappingItem("Kucing Catatan", "Mengelola catatan cepat & penandaan tag.", selectedCatatan) { selectedCatatan = it }
        )

        roles.forEach { item ->
            val roleTitle = item.roleTitle
            val roleDesc = item.roleDesc
            val currentSelected = item.currentSelected
            val setSelected = item.setSelected
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121212)),
                border = BorderStroke(1.dp, Color(0xFF2C2C2C))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = roleTitle,
                        color = Color(0xFFE2E8F0),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = roleDesc,
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableCats.forEach { cat ->
                            val isChosenForThisRole = currentSelected == cat
                            
                            val isTakenByOther = when {
                                roleTitle.contains("Keuangan") -> cat == selectedTodo || cat == selectedEvent || cat == selectedCatatan
                                roleTitle.contains("To-do") -> cat == selectedKeuangan || cat == selectedEvent || cat == selectedCatatan
                                roleTitle.contains("Event") -> cat == selectedKeuangan || cat == selectedTodo || cat == selectedCatatan
                                roleTitle.contains("Catatan") -> cat == selectedKeuangan || cat == selectedTodo || cat == selectedEvent
                                else -> false
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isTakenByOther || isChosenForThisRole) {
                                        setSelected(cat)
                                    }
                                    .background(
                                        if (isChosenForThisRole) Color(0xFFFFFFFF).copy(alpha = 0.1f)
                                        else if (isTakenByOther) Color.DarkGray.copy(alpha = 0.3f)
                                        else Color.Transparent
                                    )
                                    .padding(4.dp)
                            ) {
                                BloomContainer(isActive = isChosenForThisRole) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .border(
                                                width = if (isChosenForThisRole) 2.dp else 1.dp,
                                                color = if (isChosenForThisRole) Color(0xFFFFFFFF) else if (isTakenByOther) Color.DarkGray else Color(0xFF2C2C2C),
                                                shape = CircleShape
                                            )
                                    ) {
                                        CatAvatar(catName = cat, modifier = Modifier.fillMaxSize().clip(CircleShape))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = cat,
                                    color = if (isChosenForThisRole) Color(0xFFFFFFFF) else if (isTakenByOther) Color.DarkGray else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (isChosenForThisRole) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        val selectedSet = setOf(selectedKeuangan, selectedTodo, selectedEvent, selectedCatatan).filter { it.isNotEmpty() }
        val allSelected = selectedKeuangan.isNotEmpty() && selectedTodo.isNotEmpty() && selectedEvent.isNotEmpty() && selectedCatatan.isNotEmpty()
        val hasDuplicate = selectedSet.size < listOf(selectedKeuangan, selectedTodo, selectedEvent, selectedCatatan).filter { it.isNotEmpty() }.size

        if (!allSelected) {
            Text(
                text = "Silakan pilih asisten kucing unik untuk setiap peran meow! 🐾",
                color = Color.LightGray,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
        } else if (hasDuplicate) {
            Text(
                text = "Setiap peran asisten harus menggunakan kucing yang berbeda!",
                color = Color(0xFFFF5252),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        Button(
            onClick = {
                if (allSelected && !hasDuplicate) {
                    viewModel.updateCatForRole("Keuangan", selectedKeuangan)
                    viewModel.updateCatForRole("To-do", selectedTodo)
                    viewModel.updateCatForRole("Event", selectedEvent)
                    viewModel.updateCatForRole("Catatan", selectedCatatan)
                    viewModel.updateCompletedOnboarding(true)
                    onComplete()
                }
            },
            enabled = allSelected && !hasDuplicate,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFE2E8F0),
                contentColor = Color.Black,
                disabledContainerColor = Color.DarkGray,
                disabledContentColor = Color.Gray
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_onboarding_button")
        ) {
            Text("Mulai Petualangan 🐾", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun CatAssistantSpecialistScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val catKeuangan by viewModel.roleKeuanganCat.collectAsState()
    val catTodo by viewModel.roleTodoCat.collectAsState()
    val catEvent by viewModel.roleEventCat.collectAsState()
    val catCatatan by viewModel.roleCatatanCat.collectAsState()

    val availableCats = listOf("Dudul", "Sumbul", "Little Princess", "Xiaomimi", "Tut", "Joy")

    var selectedKeuangan by remember { mutableStateOf(catKeuangan) }
    var selectedTodo by remember { mutableStateOf(catTodo) }
    var selectedEvent by remember { mutableStateOf(catEvent) }
    var selectedCatatan by remember { mutableStateOf(catCatatan) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .statusBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Konfigurasi Cat Assistant",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Sesuaikan pemetaan kucing asisten dengan peran yang kamu inginkan meow!",
            color = Color.Gray,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        val roles = listOf(
            RoleMappingItem("Kucing Keuangan", "Mengelola keuangan & dompet.", selectedKeuangan) { selectedKeuangan = it },
            RoleMappingItem("Kucing To-do", "Mengelola daftar tugas.", selectedTodo) { selectedTodo = it },
            RoleMappingItem("Kucing Event", "Mengelola kalender acara.", selectedEvent) { selectedEvent = it },
            RoleMappingItem("Kucing Catatan", "Mengelola catatan & tag.", selectedCatatan) { selectedCatatan = it }
        )

        roles.forEach { item ->
            val roleTitle = item.roleTitle
            val roleDesc = item.roleDesc
            val currentSelected = item.currentSelected
            val setSelected = item.setSelected
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121212)),
                border = BorderStroke(1.dp, Color(0xFF2C2C2C))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = roleTitle,
                        color = Color(0xFFE2E8F0),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = roleDesc,
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableCats.forEach { cat ->
                            val isChosenForThisRole = currentSelected == cat
                            val isTakenByOther = when {
                                roleTitle.contains("Keuangan") -> cat == selectedTodo || cat == selectedEvent || cat == selectedCatatan
                                roleTitle.contains("To-do") -> cat == selectedKeuangan || cat == selectedEvent || cat == selectedCatatan
                                roleTitle.contains("Event") -> cat == selectedKeuangan || cat == selectedTodo || cat == selectedCatatan
                                roleTitle.contains("Catatan") -> cat == selectedKeuangan || cat == selectedTodo || cat == selectedEvent
                                else -> false
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isTakenByOther || isChosenForThisRole) {
                                        setSelected(cat)
                                    }
                                    .background(
                                        if (isChosenForThisRole) Color(0xFFFFFFFF).copy(alpha = 0.1f)
                                        else if (isTakenByOther) Color.DarkGray.copy(alpha = 0.3f)
                                        else Color.Transparent
                                    )
                                    .padding(4.dp)
                            ) {
                                BloomContainer(isActive = isChosenForThisRole) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .border(
                                                width = if (isChosenForThisRole) 2.dp else 1.dp,
                                                color = if (isChosenForThisRole) Color(0xFFFFFFFF) else if (isTakenByOther) Color.DarkGray else Color(0xFF2C2C2C),
                                                shape = CircleShape
                                            )
                                    ) {
                                        CatAvatar(catName = cat, modifier = Modifier.fillMaxSize().clip(CircleShape))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = cat,
                                    color = if (isChosenForThisRole) Color(0xFFFFFFFF) else if (isTakenByOther) Color.DarkGray else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (isChosenForThisRole) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        val selectedSet = setOf(selectedKeuangan, selectedTodo, selectedEvent, selectedCatatan)
        val hasDuplicate = selectedSet.size < 4

        Button(
            onClick = {
                if (!hasDuplicate) {
                    viewModel.updateCatForRole("Keuangan", selectedKeuangan)
                    viewModel.updateCatForRole("To-do", selectedTodo)
                    viewModel.updateCatForRole("Event", selectedEvent)
                    viewModel.updateCatForRole("Catatan", selectedCatatan)
                    onBack()
                }
            },
            enabled = !hasDuplicate,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFE2E8F0),
                contentColor = Color.Black,
                disabledContainerColor = Color.DarkGray,
                disabledContentColor = Color.Gray
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_config_button")
        ) {
            Text("Simpan Konfigurasi 🐾", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}
