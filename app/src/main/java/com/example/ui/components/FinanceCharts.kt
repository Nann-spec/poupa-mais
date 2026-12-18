package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategoryBreakdown
import com.example.data.MonthlyTrendPoint
import com.example.data.formatBrl
import com.example.data.formatCompactBrl
import com.example.data.formatPercent
import com.example.ui.theme.LocalFinanceColors
import kotlin.math.max

@Composable
fun SixMonthProgressChart(
    points: List<MonthlyTrendPoint>,
    selectedYearMonth: String,
    onMonthSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeLabelColor = MaterialTheme.colorScheme.primary

    var animTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(points) { animTrigger = true }
    val animProgress by animateFloatAsState(
        targetValue = if (animTrigger) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "six_month_bar_anim",
    )

    val selectedIndex = remember(points, selectedYearMonth) {
        points.indexOfFirst { it.yearMonth == selectedYearMonth }.takeIf { it >= 0 } ?: (points.lastIndex.coerceAtLeast(0))
    }
    var inspectedIndex by remember(selectedIndex) { mutableIntStateOf(selectedIndex) }

    val maxVal = remember(points) {
        max(100.0, points.maxOfOrNull { max(it.income, it.expense) } ?: 100.0)
    }

    val inspected = points.getOrNull(inspectedIndex)

    Column(modifier = modifier.fillMaxWidth()) {
        if (inspected != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = inspected.shortLabel.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Saldo: ${formatCompactBrl(inspected.netSavings)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (inspected.netSavings >= 0) financeColors.income else financeColors.frivolous,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniMetricPill(
                            label = "Entradas",
                            value = formatCompactBrl(inspected.income),
                            dotColor = financeColors.income,
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricPill(
                            label = "Saídas",
                            value = formatCompactBrl(inspected.expense),
                            dotColor = financeColors.desire,
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricPill(
                            label = "Extras",
                            value = formatCompactBrl(inspected.frivolous),
                            dotColor = financeColors.frivolous,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty() && size.width > 0) {
                            val slotWidth = size.width.toFloat() / points.size
                            val idx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                            inspectedIndex = idx
                            onMonthSelected(points[idx].yearMonth)
                        }
                    }
                },
        ) {
            if (points.isEmpty()) return@Canvas

            val chartTop = 10.dp.toPx()
            val chartBottom = size.height - 6.dp.toPx()
            val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)

            // Subtle horizontal reference grid lines
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            for (step in 0..3) {
                val y = chartTop + (chartHeight / 3f) * step
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (step == 3) null else dashEffect,
                )
            }

            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.25f).coerceIn(8.dp.toPx(), 20.dp.toPx())
            val barGap = 4.dp.toPx()
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            points.forEachIndexed { index, point ->
                val centerX = groupWidth * index + groupWidth / 2f
                val isSelected = index == inspectedIndex

                if (isSelected) {
                    drawRoundRect(
                        color = activeLabelColor.copy(alpha = 0.08f),
                        topLeft = Offset(groupWidth * index + 4.dp.toPx(), chartTop),
                        size = Size(groupWidth - 8.dp.toPx(), chartHeight),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    )
                }

                val incomeRatio = (point.income / maxVal).toFloat().coerceIn(0f, 1f) * animProgress
                val expenseRatio = (point.expense / maxVal).toFloat().coerceIn(0f, 1f) * animProgress
                val frivolousRatio = (point.frivolous / maxVal).toFloat().coerceIn(0f, expenseRatio) * animProgress

                val incHeight = (chartHeight * incomeRatio).coerceAtLeast(if (point.income > 0) 4.dp.toPx() else 0f)
                val expHeight = (chartHeight * expenseRatio).coerceAtLeast(if (point.expense > 0) 4.dp.toPx() else 0f)
                val frivHeight = (chartHeight * frivolousRatio).coerceAtLeast(if (point.frivolous > 0) 3.dp.toPx() else 0f)

                // Income bar (left)
                if (incHeight > 0f) {
                    drawRoundRect(
                        color = financeColors.income.copy(alpha = if (isSelected) 1f else 0.72f),
                        topLeft = Offset(centerX - barWidth - barGap / 2f, chartBottom - incHeight),
                        size = Size(barWidth, incHeight),
                        cornerRadius = radius,
                    )
                }

                // Expense bar (right) with frivolous overlay at base
                if (expHeight > 0f) {
                    drawRoundRect(
                        color = financeColors.desire.copy(alpha = if (isSelected) 0.95f else 0.65f),
                        topLeft = Offset(centerX + barGap / 2f, chartBottom - expHeight),
                        size = Size(barWidth, expHeight),
                        cornerRadius = radius,
                    )
                }
                if (frivHeight > 0f) {
                    drawRoundRect(
                        color = financeColors.frivolous.copy(alpha = if (isSelected) 1f else 0.85f),
                        topLeft = Offset(centerX + barGap / 2f, chartBottom - frivHeight),
                        size = Size(barWidth, frivHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, point ->
                val isSelected = idx == inspectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            inspectedIndex = idx
                            onMonthSelected(point.yearMonth)
                        }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) activeLabelColor else labelColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetricPill(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ConsciousnessDonutChart(
    essentialTotal: Double,
    desireTotal: Double,
    frivolousTotal: Double,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val total = essentialTotal + desireTotal + frivolousTotal

    val animProgress by animateFloatAsState(
        targetValue = if (total > 0) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "donut_sweep",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier = Modifier.size(152.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(152.dp)) {
                val strokePx = 22.dp.toPx()
                val arcDiameter = size.minDimension - strokePx
                val topLeft = Offset((size.width - arcDiameter) / 2f, (size.height - arcDiameter) / 2f)
                val arcSize = Size(arcDiameter, arcDiameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx),
                )

                if (total > 0.0) {
                    val slices = listOf(
                        essentialTotal to financeColors.essential,
                        desireTotal to financeColors.desire,
                        frivolousTotal to financeColors.frivolous,
                    ).filter { it.first > 0.0 }

                    var currentStart = -90f
                    val gapDegrees = if (slices.size > 1) 4f else 0f
                    slices.forEach { (amount, color) ->
                        val rawSweep = ((amount / total) * 360.0).toFloat() * animProgress
                        val sweep = (rawSweep - gapDegrees).coerceAtLeast(2f)
                        drawArc(
                            color = color,
                            startAngle = currentStart + gapDegrees / 2f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        currentStart += rawSweep
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (total > 0.0) formatPercent(frivolousTotal / total) else "0%",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (total > 0.0 && frivolousTotal / total > 0.2) {
                        financeColors.frivolous
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = "extras",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DonutLegendItem(
                label = "Essenciais",
                amount = essentialTotal,
                share = if (total > 0) essentialTotal / total else 0.0,
                color = financeColors.essential,
            )
            DonutLegendItem(
                label = "Lazer planejado",
                amount = desireTotal,
                share = if (total > 0) desireTotal / total else 0.0,
                color = financeColors.desire,
            )
            DonutLegendItem(
                label = "Gastos extras",
                amount = frivolousTotal,
                share = if (total > 0) frivolousTotal / total else 0.0,
                color = financeColors.frivolous,
            )
        }
    }
}

@Composable
private fun DonutLegendItem(
    label: String,
    amount: Double,
    share: Double,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = formatBrl(amount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = formatPercent(share),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

@Composable
fun Rule503020Bar(
    essentialRatio: Double,
    wantsRatio: Double,
    savingsRatio: Double,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val total = (essentialRatio + wantsRatio + savingsRatio).coerceAtLeast(0.01)
    val w1 = (essentialRatio / total).toFloat().coerceIn(0.02f, 1f)
    val w2 = (wantsRatio / total).toFloat().coerceIn(0.02f, 1f)
    val w3 = (savingsRatio / total).toFloat().coerceIn(0.02f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (essentialRatio > 0) {
                Box(
                    modifier = Modifier
                        .weight(w1)
                        .height(12.dp)
                        .background(financeColors.essential),
                )
            }
            if (wantsRatio > 0) {
                Box(
                    modifier = Modifier
                        .weight(w2)
                        .height(12.dp)
                        .background(financeColors.frivolous),
                )
            }
            if (savingsRatio > 0) {
                Box(
                    modifier = Modifier
                        .weight(w3)
                        .height(12.dp)
                        .background(financeColors.goldAccent),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RuleTargetCaption(
                label = "Essenciais",
                actual = formatPercent(essentialRatio),
                target = "Meta 50%",
                color = financeColors.essential,
            )
            RuleTargetCaption(
                label = "Lazer/Extras",
                actual = formatPercent(wantsRatio),
                target = "Ideal 30%",
                color = financeColors.frivolous,
            )
            RuleTargetCaption(
                label = "Guardar",
                actual = formatPercent(savingsRatio),
                target = "Ideal 20%",
                color = financeColors.goldAccent,
            )
        }
    }
}

@Composable
private fun RuleTargetCaption(
    label: String,
    actual: String,
    target: String,
    color: Color,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = actual,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = target,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun CategoryBreakdownList(
    breakdowns: List<CategoryBreakdown>,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        breakdowns.forEach { item ->
            val animFraction by animateFloatAsState(
                targetValue = item.shareOfExpenses.coerceIn(0.03f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "cat_bar_${item.category.name}",
            )
            val barColor = if (item.frivolousAmount >= item.total * 0.5) {
                financeColors.frivolous
            } else {
                financeColors.essential
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(barColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.category.icon,
                                contentDescription = null,
                                tint = barColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = item.category.labelPt,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("${item.count} ${if (item.count == 1) "item" else "itens"}")
                                    if (item.frivolousAmount > 0.0) {
                                        append(" · ${formatBrl(item.frivolousAmount)} extra")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.frivolousAmount > 0.0) {
                                    financeColors.frivolous
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatBrl(item.total),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = formatPercent(item.shareOfExpenses.toDouble()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animFraction)
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor),
                    )
                }
            }
        }
    }
}
