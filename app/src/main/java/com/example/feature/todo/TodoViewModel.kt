package com.example.feature.todo

import androidx.lifecycle.ViewModel
import com.example.data.repository.TodoRepository
import com.example.data.local.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TodoUiState {
    object Loading : TodoUiState
    data class Success(
        val tasks: List<TodoTask> = emptyList(),
        val projects: List<TodoProject> = emptyList(),
        val labels: List<TodoLabel> = emptyList()
    ) : TodoUiState
    data class Error(val message: String) : TodoUiState
}

sealed interface TodoEvent {
    data class AddTask(val task: TodoTask) : TodoEvent
    data class AddProject(val project: TodoProject) : TodoEvent
    data class AddLabel(val label: TodoLabel) : TodoEvent
}

class TodoViewModel(private val repository: TodoRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<TodoUiState>(TodoUiState.Success())
    val uiState: StateFlow<TodoUiState> = _uiState.asStateFlow()

    fun handleEvent(event: TodoEvent) {
        // Skeleton event handling
    }
}
