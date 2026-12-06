package com.example.ui.state

import com.example.ai.GoalsAiRepository
import com.example.data.demo.DemoGoalsDataSource
import com.example.data.firestore.GoalsDataSource
import com.example.domain.engine.Formatters
import com.example.domain.engine.PreferredCurrency
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalCategory
import com.example.domain.model.GoalPriority
import com.example.domain.model.buildSixMonthSavingsTrend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class FinancialGoalsTest {

    private class FakeGoalsDataSource : GoalsDataSource {
        private val store = MutableStateFlow<List<FinancialGoal>>(emptyList())

        override fun observeGoals(userId: String): Flow<List<FinancialGoal>> = store.asStateFlow()

        override suspend fun fetchGoalsOnce(userId: String): Result<List<FinancialGoal>> =
            Result.success(store.value)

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
            val id = "goal-${UUID.randomUUID().toString().take(8)}"
            val item = FinancialGoal(
                id = id,
                name = name,
                category = category,
                targetAmount = targetAmount,
                currentAmount = currentAmount,
                targetDate = targetDate,
                monthlyContribution = monthlyContribution,
                notes = notes,
                reminderEnabled = reminderEnabled,
                reminderDaysBefore = reminderDaysBefore,
                priority = priority
            )
            store.update { listOf(item) + it }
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
            store.update { list ->
                list.map { g ->
                    if (g.id == goalId) {
                        g.copy(
                            name = name,
                            category = category,
                            targetAmount = targetAmount,
                            currentAmount = currentAmount,
                            targetDate = targetDate,
                            monthlyContribution = monthlyContribution,
                            notes = notes,
                            reminderEnabled = reminderEnabled,
                            reminderDaysBefore = reminderDaysBefore,
                            priority = priority
                        )
                    } else {
                        g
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
            store.update { list ->
                list.map { g ->
                    if (g.id == goalId) g.copy(currentAmount = newAmount) else g
                }
            }
            return Result.success(Unit)
        }

        override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
            store.update { list -> list.filterNot { it.id == goalId } }
            return Result.success(Unit)
        }

        override suspend fun seedStarterGoals(userId: String): Result<Unit> {
            addGoal(
                userId = userId,
                name = "Retirement",
                category = GoalCategory.RETIREMENT,
                targetAmount = 1_500_000.0,
                currentAmount = 415_000.0,
                targetDate = LocalDate.now().plusYears(18),
                monthlyContribution = 2_400.0,
                notes = "",
                reminderEnabled = true,
                reminderDaysBefore = 30
            )
            return Result.success(Unit)
        }
    }

    @Test
    fun financialGoal_progressAndMonthlyPaceComputeCorrectly() {
        val today = LocalDate.of(2026, 12, 1)
        val goal = FinancialGoal(
            id = "g1",
            name = "House Down Payment",
            category = GoalCategory.HOUSE_DOWN_PAYMENT,
            targetAmount = 100_000.0,
            currentAmount = 40_000.0,
            targetDate = LocalDate.of(2028, 12, 1),
            monthlyContribution = 2_500.0
        )

        assertEquals(0.4f, goal.progressFraction, 0.001f)
        assertEquals(40.0, goal.progressPercent, 0.01)
        assertEquals(60_000.0, goal.remainingAmount, 0.01)
        assertEquals(24L, goal.monthsRemaining(today))
        assertEquals(2_500.0, goal.requiredMonthlyPace(today), 0.01)
        assertTrue(goal.isOnPace(today))
        assertFalse(goal.isGoalFunded())
    }

    @Test
    fun financialGoal_deadlineApproachingRespectsLeadWindowAndFundedStatus() {
        val today = LocalDate.of(2026, 12, 1)
        val approachingGoal = FinancialGoal(
            id = "g-soon",
            name = "Tax Reserve",
            category = GoalCategory.CUSTOM,
            targetAmount = 20_000.0,
            currentAmount = 12_000.0,
            targetDate = today.plusDays(15),
            reminderEnabled = true,
            reminderDaysBefore = 30
        )
        assertEquals(15L, approachingGoal.daysRemaining(today))
        assertTrue(approachingGoal.isDeadlineApproaching(today))

        assertFalse(approachingGoal.copy(reminderEnabled = false).isDeadlineApproaching(today))
        assertFalse(approachingGoal.copy(currentAmount = 20_000.0).isDeadlineApproaching(today))
        assertFalse(approachingGoal.copy(targetDate = today.plusDays(45)).isDeadlineApproaching(today))
    }

    @Test
    fun fakeGoalsDataSource_crudAndProgressUpdateWorkAcrossObservations() = runBlocking {
        val dataSource = FakeGoalsDataSource()
        val uid = "user-123"

        val id = dataSource.addGoal(
            userId = uid,
            name = "Emergency Reserve",
            category = GoalCategory.EMERGENCY_FUND,
            targetAmount = 30_000.0,
            currentAmount = 10_000.0,
            targetDate = LocalDate.now().plusYears(1),
            monthlyContribution = 1_500.0,
            notes = "High-yield savings",
            reminderEnabled = true,
            reminderDaysBefore = 30
        ).getOrThrow()

        val afterAdd = dataSource.observeGoals(uid).first()
        assertEquals(1, afterAdd.size)
        assertEquals("Emergency Reserve", afterAdd.first().name)

        dataSource.updateGoalCurrentAmount(uid, id, 18_500.0).getOrThrow()
        val afterUpdate = dataSource.observeGoals(uid).first()
        assertEquals(18_500.0, afterUpdate.first().currentAmount, 0.01)

        dataSource.deleteGoal(uid, id).getOrThrow()
        val afterDelete = dataSource.observeGoals(uid).first()
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun demoGoalsDataSource_providesStarterGoalsSupportsCrudAndResets() = runBlocking {
        DemoGoalsDataSource.reset()
        val initial = DemoGoalsDataSource.fetchGoalsOnce(DemoGoalsDataSource.DEMO_USER_ID).getOrThrow()
        assertTrue(initial.size >= 3)
        assertTrue(initial.any { it.isDeadlineApproaching() })

        val addedId = DemoGoalsDataSource.addGoal(
            userId = DemoGoalsDataSource.DEMO_USER_ID,
            name = "Demo Sabbatical",
            category = GoalCategory.CUSTOM,
            targetAmount = 25_000.0,
            currentAmount = 5_000.0,
            targetDate = LocalDate.now().plusDays(10),
            monthlyContribution = 1_000.0,
            notes = "Demo test goal",
            reminderEnabled = true,
            reminderDaysBefore = 14
        ).getOrThrow()

        val afterAdd = DemoGoalsDataSource.observeGoals(DemoGoalsDataSource.DEMO_USER_ID).first()
        assertEquals(initial.size + 1, afterAdd.size)
        assertTrue(afterAdd.any { it.id == addedId && it.name == "Demo Sabbatical" })

        DemoGoalsDataSource.reset()
        val afterReset = DemoGoalsDataSource.observeGoals(DemoGoalsDataSource.DEMO_USER_ID).first()
        assertEquals(initial.size, afterReset.size)
        assertFalse(afterReset.any { it.id == addedId })
    }

    @Test
    fun formatGeminiUserError_formatsPrepaymentCreditsMessageCleanly() {
        val formatted = GoalsAiRepository.formatGeminiUserError(
            error = IllegalStateException(
                "Your prepayment credits are depleted. Please go to AI Studio at https://ai.studio/projects."
            ),
            fallbackMessage = "Fallback"
        )
        assertTrue(formatted.contains("prepayment credits are depleted", ignoreCase = true))
        assertTrue(formatted.contains("https://ai.studio/projects"))
    }

    @Test
    fun formatters_applyPreferredCurrencySymbolsAndCompactFormatting() {
        assertEquals("$12,500", Formatters.money(12_500.0, currency = PreferredCurrency.USD))
        assertEquals("€12,500", Formatters.money(12_500.0, currency = PreferredCurrency.EUR))
        assertEquals("£12,500", Formatters.money(12_500.0, currency = PreferredCurrency.GBP))
        assertEquals("+€250", Formatters.money(250.0, showPositiveSign = true, currency = PreferredCurrency.EUR))
        assertEquals("£1.5M", Formatters.compactMoney(1_500_000.0, currency = PreferredCurrency.GBP))
    }

    @Test
    fun goalPriority_persistsThroughFakeAndDemoDataSources() = runBlocking {
        val dataSource = FakeGoalsDataSource()
        val id = dataSource.addGoal(
            userId = "u1",
            name = "Urgent Tax Fund",
            category = GoalCategory.CUSTOM,
            targetAmount = 15_000.0,
            currentAmount = 4_000.0,
            targetDate = LocalDate.now().plusMonths(3),
            monthlyContribution = 2_000.0,
            notes = "",
            reminderEnabled = true,
            reminderDaysBefore = 30,
            priority = GoalPriority.HIGH
        ).getOrThrow()

        val created = dataSource.observeGoals("u1").first().first { it.id == id }
        assertEquals(GoalPriority.HIGH, created.priority)

        dataSource.updateGoal(
            userId = "u1",
            goalId = id,
            name = "Urgent Tax Fund",
            category = GoalCategory.CUSTOM,
            targetAmount = 15_000.0,
            currentAmount = 8_000.0,
            targetDate = LocalDate.now().plusMonths(3),
            monthlyContribution = 2_000.0,
            notes = "",
            reminderEnabled = true,
            reminderDaysBefore = 30,
            priority = GoalPriority.LOW
        ).getOrThrow()

        val updated = dataSource.observeGoals("u1").first().first { it.id == id }
        assertEquals(GoalPriority.LOW, updated.priority)
    }

    @Test
    fun buildSixMonthSavingsTrend_returnsSixPointsEndingAtTotalCurrent() {
        val today = LocalDate.of(2026, 12, 6)
        val goals = listOf(
            FinancialGoal(
                id = "g1",
                name = "House Down Payment",
                category = GoalCategory.HOUSE_DOWN_PAYMENT,
                targetAmount = 120_000.0,
                currentAmount = 60_000.0,
                targetDate = today.plusMonths(24),
                monthlyContribution = 2_000.0,
                priority = GoalPriority.HIGH
            ),
            FinancialGoal(
                id = "g2",
                name = "Emergency Fund",
                category = GoalCategory.EMERGENCY_FUND,
                targetAmount = 30_000.0,
                currentAmount = 20_000.0,
                targetDate = today.plusMonths(10),
                monthlyContribution = 1_000.0,
                priority = GoalPriority.MEDIUM
            )
        )

        val trend = buildSixMonthSavingsTrend(goals, asOfDate = today)
        assertEquals(6, trend.size)
        assertEquals("Jul", trend.first().monthLabel)
        assertEquals("Dec", trend.last().monthLabel)
        assertEquals(80_000.0, trend.last().actualSavings, 0.01)
        assertTrue(trend.all { it.actualSavings >= 0.0 && it.targetTrajectory >= 0.0 })
    }
}
