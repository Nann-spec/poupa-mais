package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Strictly local on-device data source for Guest Tour mode.
 * Never touches Firebase Firestore or Firebase Auth.
 */
class LocalGuestRepository(context: Context) : FinanceDataSource {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(
        UserProfile(
            userId = GUEST_USER_ID,
            displayName = "Convidado",
            monthlyIncomeGoal = 4500.0,
            frivolousMonthlyLimit = 350.0,
            monthlySavingsTarget = 900.0,
            workHoursPerMonth = 160,
        )
    )

    private val _transactions = MutableStateFlow(loadTransactionsFromPrefs())
    private val _wishlist = MutableStateFlow<List<WishlistItem>>(emptyList())
    private val _goals = MutableStateFlow<List<SavingsGoal>>(emptyList())

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = _profile.asStateFlow()

    override fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> =
        _transactions.asStateFlow()

    override fun observeWishlist(userId: String): Flow<List<WishlistItem>> = _wishlist.asStateFlow()

    override fun observeGoals(userId: String): Flow<List<SavingsGoal>> = _goals.asStateFlow()

    override suspend fun ensureUserProfile(defaultName: String): Result<Unit> = Result.success(Unit)

    override suspend fun updateUserProfile(
        displayName: String,
        monthlyIncomeGoal: Double,
        frivolousMonthlyLimit: Double,
        monthlySavingsTarget: Double,
        workHoursPerMonth: Int,
    ): Result<Unit> = Result.failure(
        IllegalStateException("Vincule uma conta Google para personalizar suas metas mensais.")
    )

    override suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ): Result<Unit> {
        val current = _transactions.value
        if (current.size >= GUEST_MAX_TRANSACTIONS) {
            return Result.failure(
                IllegalStateException("Limite de $GUEST_MAX_TRANSACTIONS lançamentos no modo convidado atingido.")
            )
        }
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Informe uma descrição."))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Informe um valor maior que zero."))

        val resolvedNecessity = if (type == TransactionType.INCOME) {
            SpendingNecessity.INCOME
        } else if (necessity == SpendingNecessity.INCOME) {
            SpendingNecessity.ESSENTIAL
        } else {
            necessity
        }

        val now = Timestamp.now()
        val newTx = FinancialTransaction(
            id = "guest_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            userId = GUEST_USER_ID,
            title = cleanTitle,
            amount = amount,
            type = type.name,
            category = category.name,
            necessity = resolvedNecessity.name,
            yearMonth = yearMonth,
            dayOfMonth = dayOfMonth.coerceIn(1, 31),
            note = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now,
        )
        val updated = sortTransactions(current + newTx)
        _transactions.value = updated
        persistTransactions(updated)
        return Result.success(Unit)
    }

    override suspend fun addTransactionsBatch(items: List<NewTransactionInput>): Result<Int> =
        Result.failure(
            IllegalStateException("Vincule sua conta Google para importar extratos bancários com IA.")
        )

    override suspend fun updateTransaction(
        transactionId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Informe uma descrição."))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Informe um valor maior que zero."))

        val resolvedNecessity = if (type == TransactionType.INCOME) {
            SpendingNecessity.INCOME
        } else if (necessity == SpendingNecessity.INCOME) {
            SpendingNecessity.ESSENTIAL
        } else {
            necessity
        }

        val updated = sortTransactions(
            _transactions.value.map { tx ->
                if (tx.id == transactionId) {
                    tx.copy(
                        title = cleanTitle,
                        amount = amount,
                        type = type.name,
                        category = category.name,
                        necessity = resolvedNecessity.name,
                        yearMonth = yearMonth,
                        dayOfMonth = dayOfMonth.coerceIn(1, 31),
                        note = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                        updatedAt = Timestamp.now(),
                    )
                } else {
                    tx
                }
            }
        )
        _transactions.value = updated
        persistTransactions(updated)
        return Result.success(Unit)
    }

    override suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        val updated = _transactions.value.filterNot { it.id == transactionId }
        _transactions.value = updated
        persistTransactions(updated)
        return Result.success(Unit)
    }

    override suspend fun addWishlistItem(
        title: String,
        price: Double,
        category: TransactionCategory,
        status: WishlistStatus,
        yearMonth: String,
        reason: String?,
        decisionScore: Int,
        unlockAtMillis: Long,
    ): Result<Unit> = Result.failure(
        IllegalStateException("Vincule sua conta Google para salvar decisões e usar a Lista de Espera de 48h.")
    )

    override suspend fun resolveWishlistItem(
        itemId: String,
        newStatus: WishlistStatus,
    ): Result<Unit> = Result.failure(
        IllegalStateException("Recurso exclusivo para contas vinculadas.")
    )

    override suspend fun deleteWishlistItem(itemId: String): Result<Unit> = Result.success(Unit)

    override suspend fun addSavingsGoal(
        title: String,
        targetAmount: Double,
        initialAmount: Double,
        iconKey: GoalIconKey,
    ): Result<Unit> = Result.failure(
        IllegalStateException("Vincule sua conta Google para criar metas de poupança.")
    )

    override suspend fun contributeToGoal(goalId: String, newCurrentAmount: Double): Result<Unit> =
        Result.failure(IllegalStateException("Recurso exclusivo para contas vinculadas."))

    override suspend fun deleteSavingsGoal(goalId: String): Result<Unit> = Result.success(Unit)

    fun clearLocalTestData() {
        _transactions.value = emptyList()
        prefs.edit().remove(KEY_TRANSACTIONS).apply()
    }

    private fun sortTransactions(list: List<FinancialTransaction>): List<FinancialTransaction> =
        list.sortedWith(
            compareByDescending<FinancialTransaction> { it.yearMonth }
                .thenByDescending { it.dayOfMonth }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        )

    private fun persistTransactions(list: List<FinancialTransaction>) {
        val arr = JSONArray()
        list.forEach { tx ->
            arr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("title", tx.title)
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("category", tx.category)
                    put("necessity", tx.necessity)
                    put("yearMonth", tx.yearMonth)
                    put("dayOfMonth", tx.dayOfMonth)
                    if (tx.note != null) put("note", tx.note)
                    put("createdAtSec", tx.createdAt?.seconds ?: 0L)
                }
            )
        }
        prefs.edit().putString(KEY_TRANSACTIONS, arr.toString()).apply()
    }

    private fun loadTransactionsFromPrefs(): List<FinancialTransaction> {
        val raw = prefs.getString(KEY_TRANSACTIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<FinancialTransaction>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val sec = obj.optLong("createdAtSec", 0L)
                val ts = if (sec > 0L) Timestamp(sec, 0) else null
                result += FinancialTransaction(
                    id = obj.optString("id", "guest_$i"),
                    userId = GUEST_USER_ID,
                    title = obj.optString("title", ""),
                    amount = obj.optDouble("amount", 0.0),
                    type = obj.optString("type", TransactionType.EXPENSE.name),
                    category = obj.optString("category", TransactionCategory.OTHER.name),
                    necessity = obj.optString("necessity", SpendingNecessity.ESSENTIAL.name),
                    yearMonth = obj.optString("yearMonth", currentYearMonth()),
                    dayOfMonth = obj.optInt("dayOfMonth", currentDayOfMonth()).coerceIn(1, 31),
                    note = obj.optString("note", "").takeIf { it.isNotEmpty() },
                    createdAt = ts,
                    updatedAt = ts,
                )
            }
            sortTransactions(result)
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val GUEST_USER_ID = "local_guest_tour"
        private const val PREFS_NAME = "poupamais_guest_sandbox"
        private const val KEY_TRANSACTIONS = "guest_transactions_json"
    }
}
