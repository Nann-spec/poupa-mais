package com.example.ui.statement

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.ImportConfidence
import com.example.ai.ImportReviewFilter
import com.example.ai.ImportedTransactionDraft
import com.example.ai.StatementImportUiState
import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.data.formatBrl
import com.example.data.formatBrlInput
import com.example.ui.modals.AtelierCategoryCarousel
import com.example.ui.modals.AtelierDragHandle
import com.example.ui.modals.AtelierLedgerDivider
import com.example.ui.modals.AtelierLedgerGroupCard
import com.example.ui.modals.AtelierLedgerInputRow
import com.example.ui.modals.AtelierNecessitySelector
import com.example.ui.modals.AtelierSectionLabel
import com.example.ui.modals.AtelierSheetHeader
import com.example.ui.modals.AtelierSheetShape
import com.example.ui.modals.EditorialDualTypeToggle
import com.example.ui.modals.HeroAmountStage
import com.example.ui.modals.atelierTopGlow
import com.example.ui.theme.LocalFinanceColors

/**
 * Full-screen in-window overlay for reviewing and editing extracted bank statement transactions.
 * Rendered directly inside the Activity window (instead of an Android Dialog) so edge-to-edge
 * WindowInsets.safeDrawing always keeps the sticky confirmation button cleanly visible on any screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementReviewScreen(
    state: StatementImportUiState.Reviewing,
    onDismiss: () -> Unit,
    onFilterSelected: (ImportReviewFilter) -> Unit,
    onToggleSelection: (String) -> Unit,
    onToggleSelectAllVisible: (Set<String>, Boolean) -> Unit,
    onUpdateCategory: (String, TransactionCategory) -> Unit,
    onUpdateNecessity: (String, SpendingNecessity) -> Unit,
    onStartEditing: (String) -> Unit,
    onStopEditing: () -> Unit,
    onSaveDraftEdit: (
        draftId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        rawDescription: String,
    ) -> Unit,
    onConfirmImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current

    val selectedDrafts = remember(state.drafts) { state.drafts.filter { it.isSelected } }
    val selectedIncome = remember(selectedDrafts) {
        selectedDrafts.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val selectedExpense = remember(selectedDrafts) {
        selectedDrafts.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val selectedFrivolous = remember(selectedDrafts) {
        selectedDrafts
            .filter { it.type == TransactionType.EXPENSE && it.necessity == SpendingNecessity.FRIVOLOUS }
            .sumOf { it.amount }
    }
    val duplicateCount = remember(state.drafts) { state.drafts.count { it.isPotentialDuplicate } }
    val lowConfidenceCount = remember(state.drafts) {
        state.drafts.count { it.confidence == ImportConfidence.LOW }
    }

    val visibleDrafts = remember(state.drafts, state.activeFilter) {
        when (state.activeFilter) {
            ImportReviewFilter.ALL -> state.drafts
            ImportReviewFilter.FRIVOLOUS -> state.drafts.filter {
                it.type == TransactionType.EXPENSE && it.necessity == SpendingNecessity.FRIVOLOUS
            }
            ImportReviewFilter.DUPLICATES -> state.drafts.filter { it.isPotentialDuplicate }
            ImportReviewFilter.LOW_CONFIDENCE -> state.drafts.filter { it.confidence == ImportConfidence.LOW }
        }
    }
    val allVisibleSelected = visibleDrafts.isNotEmpty() && visibleDrafts.all { it.isSelected }

    BackHandler(onBack = onDismiss)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Compact Header
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.import_review_title),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                if (!state.bankDetected.isNullOrBlank()) {
                                    append(state.bankDetected)
                                    append(" · ")
                                }
                                append(state.fileName)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_statement_review_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar revisão")
                    }
                },
                actions = {
                    if (visibleDrafts.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                onToggleSelectAllVisible(
                                    visibleDrafts.map { it.draftId }.toSet(),
                                    !allVisibleSelected,
                                )
                            },
                            modifier = Modifier.testTag("toggle_select_all_drafts_button"),
                        ) {
                            Text(
                                text = if (allVisibleSelected) "Desmarcar" else "Todos",
                                maxLines = 1,
                            )
                        }
                    }
                },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // 2. Scrollable Middle Area (strictly bounded by weight(1f) so footer never clips)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!state.warningMessage.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = financeColors.goldContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = financeColors.goldAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = state.warningMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    // Summary Overview Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, financeColors.cardBorder, RoundedCornerShape(20.dp)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${selectedDrafts.size} de ${state.drafts.size} selecionados",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (duplicateCount > 0) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = financeColors.goldContainer,
                                        ) {
                                            Text(
                                                text = "$duplicateCount duplicata${if (duplicateCount == 1) "" else "s"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = financeColors.goldAccent,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ReviewMetricCol(
                                        label = "Entradas",
                                        value = formatBrl(selectedIncome),
                                        color = financeColors.income,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ReviewMetricCol(
                                        label = "Saídas",
                                        value = formatBrl(selectedExpense),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ReviewMetricCol(
                                        label = "Fúteis",
                                        value = formatBrl(selectedFrivolous),
                                        color = financeColors.frivolous,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                if (duplicateCount > 0) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Possíveis duplicatas já existentes na sua conta foram desmarcadas automaticamente — você pode reativá-las se quiser.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Filter Chips Row
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ImportReviewFilter.entries) { filter ->
                                val count = when (filter) {
                                    ImportReviewFilter.ALL -> state.drafts.size
                                    ImportReviewFilter.FRIVOLOUS -> state.drafts.count {
                                        it.type == TransactionType.EXPENSE && it.necessity == SpendingNecessity.FRIVOLOUS
                                    }
                                    ImportReviewFilter.DUPLICATES -> duplicateCount
                                    ImportReviewFilter.LOW_CONFIDENCE -> lowConfidenceCount
                                }
                                FilterChip(
                                    selected = state.activeFilter == filter,
                                    onClick = { onFilterSelected(filter) },
                                    label = { Text("${filter.labelPt} ($count)", maxLines = 1) },
                                    modifier = Modifier.testTag("review_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    if (visibleDrafts.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Nenhum lançamento neste filtro.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp),
                                )
                            }
                        }
                    } else {
                        items(visibleDrafts, key = { it.draftId }) { draft ->
                            StatementDraftCard(
                                draft = draft,
                                onToggleSelected = { onToggleSelection(draft.draftId) },
                                onCategoryChange = { cat -> onUpdateCategory(draft.draftId, cat) },
                                onNecessityChange = { nec -> onUpdateNecessity(draft.draftId, nec) },
                                onEditClick = { onStartEditing(draft.draftId) },
                            )
                        }
                    }
                }
            }

            // 3. Sticky Always-Visible Confirmation Footer (inside safeDrawing bounds)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        onClick = onConfirmImport,
                        enabled = selectedDrafts.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .heightIn(min = 52.dp)
                            .testTag("confirm_import_statement_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedDrafts.isEmpty()) {
                                "Selecione ao menos 1 lançamento"
                            } else {
                                "Confirmar e importar (${selectedDrafts.size})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    val editingDraft = state.drafts.firstOrNull { it.draftId == state.editingDraftId }
    if (editingDraft != null) {
        DraftQuickEditSheet(
            draft = editingDraft,
            onDismiss = onStopEditing,
            onSave = { title, amount, type, cat, nec, ym, day, rawDesc ->
                onSaveDraftEdit(
                    editingDraft.draftId,
                    title,
                    amount,
                    type,
                    cat,
                    nec,
                    ym,
                    day,
                    rawDesc,
                )
            },
        )
    }
}

@Composable
private fun ReviewMetricCol(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatementDraftCard(
    draft: ImportedTransactionDraft,
    onToggleSelected: () -> Unit,
    onCategoryChange: (TransactionCategory) -> Unit,
    onNecessityChange: (SpendingNecessity) -> Unit,
    onEditClick: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    var showCategoryMenu by remember(draft.draftId) { mutableStateOf(false) }
    var showNecessityMenu by remember(draft.draftId) { mutableStateOf(false) }

    val (necessityBg, necessityFg) = when (draft.necessity) {
        SpendingNecessity.INCOME -> financeColors.incomeContainer to financeColors.income
        SpendingNecessity.ESSENTIAL -> financeColors.essentialContainer to financeColors.essential
        SpendingNecessity.DESIRE -> financeColors.desireContainer to financeColors.desire
        SpendingNecessity.FRIVOLOUS -> financeColors.frivolousContainer to financeColors.frivolous
    }

    val amountColor = when {
        draft.type == TransactionType.INCOME -> financeColors.income
        draft.necessity == SpendingNecessity.FRIVOLOUS -> financeColors.frivolous
        else -> MaterialTheme.colorScheme.onSurface
    }
    val formattedDate = formatDraftDate(draft.yearMonth, draft.dayOfMonth)
    val categoriesForType = if (draft.type == TransactionType.INCOME) {
        TransactionCategory.incomeCategories()
    } else {
        TransactionCategory.expenseCategories()
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (draft.isSelected) 1.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (draft.isSelected) 1f else 0.62f)
            .border(
                width = 1.dp,
                color = when {
                    draft.isPotentialDuplicate -> financeColors.goldAccent.copy(alpha = 0.55f)
                    draft.isSelected -> financeColors.cardBorder
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(18.dp),
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEditClick)
            .testTag("statement_draft_card_${draft.draftId}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(
                    checked = draft.isSelected,
                    onCheckedChange = { onToggleSelected() },
                    modifier = Modifier.testTag("draft_checkbox_${draft.draftId}"),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = draft.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = (if (draft.type == TransactionType.INCOME) "+ " else "- ") + formatBrl(draft.amount),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = amountColor,
                                maxLines = 1,
                            )
                            Text(
                                text = formattedDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }

                    if (!draft.rawDescription.equals(draft.title, ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = draft.rawDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (draft.rationale.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = draft.rationale,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (draft.isPotentialDuplicate || draft.confidence == ImportConfidence.LOW) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (draft.isPotentialDuplicate) {
                                SmallStatusPill(
                                    icon = Icons.Rounded.ContentCopy,
                                    label = "Possível duplicata",
                                    bg = financeColors.goldContainer,
                                    fg = financeColors.goldAccent,
                                )
                            }
                            if (draft.confidence == ImportConfidence.LOW) {
                                SmallStatusPill(
                                    icon = Icons.Rounded.Warning,
                                    label = "Revisar",
                                    bg = financeColors.frivolousContainer,
                                    fg = financeColors.frivolous,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    // Inline Category Selector Chip
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showCategoryMenu = true }
                                .testTag("draft_category_chip_${draft.draftId}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = draft.category.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = draft.category.labelPt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Alterar categoria",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false },
                        ) {
                            categoriesForType.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.labelPt) },
                                    leadingIcon = {
                                        Icon(cat.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showCategoryMenu = false
                                        onCategoryChange(cat)
                                    },
                                )
                            }
                        }
                    }

                    // Inline Necessity Selector Chip
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = necessityBg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = draft.type == TransactionType.EXPENSE) {
                                    showNecessityMenu = true
                                }
                                .testTag("draft_necessity_chip_${draft.draftId}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = draft.necessity.shortLabelPt,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = necessityFg,
                                    maxLines = 1,
                                )
                                if (draft.type == TransactionType.EXPENSE) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Alterar consciência do gasto",
                                        tint = necessityFg,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        if (draft.type == TransactionType.EXPENSE) {
                            DropdownMenu(
                                expanded = showNecessityMenu,
                                onDismissRequest = { showNecessityMenu = false },
                            ) {
                                listOf(
                                    SpendingNecessity.ESSENTIAL,
                                    SpendingNecessity.DESIRE,
                                    SpendingNecessity.FRIVOLOUS,
                                ).forEach { nec ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(nec.labelPt, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    nec.helperPt,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        onClick = {
                                            showNecessityMenu = false
                                            onNecessityChange(nec)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar lançamento",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallStatusPill(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DraftQuickEditSheet(
    draft: ImportedTransactionDraft,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        rawDescription: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    var title by remember(draft.draftId) { mutableStateOf(draft.title) }
    var amountText by remember(draft.draftId) {
        mutableStateOf(formatBrlInput(draft.amount))
    }
    var type by remember(draft.draftId) { mutableStateOf(draft.type) }
    var category by remember(draft.draftId) { mutableStateOf(draft.category) }
    var necessity by remember(draft.draftId) { mutableStateOf(draft.necessity) }
    var yearMonth by remember(draft.draftId) { mutableStateOf(draft.yearMonth) }
    var dayText by remember(draft.draftId) { mutableStateOf(draft.dayOfMonth.toString()) }
    var rawDesc by remember(draft.draftId) { mutableStateOf(draft.rawDescription) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isExpense = type == TransactionType.EXPENSE
    val activeAccent = if (isExpense) financeColors.frivolous else financeColors.income
    val activeContainer = if (isExpense) financeColors.frivolousContainer else financeColors.incomeContainer

    val availableCategories = if (type == TransactionType.INCOME) {
        TransactionCategory.incomeCategories()
    } else {
        TransactionCategory.expenseCategories()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = AtelierSheetShape,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { AtelierDragHandle(accent = activeAccent) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .atelierTopGlow(activeAccent)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AtelierSheetHeader(
                title = "Ajustar item do extrato",
                subtitle = "Revise os detalhes antes de salvar no seu mês",
                icon = if (isExpense) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                accent = activeAccent,
                accentContainer = activeContainer,
                onDismiss = onDismiss,
            )

            EditorialDualTypeToggle(
                selectedType = type,
                onSelect = { optType ->
                    type = optType
                    val validCats = if (optType == TransactionType.INCOME) {
                        TransactionCategory.incomeCategories()
                    } else {
                        TransactionCategory.expenseCategories()
                    }
                    if (category !in validCats) {
                        category = validCats.first()
                    }
                    necessity = if (optType == TransactionType.INCOME) {
                        SpendingNecessity.INCOME
                    } else if (necessity == SpendingNecessity.INCOME) {
                        category.defaultNecessity.let {
                            if (it == SpendingNecessity.INCOME) SpendingNecessity.DESIRE else it
                        }
                    } else {
                        necessity
                    }
                },
            )

            HeroAmountStage(
                amountText = amountText,
                onAmountChange = {
                    amountText = it
                    validationError = null
                },
                accent = activeAccent,
                accentContainer = activeContainer,
                label = if (isExpense) "Valor do gasto" else "Valor da entrada",
            )

            AtelierLedgerGroupCard {
                AtelierLedgerInputRow(
                    label = "Nome do lançamento",
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    placeholder = "Ex: Supermercado, Farmácia",
                    leadingIcon = Icons.Rounded.EditNote,
                    iconTint = activeAccent,
                )
                AtelierLedgerDivider()
                Row(modifier = Modifier.fillMaxWidth()) {
                    AtelierLedgerInputRow(
                        label = "Dia",
                        value = dayText,
                        onValueChange = { dayText = it.filter { ch -> ch.isDigit() }.take(2) },
                        placeholder = "15",
                        leadingIcon = Icons.Rounded.CalendarToday,
                        iconTint = activeAccent,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.9f),
                    )
                    AtelierLedgerInputRow(
                        label = "Mês (AAAA-MM)",
                        value = yearMonth,
                        onValueChange = { yearMonth = it.take(7) },
                        placeholder = "2026-12",
                        leadingIcon = Icons.Rounded.CalendarMonth,
                        iconTint = activeAccent,
                        modifier = Modifier.weight(1.3f),
                    )
                }
                AtelierLedgerDivider()
                AtelierLedgerInputRow(
                    label = "Descrição original do banco",
                    value = rawDesc,
                    onValueChange = { rawDesc = it },
                    placeholder = "Texto original do extrato",
                    leadingIcon = Icons.Rounded.Description,
                    iconTint = activeAccent,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AtelierSectionLabel(text = "Categoria")
                AtelierCategoryCarousel(
                    categories = availableCategories,
                    selectedCategory = category,
                    accent = activeAccent,
                    accentContainer = activeContainer,
                    onSelect = { category = it },
                )
            }

            if (isExpense) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AtelierSectionLabel(text = "Esse gasto era realmente necessário?")
                    AtelierNecessitySelector(
                        selected = necessity,
                        onSelect = { necessity = it },
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    val parsedAmount = parseDraftAmount(amountText)
                    val parsedDay = dayText.toIntOrNull() ?: draft.dayOfMonth
                    val validYm = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$").matches(yearMonth.trim())
                    when {
                        title.trim().isEmpty() -> validationError = "Informe um nome para este item."
                        parsedAmount == null || parsedAmount <= 0.0 -> validationError = "Informe um valor maior que zero."
                        !validYm -> validationError = "Informe o mês no formato AAAA-MM (ex: 2026-12)."
                        else -> onSave(
                            title.trim(),
                            parsedAmount,
                            type,
                            category,
                            necessity,
                            yearMonth.trim(),
                            parsedDay.coerceIn(1, 31),
                            rawDesc,
                        )
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("save_draft_edit_button"),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Aplicar ajuste",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun parseDraftAmount(raw: String): Double? {
    val cleaned = raw.trim().replace("R$", "", ignoreCase = true).replace(" ", "")
    if (cleaned.isEmpty()) return null
    val normalized = if (cleaned.contains(',')) {
        cleaned.replace(".", "").replace(',', '.')
    } else {
        cleaned
    }
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}

private fun formatDraftDate(yearMonth: String, dayOfMonth: Int): String {
    val parts = yearMonth.split("-")
    val d = dayOfMonth.toString().padStart(2, '0')
    return if (parts.size == 2) "$d/${parts[1]}/${parts[0]}" else "$d/$yearMonth"
}
