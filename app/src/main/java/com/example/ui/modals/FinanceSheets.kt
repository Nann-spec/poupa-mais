package com.example.ui.modals

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.FinancialTransaction
import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.data.UserProfile
import com.example.data.currentDayOfMonth
import com.example.data.formatBrlInput
import com.example.ui.theme.AlabasterBg
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.LuminousMint
import com.example.ui.theme.NightPineBg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    editingTransaction: FinancialTransaction?,
    initialType: TransactionType = TransactionType.EXPENSE,
    defaultYearMonth: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ) -> Unit,
    onDelete: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current

    var txType by remember {
        mutableStateOf(editingTransaction?.parsedType ?: initialType)
    }
    var title by remember { mutableStateOf(editingTransaction?.title.orEmpty()) }
    var amountText by remember {
        mutableStateOf(editingTransaction?.amount?.let { formatBrlInput(it) }.orEmpty())
    }
    var category by remember {
        mutableStateOf(
            editingTransaction?.parsedCategory
                ?: if (initialType == TransactionType.INCOME) TransactionCategory.SALARY else TransactionCategory.FOOD
        )
    }
    var necessity by remember {
        mutableStateOf(
            editingTransaction?.parsedNecessity?.takeIf { it != SpendingNecessity.INCOME }
                ?: SpendingNecessity.ESSENTIAL
        )
    }
    var dayText by remember {
        mutableStateOf((editingTransaction?.dayOfMonth ?: currentDayOfMonth()).toString())
    }
    var note by remember { mutableStateOf(editingTransaction?.note.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isExpense = txType == TransactionType.EXPENSE
    val activeAccent = if (isExpense) financeColors.frivolous else financeColors.income
    val activeContainer = if (isExpense) financeColors.frivolousContainer else financeColors.incomeContainer

    val availableCategories = if (txType == TransactionType.INCOME) {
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
                title = when {
                    editingTransaction != null -> "Editar anotação"
                    isExpense -> "Anotar gasto"
                    else -> "Anotar ganho"
                },
                subtitle = if (isExpense) {
                    "Registre sua saída para acompanhar seu mês"
                } else {
                    "Registre o dinheiro que entrou na sua conta"
                },
                icon = if (isExpense) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                accent = activeAccent,
                accentContainer = activeContainer,
                onDismiss = onDismiss,
                trailingAction = if (editingTransaction != null) {
                    {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        ) {
                            IconButton(
                                onClick = {
                                    onDelete(editingTransaction.id)
                                    onDismiss()
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_transaction_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            )

            EditorialDualTypeToggle(
                selectedType = txType,
                onSelect = { opt ->
                    txType = opt
                    if (opt == TransactionType.INCOME && category !in TransactionCategory.incomeCategories()) {
                        category = TransactionCategory.SALARY
                    } else if (opt == TransactionType.EXPENSE && category !in TransactionCategory.expenseCategories()) {
                        category = TransactionCategory.FOOD
                        necessity = category.defaultNecessity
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
                label = if (isExpense) "Quanto você gastou?" else "Quanto entrou?",
                quickAmounts = if (isExpense) listOf(15, 30, 50, 100) else listOf(100, 500, 1000, 2000),
                onQuickAmountClick = { add ->
                    val current = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    amountText = formatBrlInput(current + add)
                    validationError = null
                },
                inputTestTag = "tx_amount_input",
            )

            // Grouped Recessed Ledger Details Card
            AtelierLedgerGroupCard {
                AtelierLedgerInputRow(
                    label = if (isExpense) "Com o que foi esse gasto?" else "De onde veio esse valor?",
                    value = title,
                    onValueChange = {
                        title = it.take(120)
                        validationError = null
                    },
                    placeholder = if (isExpense) "Ex: Mercado, Padaria, Conta de luz" else "Ex: Salário, Venda, Trabalho extra",
                    leadingIcon = Icons.Rounded.EditNote,
                    iconTint = activeAccent,
                    testTagName = "tx_title_input",
                )

                AtelierLedgerDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AtelierLedgerInputRow(
                        label = "Dia do mês",
                        value = dayText,
                        onValueChange = { raw -> dayText = raw.filter { it.isDigit() }.take(2) },
                        placeholder = currentDayOfMonth().toString(),
                        leadingIcon = Icons.Rounded.CalendarToday,
                        iconTint = activeAccent,
                        keyboardType = KeyboardType.Number,
                        testTagName = "tx_day_input",
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = { dayText = currentDayOfMonth().toString() },
                        shape = RoundedCornerShape(12.dp),
                        color = activeContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(end = 14.dp)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = "Hoje",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = activeAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                AtelierLedgerDivider()

                AtelierLedgerInputRow(
                    label = "Anotação extra (opcional)",
                    value = note,
                    onValueChange = { note = it.take(300) },
                    placeholder = "Ex: Parcela 2 de 3, compra do mês…",
                    leadingIcon = Icons.Rounded.Notes,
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
                    onSelect = { cat ->
                        category = cat
                        if (txType == TransactionType.EXPENSE && cat.defaultNecessity != SpendingNecessity.INCOME) {
                            necessity = cat.defaultNecessity
                        }
                    },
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
                    val parsedAmount = amountText.replace(",", ".").toDoubleOrNull()
                    val parsedDay = (dayText.toIntOrNull() ?: currentDayOfMonth()).coerceIn(1, 31)
                    if (title.trim().isEmpty()) {
                        validationError = "Escreva com o que foi esse valor."
                    } else if (parsedAmount == null || parsedAmount <= 0.0) {
                        validationError = "Informe um valor maior que zero."
                    } else {
                        onSave(
                            editingTransaction?.id,
                            title.trim(),
                            parsedAmount,
                            txType,
                            category,
                            if (txType == TransactionType.INCOME) SpendingNecessity.INCOME else necessity,
                            editingTransaction?.yearMonth ?: defaultYearMonth,
                            parsedDay,
                            note.trim().takeIf { it.isNotEmpty() },
                        )
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("save_transaction_button"),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        editingTransaction != null -> "Salvar alterações"
                        isExpense -> "Salvar gasto"
                        else -> "Salvar ganho"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    profile: UserProfile,
    userEmail: String?,
    isGuestMode: Boolean,
    isSaving: Boolean,
    themeMode: AppThemeMode,
    isGuideDismissed: Boolean,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onShowGuideAgain: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        monthlyIncome: Double,
        frivolousLimit: Double,
        savingsTarget: Double,
        workHours: Int,
    ) -> Unit,
    onSignOut: () -> Unit,
    onLinkGoogleAccount: () -> Unit = {},
    onClearGuestData: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    var name by remember { mutableStateOf(profile.displayName) }
    var incomeText by remember { mutableStateOf(formatBrlInput(profile.monthlyIncomeGoal)) }
    var frivolousText by remember { mutableStateOf(formatBrlInput(profile.frivolousMonthlyLimit)) }
    var savingsText by remember { mutableStateOf(formatBrlInput(profile.monthlySavingsTarget)) }
    var workHoursText by remember { mutableStateOf(profile.workHoursPerMonth.toString()) }

    val initialChar = profile.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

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
                .atelierTopGlow(MaterialTheme.colorScheme.primary)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AtelierSheetHeader(
                title = if (isGuestMode) "Configurações" else stringResource(R.string.action_settings),
                subtitle = "Personalize aparência, limites e suas metas do mês",
                icon = Icons.Rounded.Tune,
                accent = MaterialTheme.colorScheme.primary,
                accentContainer = MaterialTheme.colorScheme.primaryContainer,
                onDismiss = onDismiss,
            )

            // Editorial Emerald-Gold Profile Crest
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(financeColors.heroCardStart, financeColors.heroCardEnd)
                        )
                    )
                    .border(1.dp, LuminousGold.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
                    .padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(LuminousGold.copy(alpha = 0.22f))
                            .border(1.dp, LuminousGold.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initialChar,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = LuminousGold,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifBlank { "Sua conta PoupaMais" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                isGuestMode -> "Modo de teste local · entre para salvar na nuvem"
                                !userEmail.isNullOrBlank() -> userEmail
                                else -> "Sincronizado com segurança na nuvem"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Visual Theme Selector Cards (Sistema / Claro / Escuro)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AtelierSectionLabel(text = stringResource(R.string.settings_theme_title))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK).forEach { mode ->
                        ThemePreviewTile(
                            mode = mode,
                            selected = themeMode == mode,
                            onClick = { onThemeModeSelected(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (isGuideDismissed) {
                Surface(
                    onClick = onShowGuideAgain,
                    shape = RoundedCornerShape(18.dp),
                    color = financeColors.goldContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .border(1.dp, financeColors.goldAccent.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                        .testTag("restore_guide_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = financeColors.goldAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Mostrar guia de primeiros passos",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (isGuestMode) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = financeColors.goldContainer.copy(alpha = 0.75f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, financeColors.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = financeColors.goldAccent,
                        )
                        Text(
                            text = "Personalize sua renda, limite de gastos extras e backup na nuvem ao entrar com sua conta Google.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Grouped Monthly Goals Ledger Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AtelierSectionLabel(text = "Suas metas do mês")
                AtelierLedgerGroupCard {
                    AtelierLedgerInputRow(
                        label = "Como prefere ser chamado",
                        value = name,
                        onValueChange = { name = it.take(100) },
                        placeholder = "Seu nome",
                        leadingIcon = Icons.Rounded.Person,
                        enabled = !isGuestMode,
                    )
                    AtelierLedgerDivider()
                    AtelierLedgerInputRow(
                        label = "Quanto você recebe por mês",
                        value = incomeText,
                        onValueChange = { incomeText = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                        placeholder = "5000,00",
                        leadingIcon = Icons.Rounded.AccountBalanceWallet,
                        iconTint = financeColors.income,
                        prefix = "R$",
                        enabled = !isGuestMode,
                        keyboardType = KeyboardType.Decimal,
                    )
                    AtelierLedgerDivider()
                    AtelierLedgerInputRow(
                        label = "Limite por mês para gastos extras",
                        value = frivolousText,
                        onValueChange = { frivolousText = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                        placeholder = "400,00",
                        leadingIcon = Icons.Rounded.LocalFireDepartment,
                        iconTint = financeColors.frivolous,
                        prefix = "R$",
                        enabled = !isGuestMode,
                        keyboardType = KeyboardType.Decimal,
                    )
                    AtelierLedgerDivider()
                    AtelierLedgerInputRow(
                        label = "Quanto quer guardar por mês",
                        value = savingsText,
                        onValueChange = { savingsText = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                        placeholder = "1000,00",
                        leadingIcon = Icons.Rounded.Savings,
                        iconTint = financeColors.goldAccent,
                        prefix = "R$",
                        enabled = !isGuestMode,
                        keyboardType = KeyboardType.Decimal,
                    )
                    AtelierLedgerDivider()
                    AtelierLedgerInputRow(
                        label = "Horas que trabalha por mês",
                        value = workHoursText,
                        onValueChange = { workHoursText = it.filter { c -> c.isDigit() }.take(3) },
                        placeholder = "160",
                        leadingIcon = Icons.Rounded.Schedule,
                        iconTint = financeColors.desire,
                        enabled = !isGuestMode,
                        keyboardType = KeyboardType.Number,
                    )
                }
            }

            if (isGuestMode) {
                Button(
                    onClick = onLinkGoogleAccount,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("settings_link_google_button"),
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.guest_unlock_button),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                TextButton(
                    onClick = onClearGuestData,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Limpar registros de teste")
                }
            } else {
                Button(
                    onClick = {
                        val inc = incomeText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: profile.monthlyIncomeGoal
                        val friv = frivolousText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: profile.frivolousMonthlyLimit
                        val sav = savingsText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: profile.monthlySavingsTarget
                        val hrs = (workHoursText.toIntOrNull() ?: profile.workHoursPerMonth).coerceIn(1, 744)
                        onSave(name.ifBlank { profile.displayName }, inc, friv, sav, hrs)
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("save_settings_button"),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Salvar configurações",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(if (isGuestMode) R.string.guest_exit_tour else R.string.action_sign_out))
            }
        }
    }
}

@Composable
private fun ThemePreviewTile(
    mode: AppThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else financeColors.cardBorder,
        label = "theme_tile_border_${mode.name}",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "theme_tile_bg_${mode.name}",
    )
    val icon = when (mode) {
        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
        AppThemeMode.DARK -> Icons.Rounded.DarkMode
    }
    val swatchBrush = when (mode) {
        AppThemeMode.SYSTEM -> Brush.horizontalGradient(listOf(AlabasterBg, NightPineBg))
        AppThemeMode.LIGHT -> Brush.linearGradient(listOf(AlabasterBg, Color(0xFFE1F2EB)))
        AppThemeMode.DARK -> Brush.linearGradient(listOf(NightPineBg, Color(0xFF192B24)))
    }
    val swatchIconTint = when (mode) {
        AppThemeMode.SYSTEM -> financeColors.goldAccent
        AppThemeMode.LIGHT -> ForestEmerald
        AppThemeMode.DARK -> LuminousMint
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        modifier = modifier
            .heightIn(min = 90.dp)
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(18.dp))
            .testTag("theme_mode_${mode.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(swatchBrush)
                    .border(1.dp, financeColors.cardBorder, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = swatchIconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = mode.labelPt,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
