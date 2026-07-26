package com.example.feature.event

import androidx.lifecycle.ViewModel
import com.example.data.repository.EventRepository
import com.example.data.local.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface EventUiState {
    object Loading : EventUiState
    data class Success(
        val events: List<CatEvent> = emptyList(),
        val calendars: List<TodoCalendar> = emptyList()
    ) : EventUiState
    data class Error(val message: String) : EventUiState
}

sealed interface EventEvent {
    data class AddEvent(val event: CatEvent) : EventEvent
    data class AddCalendar(val calendar: TodoCalendar) : EventEvent
}

class EventViewModel(private val repository: EventRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<EventUiState>(EventUiState.Success())
    val uiState: StateFlow<EventUiState> = _uiState.asStateFlow()

    fun handleEvent(event: EventEvent) {
        // Skeleton event handling
    }
}
