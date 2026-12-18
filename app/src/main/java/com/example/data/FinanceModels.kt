package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val labelPt: String) {
    INCOME("Entrada"),
    EXPENSE("Saída");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class SpendingNecessity(
    val labelPt: String,
    val shortLabelPt: String,
    val helperPt: String,
) {
    ESSENTIAL("Essencial", "Essencial", "Contas fixas, moradia, mercado e saúde"),
    DESIRE("Lazer Planejado", "Lazer", "Passeios e compras que já cabem no mês"),
    FRIVOLOUS("Gasto Extra", "Extra", "Compras por impulso, delivery frequente ou supérfluos"),
    INCOME("Entrada", "Entrada", "Salário, trabalhos extras e rendimentos");

    companion object {
        fun fromRaw(raw: String): SpendingNecessity =
            entries.firstOrNull { it.name == raw } ?: ESSENTIAL
    }
}

enum class TransactionCategory(
    val labelPt: String,
    val icon: ImageVector,
    val defaultType: TransactionType,
    val defaultNecessity: SpendingNecessity,
) {
    HOUSING("Moradia", Icons.Rounded.Home, TransactionType.EXPENSE, SpendingNecessity.ESSENTIAL),
    FOOD("Mercado", Icons.Rounded.Restaurant, TransactionType.EXPENSE, SpendingNecessity.ESSENTIAL),
    TRANSPORT("Transporte", Icons.Rounded.DirectionsCar, TransactionType.EXPENSE, SpendingNecessity.ESSENTIAL),
    HEALTH("Saúde", Icons.Rounded.LocalHospital, TransactionType.EXPENSE, SpendingNecessity.ESSENTIAL),
    EDUCATION("Educação", Icons.Rounded.School, TransactionType.EXPENSE, SpendingNecessity.ESSENTIAL),
    LEISURE("Lazer", Icons.Rounded.Movie, TransactionType.EXPENSE, SpendingNecessity.DESIRE),
    SHOPPING("Compras", Icons.Rounded.ShoppingBag, TransactionType.EXPENSE, SpendingNecessity.FRIVOLOUS),
    SUBSCRIPTIONS("Assinaturas", Icons.Rounded.Autorenew, TransactionType.EXPENSE, SpendingNecessity.FRIVOLOUS),
    DELIVERY("Delivery & Cafés", Icons.Rounded.Fastfood, TransactionType.EXPENSE, SpendingNecessity.FRIVOLOUS),
    INVESTMENTS("Investimentos", Icons.Rounded.TrendingUp, TransactionType.INCOME, SpendingNecessity.INCOME),
    SALARY("Salário", Icons.Rounded.AccountBalanceWallet, TransactionType.INCOME, SpendingNecessity.INCOME),
    FREELANCE("Renda Extra", Icons.Rounded.Work, TransactionType.INCOME, SpendingNecessity.INCOME),
    OTHER("Outros", Icons.Rounded.Category, TransactionType.EXPENSE, SpendingNecessity.DESIRE);

    companion object {
        fun fromRaw(raw: String): TransactionCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun expenseCategories(): List<TransactionCategory> = listOf(
            FOOD, DELIVERY, HOUSING, TRANSPORT, HEALTH, EDUCATION,
            LEISURE, SHOPPING, SUBSCRIPTIONS, OTHER,
        )

        fun incomeCategories(): List<TransactionCategory> = listOf(
            SALARY, FREELANCE, INVESTMENTS, OTHER,
        )
    }
}

enum class WishlistStatus(val labelPt: String) {
    WAITING("Pensando por 48h"),
    RESISTED("Não comprei e guardei"),
    BOUGHT("Comprado");

    companion object {
        fun fromRaw(raw: String): WishlistStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class GoalIconKey(val labelPt: String, val icon: ImageVector) {
    EMERGENCY("Emergência", Icons.Rounded.Security),
    TRAVEL("Viagem", Icons.Rounded.FlightTakeoff),
    HOME("Casa", Icons.Rounded.Home),
    EDUCATION("Estudos", Icons.Rounded.School),
    TECH("Tecnologia", Icons.Rounded.Computer),
    FREEDOM("Liberdade", Icons.Rounded.AccountBalance),
    OTHER("Poupança", Icons.Rounded.Savings);

    companion object {
        fun fromRaw(raw: String): GoalIconKey =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val monthlyIncomeGoal: Double = 5000.0,
    val frivolousMonthlyLimit: Double = 400.0,
    val monthlySavingsTarget: Double = 1000.0,
    val workHoursPerMonth: Int = 160,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TransactionType.EXPENSE.name,
    val category: String = TransactionCategory.OTHER.name,
    val necessity: String = SpendingNecessity.ESSENTIAL.name,
    val yearMonth: String = "",
    val dayOfMonth: Int = 1,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
    val parsedCategory: TransactionCategory get() = TransactionCategory.fromRaw(category)
    val parsedNecessity: SpendingNecessity get() = SpendingNecessity.fromRaw(necessity)
}

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val price: Double = 0.0,
    val category: String = TransactionCategory.SHOPPING.name,
    val status: String = WishlistStatus.WAITING.name,
    val yearMonth: String = "",
    val reason: String? = null,
    val decisionScore: Int = 0,
    val unlockAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedCategory: TransactionCategory get() = TransactionCategory.fromRaw(category)
    val parsedStatus: WishlistStatus get() = WishlistStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetAmount: Double = 1000.0,
    val currentAmount: Double = 0.0,
    val iconKey: String = GoalIconKey.EMERGENCY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedIcon: GoalIconKey get() = GoalIconKey.fromRaw(iconKey)
    val progress: Float
        get() = if (targetAmount <= 0.0) 0f else (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f)
}
