package com.example.data

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

private val ptBrLocale = Locale("pt", "BR")

fun formatBrl(value: Double): String {
    val nf = NumberFormat.getCurrencyInstance(ptBrLocale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return nf.format(value)
}

fun formatBrlInput(value: Double): String =
    String.format(ptBrLocale, "%.2f", value)

fun formatCompactBrl(value: Double): String {
    val absVal = abs(value)
    val sign = if (value < 0) "-" else ""
    return when {
        absVal >= 1_000_000 -> "${sign}R$ ${String.format(ptBrLocale, "%.2fM", absVal / 1_000_000)}"
        else -> formatBrl(value)
    }
}

fun formatPercent(ratio: Double): String {
    val pct = (ratio * 100.0).coerceIn(0.0, 999.0)
    return "${pct.roundToInt()}%"
}

fun currentYearMonth(): String {
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    return String.format(Locale.US, "%04d-%02d", year, month)
}

fun currentDayOfMonth(): Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
    val parts = yearMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
    val month = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, deltaMonths)
    }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

fun lastSixYearMonths(anchorYearMonth: String): List<String> =
    (-5..0).map { offset -> shiftYearMonth(anchorYearMonth, offset) }

private val ptMonthsFull = listOf(
    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
)

private val ptMonthsShort = listOf(
    "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
    "Jul", "Ago", "Set", "Out", "Nov", "Dez",
)

fun formatYearMonthFull(yearMonth: String): String {
    val parts = yearMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
    val monthName = ptMonthsFull.getOrElse(monthIdx) { "Mês" }
    return "$monthName $year"
}

fun formatYearMonthShort(yearMonth: String): String {
    val parts = yearMonth.split("-")
    val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
    return ptMonthsShort.getOrElse(monthIdx) { "Mês" }
}

data class CategoryBreakdown(
    val category: TransactionCategory,
    val total: Double,
    val shareOfExpenses: Float,
    val frivolousAmount: Double,
    val count: Int,
)

data class MonthlyTrendPoint(
    val yearMonth: String,
    val shortLabel: String,
    val income: Double,
    val expense: Double,
    val frivolous: Double,
    val netSavings: Double,
)

enum class InsightTone { POSITIVE, WARNING, ALERT, INFO }

data class FinancialInsight(
    val title: String,
    val message: String,
    val tone: InsightTone,
)

data class MonthlySummary(
    val yearMonth: String,
    val totalIncome: Double,
    val totalExpense: Double,
    val netBalance: Double,
    val essentialTotal: Double,
    val desireTotal: Double,
    val frivolousTotal: Double,
    val resistedSavingsThisMonth: Double,
    val totalResistedAllTime: Double,
    val savingsRate: Double,
    val frivolousShareOfExpenses: Double,
    val frivolousLimitUsage: Double,
    val annualFrivolousOpportunityCost: Double,
    val essentialRatio: Double,
    val wantsAndFrivolousRatio: Double,
    val savingsRatio: Double,
    val previousMonthFrivolousDelta: Double?,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val insights: List<FinancialInsight>,
)

enum class ImpulseVerdict(val titlePt: String) {
    APPROVE("Compra consciente"),
    WAIT_48H("Melhor esperar 48h"),
    AVOID("Provável gasto fútil"),
}

data class ImpulseEvaluation(
    val price: Double,
    val workHoursNeeded: Double,
    val frivolousLimitImpactPercent: Double,
    val annualValueIfInvested: Double,
    val score: Int,
    val verdict: ImpulseVerdict,
    val advice: String,
)

object FinanceAnalytics {

