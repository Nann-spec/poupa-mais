package com.example.ai

import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType

enum class ImportConfidence(val labelPt: String) {
    HIGH("Alta confiança"),
    MEDIUM("Confiança média"),
    LOW("Revisar");

    companion object {
        fun fromRaw(raw: String): ImportConfidence =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class ImportReviewFilter(val labelPt: String) {
    ALL("Todos"),
    FRIVOLOUS("Fúteis"),
    DUPLICATES("Duplicados"),
    LOW_CONFIDENCE("Revisar"),
}

data class ImportedTransactionDraft(
    val draftId: String,
    val title: String,
    val rawDescription: String,
    val amount: Double,
    val type: TransactionType,
    val category: TransactionCategory,
    val necessity: SpendingNecessity,
    val yearMonth: String,
    val dayOfMonth: Int,
    val confidence: ImportConfidence,
    val rationale: String,
    val isPotentialDuplicate: Boolean = false,
    val isSelected: Boolean = true,
)

data class StatementAnalysisResult(
    val bankDetected: String?,
    val drafts: List<ImportedTransactionDraft>,
    val warningMessage: String? = null,
)

sealed interface StatementInputPayload {
    val fileName: String

    data class TextBatches(
        override val fileName: String,
        val formatLabel: String,
        val batches: List<String>,
        val headerPrefix: String = "",
    ) : StatementInputPayload

    data class PdfDocument(
        override val fileName: String,
        val bytes: ByteArray,
    ) : StatementInputPayload

    /**
     * Multi-page PDFs rendered locally page-by-page into compact crisp JPEGs so each
     * AI call processes only one page (~15-30 transactions) instead of timing out or
     * hitting maxOutputTokens on dense multi-page statements.
     */
    data class PageImageBatches(
        override val fileName: String,
        val formatLabel: String,
        val pagesJpegBytes: List<ByteArray>,
        val totalOriginalPages: Int,
    ) : StatementInputPayload

    data class ImageDocument(
        override val fileName: String,
        val jpegBytes: ByteArray,
    ) : StatementInputPayload
}

sealed interface StatementImportUiState {
    data object Idle : StatementImportUiState
    data object PickingSource : StatementImportUiState

    data class Analyzing(
        val fileName: String,
        val stageMessage: String,
        val batchProgress: String? = null,
        val progressFraction: Float? = null,
    ) : StatementImportUiState

    data class Reviewing(
        val fileName: String,
        val bankDetected: String?,
        val drafts: List<ImportedTransactionDraft>,
        val activeFilter: ImportReviewFilter = ImportReviewFilter.ALL,
        val editingDraftId: String? = null,
        val warningMessage: String? = null,
    ) : StatementImportUiState

    data class Saving(
        val totalCount: Int,
    ) : StatementImportUiState

    data class Error(
        val fileName: String?,
        val message: String,
        val canRetry: Boolean = false,
    ) : StatementImportUiState
}
