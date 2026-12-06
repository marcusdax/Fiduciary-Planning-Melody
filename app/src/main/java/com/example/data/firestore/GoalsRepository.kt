package com.example.data.firestore

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalCategory
import com.example.domain.model.GoalPriority
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

@Keep
@IgnoreExtraProperties
data class FirestoreGoalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = GoalCategory.CUSTOM.name,
    val targetAmount: Double = 0.0,
    val currentAmount: Double = 0.0,
    val targetDateEpochDay: Long = 0L,
    val monthlyContribution: Double = 0.0,
    val notes: String? = null,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Long = 30L,
    val priority: String = GoalPriority.MEDIUM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

interface GoalsDataSource {
    fun observeGoals(userId: String): Flow<List<FinancialGoal>>
    suspend fun fetchGoalsOnce(userId: String): Result<List<FinancialGoal>>
    suspend fun addGoal(
        userId: String,
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String,
        reminderEnabled: Boolean,
        reminderDaysBefore: Int,
        priority: GoalPriority = GoalPriority.MEDIUM
    ): Result<String>
    suspend fun updateGoal(
        userId: String,
        goalId: String,
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String,
        reminderEnabled: Boolean,
        reminderDaysBefore: Int,
        priority: GoalPriority = GoalPriority.MEDIUM
    ): Result<Unit>
    suspend fun updateGoalCurrentAmount(
        userId: String,
        goalId: String,
        newAmount: Double
    ): Result<Unit>
    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit>
    suspend fun seedStarterGoals(userId: String): Result<Unit>
}

class GoalsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : GoalsDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun goalsCollection(uid: String) =
        db.collection("users").document(uid).collection("goals")

    private fun FirestoreGoalDoc.toDomain(): FinancialGoal {
        val safeCategory = GoalCategory.entries.firstOrNull { it.name == category } ?: GoalCategory.CUSTOM
        val safePriority = GoalPriority.entries.firstOrNull { it.name == priority } ?: GoalPriority.MEDIUM
        val safeEpochDay = targetDateEpochDay.coerceIn(0L, 100_000L)
        return FinancialGoal(
            id = id,
            name = name.ifBlank { safeCategory.label },
            category = safeCategory,
            targetAmount = targetAmount.coerceAtLeast(1.0),
            currentAmount = currentAmount.coerceAtLeast(0.0),
            targetDate = LocalDate.ofEpochDay(safeEpochDay),
            monthlyContribution = monthlyContribution.coerceAtLeast(0.0),
            notes = notes.orEmpty(),
            reminderEnabled = reminderEnabled,
            reminderDaysBefore = reminderDaysBefore.toInt().coerceIn(0, 365),
            priority = safePriority
        )
    }

    override fun observeGoals(userId: String): Flow<List<FinancialGoal>> = flow {
        require(userId.isNotBlank()) { "Authenticated userId must not be blank." }
        val path = "users/$userId/goals"
        emitAll(
            goalsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot
                        .toObjects(
                            FirestoreGoalDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun fetchGoalsOnce(userId: String): Result<List<FinancialGoal>> {
        val path = "users/$userId/goals"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
            val snapshot = goalsCollection(uid).get().await()
            val items = snapshot
                .toObjects(
                    FirestoreGoalDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                .map { it.toDomain() }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun addGoal(
        userId: String,
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String,
        reminderEnabled: Boolean,
        reminderDaysBefore: Int,
        priority: GoalPriority
    ): Result<String> {
        var docPath = "users/$userId/goals"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val cleanName = name.trim().ifEmpty { category.label }.take(80)
            val safeTarget = targetAmount.coerceIn(1.0, 1_000_000_000.0)
            val safeCurrent = currentAmount.coerceIn(0.0, 1_000_000_000.0)
            val safeMonthly = monthlyContribution.coerceIn(0.0, 100_000_000.0)
            val safeEpochDay = targetDate.toEpochDay().coerceIn(0L, 100_000L)
            val cleanNotes = notes.trim().take(300).takeIf { it.isNotEmpty() }
            val safeLeadDays = reminderDaysBefore.coerceIn(0, 365)

            val docRef = goalsCollection(uid).document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "category" to category.name,
                "targetAmount" to safeTarget,
                "currentAmount" to safeCurrent,
                "targetDateEpochDay" to safeEpochDay,
                "monthlyContribution" to safeMonthly,
                "notes" to cleanNotes,
                "reminderEnabled" to reminderEnabled,
                "reminderDaysBefore" to safeLeadDays,
                "priority" to priority.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateGoal(
        userId: String,
        goalId: String,
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String,
        reminderEnabled: Boolean,
        reminderDaysBefore: Int,
        priority: GoalPriority
    ): Result<Unit> {
        val docPath = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            require(goalId.isNotBlank()) { "Goal ID must not be blank for update." }

            val cleanName = name.trim().ifEmpty { category.label }.take(80)
            val safeTarget = targetAmount.coerceIn(1.0, 1_000_000_000.0)
            val safeCurrent = currentAmount.coerceIn(0.0, 1_000_000_000.0)
            val safeMonthly = monthlyContribution.coerceIn(0.0, 100_000_000.0)
            val safeEpochDay = targetDate.toEpochDay().coerceIn(0L, 100_000L)
            val cleanNotes = notes.trim().take(300)
            val safeLeadDays = reminderDaysBefore.coerceIn(0, 365)

            val payload = mapOf<String, Any>(
                "name" to cleanName,
                "category" to category.name,
                "targetAmount" to safeTarget,
                "currentAmount" to safeCurrent,
                "targetDateEpochDay" to safeEpochDay,
                "monthlyContribution" to safeMonthly,
                "notes" to cleanNotes,
                "reminderEnabled" to reminderEnabled,
                "reminderDaysBefore" to safeLeadDays,
                "priority" to priority.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            goalsCollection(uid).document(goalId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateGoalCurrentAmount(
        userId: String,
        goalId: String,
        newAmount: Double
    ): Result<Unit> {
        val docPath = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            require(goalId.isNotBlank()) { "Goal ID must not be blank for progress update." }

            val safeAmount = if (newAmount.isFinite()) {
                newAmount.coerceIn(0.0, 1_000_000_000.0)
            } else {
                0.0
            }

            goalsCollection(uid).document(goalId).update(
                mapOf(
                    "currentAmount" to safeAmount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        val docPath = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(goalId.isNotBlank()) { "Goal ID must not be blank for delete." }

            goalsCollection(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun seedStarterGoals(userId: String): Result<Unit> {
        val today = LocalDate.now()
        val res1 = addGoal(
            userId = userId,
            name = "Retirement",
            category = GoalCategory.RETIREMENT,
            targetAmount = 1_500_000.0,
            currentAmount = 415_000.0,
            targetDate = today.plusYears(18).withMonth(6).withDayOfMonth(15),
            monthlyContribution = 2_400.0,
            notes = "401(k) + Roth IRA long-horizon compounding",
            reminderEnabled = true,
            reminderDaysBefore = 30,
            priority = GoalPriority.MEDIUM
        )
        if (res1.isFailure) return Result.failure(res1.exceptionOrNull()!!)

        val res2 = addGoal(
            userId = userId,
            name = "House Down Payment",
            category = GoalCategory.HOUSE_DOWN_PAYMENT,
            targetAmount = 120_000.0,
            currentAmount = 68_500.0,
            targetDate = today.plusDays(21),
            monthlyContribution = 1_850.0,
            notes = "20% down + closing reserve in liquid savings",
            reminderEnabled = true,
            reminderDaysBefore = 30,
            priority = GoalPriority.HIGH
        )
        return res2.map { }
    }
}
