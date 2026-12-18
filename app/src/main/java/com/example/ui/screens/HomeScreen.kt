package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinancialInsight
import com.example.data.FinancialTransaction
import com.example.data.InsightTone
import com.example.data.formatBrl
import com.example.data.formatPercent
import com.example.ui.FinanceDashboardState
import com.example.ui.components.LockedFeatureOverlayCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.Rule503020Bar
import com.example.ui.components.TransactionCardRow
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.LuminousMint

@Composable
fun HomeScreen(
    state: FinanceDashboardState,
    isDarkTheme: Boolean,
    isGuideDismissed: Boolean,
    onQuickToggleTheme: () -> Unit,
    onDismissGuide: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onImportStatement: () -> Unit,
    onEditTransaction: (FinancialTransaction) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenImpulseGuard: () -> Unit,
    onRequestUpgrade: (featureName: String, explanation: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val summary = state.summary
    val firstName = state.profile.displayName.trim().substringBefore(" ").ifBlank { "Olá" }

    val step1Done = state.allTransactions.isNotEmpty()
    val step2Done = state.allTransactions.any {
        it.note?.startsWith("Extrato", ignoreCase = true) == true
    } || state.allTransactions.size >= 5
    val step3Done = state.wishlist.isNotEmpty() || state.goals.isNotEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Top Header with Quick Theme Toggle & Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Olá, $firstName",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.border(1.dp, financeColors.cardBorder, CircleShape),
                    ) {
                        IconButton(
                            onClick = onQuickToggleTheme,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_theme_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = if (isDarkTheme) financeColors.goldAccent else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.border(1.dp, financeColors.cardBorder, CircleShape),
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_open_settings),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }
        }

        // Month selector
        item {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                MonthSelectorBar(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    isNavigationLocked = state.isGuestMode,
                    onLockedClick = {
                        onRequestUpgrade(
                            "Histórico de outros meses",
                            "No modo de teste você visualiza apenas o mês atual. Entre com sua conta Google para ver meses anteriores e guardar tudo com segurança.",
                        )
                    },
                )
            }
        }

        // Refined Emerald & Gold Hero Balance Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(financeColors.heroCardStart, financeColors.heroCardEnd)
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = LuminousGold.copy(alpha = 0.26f),
                        shape = RoundedCornerShape(26.dp),
                    )
                    .padding(22.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_balance_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (summary.resistedSavingsThisMonth > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = LuminousGold.copy(alpha = 0.22f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Savings,
                                        contentDescription = null,
                                        tint = LuminousGold,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "+${formatBrl(summary.resistedSavingsThisMonth)} salvos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LuminousGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = formatBrl(summary.netBalance),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HeroFlowPill(
                            label = stringResource(R.string.home_income_label),
                            amount = formatBrl(summary.totalIncome),
                            icon = Icons.Rounded.ArrowUpward,
                            accent = LuminousMint,
                            modifier = Modifier.weight(1f),
                        )
                        HeroFlowPill(
                            label = stringResource(R.string.home_expense_label),
                            amount = formatBrl(summary.totalExpense),
                            icon = Icons.Rounded.ArrowDownward,
                            accent = Color(0xFFFFA58A),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Didactic Quick Actions Dock (Large, Clear Buttons)
        item {
            HomeQuickActionsSection(
                isGuestMode = state.isGuestMode,
                onAddExpense = onAddExpense,
                onAddIncome = onAddIncome,
                onImportStatement = onImportStatement,
                onOpenImpulseGuard = onOpenImpulseGuard,
            )
        }

        // Interactive Getting-Started Guide (Dismissible & Restorable in Settings)
        if (!isGuideDismissed) {
            item {
                GettingStartedGuideCard(
                    step1Done = step1Done,
                    step2Done = step2Done,
                    step3Done = step3Done,
                    onStep1Click = onAddExpense,
                    onStep2Click = onImportStatement,
                    onStep3Click = onOpenImpulseGuard,
                    onDismiss = onDismissGuide,
                )
            }
        }

        // Extra / Frivolous Spending Control Card
        item {
            FrivolousThermometerCard(
                frivolousTotal = summary.frivolousTotal,
                frivolousLimit = state.profile.frivolousMonthlyLimit,
                limitUsage = summary.frivolousLimitUsage,
                annualOpportunity = summary.annualFrivolousOpportunityCost,
                onOpenImpulseGuard = onOpenImpulseGuard,
            )
        }

        // 50/30/20 Ideal Balance Card (explicitly locked in Guest Tour)
        item {
            val rule503020Card: @Composable () -> Unit = {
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
                            text = stringResource(R.string.home_rule_503020_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Compare seu mês com uma divisão saudável: 50% contas essenciais, 30% lazer e extras, 20% para guardar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Rule503020Bar(
                            essentialRatio = if (state.isGuestMode) 0.52 else summary.essentialRatio,
                            wantsRatio = if (state.isGuestMode) 0.28 else summary.wantsAndFrivolousRatio,
                            savingsRatio = if (state.isGuestMode) 0.20 else summary.savingsRatio,
                        )
                    }
                }
            }
            if (state.isGuestMode) {
                LockedFeatureOverlayCard(
                    featureTitle = "Divisão ideal do mês (50 · 30 · 20)",
                    featureDescription = "Veja automaticamente quanto da sua renda vai para contas essenciais, lazer e dinheiro guardado.",
                    onUnlockClick = {
                        onRequestUpgrade(
                            "Divisão ideal (50 · 30 · 20)",
                            "Veja em tempo real se seu dinheiro está equilibrado entre contas essenciais (50%), lazer e extras (30%) e economia (20%).",
                        )
                    },
                    testTagName = "locked_503020_card",
                    previewContent = rule503020Card,
                )
            } else {
                rule503020Card()
            }
        }

        // Friendly Monthly Tips (explicitly locked in Guest Tour)
        item {
            if (state.isGuestMode) {
                LockedFeatureOverlayCard(
                    featureTitle = "Dicas personalizadas do mês",
                    featureDescription = "Avisos simples quando seus gastos extras sobem e ideias práticas de onde economizar.",
                    onUnlockClick = {
                        onRequestUpgrade(
                            "Dicas do mês",
                            "Receba avisos claros quando estiver perto do limite de gastos extras e descubra onde guardar mais dinheiro.",
                        )
                    },
                    testTagName = "locked_insights_card",
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_insights_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        summary.insights.take(2).forEach { insight ->
                            InsightBannerCard(insight = insight)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.home_insights_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    summary.insights.forEach { insight ->
                        InsightBannerCard(insight = insight)
                    }
                }
            }
        }

        // Recent Movements Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_recent_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.monthTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = onSeeAllTransactions,
                        modifier = Modifier.testTag("see_all_transactions_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.home_see_all),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (state.monthTransactions.isEmpty()) {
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
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.home_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.home_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onAddExpense,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("empty_add_transaction_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Anotar primeiro gasto")
                        }
                    }
                }
            }
        } else {
            items(state.monthTransactions.take(5), key = { it.id }) { tx ->
                TransactionCardRow(
                    transaction = tx,
                    onClick = { onEditTransaction(tx) },
                )
            }
        }
    }
}

