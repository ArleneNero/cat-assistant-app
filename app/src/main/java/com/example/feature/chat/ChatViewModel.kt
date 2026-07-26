package com.example.feature.chat

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Message(
    val id: String,
    val sender: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PendingClarification(
    val prompt: String,
    val options: List<String> = emptyList()
)

data class ChatUiState(
    val messages: List<Message> = emptyList(),
    val pendingClarification: PendingClarification? = null,
    val routingCommand: String? = null
)

class ChatViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    fun sendMessage(text: String) {
        val newMessage = Message(
            id = System.currentTimeMillis().toString(),
            sender = "user",
            text = text
        )
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + newMessage
        )
    }

    fun setPendingClarification(clarification: PendingClarification?) {
        _uiState.value = _uiState.value.copy(pendingClarification = clarification)
    }

    fun triggerRoutingCommand(command: String?) {
        _uiState.value = _uiState.value.copy(routingCommand = command)
    }
}
