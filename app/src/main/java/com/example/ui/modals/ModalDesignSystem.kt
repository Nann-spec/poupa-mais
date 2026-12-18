package com.example.ui.modals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.data.formatBrl
import com.example.data.formatBrlInput
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.SpaceGroteskFamily

val AtelierSheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

@Composable
fun AtelierDragHandle(accent: Color = MaterialTheme.colorScheme.outlineVariant) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accent.copy(alpha = 0.55f)),
        )
    }
}

fun Modifier.atelierTopGlow(accent: Color): Modifier = drawBehind {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.14f),
                accent.copy(alpha = 0.04f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, 0f),
            radius = size.width * 0.85f,
        ),
    )
}

@Composable
fun AtelierSheetHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    accent: Color,
    accentContainer: Color,
    onDismiss: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val financeColors = LocalFinanceColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(accentContainer)
                .border(1.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailingAction != null) {
            trailingAction()
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.border(1.dp, financeColors.cardBorder, CircleShape),
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fechar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun AtelierSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 2.dp),
    )
}

@Composable
fun EditorialDualTypeToggle(
    selectedType: TransactionType,
    onSelect: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, financeColors.cardBorder, RoundedCornerShape(20.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { opt ->
                val isSelected = selectedType == opt
                val isExpense = opt == TransactionType.EXPENSE
                val accent = if (isExpense) financeColors.frivolous else financeColors.income
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dual_toggle_bg_${opt.name}",
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isSelected) accent.copy(alpha = 0.45f) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dual_toggle_border_${opt.name}",
                )
                val contentTint by animateColorAsState(
                    targetValue = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dual_toggle_tint_${opt.name}",
                )

                Surface(
                    onClick = { onSelect(opt) },
                    shape = RoundedCornerShape(16.dp),
                    color = pillBg,
                    tonalElevation = if (isSelected) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, pillBorder, RoundedCornerShape(16.dp))
                        .testTag("tx_type_${opt.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) accent.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isExpense) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = contentTint,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isExpense) "Gasto" else "Ganho",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroAmountStage(
    amountText: String,
    onAmountChange: (String) -> Unit,
    accent: Color,
    accentContainer: Color,
    label: String,
    quickAmounts: List<Int> = emptyList(),
    onQuickAmountClick: ((Int) -> Unit)? = null,
    inputTestTag: String = "hero_amount_input",
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var wasFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (wasFocused && !isFocused && amountText.isNotBlank()) {
            val parsed = amountText.replace(",", ".").toDoubleOrNull()
            if (parsed != null && parsed >= 0.0) {
                val formatted = formatBrlInput(parsed)
                if (formatted != amountText) onAmountChange(formatted)
            }
        }
        wasFocused = isFocused
    }
    val animatedAccent by animateColorAsState(
        targetValue = accent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hero_amount_accent",
    )
    val animatedContainer by animateColorAsState(
        targetValue = accentContainer,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hero_amount_container",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) animatedAccent.copy(alpha = 0.7f) else animatedAccent.copy(alpha = 0.24f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hero_amount_border",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = animatedContainer.copy(alpha = 0.48f),
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, borderColor, RoundedCornerShape(24.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = animatedAccent,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "R$",
                    style = TextStyle(
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        color = animatedAccent.copy(alpha = 0.85f),
                    ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.width(210.dp),
                ) {
                    if (amountText.isEmpty()) {
                        Text(
                            text = "0,00",
                            style = TextStyle(
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 38.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    BasicTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            onAmountChange(raw.filter { it.isDigit() || it == ',' || it == '.' }.take(12))
                        },
                        singleLine = true,
                        interactionSource = interactionSource,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        cursorBrush = SolidColor(animatedAccent),
                        textStyle = TextStyle(
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 38.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(inputTestTag),
                    )
                }
            }

            if (quickAmounts.isNotEmpty() && onQuickAmountClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    items(quickAmounts) { value ->
                        Surface(
                            onClick = { onQuickAmountClick(value) },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(1.dp, animatedAccent.copy(alpha = 0.28f), RoundedCornerShape(999.dp)),
                        ) {
                            Text(
                                text = "+${formatBrl(value.toDouble())}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = animatedAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AtelierLedgerGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, financeColors.cardBorder, RoundedCornerShape(22.dp)),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun AtelierLedgerDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = LocalFinanceColors.current.cardBorder.copy(alpha = 0.75f),
    )
}

@Composable
fun AtelierLedgerInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    prefix: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    testTagName: String? = null,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var wasFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (wasFocused && !isFocused && prefix == "R$" && value.isNotBlank()) {
            val parsed = value.replace(",", ".").toDoubleOrNull()
            if (parsed != null && parsed >= 0.0) {
                val formatted = formatBrlInput(parsed)
                if (formatted != value) onValueChange(formatted)
            }
        }
        wasFocused = isFocused
    }
    val tint by animateColorAsState(
        targetValue = if (isFocused) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "ledger_icon_tint",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isFocused) iconTint.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surface
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isFocused) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!prefix.isNullOrEmpty()) {
                    Text(
                        text = prefix,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = singleLine,
                        interactionSource = interactionSource,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        cursorBrush = SolidColor(iconTint),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = if (enabled) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { m -> if (testTagName != null) m.testTag(testTagName) else m },
                    )
                }
            }
        }
    }
}

