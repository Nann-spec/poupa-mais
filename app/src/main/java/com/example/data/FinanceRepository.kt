package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : FinanceDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            userDoc(userId)
                .collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinancialTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<FinancialTransaction> { it.yearMonth }
                            .thenByDescending { it.dayOfMonth }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeWishlist(userId: String): Flow<List<WishlistItem>> = flow {
        val path = "users/$userId/wishlist"
        emitAll(
            userDoc(userId)
                .collection("wishlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WishlistItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val path = "users/$userId/goals"
        emitAll(
            userDoc(userId)
                .collection("goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavingsGoal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfile(defaultName: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val existingSnap = ref.get().await()
            if (!existingSnap.exists()) {
                val safeName = defaultName.trim().ifBlank { "Usuário PoupaMais" }.take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "monthlyIncomeGoal" to 5000.0,
                    "frivolousMonthlyLimit" to 400.0,
                    "monthlySavingsTarget" to 1000.0,
                    "workHoursPerMonth" to 160,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(
        displayName: String,
        monthlyIncomeGoal: Double,
        frivolousMonthlyLimit: Double,
        monthlySavingsTarget: Double,
        workHoursPerMonth: Int,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Usuário PoupaMais" }.take(100)
            require(monthlyIncomeGoal in 0.0..10_000_000.0) { "Renda mensal inválida." }
            require(frivolousMonthlyLimit in 0.0..10_000_000.0) { "Limite de fúteis inválido." }
            require(monthlySavingsTarget in 0.0..10_000_000.0) { "Meta de poupança inválida." }
            require(workHoursPerMonth in 1..744) { "Horas de trabalho inválidas." }

            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to cleanName,
                        "monthlyIncomeGoal" to monthlyIncomeGoal,
                        "frivolousMonthlyLimit" to frivolousMonthlyLimit,
                        "monthlySavingsTarget" to monthlySavingsTarget,
                        "workHoursPerMonth" to workHoursPerMonth,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "monthlyIncomeGoal" to monthlyIncomeGoal,
                        "frivolousMonthlyLimit" to frivolousMonthlyLimit,
                        "monthlySavingsTarget" to monthlySavingsTarget,
                        "workHoursPerMonth" to workHoursPerMonth,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Informe uma descrição para o lançamento." }
            require(amount > 0.0 && amount <= 10_000_000.0) { "Informe um valor maior que zero." }
            val resolvedNecessity = if (type == TransactionType.INCOME) {
                SpendingNecessity.INCOME
            } else if (necessity == SpendingNecessity.INCOME) {
                SpendingNecessity.ESSENTIAL
            } else {
                necessity
            }
            val safeDay = dayOfMonth.coerceIn(1, 31)
            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }

            val docRef = userDoc(uid).collection("transactions").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "category" to category.name,
                "necessity" to resolvedNecessity.name,
                "yearMonth" to yearMonth,
                "dayOfMonth" to safeDay,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addTransactionsBatch(items: List<NewTransactionInput>): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            if (items.isEmpty()) return Result.success(0)

            val collection = userDoc(uid).collection("transactions")
            path = collection.path
            val validYearMonthRegex = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$")
            var written = 0

            // Firestore WriteBatch supports up to 500 operations; chunk at 400 safely.
            items.chunked(400).forEach { chunk ->
                val batch = db.batch()
                var chunkCount = 0
                chunk.forEach { item ->
                    val cleanTitle = item.title.trim().take(120)
                    if (cleanTitle.isEmpty() || item.amount <= 0.0 || item.amount > 10_000_000.0) {
                        return@forEach
                    }
                    val safeYearMonth = if (validYearMonthRegex.matches(item.yearMonth)) {
                        item.yearMonth
                    } else {
                        currentYearMonth()
                    }
                    val resolvedNecessity = if (item.type == TransactionType.INCOME) {
                        SpendingNecessity.INCOME
                    } else if (item.necessity == SpendingNecessity.INCOME) {
                        SpendingNecessity.ESSENTIAL
                    } else {
                        item.necessity
                    }
                    val cleanNote = item.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
                    val docRef = collection.document()
                    val payload = mapOf<String, Any?>(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "amount" to item.amount,
                        "type" to item.type.name,
                        "category" to item.category.name,
                        "necessity" to resolvedNecessity.name,
                        "yearMonth" to safeYearMonth,
                        "dayOfMonth" to item.dayOfMonth.coerceIn(1, 31),
                        "note" to cleanNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    batch.set(docRef, payload)
                    chunkCount++
                }
                if (chunkCount > 0) {
                    batch.commit().await()
                    written += chunkCount
                }
            }

            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTransaction(
        transactionId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: TransactionCategory,
        necessity: SpendingNecessity,
        yearMonth: String,
        dayOfMonth: Int,
        note: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "ID do lançamento inválido." }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Informe uma descrição." }
            require(amount > 0.0 && amount <= 10_000_000.0) { "Valor inválido." }
            val resolvedNecessity = if (type == TransactionType.INCOME) {
                SpendingNecessity.INCOME
            } else if (necessity == SpendingNecessity.INCOME) {
                SpendingNecessity.ESSENTIAL
            } else {
                necessity
            }
            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }

            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            path = docRef.path
            val updates = mapOf<String, Any?>(
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "category" to category.name,
                "necessity" to resolvedNecessity.name,
                "yearMonth" to yearMonth,
                "dayOfMonth" to dayOfMonth.coerceIn(1, 31),
                "note" to (cleanNote ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "ID inválido." }
            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addWishlistItem(
        title: String,
        price: Double,
        category: TransactionCategory,
        status: WishlistStatus,
        yearMonth: String,
        reason: String?,
        decisionScore: Int,
        unlockAtMillis: Long,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wishlist"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Informe o nome do item." }
            require(price > 0.0 && price <= 10_000_000.0) { "Informe um preço válido." }
            val cleanReason = reason?.trim()?.take(300)?.takeIf { it.isNotEmpty() }

            val docRef = userDoc(uid).collection("wishlist").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "price" to price,
                "category" to category.name,
                "status" to status.name,
                "yearMonth" to yearMonth,
                "reason" to cleanReason,
                "decisionScore" to decisionScore.coerceIn(0, 3),
                "unlockAtMillis" to unlockAtMillis.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun resolveWishlistItem(
        itemId: String,
        newStatus: WishlistStatus,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wishlist/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item inválido." }
            require(newStatus == WishlistStatus.RESISTED || newStatus == WishlistStatus.BOUGHT) {
                "Status final inválido."
            }
            val docRef = userDoc(uid).collection("wishlist").document(itemId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteWishlistItem(itemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wishlist/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item inválido." }
            val docRef = userDoc(uid).collection("wishlist").document(itemId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addSavingsGoal(
        title: String,
        targetAmount: Double,
        initialAmount: Double,
        iconKey: GoalIconKey,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Informe o nome da meta." }
            require(targetAmount > 0.0 && targetAmount <= 100_000_000.0) { "Valor da meta inválido." }
            require(initialAmount >= 0.0 && initialAmount <= 100_000_000.0) { "Valor inicial inválido." }

            val docRef = userDoc(uid).collection("goals").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "targetAmount" to targetAmount,
                "currentAmount" to initialAmount,
                "iconKey" to iconKey.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun contributeToGoal(goalId: String, newCurrentAmount: Double): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank()) { "Meta inválida." }
            require(newCurrentAmount >= 0.0 && newCurrentAmount <= 100_000_000.0) { "Valor inválido." }
            val docRef = userDoc(uid).collection("goals").document(goalId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "currentAmount" to newCurrentAmount,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSavingsGoal(goalId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank()) { "Meta inválida." }
            val docRef = userDoc(uid).collection("goals").document(goalId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
