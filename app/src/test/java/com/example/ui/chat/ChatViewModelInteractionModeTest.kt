package com.example.ui.chat

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.RoomEntity
import com.example.data.local.Wallet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatViewModelInteractionModeTest {

    private lateinit var application: Application
    private lateinit var viewModel: ChatViewModel

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        
        // Clear shared preferences
        val prefs = application.getSharedPreferences("cat_money_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        
        // Clear database for clean tests
        runBlocking {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                AppDatabase.getDatabase(application).clearAllTables()
            }
        }
        
        viewModel = ChatViewModel(application)
    }

    @Test
    fun testDefaultInteractionMode() = runBlocking {
        val state = viewModel.uiState.first { it is ChatUiState.Success } as ChatUiState.Success
        assertNotNull(state)
        assertEquals(InteractionMode.ASK, state.interactionMode)
    }

    @Test
    fun testSetInteractionModeAndPersistence() = runBlocking {
        // Change mode to INPUT
        viewModel.setInteractionMode(InteractionMode.INPUT)
        
        // Check state updated
        var state = viewModel.uiState.first { it is ChatUiState.Success && it.interactionMode == InteractionMode.INPUT } as ChatUiState.Success
        assertNotNull(state)
        assertEquals(InteractionMode.INPUT, state.interactionMode)

        // Recreate ViewModel to check persistence
        val newViewModel = ChatViewModel(application)
        state = newViewModel.uiState.first { it is ChatUiState.Success } as ChatUiState.Success
        assertNotNull(state)
        assertEquals(InteractionMode.INPUT, state.interactionMode)
    }

    @Test
    fun testAskModeDoesNotWriteDatabase() = runBlocking {
        viewModel.setInteractionMode(InteractionMode.ASK)
        
        val db = AppDatabase.getDatabase(application)
        // Wait for first room to be created or insert it
        val state = viewModel.uiState.first { it is ChatUiState.Success } as ChatUiState.Success
        val roomId = state.activeRoom.id
        
        // Prepare state input field and send in ASK mode
        viewModel.onComposerTextChanged("Beli cilok 15rb")
        viewModel.onSendMessage()
        delay(250)
        
        // Wait/assert no draft/transaction is in DB
        val txs = db.transactionDao().getAllTransactions()
        assertTrue(txs.isEmpty())
    }

    @Test
    fun testAskFolderQueryDoesNotCreateNote() = runBlocking {
        viewModel.setInteractionMode(InteractionMode.ASK)

        val db = AppDatabase.getDatabase(application)
        viewModel.uiState.first { it is ChatUiState.Success }
        val before = db.noteDao().getAllNotes().first().size

        viewModel.onComposerTextChanged("catatan apa saja di folder A?")
        viewModel.onSendMessage()
        delay(250)

        val after = db.noteDao().getAllNotes().first().size
        assertEquals(before, after)
    }

    /**
     * R4 - Input yang slot-nya belum lengkap membuat SESI rule engine (bukan
     * kartu konfirmasi) dan belum menulis apa pun ke basis data.
     * "Beli bakso 20rb" sengaja tanpa kategori sehingga slot financeCategory kosong.
     */
    @Test
    fun inputKurangSlotMembuatSesi() = runBlocking {
        viewModel.setInteractionMode(InteractionMode.INPUT)

        val db = AppDatabase.getDatabase(application)
        val state = viewModel.uiState.first {
            it is ChatUiState.Success && it.interactionMode == InteractionMode.INPUT
        } as ChatUiState.Success
        val roomId = state.activeRoom.id

        viewModel.onComposerTextChanged("Beli bakso 20rb")
        viewModel.onSendMessage()
        delay(400)

        val session = viewModel.ruleEngineSessions[roomId]
        assertNotNull(session)
        assertEquals("Bakso", session!!.financeDescription)
        assertEquals(20000L, session.financeUnitPrice)
        assertTrue(getEmptySlots(session).contains("financeCategory"))

        // Belum lengkap -> belum ada penulisan transaksi.
        assertTrue(db.transactionDao().getAllTransactions().isEmpty())
    }

    /**
     * R4 - Kebijakan produk saat ini: pembuatan data yang lengkap dan aman
     * DISIMPAN LANGSUNG tanpa kartu konfirmasi. Konfirmasi hanya untuk
     * edit/hapus/transfer/bulk. Test ini mengunci kontrak tersebut.
     */
    @Test
    fun inputLengkapLangsungTersimpan() = runBlocking {
        viewModel.setInteractionMode(InteractionMode.INPUT)

        val db = AppDatabase.getDatabase(application)
        db.walletDao().insertWallet(Wallet(name = "Cash", type = "Cash", balance = 0L))

        val state = viewModel.uiState.first {
            it is ChatUiState.Success &&
                it.interactionMode == InteractionMode.INPUT &&
                it.wallets.size == 1
        } as ChatUiState.Success
        val roomId = state.activeRoom.id

        // Pemasukan lengkap: deskripsi + nominal terbaca, kategori tidak wajib
        // untuk pemasukan, sehingga tidak ada slot kosong.
        viewModel.onComposerTextChanged("Gajian 5 juta")
        viewModel.onSendMessage()
        delay(800)

        val saved = db.transactionDao().getAllTransactions()
        assertEquals(1, saved.size)
        assertEquals("Pemasukan", saved.first().type)
        assertEquals(5_000_000L, saved.first().amount)

        // Tersimpan langsung: tidak ada sesi menggantung dan tidak ada kartu konfirmasi.
        assertNull(viewModel.ruleEngineSessions[roomId])
        assertNull(viewModel.pendingDbOperation.value)
    }
}
