package com.example.ui.chat

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.CatEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommandSafetyTest {
    private lateinit var viewModel: ChatViewModel

    @Before
    fun setUp() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<Application>()
        application.getSharedPreferences("cat_money_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        AppDatabase.getDatabase(application).clearAllTables()
        viewModel = ChatViewModel(application)
        viewModel.uiState.first { it is ChatUiState.Success }
    }

    @Test
    fun askModeCannotCreatePendingWrite() {
        viewModel.setInteractionMode(InteractionMode.ASK)
        var writes = 0
        val queued = viewModel.queuePendingDbOperation(
            "ask-1", "note-1", PendingOperationKind.DELETE_NOTE, "Hapus", "Preview"
        ) { writes++ }
        assertFalse(queued)
        assertNull(viewModel.pendingDbOperation.value)
        assertEquals(0, writes)
    }

    @Test
    fun cancelDoesNotWriteAndConfirmIsIdempotent() {
        viewModel.setInteractionMode(InteractionMode.INPUT)
        var writes = 0
        viewModel.queuePendingDbOperation(
            "request-cancel", "note-1", PendingOperationKind.DELETE_NOTE, "Hapus", "Preview"
        ) { writes++ }
        viewModel.cancelPendingDbOperation()
        assertEquals(0, writes)

        viewModel.queuePendingDbOperation(
            "request-confirm", "note-1", PendingOperationKind.DELETE_NOTE, "Hapus", "Preview"
        ) { writes++ }
        viewModel.confirmPendingDbOperation()
        viewModel.confirmPendingDbOperation()
        assertEquals(1, writes)
    }

    @Test
    fun duplicateEventTitlesRequireDisambiguation() {
        val events = listOf(
            CatEvent(id = "one", title = "Meeting", date = "2026-07-22", time = "09:00", location = "A"),
            CatEvent(id = "two", title = "Meeting", date = "2026-07-23", time = "10:00", location = "B")
        )
        assertEquals(setOf("one", "two"), findEventCandidates("hapus meeting", events).map { it.id }.toSet())
    }
}
