package com.example.domain.engine

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin port of fiduciary-os/backend/src/routes/calculations.ts and workflow.ts compareIncome.
 * Every calculator returns illustrative educational estimates with explicit assumptions.
 */
object CalculationsEngine {

    const val DISCLAIMER =
        "Illustrative estimate from a simplified formula with assumed rates. It is not a quote, offer, or recommendation, and it is not tax, insurance, or investment advice. Review any decision with a licensed professional."

    data class HorizonComparison(
        val annualDraw: Double,
        val annualGap: Double
    )

    fun compareIncome(assets: Double, spending: Double, years: Int): HorizonComparison {
        require(assets.isFinite() && assets >= 0.0) { "Enter non-negative assets." }
        require(spending.isFinite() && spending >= 0.0) { "Enter non-negative spending." }
        require(years in 1..60) { "Horizon must be between 1 and 60 years." }
        val draw = assets / years
        return HorizonComparison(
            annualDraw = draw,
            annualGap = max(0.0, spending - draw)
        )
    }

    enum class AnnuityProduct(val id: String, val label: String, val baseRate: Double) {
        FIXED("fixed", "Fixed", 0.055),
        INDEXED("indexed", "Indexed", 0.065),
        VARIABLE("variable", "Variable", 0.060),
        IMMEDIATE("immediate", "Immediate", 0.060)
    }

    enum class JointLifeOption(val id: String, val label: String, val factor: Double) {
        NO("no", "Single life", 1.0),
        REDUCED("reduced", "Joint (reduced)", 0.90),
        YES("yes", "Joint (100%)", 0.85)
    }

    enum class ColaRider(val id: String, val label: String, val pctReduction: Double) {
        NONE("0", "None (0%)", 0.0),
        TWO("2", "2% COLA", 2.0),
        THREE("3", "3% COLA", 3.0),
        CPI("cpi", "CPI-linked", 0.0)
    }

    data class AnnuityResult(
        val monthlyIncome: Double,
        val annualIncome: Double,
        val yieldRatePct: Double,
        val tenYearTotal: Double
    )

    fun calculateAnnuity(
        principal: Double,
        deferralYears: Int,
        product: AnnuityProduct,
        jointLife: JointLifeOption,
        colaRider: ColaRider
    ): AnnuityResult {
        val safePrincipal = max(0.0, principal)
        val rate = product.baseRate
        var multiplier = (1.0 + max(0, deferralYears) * 0.015) * jointLife.factor
        var annual = safePrincipal * rate * multiplier
        if (colaRider.pctReduction > 0.0) {
            annual *= (1.0 - colaRider.pctReduction * 0.08)
        }
        val monthly = floor(annual / 12.0)
        return AnnuityResult(
            monthlyIncome = monthly,
            annualIncome = annual,
            yieldRatePct = rate * 100.0,
            tenYearTotal = monthly * 120.0
        )
    }

    enum class LifeTerm(val id: String, val label: String, val factor: Double, val years: Int) {
        Y10("10", "10-yr Term", 0.5, 10),
        Y20("20", "20-yr Term", 1.0, 20),
        Y30("30", "30-yr Term", 1.5, 30),
        PERM("perm", "Permanent", 10.0, 50)
    }

    enum class HealthClass(val id: String, val label: String, val factor: Double) {
        PREFERRED_PLUS("pp", "Preferred Plus", 0.8),
        PREFERRED("p", "Preferred", 1.0),
        STANDARD_PLUS("sp", "Standard Plus", 1.2),
        STANDARD("s", "Standard", 1.5)
    }

    data class LifeProtectionResult(
        val targetNeed: Double,
        val protectionGap: Double,
        val monthlyEstimate: Double,
        val lifetimeCost: Double
    )

