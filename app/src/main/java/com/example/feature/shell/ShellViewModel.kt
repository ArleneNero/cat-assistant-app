package com.example.feature.shell

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ShellUiState(
    val activeAssistantId: String = "cat_assistant",
    val activeRoleId: String = "Keuangan",
    val currentRoute: String = "chat",
    val activeRoomSessionId: Int? = null,
    val draftText: String = ""
)

class ShellViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ShellUiState())
    val uiState: StateFlow<ShellUiState> = _uiState.asStateFlow()

    fun setActiveAssistant(assistantId: String) {
        _uiState.value = _uiState.value.copy(activeAssistantId = assistantId)
    }

    fun setActiveRole(roleId: String) {
        _uiState.value = _uiState.value.copy(activeRoleId = roleId)
    }

    fun setRoute(route: String) {
        _uiState.value = _uiState.value.copy(currentRoute = route)
    }

    fun setActiveRoomSession(roomId: Int?) {
        _uiState.value = _uiState.value.copy(activeRoomSessionId = roomId)
    }

    fun setDraftText(draft: String) {
        _uiState.value = _uiState.value.copy(draftText = draft)
    }
}
