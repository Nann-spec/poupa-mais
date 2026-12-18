package com.example.ui.modals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GoalIconKey
import com.example.data.SavingsGoal
import com.example.data.formatBrl
import com.example.data.formatBrlInput
import com.example.data.formatPercent
import com.example.ui.theme.LocalFinanceColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoalDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, target: Double, initial: Double, iconKey: GoalIconKey) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    var title by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var initialText by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf(GoalIconKey.EMERGENCY) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedTarget = targetText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val parsedInitial = initialText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val previewProgress = if (parsedTarget > 0.0) {
        (parsedInitial / parsedTarget).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = AtelierSheetShape,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { AtelierDragHandle(accent = financeColors.goldAccent) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .atelierTopGlow(financeColors.goldAccent)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AtelierSheetHeader(
                title = "Novo objetivo",
                subtitle = "Dê um destino especial para o dinheiro que você guardar",
                icon = selectedIcon.icon,
                accent = financeColors.goldAccent,
                accentContainer = financeColors.goldContainer,
                onDismiss = onDismiss,
            )

            HeroAmountStage(
                amountText = targetText,
                onAmountChange = {
                    targetText = it
                    validationError = null
                },
                accent = financeColors.goldAccent,
                accentContainer = financeColors.goldContainer,
                label = "Quanto você quer juntar?",
                quickAmounts = listOf(500, 1000, 3000, 5000),
                onQuickAmountClick = { add ->
                    val current = targetText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    targetText = formatBrlInput(current + add)
                    validationError = null
                },
                inputTestTag = "goal_target_input",
            )

            AtelierLedgerGroupCard {
                AtelierLedgerInputRow(
                    label = "Qual é o seu objetivo?",
                    value = title,
                    onValueChange = {
                        title = it.take(100)
                        validationError = null
                    },
                    placeholder = "Ex: Reserva de emergência, Viagem, Carro",
                    leadingIcon = Icons.Rounded.Flag,
                    iconTint = financeColors.goldAccent,
                    testTagName = "goal_title_input",
                )
                AtelierLedgerDivider()
                AtelierLedgerInputRow(
                    label = "Já tem algum valor guardado? (opcional)",
                    value = initialText,
                    onValueChange = { initialText = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                    placeholder = "0,00",
                    leadingIcon = Icons.Rounded.AccountBalanceWallet,
                    iconTint = financeColors.income,
                    prefix = "R$",
                    keyboardType = KeyboardType.Decimal,
                    testTagName = "goal_initial_input",
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AtelierSectionLabel(text = "Escolha um símbolo")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(GoalIconKey.entries, key = { it.name }) { iconKey ->
                        val selected = selectedIcon == iconKey
                        val bg by animateColorAsState(
                            targetValue = if (selected) financeColors.goldContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            label = "goal_icon_bg_${iconKey.name}",
                        )
                        val border by animateColorAsState(
                            targetValue = if (selected) financeColors.goldAccent else financeColors.cardBorder,
                            label = "goal_icon_border_${iconKey.name}",
                        )
                        Surface(
                            onClick = { selectedIcon = iconKey },
                            shape = RoundedCornerShape(18.dp),
                            color = bg,
                            modifier = Modifier
                                .width(84.dp)
                                .heightIn(min = 80.dp)
                                .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(18.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) financeColors.goldAccent else MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = iconKey.icon,
                                        contentDescription = null,
                                        tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = iconKey.labelPt,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) financeColors.goldAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            // Live Goal Card Preview
            if (parsedTarget > 0.0) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, financeColors.cardBorder, RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = title.trim().ifBlank { selectedIcon.labelPt },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatPercent(previewProgress.toDouble()),
                                style = MaterialTheme.typography.labelLarge,
                                color = financeColors.income,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (previewProgress > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(previewProgress.coerceAtLeast(0.03f))
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(financeColors.income),
                                )
                            }
                        }
                        Text(
                            text = "${formatBrl(parsedInitial)} de ${formatBrl(parsedTarget)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            validationError?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    when {
                        title.trim().isEmpty() -> validationError = "Dê um nome para o seu objetivo."
                        parsedTarget <= 0.0 -> validationError = "Informe quanto você deseja juntar."
                        else -> onCreate(title.trim(), parsedTarget, parsedInitial, selectedIcon)
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("create_goal_confirm_button"),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Criar objetivo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContributeGoalDialog(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    var amountText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val depositAmount = amountText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val projectedTotal = goal.currentAmount + depositAmount
    val currentRatio = if (goal.targetAmount > 0.0) {
        (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val projectedRatio by animateFloatAsState(
        targetValue = if (goal.targetAmount > 0.0) {
            (projectedTotal / goal.targetAmount).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "goal_projected_ratio",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = AtelierSheetShape,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { AtelierDragHandle(accent = financeColors.income) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .atelierTopGlow(financeColors.income)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AtelierSheetHeader(
                title = "Guardar valor",
                subtitle = goal.title,
                icon = goal.parsedIcon.icon,
                accent = financeColors.goldAccent,
                accentContainer = financeColors.goldContainer,
                onDismiss = onDismiss,
            )

            // Live Progress Projection Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, financeColors.cardBorder, RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (depositAmount > 0.0) "Novo saldo do objetivo" else "Já guardado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatBrl(projectedTotal),
                                style = MaterialTheme.typography.titleLarge,
                                color = if (depositAmount > 0.0) financeColors.income else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = financeColors.incomeContainer,
                        ) {
                            Text(
                                text = formatPercent(projectedRatio.toDouble()),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.income,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Dual-layer bar: existing in emerald + new deposit preview in gold
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        if (projectedRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(projectedRatio.coerceAtLeast(0.02f))
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(financeColors.goldAccent),
                            )
                        }
                        if (currentRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(currentRatio.coerceAtLeast(0.02f))
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(financeColors.income),
                            )
                        }
                    }

                    Text(
                        text = "Meta total: ${formatBrl(goal.targetAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HeroAmountStage(
                amountText = amountText,
                onAmountChange = {
                    amountText = it
                    validationError = null
                },
                accent = financeColors.income,
                accentContainer = financeColors.incomeContainer,
                label = "Quanto quer guardar agora?",
                quickAmounts = listOf(50, 100, 250, 500),
                onQuickAmountClick = { add ->
                    val current = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    amountText = formatBrlInput(current + add)
                    validationError = null
                },
                inputTestTag = "goal_contribute_input",
            )

            validationError?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    if (depositAmount <= 0.0) {
                        validationError = "Informe um valor maior que zero para guardar."
                    } else {
                        onConfirm(depositAmount)
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("confirm_contribute_goal_button"),
            ) {
                Icon(Icons.Rounded.Savings, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (depositAmount > 0.0) "Guardar ${formatBrl(depositAmount)}" else "Confirmar valor",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
