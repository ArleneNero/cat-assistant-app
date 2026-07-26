package com.example.data.repository

import com.example.data.local.*
import kotlinx.coroutines.flow.Flow

data class FinanceQuery(
    val walletIds: Set<Int>? = null,
    val categoryIds: Set<Int>? = null,
    val startInclusive: Long? = null,
    val endExclusive: Long? = null
)

interface FinanceRepository {
    fun getAllWalletsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Wallet>>
    suspend fun getWallet(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Wallet?
    suspend fun insertWallet(wallet: Wallet): Long
    suspend fun updateWallet(wallet: Wallet)
    suspend fun deleteWallet(wallet: Wallet)
    
    fun getAllCategoriesFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Category>>
    suspend fun getCategory(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Category?
    suspend fun insertCategory(category: Category): Long
    suspend fun updateCategory(category: Category)
    suspend fun deleteCategory(category: Category)

    fun getAllBudgetsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Budget>>
    suspend fun insertBudget(budget: Budget): Long
    suspend fun updateBudget(budget: Budget)
    suspend fun deleteBudget(budget: Budget)

    fun getAllDebtsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Debt>>
    suspend fun getDebt(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Debt?
    suspend fun insertDebt(debt: Debt): Long
    suspend fun updateDebt(debt: Debt)
    suspend fun deleteDebt(debt: Debt)

    fun getAllSavingsGoalsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<SavingsGoal>>
    suspend fun getSavingsGoal(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): SavingsGoal?
    suspend fun insertSavingsGoal(goal: SavingsGoal): Long
    suspend fun updateSavingsGoal(goal: SavingsGoal)
    suspend fun deleteSavingsGoal(goal: SavingsGoal)

    fun getAllRecurringFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<RecurringTransaction>>
    suspend fun insertRecurring(rec: RecurringTransaction): Long
    suspend fun updateRecurring(rec: RecurringTransaction)
    suspend fun deleteRecurring(rec: RecurringTransaction)

    fun getAllTransactionsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<TransactionEntity>>
    fun getTransactionsByRoom(roomId: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<TransactionEntity>>
    suspend fun addTransaction(tx: TransactionEntity): Long
    /** All rows commit or all rows roll back. Every row must have a unique idempotency key. */
    suspend fun addTransactionsBatch(transactions: List<TransactionEntity>, batchRequestId: String): List<Long>
    suspend fun updateTransaction(newTx: TransactionEntity, oldTx: TransactionEntity)
    suspend fun deleteTransaction(tx: TransactionEntity)
    suspend fun aggregateFinance(walletIds: Set<Int>? = null): FinanceAggregate
    suspend fun aggregateFinance(query: FinanceQuery): FinanceAggregate
    suspend fun populateDefaultsForCatAndRole(catName: String, roleId: String)
}