    fun calculateLifeProtection(
        currentAge: Int,
        annualIncome: Double,
        existingCoverage: Double,
        term: LifeTerm,
        healthClass: HealthClass,
        female: Boolean,
        tobacco: Boolean
    ): LifeProtectionResult {
        val needed = max(0.0, annualIncome) * 10.0
        val gap = max(0.0, needed - max(0.0, existingCoverage))
        val ageFactor = 1.0 + ((currentAge.coerceIn(25, 70) - 40) * 0.03)
        val genderFactor = if (female) 0.9 else 1.0
        val tobaccoFactor = if (tobacco) 2.5 else 1.0
        val baseRate = 0.2
        val coveredBase = if (gap > 0.0) gap else needed
        val monthly = floor((coveredBase / 1000.0) * baseRate * ageFactor * healthClass.factor * genderFactor * tobaccoFactor * term.factor)
        return LifeProtectionResult(
            targetNeed = needed,
            protectionGap = gap,
            monthlyEstimate = monthly,
            lifetimeCost = floor(monthly * 12.0 * term.years)
        )
    }

    enum class FilingStatus(val id: String, val label: String, val standardDeduction: Double) {
        SINGLE("single", "Single", 14_600.0),
        MARRIED("married", "Married Filing Jointly", 29_200.0),
        HEAD("head", "Head of Household", 21_900.0)
    }

    data class FederalTaxResult(
        val taxableIncome: Double,
        val marginalRatePct: Double,
        val effectiveRatePct: Double,
        val baselineLiability: Double,
        val taxAfterStrategy: Double,
        val totalSavings: Double,
        val niitApplies: Boolean
    )

    private val brackets = mapOf(
        FilingStatus.SINGLE to listOf(
            11_600.0 to 0.10,
            47_150.0 to 0.12,
            100_525.0 to 0.22,
            191_950.0 to 0.24,
            243_725.0 to 0.32,
            609_350.0 to 0.35,
            Double.POSITIVE_INFINITY to 0.37
        ),
        FilingStatus.MARRIED to listOf(
            23_200.0 to 0.10,
            94_300.0 to 0.12,
            201_050.0 to 0.22,
            383_900.0 to 0.24,
            487_450.0 to 0.32,
            731_200.0 to 0.35,
            Double.POSITIVE_INFINITY to 0.37
        ),
        FilingStatus.HEAD to listOf(
            16_550.0 to 0.10,
            63_100.0 to 0.12,
            100_500.0 to 0.22,
            191_950.0 to 0.24,
            243_700.0 to 0.32,
            609_350.0 to 0.35,
            Double.POSITIVE_INFINITY to 0.37
        )
    )

    fun calculateFederalTax(
        filingStatus: FilingStatus,
        annualIncome: Double,
        contribution401k: Double,
        rothConversion: Double,
        capitalLossHarvest: Double,
        hsaContribution: Double,
        qcdAmount: Double
    ): FederalTaxResult {
        val safeIncome = max(0.0, annualIncome)
        val stdDed = filingStatus.standardDeduction
        val statusBrackets = brackets.getValue(filingStatus)

        fun computeTax(income: Double): Pair<Double, Double> {
            var remaining = max(0.0, income - stdDed)
            var tax = 0.0
            var prevLimit = 0.0
            var marginal = 0.0
            for ((limit, rate) in statusBrackets) {
                val band = min(remaining, limit - prevLimit)
                if (band > 0.0) {
                    tax += band * rate
                    marginal = rate
                }
                remaining -= band
                prevLimit = limit
                if (remaining <= 0.0) break
            }
            return tax to marginal
        }

        val (baseTax, marginalRate) = computeTax(safeIncome)
        val adjustedIncome = max(
            0.0,
            safeIncome - max(0.0, contribution401k) - max(0.0, hsaContribution) -
                max(0.0, capitalLossHarvest) - max(0.0, qcdAmount)
        )
        val (afterTax, _) = computeTax(adjustedIncome + max(0.0, rothConversion))
        val savings = max(0.0, baseTax - afterTax)

        return FederalTaxResult(
            taxableIncome = max(0.0, adjustedIncome - stdDed),
            marginalRatePct = marginalRate * 100.0,
            effectiveRatePct = if (safeIncome > 0.0) (baseTax / safeIncome) * 100.0 else 0.0,
            baselineLiability = baseTax,
            taxAfterStrategy = afterTax,
            totalSavings = savings,
            niitApplies = safeIncome > 250_000.0
        )
    }
}
