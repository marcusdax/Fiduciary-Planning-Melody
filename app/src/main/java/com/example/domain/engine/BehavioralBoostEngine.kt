package com.example.domain.engine

import com.example.domain.engine.HouseholdPictureEngine.HouseholdInputs
import com.example.domain.engine.HouseholdPictureEngine.HouseholdPicture
import com.example.domain.model.FinancialGoal
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Behavioral Science "Boosts" & Ethical Retention Engine.
 *
 * Grounded in:
 * - Hallsworth (2023) "A manifesto for applying behavioural science", Nature Human Behaviour
 *   (transparent capability-building "boosts" over opaque manipulation)
 * - Thaler & Benartzi "Save More Tomorrow" (SMarT) pre-commitment auto-escalation
 * - Goal-gradient momentum & mastery progression from behavioral game design
 */
object BehavioralBoostEngine {

    const val ENGINE_VERSION = "behavioral-boosts@1.0.0"

    data class SmartEscalationResult(
        val raiseCommitmentPct: Double,
        val annualRaiseAssumptionPct: Double,
        val yearsToRetire: Int,
        val baselineProjectedAtRetire: Double,
        val boostedProjectedAtRetire: Double,
        val incrementalWealthDelta: Double,
        val extraMonthlyIncomeAt4Pct: Double,
        val baselineReadinessScore: Int,
        val boostedReadinessScore: Int,
        val behavioralInsight: String
    )

    data class MasteryMilestone(
        val id: String,
        val title: String,
        val detail: String,
        val completed: Boolean
    )

    data class MasterySnapshot(
        val completedCount: Int,
        val totalCount: Int,
        val masteryPct: Int,
        val tierLabel: String,
        val milestones: List<MasteryMilestone>,
        val nextSmallestBoost: String
    )

    /**
     * Simulates Thaler & Benartzi's Save More Tomorrow (SMarT) pre-commitment:
     * committing [raiseCommitmentPct] of future annual pay raises to savings each year,
     * capped at a 35% total savings rate so projections remain realistic.
     */
    fun simulateSmartEscalation(
        inputs: HouseholdInputs,
        raiseCommitmentPct: Double = 2.0,
        annualRaiseAssumptionPct: Double = 3.0
    ): SmartEscalationResult {
        val clamped = HouseholdPictureEngine.clampInputs(inputs)
        val basePicture = HouseholdPictureEngine.buildPicture(clamped)
        val years = max(0, clamped.retireAge - clamped.age)
        val r = HouseholdPictureEngine.REAL_RETURN_PCT / 100.0
        val commit = raiseCommitmentPct.coerceIn(0.0, 5.0)
        val raiseRate = annualRaiseAssumptionPct.coerceIn(0.0, 8.0) / 100.0

        var boostedBalance = clamped.investableAssets
        var salary = clamped.annualIncome
        val baseSavingsRate = max(0.0, (clamped.annualIncome - clamped.annualSpending) / clamped.annualIncome)
        var effectiveSavingsRate = baseSavingsRate

        for (yr in 1..years) {
            if (yr > 1) {
                salary *= (1.0 + raiseRate)
                effectiveSavingsRate = (effectiveSavingsRate + commit / 100.0).coerceAtMost(0.35)
            }
            val annualContribution = salary * effectiveSavingsRate
            boostedBalance = boostedBalance * (1.0 + r) + annualContribution
        }

        val baselineProjected = basePicture.projectedAtRetire
        val boostedProjected = if (commit == 0.0 || years == 0) baselineProjected else max(baselineProjected, boostedBalance)
        val delta = max(0.0, boostedProjected - baselineProjected)
        val extraMonthly = (delta * (HouseholdPictureEngine.WITHDRAWAL_RATE_PCT / 100.0)) / 12.0

        val boostedReadinessPct = if (basePicture.capitalNeeded > 0.0) {
            (boostedProjected / basePicture.capitalNeeded) * 100.0
        } else {
            0.0
        }
        val readinessLiftPts = (((boostedReadinessPct - basePicture.readinessPct) / 1.2) * 0.40)
            .coerceIn(0.0, 100.0 - basePicture.riskScore)
            .roundToInt()
        val boostedScore = (basePicture.riskScore + readinessLiftPts).coerceIn(0, 100)

        val insight = when {
            years == 0 -> "Already at target retirement age — focus shifts from raise escalation to tax-corridor drawdown."
            commit <= 0.0 -> "Move the pre-commitment slider above 0% to see how assigning future raises bypasses present bias."
            else -> "Pre-committing +${"%.1f".format(commit)}% of future raises adds ${Formatters.money(delta)} illustrative projected capital without cutting today's take-home pay."
        }

        return SmartEscalationResult(
            raiseCommitmentPct = commit,
            annualRaiseAssumptionPct = annualRaiseAssumptionPct,
            yearsToRetire = years,
            baselineProjectedAtRetire = baselineProjected,
            boostedProjectedAtRetire = boostedProjected,
            incrementalWealthDelta = delta,
            extraMonthlyIncomeAt4Pct = extraMonthly,
            baselineReadinessScore = basePicture.riskScore,
            boostedReadinessScore = boostedScore,
            behavioralInsight = insight
        )
    }

