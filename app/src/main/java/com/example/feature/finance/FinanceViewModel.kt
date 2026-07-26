package com.example.feature.finance

import androidx.lifecycle.ViewModel
import com.example.data.repository.FinanceRepository
import com.example.data.local.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface FinanceUiState {
    object Loading : FinanceUiState
    data class Success(
        val wallets: List<Wallet> = emptyList(),
        val transactions: List<TransactionEntity> = emptyList(),
        val budgets: List<Budget> = emptyList(),
        val debts: List<Debt> = emptyList(),
        val savingsGoals: List<SavingsGoal> = emptyList()
    ) : FinanceUiState
    data class Error(val message: String) : FinanceUiState
}

sealed interface FinanceEvent {
    data class AddWallet(val name: String, val balance: Long) : FinanceEvent
    data class AddTransaction(val tx: TransactionEntity) : FinanceEvent
    data class AddBudget(val budget: Budget) : FinanceEvent
    data class AddDebt(val debt: Debt) : FinanceEvent
    data class AddSavingsGoal(val goal: SavingsGoal) : FinanceEvent
}

class FinanceViewModel(private val repository: FinanceRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<FinanceUiState>(FinanceUiState.Success())
    val uiState: StateFlow<FinanceUiState> = _uiState.asStateFlow()

    fun handleEvent(event: FinanceEvent) {
        // Skeleton event handling
    }
}