    fun computeMonthlySummary(
        yearMonth: String,
        allTransactions: List<FinancialTransaction>,
        allWishlist: List<WishlistItem>,
        profile: UserProfile,
    ): MonthlySummary {
        val monthTxs = allTransactions.filter { it.yearMonth == yearMonth }
        val totalIncome = monthTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val expenses = monthTxs.filter { it.parsedType == TransactionType.EXPENSE }
        val totalExpense = expenses.sumOf { it.amount }
        val netBalance = totalIncome - totalExpense

        val essentialTotal = expenses.filter { it.parsedNecessity == SpendingNecessity.ESSENTIAL }.sumOf { it.amount }
        val desireTotal = expenses.filter { it.parsedNecessity == SpendingNecessity.DESIRE }.sumOf { it.amount }
        val frivolousTotal = expenses.filter { it.parsedNecessity == SpendingNecessity.FRIVOLOUS }.sumOf { it.amount }

        val resistedThisMonth = allWishlist
            .filter { it.parsedStatus == WishlistStatus.RESISTED && it.yearMonth == yearMonth }
            .sumOf { it.price }
        val totalResistedAllTime = allWishlist
            .filter { it.parsedStatus == WishlistStatus.RESISTED }
            .sumOf { it.price }

        val incomeBase = when {
            totalIncome > 0.0 -> totalIncome
            profile.monthlyIncomeGoal > 0.0 -> profile.monthlyIncomeGoal
            else -> 0.0
        }

        val savingsRate = if (totalIncome > 0.0) (netBalance / totalIncome).coerceIn(-1.0, 1.0) else 0.0
        val frivolousShare = if (totalExpense > 0.0) frivolousTotal / totalExpense else 0.0
        val frivolousLimitUsage = if (profile.frivolousMonthlyLimit > 0.0) {
            frivolousTotal / profile.frivolousMonthlyLimit
        } else {
            0.0
        }

        // Compound monthly value over 12 months at ~10% a.a. (0.8% a.m.) if saved instead
        val monthlyRate = 0.008
        val annualOpportunity = if (frivolousTotal > 0.0) {
            frivolousTotal * (((1.0 + monthlyRate).pow(12.0) - 1.0) / monthlyRate)
        } else {
            0.0
        }

        val essentialRatio = if (incomeBase > 0.0) essentialTotal / incomeBase else 0.0
        val wantsAndFrivolousRatio = if (incomeBase > 0.0) (desireTotal + frivolousTotal) / incomeBase else 0.0
        val savingsRatio = if (incomeBase > 0.0) max(0.0, incomeBase - totalExpense) / incomeBase else 0.0

        val prevMonth = shiftYearMonth(yearMonth, -1)
        val prevExpenses = allTransactions.filter {
            it.yearMonth == prevMonth && it.parsedType == TransactionType.EXPENSE
        }
        val prevFrivolous = prevExpenses
            .filter { it.parsedNecessity == SpendingNecessity.FRIVOLOUS }
            .sumOf { it.amount }
        val prevFrivolousDelta = if (prevFrivolous > 0.0) {
            (frivolousTotal - prevFrivolous) / prevFrivolous
        } else {
            null
        }

        val breakdowns = expenses
            .groupBy { it.parsedCategory }
            .map { (cat, list) ->
                val catTotal = list.sumOf { it.amount }
                val catFriv = list.filter { it.parsedNecessity == SpendingNecessity.FRIVOLOUS }.sumOf { it.amount }
                CategoryBreakdown(
                    category = cat,
                    total = catTotal,
                    shareOfExpenses = if (totalExpense > 0.0) (catTotal / totalExpense).toFloat() else 0f,
                    frivolousAmount = catFriv,
                    count = list.size,
                )
            }
            .sortedByDescending { it.total }

        val insights = buildInsights(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            frivolousTotal = frivolousTotal,
            frivolousLimit = profile.frivolousMonthlyLimit,
            resistedThisMonth = resistedThisMonth,
            annualOpportunity = annualOpportunity,
            prevFrivolousDelta = prevFrivolousDelta,
            topFrivolousCategory = breakdowns.firstOrNull { it.frivolousAmount > 0.0 },
            savingsRate = savingsRate,
        )

        return MonthlySummary(
            yearMonth = yearMonth,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            essentialTotal = essentialTotal,
            desireTotal = desireTotal,
            frivolousTotal = frivolousTotal,
            resistedSavingsThisMonth = resistedThisMonth,
            totalResistedAllTime = totalResistedAllTime,
            savingsRate = savingsRate,
            frivolousShareOfExpenses = frivolousShare,
            frivolousLimitUsage = frivolousLimitUsage,
            annualFrivolousOpportunityCost = annualOpportunity,
            essentialRatio = essentialRatio,
            wantsAndFrivolousRatio = wantsAndFrivolousRatio,
            savingsRatio = savingsRatio,
            previousMonthFrivolousDelta = prevFrivolousDelta,
            categoryBreakdowns = breakdowns,
            insights = insights,
        )
    }