@Composable
fun AtelierCategoryCarousel(
    categories: List<TransactionCategory>,
    selectedCategory: TransactionCategory,
    accent: Color,
    accentContainer: Color,
    onSelect: (TransactionCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(categories, key = { it.name }) { cat ->
            val selected = selectedCategory == cat
            val bg by animateColorAsState(
                targetValue = if (selected) accentContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                label = "cat_tile_bg_${cat.name}",
            )
            val border by animateColorAsState(
                targetValue = if (selected) accent else financeColors.cardBorder,
                label = "cat_tile_border_${cat.name}",
            )
            val iconBg by animateColorAsState(
                targetValue = if (selected) accent else MaterialTheme.colorScheme.surface,
                label = "cat_icon_bg_${cat.name}",
            )
            val iconTint by animateColorAsState(
                targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "cat_icon_tint_${cat.name}",
            )

            Surface(
                onClick = { onSelect(cat) },
                shape = RoundedCornerShape(18.dp),
                color = bg,
                modifier = Modifier
                    .width(86.dp)
                    .heightIn(min = 82.dp)
                    .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = cat.labelPt,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun AtelierNecessitySelector(
    selected: SpendingNecessity,
    onSelect: (SpendingNecessity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val options = listOf(
        Triple(SpendingNecessity.ESSENTIAL, Icons.Rounded.Shield, financeColors.essential to financeColors.essentialContainer),
        Triple(SpendingNecessity.DESIRE, Icons.Rounded.AutoAwesome, financeColors.desire to financeColors.desireContainer),
        Triple(SpendingNecessity.FRIVOLOUS, Icons.Rounded.LocalFireDepartment, financeColors.frivolous to financeColors.frivolousContainer),
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useCompactColumn = maxWidth < 310.dp
            if (useCompactColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (nec, icon, palette) ->
                        NecessityOptionTile(
                            necessity = nec,
                            icon = icon,
                            accent = palette.first,
                            container = palette.second,
                            selected = selected == nec,
                            onClick = { onSelect(nec) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.forEach { (nec, icon, palette) ->
                        NecessityOptionTile(
                            necessity = nec,
                            icon = icon,
                            accent = palette.first,
                            container = palette.second,
                            selected = selected == nec,
                            onClick = { onSelect(nec) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        val activeAccent = when (selected) {
            SpendingNecessity.FRIVOLOUS -> financeColors.frivolous
            SpendingNecessity.DESIRE -> financeColors.desire
            else -> financeColors.essential
        }
        val activeContainer = when (selected) {
            SpendingNecessity.FRIVOLOUS -> financeColors.frivolousContainer
            SpendingNecessity.DESIRE -> financeColors.desireContainer
            else -> financeColors.essentialContainer
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = activeContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = selected.helperPt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun NecessityOptionTile(
    necessity: SpendingNecessity,
    icon: ImageVector,
    accent: Color,
    container: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) container else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "nec_bg_${necessity.name}",
    )
    val border by animateColorAsState(
        targetValue = if (selected) accent else financeColors.cardBorder,
        label = "nec_border_${necessity.name}",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier
            .heightIn(min = 66.dp)
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(16.dp))
            .testTag("tx_necessity_${necessity.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = necessity.shortLabelPt,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
