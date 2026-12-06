package com.example.domain.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max

enum class GoalCategory(val label: String) {
    RETIREMENT("Retirement"),
    HOUSE_DOWN_PAYMENT("House Down Payment"),
    EMERGENCY_FUND("Emergency Fund"),
    EDUCATION("Education"),
    TAXABLE_INVESTING("Taxable Investing"),
    CUSTOM("Custom Goal")
}

enum class GoalPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

data class FinancialGoal(
    val id: String,
    val name: String,
    val category: GoalCategory,
    val targetAmount: Double,
    val currentAmount: Double,
    val targetDate: LocalDate,
    val monthlyContribution: Double = 0.0,
    val notes: String = "",
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Int = 30,
    val priority: GoalPriority = GoalPriority.MEDIUM
) {
    val progressFraction: Float
        get() = if (targetAmount <= 0.0) 0f else (currentAmount / targetAmount).coerceIn(0.0, 1.0).toFloat()

    val progressPercent: Double
        get() = if (targetAmount <= 0.0) 0.0 else (currentAmount / targetAmount * 100.0).coerceIn(0.0, 100.0)

    val remainingAmount: Double
        get() = max(0.0, targetAmount - currentAmount)

    fun monthsRemaining(fromDate: LocalDate = LocalDate.now()): Long {
        val diff = ChronoUnit.MONTHS.between(fromDate, targetDate)
        return max(0L, diff)
    }

    fun daysRemaining(fromDate: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(fromDate, targetDate)

    fun isDeadlineApproaching(fromDate: LocalDate = LocalDate.now()): Boolean {
        if (!reminderEnabled || isGoalFunded()) return false
        val days = daysRemaining(fromDate)
        return days in 0L..reminderDaysBefore.toLong()
    }

    fun requiredMonthlyPace(fromDate: LocalDate = LocalDate.now()): Double {
        if (remainingAmount <= 0.0) return 0.0
        val months = max(1L, monthsRemaining(fromDate))
        return remainingAmount / months.toDouble()
    }

    fun formattedTargetDate(): String =
        targetDate.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US))

    fun isGoalFunded(): Boolean = targetAmount > 0.0 && currentAmount >= targetAmount

    fun isOnPace(fromDate: LocalDate = LocalDate.now()): Boolean {
        if (isGoalFunded()) return true
        val pace = requiredMonthlyPace(fromDate)
        return monthlyContribution > 0.0 && monthlyContribution >= pace * 0.9
    }
}

data class MonthlySavingsPoint(
    val monthLabel: String,
    val actualSavings: Double,
    val targetTrajectory: Double
)

fun buildSixMonthSavingsTrend(
    goals: List<FinancialGoal>,
    asOfDate: LocalDate = LocalDate.now()
): List<MonthlySavingsPoint> {
    if (goals.isEmpty()) return emptyList()

    val monthFormatter = DateTimeFormatter.ofPattern("MMM", Locale.US)
    val totalRequiredMonthly = goals.sumOf { it.requiredMonthlyPace(asOfDate) }
    val actualSeries = (0..5).map { step ->
        val monthsAgo = 5 - step
        goals.sumOf { goal ->
            max(0.0, goal.currentAmount - goal.monthlyContribution * monthsAgo.toDouble())
        }
    }
    val startBaseline = actualSeries.first()

    return (0..5).map { step ->
        val monthsAgo = (5 - step).toLong()
        val label = asOfDate.minusMonths(monthsAgo).format(monthFormatter)
        val targetAtStep = startBaseline + totalRequiredMonthly * step.toDouble()
        MonthlySavingsPoint(
            monthLabel = label,
            actualSavings = actualSeries[step],
            targetTrajectory = targetAtStep
        )
    }
}

enum class TipPriority(val label: String) {
    HIGH("High Priority"),
    MEDIUM("Focus Area"),
    ON_TRACK("On Track")
}

data class GoalInvestmentTip(
    val goalName: String,
    val priority: TipPriority,
    val headline: String,
    val recommendation: String,
    val suggestedVehicle: String
)

data class PersonalizedGoalsPlan(
    val portfolioSummary: String,
    val allocationNote: String,
    val tips: List<GoalInvestmentTip>,
    val modelUsed: String
)