    private fun buildInsights(
        totalIncome: Double,
        totalExpense: Double,
        frivolousTotal: Double,
        frivolousLimit: Double,
        resistedThisMonth: Double,
        annualOpportunity: Double,
        prevFrivolousDelta: Double?,
        topFrivolousCategory: CategoryBreakdown?,
        savingsRate: Double,
    ): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()

        if (frivolousLimit > 0.0 && frivolousTotal > frivolousLimit) {
            val over = frivolousTotal - frivolousLimit
            list += FinancialInsight(
                title = "Teto de fúteis ultrapassado",
                message = "Você passou ${formatBrl(over)} do limite mensal. Use o Teste do Impulso antes das próximas compras.",
                tone = InsightTone.ALERT,
            )
        } else if (frivolousLimit > 0.0 && frivolousTotal >= frivolousLimit * 0.75) {
            val remaining = frivolousLimit - frivolousTotal
            list += FinancialInsight(
                title = "Atenção ao limite de fúteis",
                message = "Restam apenas ${formatBrl(remaining)} no seu orçamento de supérfluos neste mês.",
                tone = InsightTone.WARNING,
            )
        }

        if (topFrivolousCategory != null && frivolousTotal > 0.0) {
            list += FinancialInsight(
                title = "Maior vilão: ${topFrivolousCategory.category.labelPt}",
                message = "${formatBrl(topFrivolousCategory.frivolousAmount)} em gastos fúteis nesta categoria. Cortando metade por 1 ano você acumularia ${formatBrl(annualOpportunity / 2.0)}.",
                tone = InsightTone.INFO,
            )
        }

        if (prevFrivolousDelta != null && prevFrivolousDelta <= -0.1) {
            list += FinancialInsight(
                title = "Menos gastos fúteis que no mês passado",
                message = "Redução de ${formatPercent(abs(prevFrivolousDelta))} em compras supérfluas. Excelente disciplina!",
                tone = InsightTone.POSITIVE,
            )
        }

        if (resistedThisMonth > 0.0) {
            list += FinancialInsight(
                title = "Vitória contra o impulso",
                message = "Você evitou ${formatBrl(resistedThisMonth)} em compras desnecessárias neste mês.",
                tone = InsightTone.POSITIVE,
            )
        }

        if (totalIncome > 0.0 && savingsRate >= 0.2) {
            list += FinancialInsight(
                title = "Meta 20% de poupança atingida",
                message = "Você está retendo ${formatPercent(savingsRate)} da sua renda neste mês.",
                tone = InsightTone.POSITIVE,
            )
        } else if (totalIncome > 0.0 && totalExpense > totalIncome) {
            list += FinancialInsight(
                title = "Despesas acima das receitas",
                message = "Revise assinaturas e compras fúteis para recuperar ${formatBrl(totalExpense - totalIncome)}.",
                tone = InsightTone.ALERT,
            )
        }

        if (list.isEmpty()) {
            list += FinancialInsight(
                title = "Pronto para decisões mais inteligentes",
                message = "Classifique cada despesa entre Essencial, Desejo ou Fútil para enxergar onde economizar sem perder qualidade de vida.",
                tone = InsightTone.INFO,
            )
        }

