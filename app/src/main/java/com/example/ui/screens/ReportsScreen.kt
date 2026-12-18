package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceAnalytics
import com.example.data.formatBrl
import com.example.data.formatPercent
import com.example.ui.FinanceDashboardState
import com.example.ui.components.CategoryBreakdownList
import com.example.ui.components.ConsciousnessDonutChart
import com.example.ui.components.LockedFeatureOverlayCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SixMonthProgressChart
import com.example.ui.theme.LocalFinanceColors
import kotlin.math.abs
import kotlin.math.max

@Composable
fun ReportsScreen(
    state: FinanceDashboardState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectYearMonth: (String) -> Unit,
    onRequestUpgrade: (featureName: String, explanation: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val financeColors = LocalFinanceColors.current
    val summary = state.summary

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reports_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (state.isGuestMode) {
                            onRequestUpgrade(
                                "Exportar e Compartilhar Relatório",
                                "Vincule sua conta Google para gerar e compartilhar o resumo completo do seu relatório mensal.",
                            )
                        } else {
                            val reportText = FinanceAnalytics.buildShareableMonthlyReport(summary)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, reportText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Compartilhar relatório mensal"))
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("share_report_button"),
                ) {
                    Icon(
                        imageVector = if (state.isGuestMode) Icons.Rounded.Lock else Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_report),
                        tint = if (state.isGuestMode) financeColors.goldAccent else MaterialTheme.colorScheme.primary,
                    )
                }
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
                            "Relatórios de Meses Anteriores",
                            "Vincule sua conta Google para consultar relatórios históricos e comparar seu progresso mês a mês.",
                        )
                    },
                )
            }
        }

        // KPI 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReportKpiCard(
                        title = "Quanto você guardou",
                        value = formatPercent(max(0.0, summary.savingsRate)),
                        subtitle = if (summary.savingsRate >= 0.2) "Acima da meta ideal de 20%" else "Meta ideal: guardar 20%",
                        accent = financeColors.income,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    ReportKpiCard(
                        title = "Gastos extras",
                        value = formatBrl(summary.frivolousTotal),
                        subtitle = summary.previousMonthFrivolousDelta?.let { delta ->
                            val arrow = if (delta <= 0) "↓" else "↑"
                            "$arrow ${formatPercent(abs(delta))} vs. mês anterior"
                        } ?: "${formatPercent(summary.frivolousShareOfExpenses)} das saídas",
                        accent = financeColors.frivolous,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReportKpiCard(
                        title = "Quanto sobrou",
                        value = formatBrl(summary.netBalance),
                        subtitle = "Entradas menos saídas",
                        accent = if (summary.netBalance >= 0) financeColors.income else financeColors.frivolous,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    ReportKpiCard(
                        title = "Compras evitadas",
                        value = formatBrl(summary.resistedSavingsThisMonth),
                        subtitle = "Salvo no mês",
                        accent = financeColors.goldAccent,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        // 6-Month Progress Chart (explicitly locked in Guest Tour)
        item {
            val evolutionCard: @Composable () -> Unit = {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, financeColors.cardBorder, RoundedCornerShape(22.dp)),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.reports_evolution_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Toque em qualquer mês para ver entradas, saídas e gastos extras.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        SixMonthProgressChart(
                            points = state.sixMonthTrend,
                            selectedYearMonth = state.selectedYearMonth,
                            onMonthSelected = onSelectYearMonth,
                        )
                    }
                }
            }

            if (state.isGuestMode) {
                LockedFeatureOverlayCard(
                    featureTitle = "Gráfico de Evolução (6 Meses)",
                    featureDescription = "Compare receitas, despesas e redução de gastos fúteis ao longo dos últimos 6 meses.",
                    onUnlockClick = {
                        onRequestUpgrade(
                            "Gráfico de Evolução Mensal",
                            "Acompanhe sua curva de progresso dos últimos 6 meses com histórico salvo na nuvem vinculando sua conta Google.",
                        )
                    },
                    testTagName = "locked_six_month_chart",
                    previewContent = evolutionCard,
                )
            } else {
                evolutionCard()
            }
        }

        // Consciousness Donut Chart (unlocked for Guest Tour so curious users see live chart polish!)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, financeColors.cardBorder, RoundedCornerShape(22.dp)),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.reports_consciousness_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Como suas saídas foram divididas entre contas essenciais, lazer e gastos extras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    ConsciousnessDonutChart(
                        essentialTotal = summary.essentialTotal,
                        desireTotal = summary.desireTotal,
                        frivolousTotal = summary.frivolousTotal,
                    )
                }
            }
        }

        // Category Breakdown Chart (explicitly locked in Guest Tour)
        item {
            val categoryCard: @Composable () -> Unit = {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, financeColors.cardBorder, RoundedCornerShape(22.dp)),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.reports_categories_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        if (summary.categoryBreakdowns.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoGraph,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.reports_empty_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.reports_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            CategoryBreakdownList(breakdowns = summary.categoryBreakdowns)
                        }
                    }
                }
            }

            if (state.isGuestMode) {
                LockedFeatureOverlayCard(
                    featureTitle = "Ranking Detalhado por Categoria",
                    featureDescription = "Descubra exatamente em quais categorias seu dinheiro escapa e quanto delas são gastos fúteis.",
                    onUnlockClick = {
                        onRequestUpgrade(
                            "Ranking por Categoria",
                            "Desbloqueie o detalhamento completo por categoria com destaque de gastos supérfluos vinculando sua conta Google.",
                        )
                    },
                    testTagName = "locked_category_breakdown",
                    previewContent = categoryCard,
                )
            } else {
                categoryCard()
            }
        }
    }
}

@Composable
private fun ReportKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.border(1.dp, financeColors.cardBorder, RoundedCornerShape(18.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
