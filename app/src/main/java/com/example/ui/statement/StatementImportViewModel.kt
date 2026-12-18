package com.example.ui.statement

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DuplicateTransactionDetector
import com.example.ai.ImportReviewFilter
import com.example.ai.ImportedTransactionDraft
import com.example.ai.StatementAiAnalyzer
import com.example.ai.StatementFilePreprocessor
import com.example.ai.StatementImportUiState
import com.example.data.FinanceDataSource
import com.example.data.FinancialTransaction
import com.example.data.NewTransactionInput
import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.data.currentYearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "StatementImportVM"

class StatementImportViewModel(
    private val repository: FinanceDataSource,
    private val analyzer: StatementAiAnalyzer = StatementAiAnalyzer(),
) : ViewModel() {

    private val _uiState = MutableStateFlow<StatementImportUiState>(StatementImportUiState.Idle)
    val uiState: StateFlow<StatementImportUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var lastUri: Uri? = null
    private var lastForceImage: Boolean = false
    private var lastExistingTransactions: List<FinancialTransaction> = emptyList()
    private var lastFallbackYearMonth: String = currentYearMonth()

    fun openSourcePicker() {
        _uiState.value = StatementImportUiState.PickingSource
    }

    fun dismiss() {
        activeJob?.cancel()
        activeJob = null
        _uiState.value = StatementImportUiState.Idle
    }

    fun analyzeStatementUri(
        context: Context,
        uri: Uri,
        forceImage: Boolean,
        existingTransactions: List<FinancialTransaction>,
        fallbackYearMonth: String,
    ) {
        activeJob?.cancel()
        lastUri = uri
        lastForceImage = forceImage
        lastExistingTransactions = existingTransactions
        lastFallbackYearMonth = fallbackYearMonth

        val appContext = context.applicationContext
        activeJob = viewModelScope.launch {
            var currentFileName = "extrato"
            try {
                _uiState.value = StatementImportUiState.Analyzing(
                    fileName = currentFileName,
                    stageMessage = "Lendo arquivo do banco…",
                )

                val payload = withContext(Dispatchers.IO) {
                    StatementFilePreprocessor.prepareFromUri(
                        context = appContext,
                        uri = uri,
                        forceImage = forceImage,
                    )
                }
                currentFileName = payload.fileName
                _uiState.value = StatementImportUiState.Analyzing(
                    fileName = currentFileName,
                    stageMessage = "Identificando entradas, saídas e estabelecimentos…",
                )

                val analysis = analyzer.analyzePayload(
                    payload = payload,
                    fallbackYearMonth = fallbackYearMonth,
                    onStageUpdate = { stage, batchProgress, progressFraction ->
                        _uiState.value = StatementImportUiState.Analyzing(
                            fileName = currentFileName,
                            stageMessage = stage,
                            batchProgress = batchProgress,
                            progressFraction = progressFraction,
                        )
                    },
                )

                if (analysis.drafts.isEmpty()) {
                    _uiState.value = StatementImportUiState.Error(
                        fileName = currentFileName,
                        message = "Nenhuma movimentação financeira foi encontrada neste arquivo. " +
                            "Verifique se o PDF não está protegido por senha ou tente enviar em CSV, OFX ou print nítido.",
                        canRetry = true,
                    )
                    return@launch
                }

                val draftsWithDuplicateFlags = DuplicateTransactionDetector.markPotentialDuplicates(
                    drafts = analysis.drafts,
                    existingTransactions = existingTransactions,
                )

                _uiState.value = StatementImportUiState.Reviewing(
                    fileName = currentFileName,
                    bankDetected = analysis.bankDetected,
                    drafts = draftsWithDuplicateFlags,
                    activeFilter = ImportReviewFilter.ALL,
                    editingDraftId = null,
                    warningMessage = analysis.warningMessage,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Statement AI analysis timed out after fallback attempt", e)
                _uiState.value = StatementImportUiState.Error(
                    fileName = currentFileName,
                    message = "A análise demorou mais do que o esperado devido à conexão ou tamanho do extrato. Toque em tentar novamente ou envie em CSV/OFX para leitura instantânea.",
                    canRetry = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Statement analysis failed", e)
                val friendly = formatAnalysisError(e)
                _uiState.value = StatementImportUiState.Error(
                    fileName = currentFileName,
                    message = friendly,
                    canRetry = true,
                )
            }
        }
    }

    fun retryLastAnalysis(context: Context) {
        val uri = lastUri ?: run {
            _uiState.value = StatementImportUiState.PickingSource
            return
        }
        analyzeStatementUri(
            context = context,
            uri = uri,
            forceImage = lastForceImage,
            existingTransactions = lastExistingTransactions,
            fallbackYearMonth = lastFallbackYearMonth,
        )
    }

    fun setReviewFilter(filter: ImportReviewFilter) {
        updateReviewState { it.copy(activeFilter = filter) }
    }

    fun toggleDraftSelection(draftId: String) {
        updateReviewState { review ->
            review.copy(
                drafts = review.drafts.map { draft ->
                    if (draft.draftId == draftId) draft.copy(isSelected = !draft.isSelected) else draft
                }
            )
        }
    }

    fun setAllVisibleSelected(visibleIds: Set<String>, selected: Boolean) {
        updateReviewState { review ->
            review.copy(
                drafts = review.drafts.map { draft ->
                    if (draft.draftId in visibleIds) draft.copy(isSelected = selected) else draft
                }
            )
        }
    }

    fun updateDraftCategory(draftId: String, category: TransactionCategory) {
        updateReviewState { review ->
            review.copy(
                drafts = review.drafts.map { draft ->
                    if (draft.draftId != draftId) return@map draft
                    val nextType = if (category in TransactionCategory.incomeCategories() && category != TransactionCategory.OTHER) {
                        TransactionType.INCOME
                    } else if (draft.type == TransactionType.INCOME && category !in TransactionCategory.incomeCategories()) {
                        TransactionType.EXPENSE
                    } else {
                        draft.type
                    }
                    val nextNecessity = when {
                        nextType == TransactionType.INCOME -> SpendingNecessity.INCOME
                        draft.necessity == SpendingNecessity.INCOME -> category.defaultNecessity.let {
                            if (it == SpendingNecessity.INCOME) SpendingNecessity.DESIRE else it
                        }
                        else -> draft.necessity
                    }
                    draft.copy(
                        type = nextType,
                        category = category,
                        necessity = nextNecessity,
                    )
                }
            )
        }
    }

    fun updateDraftNecessity(draftId: String, necessity: SpendingNecessity) {
        updateReviewState { review ->
            review.copy(
                drafts = review.drafts.map { draft ->
                    if (draft.draftId != draftId) return@map draft
                    if (draft.type == TransactionType.INCOME) {
                        draft.copy(necessity = SpendingNecessity.INCOME)
                    } else {
                        val validNecessity = if (necessity == SpendingNecessity.INCOME) {
                            SpendingNecessity.ESSENTIAL
                        } else {
                            necessity
                        }
                        draft.copy(necessity = validNecessity)
                    }
                }
            )
        }
    }

    fun startEditingDraft(draftId: String) {
        updateReviewState { it.copy(editingDraftId = draftId) }
    }

    fun stopEditingDraft() {
        updateReviewState { it.copy(editingDraftId = null) }
    }

    fun updateDraftDetails(
        draftId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        rawDescription: String,
    ) {
        val resolvedNecessity = if (type == TransactionType.INCOME) {
            SpendingNecessity.INCOME
        } else if (necessity == SpendingNecessity.INCOME) {
            SpendingNecessity.ESSENTIAL
        } else {
            necessity
        }

        updateReviewState { review ->
            review.copy(
                editingDraftId = null,
                drafts = review.drafts.map { draft ->
                    if (draft.draftId != draftId) {
                        draft
                    } else {
                        draft.copy(
                            title = title.trim().take(120),
                            amount = amount.coerceIn(0.01, 10_000_000.0),
                            type = type,
                            category = category,
                            necessity = resolvedNecessity,
                            yearMonth = yearMonth,
                            dayOfMonth = dayOfMonth.coerceIn(1, 31),
                            rawDescription = rawDescription.trim().take(220),
                        )
                    }
                },
            )
        }
    }

    fun confirmImport(
        onCompleted: (importedCount: Int, primaryYearMonth: String?) -> Unit,
    ) {
        val review = _uiState.value as? StatementImportUiState.Reviewing ?: return
        val selected = review.drafts.filter { it.isSelected }
        if (selected.isEmpty()) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = StatementImportUiState.Saving(totalCount = selected.size)

            val inputs = selected.map { draft ->
                val notePrefix = buildString {
                    if (!review.bankDetected.isNullOrBlank()) {
                        append("Extrato ${review.bankDetected}: ")
                    } else {
                        append("Extrato: ")
                    }
                    append(draft.rawDescription)
                }.take(300)

                NewTransactionInput(
                    title = draft.title,
                    amount = draft.amount,
                    type = draft.type,
                    category = draft.category,
                    necessity = draft.necessity,
                    yearMonth = draft.yearMonth,
                    dayOfMonth = draft.dayOfMonth,
                    note = notePrefix,
                )
            }

            val result = repository.addTransactionsBatch(inputs)
            result.onSuccess { count ->
                val primaryYearMonth = selected
                    .groupingBy { it.yearMonth }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                _uiState.value = StatementImportUiState.Idle
                onCompleted(count, primaryYearMonth)
            }.onFailure { err ->
                Log.e(TAG, "Batch import save failed", err)
                _uiState.value = StatementImportUiState.Error(
                    fileName = review.fileName,
                    message = err.localizedMessage ?: "Não foi possível salvar os lançamentos importados.",
                    canRetry = false,
                )
            }
        }
    }

    private fun updateReviewState(
        transform: (StatementImportUiState.Reviewing) -> StatementImportUiState.Reviewing,
    ) {
        val current = _uiState.value
        if (current is StatementImportUiState.Reviewing) {
            _uiState.value = transform(current)
        }
    }

    private fun formatAnalysisError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "senha" in lower || "password" in lower || "encrypt" in lower || "corrupt" in lower ->
                "O PDF parece estar protegido por senha ou corrompido. Remova a senha do PDF ou exporte o extrato em CSV/OFX ou print."
            "app check" in lower || "403" in lower ->
                "Erro de autenticação do serviço de IA (App Check): $raw"
            "unable to resolve host" in lower || "unknownhost" in lower || "failed to connect" in lower || "network" in lower || "no address associated" in lower ->
                "Sem conexão estável com a internet para analisar o extrato. Verifique seu Wi-Fi ou dados móveis e tente novamente."
            "429" in lower || "quota" in lower || "resource_exhausted" in lower || "resource exhausted" in lower || "overloaded" in lower || "503" in lower || "unavailable" in lower ->
                "O serviço de IA está temporariamente congestionado. Aguarde alguns segundos e toque em Tentar novamente."
            "max_tokens" in lower || "response stopped" in lower ->
                "O extrato enviado é muito denso para leitura única. Tente exportar em CSV/OFX ou dividir o período."
            raw.isNotBlank() -> raw
            else -> "Não foi possível ler o extrato. Tente outro arquivo em PDF, CSV, OFX ou imagem."
        }
    }
}