        return list.take(3)
    }

    fun computeSixMonthTrend(
        anchorYearMonth: String,
        allTransactions: List<FinancialTransaction>,
    ): List<MonthlyTrendPoint> {
        val months = lastSixYearMonths(anchorYearMonth)
        return months.map { ym ->
            val txs = allTransactions.filter { it.yearMonth == ym }
            val inc = txs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
            val exp = txs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
            val friv = txs.filter {
                it.parsedType == TransactionType.EXPENSE && it.parsedNecessity == SpendingNecessity.FRIVOLOUS
            }.sumOf { it.amount }
            MonthlyTrendPoint(
                yearMonth = ym,
                shortLabel = formatYearMonthShort(ym),
                income = inc,
                expense = exp,
                frivolous = friv,
                netSavings = inc - exp,
            )
        }
    }

    fun evaluateImpulsePurchase(
        price: Double,
        neededSevenDaysAgo: Boolean,
        fitsMonthlyBudget: Boolean,
        willUseInThreeMonths: Boolean,
        profile: UserProfile,
    ): ImpulseEvaluation {
        val hourlyRate = if (profile.monthlyIncomeGoal > 0.0 && profile.workHoursPerMonth > 0) {
            profile.monthlyIncomeGoal / profile.workHoursPerMonth.toDouble()
        } else {
            30.0
        }
        val workHours = if (hourlyRate > 0.0) price / hourlyRate else 0.0
        val limitImpact = if (profile.frivolousMonthlyLimit > 0.0) {
            (price / profile.frivolousMonthlyLimit) * 100.0
        } else {
            0.0
        }
        val annualIfInvested = price * 1.105 // ~10.5% a.a.
        val score = listOf(neededSevenDaysAgo, fitsMonthlyBudget, willUseInThreeMonths).count { it }

        val (verdict, advice) = when {
            score == 3 && limitImpact <= 80.0 -> ImpulseVerdict.APPROVE to
                "Parece uma escolha planejada e dentro do orçamento. Ainda assim, vale comparar preços."
            score >= 2 -> ImpulseVerdict.WAIT_48H to
                "Coloque na Lista de Espera por 48h. Se a vontade passar, você economiza ${formatBrl(price)}."
            else -> ImpulseVerdict.AVOID to
                "Alto risco de arrependimento! Este item custa ${String.format(ptBrLocale, "%.1f", workHours)}h do seu trabalho. Resista e direcione para suas metas."
        }

        return ImpulseEvaluation(
            price = price,
            workHoursNeeded = workHours,
            frivolousLimitImpactPercent = limitImpact,
            annualValueIfInvested = annualIfInvested,
            score = score,
            verdict = verdict,
            advice = advice,
        )
    }

    fun buildShareableMonthlyReport(summary: MonthlySummary): String {
        val sb = StringBuilder()
        sb.appendLine("Relatório PoupaMais — ${formatYearMonthFull(summary.yearMonth)}")
        sb.appendLine("------------------------------")
        sb.appendLine("Receitas: ${formatBrl(summary.totalIncome)}")
        sb.appendLine("Despesas: ${formatBrl(summary.totalExpense)}")
        sb.appendLine("Saldo líquido: ${formatBrl(summary.netBalance)}")
        sb.appendLine("Taxa de poupança: ${formatPercent(max(0.0, summary.savingsRate))}")
        sb.appendLine()
        sb.appendLine("Raio-X de Consciência:")
        sb.appendLine("• Essenciais: ${formatBrl(summary.essentialTotal)}")
        sb.appendLine("• Desejos planejados: ${formatBrl(summary.desireTotal)}")
        sb.appendLine("• Gastos fúteis: ${formatBrl(summary.frivolousTotal)} (${formatPercent(summary.frivolousShareOfExpenses)})")
        sb.appendLine("• Economia anti-impulso: ${formatBrl(summary.resistedSavingsThisMonth)}")
        if (summary.categoryBreakdowns.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Top categorias:")
            summary.categoryBreakdowns.take(4).forEach { cat ->
                sb.appendLine("• ${cat.category.labelPt}: ${formatBrl(cat.total)} (${formatPercent(cat.shareOfExpenses.toDouble())})")
            }
        }
        return sb.toString()
    }
}
