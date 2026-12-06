package com.example.data.demo

import com.example.data.firestore.GoalsDataSource
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalCategory
import com.example.domain.model.GoalPriority
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.UUID

/**
 * In-memory demo data source for exploring financial goals, charts,
 * local deadline notifications, and Gemini investment tips without signing in.
 */
object DemoGoalsDataSource : GoalsDataSource {
    const val DEMO_USER_ID = "demo-local-account"

    private fun initialDemoGoals(today: LocalDate = LocalDate.now()): List<FinancialGoal> = listOf(
        FinancialGoal(
            id = "demo-house",
            name = "House Down Payment",
            category = GoalCategory.HOUSE_DOWN_PAYMENT,
            targetAmount = 120_000.0,
            currentAmount = 74_500.0,
            targetDate = today.plusDays(18),
            monthlyContribution = 2_100.0,
            notes = "Demo: High-yield treasury reserve · target date approaching",
            reminderEnabled = true,
            reminderDaysBefore = 30,
            priority = GoalPriority.HIGH
        ),
        FinancialGoal(
            id = "demo-retirement",
            name = "Retirement Portfolio",
            category = GoalCategory.RETIREMENT,
            targetAmount = 1_500_000.0,
            currentAmount = 445_000.0,
            targetDate = today.plusYears(16).withMonth(6).withDayOfMonth(15),
            monthlyContribution = 2_650.0,
            notes = "Demo: 401(k) + Roth IRA tax-advantaged compounding",
            reminderEnabled = true,
            reminderDaysBefore = 30,
            priority = GoalPriority.MEDIUM
        ),
        FinancialGoal(
            id = "demo-emergency",
            name = "Emergency Reserve (6 Mo)",
            category = GoalCategory.EMERGENCY_FUND,
            targetAmount = 45_000.0,
            currentAmount = 38_000.0,
            targetDate = today.plusMonths(4),
            monthlyContribution = 1_500.0,
            notes = "Demo: FDIC-insured money market cash buffer",
            reminderEnabled = true,
            reminderDaysBefore = 14,
            priority = GoalPriority.HIGH
        ),
        FinancialGoal(
            id = "demo-education",
            name = "529 Education Fund",
            category = GoalCategory.EDUCATION,
            targetAmount = 180_000.0,
            currentAmount = 62_000.0,
            targetDate = today.plusYears(9),
            monthlyContribution = 950.0,
            notes = "Demo: Age-based target enrollment index mix",
            reminderEnabled = false,
            reminderDaysBefore = 30,
            priority = GoalPriority.LOW
        )
    )

    private val goalsFlow = MutableStateFlow(initialDemoGoals())

    fun reset() {
        goalsFlow.value = initialDemoGoals()
    }

    override fun observeGoals(userId: String): Flow<List<FinancialGoal>> = goalsFlow.asStateFlow()

    override suspend fun fetchGoalsOnce(userId: String): Result<List<FinancialGoal>> =
        Result.success(goalsFlow.value)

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
        val id = "demo-${UUID.randomUUID().toString().take(8)}"
        val cleanName = name.trim().ifEmpty { category.label }.take(80)
        val item = FinancialGoal(
            id = id,
            name = cleanName,
            category = category,
            targetAmount = targetAmount.coerceIn(1.0, 1_000_000_000.0),
            currentAmount = currentAmount.coerceIn(0.0, 1_000_000_000.0),
            targetDate = targetDate,
            monthlyContribution = monthlyContribution.coerceIn(0.0, 100_000_000.0),
            notes = notes.trim().take(300),
            reminderEnabled = reminderEnabled,
            reminderDaysBefore = reminderDaysBefore.coerceIn(0, 365),
            priority = priority
        )
        goalsFlow.update { current -> listOf(item) + current }
        return Result.success(id)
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
        val cleanName = name.trim().ifEmpty { category.label }.take(80)
        goalsFlow.update { current ->
            current.map { goal ->
                if (goal.id == goalId) {
                    goal.copy(
                        name = cleanName,
                        category = category,
                        targetAmount = targetAmount.coerceIn(1.0, 1_000_000_000.0),
                        currentAmount = currentAmount.coerceIn(0.0, 1_000_000_000.0),
                        targetDate = targetDate,
                        monthlyContribution = monthlyContribution.coerceIn(0.0, 100_000_000.0),
                        notes = notes.trim().take(300),
                        reminderEnabled = reminderEnabled,
                        reminderDaysBefore = reminderDaysBefore.coerceIn(0, 365),
                        priority = priority
                    )
                } else {
                    goal
                }
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateGoalCurrentAmount(
        userId: String,
        goalId: String,
        newAmount: Double
    ): Result<Unit> {
        val safeAmount = if (newAmount.isFinite()) newAmount.coerceIn(0.0, 1_000_000_000.0) else 0.0
        goalsFlow.update { current ->
            current.map { goal ->
                if (goal.id == goalId) goal.copy(currentAmount = safeAmount) else goal
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        goalsFlow.update { current -> current.filterNot { it.id == goalId } }
        return Result.success(Unit)
    }

    override suspend fun seedStarterGoals(userId: String): Result<Unit> {
        reset()
        return Result.success(Unit)
    }
}