    fun evaluateMastery(
        picture: HouseholdPicture,
        goals: List<FinancialGoal>,
        hasOptimizedRenovation: Boolean,
        hasVerifiedAttestation: Boolean,
        hasSimulatedSmart: Boolean,
        hasReviewedConsent: Boolean
    ): MasterySnapshot {
        val milestones = listOf(
            MasteryMilestone(
                id = "readiness_baseline",
                title = "Household Baseline Modeled",
                detail = "Readiness score ${picture.riskScore}/100 with FNV-1a receipt.",
                completed = picture.netWorth != 0.0 || picture.annualSavings > 0.0
            ),
            MasteryMilestone(
                id = "goals_active",
                title = "Active Goal Pace Tracked",
                detail = "${goals.size} goal(s) with monthly contribution pace modeled.",
                completed = goals.isNotEmpty()
            ),
            MasteryMilestone(
                id = "smart_boost",
                title = "SMarT Raise Pre-Commitment Tested",
                detail = "Modeled future raise auto-escalation to counter present bias.",
                completed = hasSimulatedSmart
            ),
            MasteryMilestone(
                id = "odasi_renovation",
                title = "ODASI Renovation ROI Ranked",
                detail = "Evaluated payback-ordered property upgrades & incentives.",
                completed = hasOptimizedRenovation
            ),
            MasteryMilestone(
                id = "merkle_verified",
                title = "Merkle Attestation Verified Offline",
                detail = "Confirmed tamper-evident SHA-256 receipt in Advisor Center.",
                completed = hasVerifiedAttestation
            ),
            MasteryMilestone(
                id = "consent_reviewed",
                title = "Unbundled Handoff Consent Reviewed",
                detail = "Verified 3-part privacy & education-only scope controls.",
                completed = hasReviewedConsent
            )
        )

        val done = milestones.count { it.completed }
        val total = milestones.size
        val pct = ((done.toDouble() / total) * 100.0).roundToInt()
        val tier = when {
            done == total -> "Sovereign Planner"
            done >= 4 -> "Disciplined Strategist"
            done >= 2 -> "Active Builder"
            else -> "Foundation Explorer"
        }

        val nextBoost = when {
            !hasSimulatedSmart -> "Try the SMarT +2% raise pre-commitment slider in Household to test zero-pain compounding."
            !hasOptimizedRenovation -> "Run the ODASI Renovation ROI optimizer in Insights to rank fastest-payback upgrades."
            !hasVerifiedAttestation -> "Open Advisor Command Center and verify your offline Merkle attestation receipt."
            goals.any { it.monthlyContribution < it.requiredMonthlyPace() } -> {
                val lagging = goals.first { it.monthlyContribution < it.requiredMonthlyPace() }
                val gap = (lagging.requiredMonthlyPace() - lagging.monthlyContribution).coerceAtLeast(0.0)
                "Goal-gradient boost: adding ${Formatters.money(gap)}/mo to '${lagging.name}' closes its timeline pace gap."
            }
            else -> "All core planning capability milestones are active — stress-test a Tail Shock regime in Advisor."
        }

        return MasterySnapshot(
            completedCount = done,
            totalCount = total,
            masteryPct = pct,
            tierLabel = tier,
            milestones = milestones,
            nextSmallestBoost = nextBoost
        )
    }
}
