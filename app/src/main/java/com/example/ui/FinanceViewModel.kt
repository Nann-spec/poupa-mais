package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceAnalytics
import com.example.data.FinanceDataSource
import com.example.data.FinancialTransaction
import com.example.data.GUEST_MAX_TRANSACTIONS
import com.example.data.GoalIconKey
import com.example.data.LocalGuestRepository
import com.example.data.MonthlySummary
import com.example.data.MonthlyTrendPoint
import com.example.data.SavingsGoal
import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.data.UserProfile
import com.example.data.WishlistItem
import com.example.data.WishlistStatus
import com.example.data.currentDayOfMonth
import com.example.data.currentYearMonth
import com.example.data.formatBrl
import com.example.data.shiftYearMonth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TransactionFilter { ALL, INCOME, EXPENSE, FRIVOLOUS }

data class FinanceDashboardState(
    val isGuestMode: Boolean,
    val guestMaxTransactions: Int,
    val selectedYearMonth: String,
    val profile: UserProfile,
    val allTransactions: List<FinancialTransaction>,
    val monthTransactions: List<FinancialTransaction>,
    val filteredMonthTransactions: List<FinancialTransaction>,
    val wishlist: List<WishlistItem>,
    val goals: List<SavingsGoal>,
    val summary: MonthlySummary,
    val sixMonthTrend: List<MonthlyTrendPoint>,
    val activeFilter: TransactionFilter,
    val searchQuery: String,
)

