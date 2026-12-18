package com.example.data

import kotlinx.coroutines.flow.Flow

const val GUEST_MAX_TRANSACTIONS = 5

data class NewTransactionInput(
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: TransactionCategory,
    val necessity: SpendingNecessity,
    val yearMonth: String,
    val dayOfMonth: Int,
    val note: String?,
)

interface FinanceDataSource {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeTransactions(userId: String): Flow<List<FinancialTransaction>>
    fun observeWishlist(userId: String): Flow<List<WishlistItem>>
    fun observeGoals(userId: String): Flow<List<SavingsGoal>>

    suspend fun ensureUserProfile(defaultName: String): Result<Unit>

    suspend fun updateUserProfile(
        displayName: String,
        monthlyIncomeGoal: Double,
        frivolousMonthlyLimit: Double,
        monthlySavingsTarget: Double,
        workHoursPerMonth: Int,
    ): Result<Unit>

    suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ): Result<Unit>

    suspend fun addTransactionsBatch(items: List<NewTransactionInput>): Result<Int>

    suspend fun updateTransaction(
        transactionId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ): Result<Unit>

    suspend fun deleteTransaction(transactionId: String): Result<Unit>

    suspend fun addWishlistItem(
        title: String,
        price: Double,
        category: TransactionCategory,
        status: WishlistStatus,
        yearMonth: String,
        reason: String?,
        decisionScore: Int,
        unlockAtMillis: Long,
    ): Result<Unit>

    suspend fun resolveWishlistItem(
        itemId: String,
        newStatus: WishlistStatus,
    ): Result<Unit>

    suspend fun deleteWishlistItem(itemId: String): Result<Unit>

    suspend fun addSavingsGoal(
        title: String,
        targetAmount: Double,
        initialAmount: Double,
        iconKey: GoalIconKey,
    ): Result<Unit>

    suspend fun contributeToGoal(goalId: String, newCurrentAmount: Double): Result<Unit>

    suspend fun deleteSavingsGoal(goalId: String): Result<Unit>
}
