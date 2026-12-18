package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinancialTransaction
import com.example.data.formatBrl
import com.example.ui.FinanceDashboardState
import com.example.ui.TransactionFilter
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionCardRow
import com.example.ui.statement.ImportHeaderActionChip
import com.example.ui.statement.StatementImportEntryCard
import com.example.ui.theme.LocalFinanceColors

@Composable
fun TransactionsScreen(
    state: FinanceDashboardState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onFilterSelected: (TransactionFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEditTransaction: (FinancialTransaction) -> Unit,
    onImportStatement: () -> Unit,
    onRequestUpgrade: (featureName: String, explanation: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.nav_transactions),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ImportHeaderActionChip(
                    isGuestMode = state.isGuestMode,
                    onClick = onImportStatement,
                )
            }
        }

        item {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonthSelectorBar(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    isNavigationLocked = state.isGuestMode,
                    onLockedClick = {
                        onRequestUpgrade(
                            "Histórico Multi-Mês",
                            "Vincule sua conta Google para consultar e editar lançamentos de meses anteriores e futuros.",
                        )
                    },
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, financeColors.cardBorder, RoundedCornerShape(18.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactTotalCol(
                        label = "Entradas",
                        value = formatBrl(state.summary.totalIncome),
                        color = financeColors.income,
                        modifier = Modifier.weight(1f),
                    )
                    CompactTotalCol(
                        label = "Saídas",
                        value = formatBrl(state.summary.totalExpense),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    CompactTotalCol(
                        label = "Extras",
                        value = formatBrl(state.summary.frivolousTotal),
                        color = financeColors.frivolous,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            StatementImportEntryCard(
                isGuestMode = state.isGuestMode,
                onImportClick = onImportStatement,
                onRequestUpgrade = onRequestUpgrade,
            )
        }

        item {
            if (state.isGuestMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onRequestUpgrade(
                                "Busca Inteligente de Lançamentos",
                                "Pesquise rapidamente por categoria, descrição ou observação em todo o seu histórico vinculando uma conta Google.",
                            )
                        }
                        .testTag("locked_search_bar"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                            Spacer(modifier = Modifier.size(12.dp))
                            Text(
                                text = "Procurar movimentações (entre com Google)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Busca bloqueada no modo convidado",
                            tint = financeColors.goldAccent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.tx_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpar busca")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transactions_search_input"),
                )
            }
        }

        item {
            val filters = listOf(
                TransactionFilter.ALL to stringResource(R.string.tx_filter_all),
                TransactionFilter.INCOME to stringResource(R.string.tx_filter_income),
                TransactionFilter.EXPENSE to stringResource(R.string.tx_filter_expense),
                TransactionFilter.FRIVOLOUS to stringResource(R.string.tx_filter_frivolous),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (filter, label) ->
                    val isLockedChip = state.isGuestMode && filter == TransactionFilter.FRIVOLOUS
                    val selected = state.activeFilter == filter && !isLockedChip
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (isLockedChip) {
                                onRequestUpgrade(
                                    "Filtro de gastos extras",
                                    "Veja apenas os gastos extras do mês para decidir o que cortar entrando com sua conta Google.",
                                )
                            } else {
                                onFilterSelected(filter)
                            }
                        },
                        label = { Text(label) },
                        trailingIcon = if (isLockedChip) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Filtro bloqueado",
                                    tint = financeColors.goldAccent,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        } else {
                            null
                        },
                        colors = if (filter == TransactionFilter.FRIVOLOUS) {
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = financeColors.frivolousContainer,
                                selectedLabelColor = financeColors.frivolous,
                            )
                        } else {
                            FilterChipDefaults.filterChipColors()
                        },
                        modifier = Modifier.testTag("tx_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        if (state.filteredMonthTransactions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, financeColors.cardBorder, RoundedCornerShape(22.dp)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.tx_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.tx_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(state.filteredMonthTransactions, key = { it.id }) { tx ->
                TransactionCardRow(
                    transaction = tx,
                    onClick = { onEditTransaction(tx) },
                )
            }
        }
    }
}

@Composable
private fun CompactTotalCol(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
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
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
