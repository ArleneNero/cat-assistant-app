package com.example.feature.notes

import androidx.lifecycle.ViewModel
import com.example.data.repository.NotesRepository
import com.example.data.local.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface NotesUiState {
    object Loading : NotesUiState
    data class Success(
        val notes: List<Note> = emptyList(),
        val folders: List<NoteFolder> = emptyList(),
        val tags: List<NoteTag> = emptyList()
    ) : NotesUiState
    data class Error(val message: String) : NotesUiState
}

sealed interface NotesEvent {
    data class AddNote(val note: Note) : NotesEvent
    data class AddFolder(val folder: NoteFolder) : NotesEvent
    data class AddTag(val tag: NoteTag) : NotesEvent
}

class NotesViewModel(private val repository: NotesRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<NotesUiState>(NotesNotesUiStateSuccess())
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    fun handleEvent(event: NotesEvent) {
        // Skeleton event handling
    }
}

// Inline unique helper class name to avoid name conflicts
private fun NotesNotesUiStateSuccess() = NotesUiState.Success()
