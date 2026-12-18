package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceAnalytics
import com.example.data.ImpulseVerdict
import com.example.data.SavingsGoal
import com.example.data.TransactionCategory
import com.example.data.WishlistItem
import com.example.data.WishlistStatus
import com.example.data.formatBrl
import com.example.data.formatPercent
import com.example.ui.FinanceDashboardState
import com.example.ui.components.LockedFeatureOverlayCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LuminousGold
import java.util.Locale
import kotlin.math.ceil

@Composable
fun SaveImpulseScreen(
    state: FinanceDashboardState,
    isSaving: Boolean,
    onLogResisted: (title: String, price: Double, category: TransactionCategory, score: Int, reason: String?) -> Unit,
    onAddCoolingOff: (title: String, price: Double, category: TransactionCategory, score: Int, reason: String?) -> Unit,
    onResolveResisted: (WishlistItem) -> Unit,
    onResolveBought: (WishlistItem) -> Unit,
    onDeleteWishlistItem: (String) -> Unit,
    onOpenAddGoal: () -> Unit,
    onOpenContributeGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onRequestUpgrade: (featureName: String, explanation: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    var itemTitle by rememberSaveable { mutableStateOf("") }
    var itemPriceText by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf(TransactionCategory.SHOPPING.name) }
    var needed7DaysAgo by rememberSaveable { mutableStateOf(false) }
    var fitsBudget by rememberSaveable { mutableStateOf(false) }
    var willUse3Months by rememberSaveable { mutableStateOf(false) }

    val selectedCategory = TransactionCategory.fromRaw(selectedCategoryName)
    val parsedPrice = itemPriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val evaluation = remember(parsedPrice, needed7DaysAgo, fitsBudget, willUse3Months, state.profile) {
        if (parsedPrice > 0.0) {
            FinanceAnalytics.evaluateImpulsePurchase(
                price = parsedPrice,
                neededSevenDaysAgo = needed7DaysAgo,
                fitsMonthlyBudget = fitsBudget,
                willUseInThreeMonths = willUse3Months,
                profile = state.profile,
            )
        } else {
            null
        }
    }

    val waitingItems = state.wishlist.filter { it.parsedStatus == WishlistStatus.WAITING }
    val resistedItems = state.wishlist.filter { it.parsedStatus == WishlistStatus.RESISTED }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Anti-Impulse Savings Hero
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(financeColors.heroCardStart, financeColors.heroCardEnd)
                        )
                    )
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.save_hero_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = LuminousGold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatBrl(state.summary.totalResistedAllTime),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${formatBrl(state.summary.resistedSavingsThisMonth)} salvos neste mês · ${resistedItems.size} compras evitadas",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(LuminousGold.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = LuminousGold,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }

        // Interactive "Devo Comprar?" Decision Guard Card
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
                        text = stringResource(R.string.save_impulse_check_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.save_impulse_check_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = itemTitle,
                        onValueChange = { itemTitle = it.take(120) },
                        label = { Text("O que você quer comprar?") },
                        placeholder = { Text("Ex: Tênis novo, fone, delivery extra") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("impulse_title_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = itemPriceText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            itemPriceText = clean.take(12)
                        },
                        label = { Text("Preço (R$)") },
                        placeholder = { Text("Ex: 249,90") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("impulse_price_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TransactionCategory.expenseCategories()) { cat ->
                            FilterChip(
                                selected = cat == selectedCategory,
                                onClick = { selectedCategoryName = cat.name },
                                label = { Text(cat.labelPt) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ReflectionCheckboxRow(
                        label = "Eu já precisava disso há 7 dias?",
                        checked = needed7DaysAgo,
                        onToggle = { needed7DaysAgo = it },
                    )
                    ReflectionCheckboxRow(
                        label = "Cabe no orçamento sem atrasar metas?",
                        checked = fitsBudget,
                        onToggle = { fitsBudget = it },
                    )
                    ReflectionCheckboxRow(
                        label = "Vou usar isso daqui a 3 meses?",
                        checked = willUse3Months,
                        onToggle = { willUse3Months = it },
                    )

                    AnimatedVisibility(visible = evaluation != null) {
                        evaluation?.let { eval ->
                            val (vBg, vColor) = when (eval.verdict) {
                                ImpulseVerdict.APPROVE -> financeColors.incomeContainer to financeColors.income
                                ImpulseVerdict.WAIT_48H -> financeColors.goldContainer to financeColors.goldAccent
                                ImpulseVerdict.AVOID -> financeColors.frivolousContainer to financeColors.frivolous
                            }

                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = vBg,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = eval.verdict.titlePt,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = vColor,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            VerdictStat(
                                                label = "Custo em trabalho",
                                                value = "${String.format(Locale("pt", "BR"), "%.1f", eval.workHoursNeeded)}h",
                                                modifier = Modifier.weight(1f),
                                            )
                                            VerdictStat(
                                                label = "Do limite extra",
                                                value = "${eval.frivolousLimitImpactPercent.toInt()}%",
                                                modifier = Modifier.weight(1f),
                                            )
                                            VerdictStat(
                                                label = "Em 1 ano rendendo",
                                                value = formatBrl(eval.annualValueIfInvested),
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = eval.advice,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                val onResistClick = {
                                    if (state.isGuestMode) {
                                        onRequestUpgrade(
                                            "Registrar Economia Anti-Impulso",
                                            "Você já pôde simular o Teste do Impulso! Vincule sua conta Google para salvar suas vitórias e somar o total economizado.",
                                        )
                                    } else {
                                        val cleanTitle = itemTitle.trim().ifBlank { selectedCategory.labelPt }
                                        onLogResisted(
                                            cleanTitle,
                                            parsedPrice,
                                            selectedCategory,
                                            eval.score,
                                            "Decisão consciente no Teste do Impulso",
                                        )
                                        itemTitle = ""
                                        itemPriceText = ""
                                        needed7DaysAgo = false
                                        fitsBudget = false
                                        willUse3Months = false
                                    }
                                }
                                val onWaitClick = {
                                    if (state.isGuestMode) {
                                        onRequestUpgrade(
                                            "Lista de Espera de 48h",
                                            "Salve compras duvidosas com cronômetro de 48 horas para decidir com calma vinculando sua conta Google.",
                                        )
                                    } else {
                                        val cleanTitle = itemTitle.trim().ifBlank { selectedCategory.labelPt }
                                        onAddCoolingOff(
                                            cleanTitle,
                                            parsedPrice,
                                            selectedCategory,
                                            eval.score,
                                            "Aguardando pausa de 48h",
                                        )
                                        itemTitle = ""
                                        itemPriceText = ""
                                        needed7DaysAgo = false
                                        fitsBudget = false
                                        willUse3Months = false
                                    }
                                }

                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    if (maxWidth < 360.dp) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Button(
                                                onClick = onResistClick,
                                                enabled = !isSaving && parsedPrice > 0.0,
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = financeColors.income,
                                                    contentColor = Color.White,
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("resist_impulse_button"),
                                            ) {
                                                if (state.isGuestMode) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                Text(
                                                    text = stringResource(R.string.save_resist_button),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = onWaitClick,
                                                enabled = !isSaving && parsedPrice > 0.0,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wait_48h_button"),
                                            ) {
                                                if (state.isGuestMode) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = stringResource(R.string.save_wait_48h_button),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Button(
                                                onClick = onResistClick,
                                                enabled = !isSaving && parsedPrice > 0.0,
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = financeColors.income,
                                                    contentColor = Color.White,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("resist_impulse_button"),
                                            ) {
                                                if (state.isGuestMode) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                Text(
                                                    text = stringResource(R.string.save_resist_button),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = onWaitClick,
                                                enabled = !isSaving && parsedPrice > 0.0,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wait_48h_button"),
                                            ) {
                                                if (state.isGuestMode) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = stringResource(R.string.save_wait_48h_button),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 48h Waiting List
        item {
            Text(
                text = stringResource(R.string.save_wishlist_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (state.isGuestMode) {
            item {
                LockedFeatureOverlayCard(
                    featureTitle = "Lista de Espera (Regra das 48h)",
                    featureDescription = "Pause compras por impulso por 48 horas e acompanhe quanto você já economizou resistindo.",
                    onUnlockClick = {
                        onRequestUpgrade(
                            "Lista de Espera de 48h",
                            "Ative o cronômetro anti-impulso e registre cada compra evitada vinculando sua conta Google.",
                        )
                    },
                    testTagName = "locked_wishlist_card",
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Item em espera · Faltam 36h", style = MaterialTheme.typography.titleSmall)
                                Text("R$ 349,90", style = MaterialTheme.typography.titleSmall, color = financeColors.frivolous)
                            }
                            Text(
                                text = "Desistir e poupar · Comprar depois",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else if (waitingItems.isEmpty()) {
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
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Nenhum desejo em espera. Coloque compras duvidosas aqui por 48h antes de gastar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(waitingItems, key = { it.id }) { item ->
                WaitingWishlistCard(
                    item = item,
                    onResisted = { onResolveResisted(item) },
                    onBought = { onResolveBought(item) },
                    onDelete = { onDeleteWishlistItem(item.id) },
                )
            }
        }

        // Savings Goals Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.save_goals_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        if (state.isGuestMode) {
                            onRequestUpgrade(
                                "Metas de Poupança",
                                "Crie metas personalizadas (como Reserva de Emergência ou Viagem) e acompanhe seus aportes na nuvem.",
                            )
                        } else {
                            onOpenAddGoal()
                        }
                    },
                    modifier = Modifier.testTag("add_goal_button"),
                ) {
                    Icon(
                        imageVector = if (state.isGuestMode) Icons.Rounded.Lock else Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.save_add_goal))
                }
            }
        }

        if (state.isGuestMode) {
            item {
                LockedFeatureOverlayCard(
                    featureTitle = "Metas de Poupança Personalizadas",
                    featureDescription = "Transforme o dinheiro economizado de gastos fúteis em reserva de emergência, viagens e projetos reais.",
                    onUnlockClick = {
                        onRequestUpgrade(
                            "Metas de Poupança",
                            "Vincule sua conta Google para criar metas, registrar aportes e acompanhar seu progresso com backup automático.",
                        )
                    },
                    testTagName = "locked_goals_card",
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Reserva de Emergência · 45%", style = MaterialTheme.typography.titleSmall)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.45f)
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(financeColors.income),
                                )
                            }
                            Text("R$ 4.500,00 de R$ 10.000,00", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else if (state.goals.isEmpty()) {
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
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = financeColors.goldAccent,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Crie uma meta (ex: Reserva de Emergência ou Viagem) para dar propósito ao dinheiro poupado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(state.goals, key = { it.id }) { goal ->
                SavingsGoalCard(
                    goal = goal,
                    onContribute = { onOpenContributeGoal(goal) },
                    onDelete = { onDeleteGoal(goal.id) },
                )
            }
        }
    }
}

@Composable
private fun ReflectionCheckboxRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun VerdictStat(
    label: String,
    value: String,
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
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WaitingWishlistCard(
    item: WishlistItem,
    onResisted: () -> Unit,
    onBought: () -> Unit,
    onDelete: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val remainingMs = (item.unlockAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
    val remainingHours = ceil(remainingMs / (1000.0 * 60.0 * 60.0)).toInt()
    val statusLine = if (remainingHours > 0) {
        "Faltam ${remainingHours}h de pausa consciente"
    } else {
        "48h concluídas — você ainda quer comprar?"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, financeColors.cardBorder, RoundedCornerShape(18.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.parsedCategory.labelPt} · $statusLine",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = formatBrl(item.price),
                    style = MaterialTheme.typography.titleSmall,
                    color = financeColors.frivolous,
                    maxLines = 1,
                    softWrap = false,
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 340.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onResisted,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = financeColors.incomeContainer,
                                contentColor = financeColors.income,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Desisti e guardei", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onBought,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Comprei", maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onResisted,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = financeColors.incomeContainer,
                                contentColor = financeColors.income,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Desisti e guardei", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onBought,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 46.dp),
                        ) {
                            Icon(Icons.Rounded.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Comprei", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoal,
    onContribute: () -> Unit,
    onDelete: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(financeColors.goldContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = goal.parsedIcon.icon,
                            contentDescription = null,
                            tint = financeColors.goldAccent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${formatBrl(goal.currentAmount)} de ${formatBrl(goal.targetAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = formatPercent(goal.progress.toDouble()),
                    style = MaterialTheme.typography.titleSmall,
                    color = financeColors.income,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(goal.progress.coerceIn(0.02f, 1f))
                        .height(9.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(financeColors.income),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = onContribute,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Guardar valor")
                }
            }
        }
    }
}