class FinanceViewModel(
    private val repository: FinanceDataSource,
    private val currentUserId: String,
    private val defaultDisplayName: String,
    val isGuestMode: Boolean = false,
) : ViewModel() {

    private val _selectedYearMonth = MutableStateFlow(currentYearMonth())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _activeFilter = MutableStateFlow(TransactionFilter.ALL)
    private val _searchQuery = MutableStateFlow("")

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultDisplayName)
        }
    }

    private data class FilterInputs(
        val yearMonth: String,
        val filter: TransactionFilter,
        val query: String,
    )

    private val filterFlow = combine(
        _selectedYearMonth,
        _activeFilter,
        _searchQuery,
    ) { ym, filter, query ->
        FilterInputs(ym, filter, query)
    }

    val uiState: StateFlow<UiState<FinanceDashboardState>> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeWishlist(currentUserId),
        repository.observeGoals(currentUserId),
        filterFlow,
    ) { profileOrNull, transactions, wishlist, goals, filters ->
        val profile = profileOrNull ?: UserProfile(
            userId = currentUserId,
            displayName = defaultDisplayName.ifBlank { "Usuário PoupaMais" },
        )
        val monthTxs = transactions.filter { it.yearMonth == filters.yearMonth }
        val filtered = monthTxs.filter { tx ->
            val matchesFilter = when (filters.filter) {
                TransactionFilter.ALL -> true
                TransactionFilter.INCOME -> tx.parsedType == TransactionType.INCOME
                TransactionFilter.EXPENSE -> tx.parsedType == TransactionType.EXPENSE
                TransactionFilter.FRIVOLOUS ->
                    tx.parsedType == TransactionType.EXPENSE && tx.parsedNecessity == SpendingNecessity.FRIVOLOUS
            }
            val q = filters.query.trim()
            val matchesQuery = q.isEmpty() ||
                tx.title.contains(q, ignoreCase = true) ||
                (tx.note?.contains(q, ignoreCase = true) == true) ||
                tx.parsedCategory.labelPt.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        val summary = FinanceAnalytics.computeMonthlySummary(
            yearMonth = filters.yearMonth,
            allTransactions = transactions,
            allWishlist = wishlist,
            profile = profile,
        )
        val trend = FinanceAnalytics.computeSixMonthTrend(
            anchorYearMonth = filters.yearMonth,
            allTransactions = transactions,
        )
        UiState.Success(
            FinanceDashboardState(
                isGuestMode = isGuestMode,
                guestMaxTransactions = GUEST_MAX_TRANSACTIONS,
                selectedYearMonth = filters.yearMonth,
                profile = profile,
                allTransactions = transactions,
                monthTransactions = monthTxs,
                filteredMonthTransactions = filtered,
                wishlist = wishlist,
                goals = goals,
                summary = summary,
                sixMonthTrend = trend,
                activeFilter = filters.filter,
                searchQuery = filters.query,
            )
        ) as UiState<FinanceDashboardState>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing financial data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao sincronizar seus dados financeiros."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    fun previousMonth() {
        _selectedYearMonth.value = shiftYearMonth(_selectedYearMonth.value, -1)
    }

    fun nextMonth() {
        _selectedYearMonth.value = shiftYearMonth(_selectedYearMonth.value, 1)
    }

    fun selectYearMonth(yearMonth: String) {
        _selectedYearMonth.value = yearMonth
    }

    fun setFilter(filter: TransactionFilter) {
        _activeFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun consumeFeedback() {
        _feedbackMessage.value = null
    }

    fun clearGuestTestData() {
        (repository as? LocalGuestRepository)?.clearLocalTestData()
        _feedbackMessage.value = "Dados locais de teste limpos."
    }

    fun onStatementImportCompleted(importedCount: Int, primaryYearMonth: String?) {
        if (!primaryYearMonth.isNullOrBlank()) {
            _selectedYearMonth.value = primaryYearMonth
        }
        _feedbackMessage.value = if (importedCount == 1) {
            "1 lançamento importado do extrato com sucesso!"
        } else {
            "$importedCount lançamentos importados do extrato com sucesso!"
        }
    }

    fun saveTransaction(
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    necessity = necessity,
                    yearMonth = yearMonth,
                    dayOfMonth = dayOfMonth,
                    note = note,
                )
            } else {
                repository.updateTransaction(
                    transactionId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    necessity = necessity,
                    yearMonth = yearMonth,
                    dayOfMonth = dayOfMonth,
                    note = note,
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (existingId.isNullOrBlank()) {
                    "Lançamento registrado com sucesso."
                } else {
                    "Lançamento atualizado."
                }
                onComplete()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Não foi possível salvar o lançamento."
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val result = repository.deleteTransaction(transactionId)
            result.onSuccess {
                _feedbackMessage.value = "Lançamento removido."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Erro ao excluir lançamento."
            }
        }
    }

    fun logResistedImpulse(
        title: String,
        price: Double,
        category: TransactionCategory,
        score: Int,
        reason: String?,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addWishlistItem(
                title = title,
                price = price,
                category = category,
                status = WishlistStatus.RESISTED,
                yearMonth = _selectedYearMonth.value,
                reason = reason,
                decisionScore = score,
                unlockAtMillis = System.currentTimeMillis(),
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Parabéns! Você poupou ${formatBrl(price)} evitando esse impulso."
                onComplete()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Não foi possível registrar economia."
            }
        }
    }

    fun addToCoolingOffList(
        title: String,
        price: Double,
        category: TransactionCategory,
        score: Int,
        reason: String?,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val unlock48h = System.currentTimeMillis() + 48L * 60L * 60L * 1000L
            val result = repository.addWishlistItem(
                title = title,
                price = price,
                category = category,
                status = WishlistStatus.WAITING,
                yearMonth = _selectedYearMonth.value,
                reason = reason,
                decisionScore = score,
                unlockAtMillis = unlock48h,
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Adicionado à Lista de Espera de 48h!"
                onComplete()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Erro ao salvar na lista de espera."
            }
        }
    }

    fun markWishlistResisted(item: WishlistItem) {
        viewModelScope.launch {
            val result = repository.resolveWishlistItem(item.id, WishlistStatus.RESISTED)
            result.onSuccess {
                _feedbackMessage.value = "Você resistiu e economizou ${formatBrl(item.price)}!"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Erro ao atualizar item."
            }
        }
    }

    fun markWishlistBoughtAndRecordExpense(item: WishlistItem) {
        viewModelScope.launch {
            val resolveResult = repository.resolveWishlistItem(item.id, WishlistStatus.BOUGHT)
            if (resolveResult.isSuccess) {
                repository.addTransaction(
                    title = item.title,
                    amount = item.price,
                    type = TransactionType.EXPENSE,
                    category = item.parsedCategory,
                    necessity = if (item.decisionScore >= 3) SpendingNecessity.DESIRE else SpendingNecessity.FRIVOLOUS,
                    yearMonth = currentYearMonth(),
                    dayOfMonth = currentDayOfMonth(),
                    note = "Comprado após pausa de 48h",
                )
                _feedbackMessage.value = "Compra registrada nos lançamentos."
            } else {
                _feedbackMessage.value = resolveResult.exceptionOrNull()?.localizedMessage ?: "Erro ao atualizar item."
            }
        }
    }

    fun deleteWishlistItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteWishlistItem(itemId)
        }
    }

    fun addSavingsGoal(
        title: String,
        targetAmount: Double,
        initialAmount: Double,
        iconKey: GoalIconKey,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addSavingsGoal(title, targetAmount, initialAmount, iconKey)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Meta criada! Cada economia conta."
                onComplete()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Não foi possível criar a meta."
            }
        }
    }

    fun addContributionToGoal(goal: SavingsGoal, delta: Double) {
        viewModelScope.launch {
            val nextAmount = (goal.currentAmount + delta).coerceAtLeast(0.0)
            val result = repository.contributeToGoal(goal.id, nextAmount)
            result.onSuccess {
                _feedbackMessage.value = "+${formatBrl(delta)} adicionados à meta ${goal.title}!"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Erro ao atualizar meta."
            }
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch {
            val result = repository.deleteSavingsGoal(goalId)
            result.onSuccess {
                _feedbackMessage.value = "Meta excluída."
            }
        }
    }

    fun updateProfileSettings(
        displayName: String,
        monthlyIncomeGoal: Double,
        frivolousMonthlyLimit: Double,
        monthlySavingsTarget: Double,
        workHoursPerMonth: Int,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateUserProfile(
                displayName = displayName,
                monthlyIncomeGoal = monthlyIncomeGoal,
                frivolousMonthlyLimit = frivolousMonthlyLimit,
                monthlySavingsTarget = monthlySavingsTarget,
                workHoursPerMonth = workHoursPerMonth,
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Metas mensais atualizadas."
                onComplete()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Erro ao salvar configurações."
            }
        }
    }

    private companion object {
        const val TAG = "FinanceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