private data class QuickActionSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val container: Color,
    val isLocked: Boolean,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
private fun HomeQuickActionsSection(
    isGuestMode: Boolean,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onImportStatement: () -> Unit,
    onOpenImpulseGuard: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val actions = listOf(
        QuickActionSpec(
            title = "Anotar gasto",
            subtitle = "Registrar saída",
            icon = Icons.Rounded.ArrowDownward,
            accent = financeColors.frivolous,
            container = financeColors.frivolousContainer,
            isLocked = false,
            testTag = "quick_action_expense",
            onClick = onAddExpense,
        ),
        QuickActionSpec(
            title = "Anotar ganho",
            subtitle = "Salário ou extra",
            icon = Icons.Rounded.ArrowUpward,
            accent = financeColors.income,
            container = financeColors.incomeContainer,
            isLocked = false,
            testTag = "quick_action_income",
            onClick = onAddIncome,
        ),
        QuickActionSpec(
            title = "Ler extrato",
            subtitle = "PDF ou print",
            icon = Icons.Rounded.AutoAwesome,
            accent = financeColors.goldAccent,
            container = financeColors.goldContainer,
            isLocked = isGuestMode,
            testTag = "quick_action_import",
            onClick = onImportStatement,
        ),
        QuickActionSpec(
            title = "Devo comprar?",
            subtitle = "Teste do impulso",
            icon = Icons.Rounded.Shield,
            accent = financeColors.desire,
            container = financeColors.desireContainer,
            isLocked = false,
            testTag = "quick_action_impulse",
            onClick = onOpenImpulseGuard,
        ),
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Ações rápidas",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 520.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    actions.forEach { spec ->
                        QuickActionTile(
                            spec = spec,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionTile(spec = actions[0], modifier = Modifier.weight(1f))
                        QuickActionTile(spec = actions[1], modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionTile(spec = actions[2], modifier = Modifier.weight(1f))
                        QuickActionTile(spec = actions[3], modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    spec: QuickActionSpec,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        onClick = spec.onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 84.dp)
            .border(1.dp, financeColors.cardBorder, RoundedCornerShape(20.dp))
            .testTag(spec.testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(spec.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = spec.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (spec.isLocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Recurso disponível na conta Google",
                            tint = financeColors.goldAccent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GettingStartedGuideCard(
    step1Done: Boolean,
    step2Done: Boolean,
    step3Done: Boolean,
    onStep1Click: () -> Unit,
    onStep2Click: () -> Unit,
    onStep3Click: () -> Unit,
    onDismiss: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val completedCount = listOf(step1Done, step2Done, step3Done).count { it }
    val progress by animateFloatAsState(
        targetValue = (completedCount / 3f).coerceIn(0.06f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "guide_progress",
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, financeColors.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .testTag("getting_started_guide_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Primeiros passos",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (completedCount == 3) {
                            "Tudo pronto! Você já domina o básico."
                        } else {
                            "$completedCount de 3 passos concluídos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (completedCount == 3) financeColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_guide_button"),
                ) {
                    Text(
                        text = "Ocultar",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (completedCount == 3) financeColors.income else financeColors.goldAccent),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            GuideStepRow(
                title = "Anote seu primeiro ganho ou gasto",
                subtitle = "Leva menos de 10 segundos",
                completed = step1Done,
                onClick = onStep1Click,
                testTag = "guide_step_1",
            )
            GuideStepRow(
                title = "Leia um extrato do seu banco",
                subtitle = "Envie um PDF ou print da tela",
                completed = step2Done,
                onClick = onStep2Click,
                testTag = "guide_step_2",
            )
            GuideStepRow(
                title = "Teste uma compra ou crie um objetivo",
                subtitle = "Evite gastos por impulso e guarde mais",
                completed = step3Done,
                onClick = onStep3Click,
                testTag = "guide_step_3",
            )
        }
    }
}

@Composable
private fun GuideStepRow(
    title: String,
    subtitle: String,
    completed: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val financeColors = LocalFinanceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (completed) "Passo concluído" else "Passo pendente",
            tint = if (completed) financeColors.income else financeColors.goldAccent,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!completed) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun HeroFlowPill(
    label: String,
    amount: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.11f),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FrivolousThermometerCard(
    frivolousTotal: Double,
    frivolousLimit: Double,
    limitUsage: Double,
    annualOpportunity: Double,
    onOpenImpulseGuard: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val clampedProgress by animateFloatAsState(
        targetValue = limitUsage.toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "frivolous_meter",
    )
    val isOverLimit = frivolousLimit > 0.0 && frivolousTotal > frivolousLimit
    val statusColor = when {
        isOverLimit -> financeColors.frivolous
        limitUsage >= 0.75 -> financeColors.goldAccent
        else -> financeColors.income
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isOverLimit) financeColors.frivolous.copy(alpha = 0.5f) else financeColors.cardBorder,
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(financeColors.frivolousContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = financeColors.frivolous,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_frivolous_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Seu limite do mês: ${formatBrl(frivolousLimit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = formatPercent(limitUsage),
                    style = MaterialTheme.typography.titleLarge,
                    color = statusColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedProgress)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(statusColor),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gasto extra no mês: ${formatBrl(frivolousTotal)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (annualOpportunity > 0.0) {
                        Text(
                            text = "Nesse ritmo, em 1 ano você deixa de guardar ${formatBrl(annualOpportunity)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Nenhum gasto extra anotado neste mês. Ótimo controle!",
                            style = MaterialTheme.typography.bodySmall,
                            color = financeColors.income,
                        )
                    }
                }
                TextButton(
                    onClick = onOpenImpulseGuard,
                    modifier = Modifier.testTag("open_impulse_guard_shortcut"),
                ) {
                    Text("Testar compra")
                }
            }
        }
    }
}

@Composable
private fun InsightBannerCard(insight: FinancialInsight) {
    val financeColors = LocalFinanceColors.current
    val (bg, tint, icon) = when (insight.tone) {
        InsightTone.POSITIVE -> Triple(financeColors.incomeContainer, financeColors.income, Icons.Rounded.CheckCircle)
        InsightTone.WARNING -> Triple(financeColors.goldContainer, financeColors.goldAccent, Icons.Rounded.Warning)
        InsightTone.ALERT -> Triple(financeColors.frivolousContainer, financeColors.frivolous, Icons.Rounded.LocalFireDepartment)
        InsightTone.INFO -> Triple(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.primary, Icons.Rounded.Info)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, tint.copy(alpha = 0.22f), RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = insight.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = insight.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
