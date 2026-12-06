package com.example.domain.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin port of fiduciary-os/frontend/src/household/picture.ts and handoffConsent.ts.
 * Every figure is an illustrative planning estimate from entered inputs; never advice or a quote.
 */
object HouseholdPictureEngine {

    const val ENGINE_VERSION = "household-picture@1.0.0"
    const val REAL_RETURN_PCT = 4.5
    const val WITHDRAWAL_RATE_PCT = 4.0
    const val INCOME_MULTIPLE_FOR_COVER = 10
    const val CONSENT_TEXT_VERSION = "2026-11"

    const val CONTRIBUTIONS_NOTE =
        "Annual savings (income minus spending) are assumed to be reinvested each year at the same real return."
    const val REAL_RETURN_NOTE =
        "All figures are in today's money: the return is stated net of inflation, so no separate inflation line is applied."
    const val WITHDRAWAL_NOTE =
        "Capital needed = annual spending / 4%. That is a planning convention, not a guarantee of a sustainable withdrawal."
    const val COVER_NOTE =
        "Protection target = ten times income. It is a common rule of thumb, not an underwriting calculation."
    const val TAX_NOTE =
        "The tax window names the phase you are in. It does not compute a bracket, a conversion amount, or a tax bill."
    const val DISCLOSURE =
        "Illustrative planning estimate from the numbers you entered. Not investment, tax or legal advice. A licensed professional must verify every input before any decision."

    data class HouseholdInputs(
        val household: String = "Your household",
        val age: Int = 52,
        val retireAge: Int = 65,
        val investableAssets: Double = 620_000.0,
        val annualIncome: Double = 148_000.0,
        val annualSpending: Double = 96_000.0,
        val guaranteedIncome: Double = 32_000.0,
        val lifeCover: Double = 650_000.0,
        val debts: Double = 185_000.0,
        val riskTolerance: Int = 6
    )

    val DEFAULT_INPUTS = HouseholdInputs()

    enum class MovementId { FLOOR, CAPITAL, COVER }

    data class Movement(
        val id: MovementId,
        val label: String,
        val pct: Double,
        val headline: String,
        val detail: String
    )

    data class TaxWindow(
        val label: String,
        val note: String
    )

    data class ScorePart(
        val key: String,
        val value: Double,
        val weight: Double
    )

    data class HouseholdPicture(
        val netWorth: Double,
        val annualSavings: Double,
        val savingsRatePct: Double,
        val yearsToRetire: Int,
        val projectedAtRetire: Double,
        val capitalNeeded: Double,
        val readinessPct: Double,
        val floorCoversPct: Double,
        val coverPct: Double,
        val monthlySpending: Double,
        val monthlyFloor: Double,
        val monthlyGap: Double,
        val riskScore: Int,
        val riskLabel: String,
        val taxWindow: TaxWindow,
        val movements: List<Movement>,
        val parts: List<ScorePart>
    )

    enum class ConsentRetention(val id: String, val label: String) {
        DAYS_30("30d", "30 days"),
        DAYS_90("90d", "90 days"),
        YEAR_1("1y", "1 year")
    }

    data class HandoffConsent(
        val sharePicture: Boolean = false,
        val shareContact: Boolean = false,
        val acknowledgeScope: Boolean = false,
        val retention: ConsentRetention = ConsentRetention.DAYS_90
    )

    fun clampInputs(input: HouseholdInputs): HouseholdInputs = HouseholdInputs(
        household = input.household.ifBlank { "Your household" }.take(60),
        age = input.age.coerceIn(18, 95),
        retireAge = input.retireAge.coerceIn(40, 95),
        investableAssets = max(0.0, if (input.investableAssets.isFinite()) input.investableAssets else 620_000.0),
        annualIncome = max(1.0, if (input.annualIncome.isFinite()) input.annualIncome else 148_000.0),
        annualSpending = max(1.0, if (input.annualSpending.isFinite()) input.annualSpending else 96_000.0),
        guaranteedIncome = max(0.0, if (input.guaranteedIncome.isFinite()) input.guaranteedIncome else 32_000.0),
        lifeCover = max(0.0, if (input.lifeCover.isFinite()) input.lifeCover else 650_000.0),
        debts = max(0.0, if (input.debts.isFinite()) input.debts else 185_000.0),
        riskTolerance = input.riskTolerance.coerceIn(1, 10)
    )

    fun buildPicture(raw: HouseholdInputs): HouseholdPicture {
        val i = clampInputs(raw)
        val r = REAL_RETURN_PCT / 100.0
        val yearsToRetire = max(0, i.retireAge - i.age)

        val annualSavings = i.annualIncome - i.annualSpending
        val savingsRatePct = (annualSavings / i.annualIncome) * 100.0
        val netWorth = i.investableAssets - i.debts

        val growth = (1.0 + r).pow(yearsToRetire)
        val annuity = if (r == 0.0) yearsToRetire.toDouble() else (growth - 1.0) / r
        val projectedAtRetire = i.investableAssets * growth + max(0.0, annualSavings) * annuity

        val capitalNeeded = i.annualSpending / (WITHDRAWAL_RATE_PCT / 100.0)
        val readinessPct = (projectedAtRetire / capitalNeeded) * 100.0
        val floorCoversPct = (i.guaranteedIncome / i.annualSpending) * 100.0
        val coverPct = (i.lifeCover / (i.annualIncome * INCOME_MULTIPLE_FOR_COVER)) * 100.0

        val monthlySpending = i.annualSpending / 12.0
        val monthlyFloor = i.guaranteedIncome / 12.0
        val monthlyGap = max(0.0, monthlySpending - monthlyFloor)

        val parts = listOf(
            ScorePart("Readiness", (readinessPct / 1.2).coerceIn(0.0, 100.0), 0.40),
            ScorePart("Income floor", (floorCoversPct / 1.2).coerceIn(0.0, 100.0), 0.25),
            ScorePart("Cover", (coverPct / 1.2).coerceIn(0.0, 100.0), 0.15),
            ScorePart("Debt", (100.0 - (i.debts / max(1.0, i.investableAssets)) * 100.0).coerceIn(0.0, 100.0), 0.10),
            ScorePart("Posture", (i.riskTolerance / 10.0) * 100.0, 0.10)
        )
        val riskScore = parts.sumOf { it.value * it.weight }.roundToInt()
        val riskLabel = when {
            riskScore >= 80 -> "Well prepared"
            riskScore >= 65 -> "On the way"
            riskScore >= 50 -> "Needs attention"
            else -> "At risk"
        }

        val taxWindow = when {
            i.age < i.retireAge - 10 -> TaxWindow(
                "Accumulation",
                "You are still adding to the plan. The tax question is how much goes in, and into which account."
            )
            i.age < 60 -> TaxWindow(
                "Pre-retirement corridor",
                "Between 59 1/2 and your first required distribution there is usually a window to move money between brackets deliberately."
            )
            i.age <= 73 -> TaxWindow(
                "Conversion window",
                "This is the phase where a Roth conversion comparison is usually worth running, before required distributions begin."
            )
            else -> TaxWindow(
                "Distribution years",
                "Required distributions now set the floor of your taxable income. Qualified charitable distributions are the usual release valve."
            )
        }

        val movements = listOf(
            Movement(
                id = MovementId.FLOOR,
                label = "A guaranteed income floor",
                pct = min(100.0, floorCoversPct),
                headline = "${floorCoversPct.roundToInt()}% of spending covered by guaranteed income",
                detail = if (floorCoversPct >= 100.0) {
                    "Your guaranteed income already covers your planned spending. The portfolio is for extras, not essentials."
                } else {
                    "${Formatters.money(monthlyGap)} a month still has to come from the portfolio. That is the number market falls threaten."
                }
            ),
            Movement(
                id = MovementId.CAPITAL,
                label = "Enough capital to retire on",
                pct = min(100.0, readinessPct),
                headline = "${readinessPct.roundToInt()}% of the capital your spending implies",
                detail = if (readinessPct >= 100.0) {
                    "At the stated return, the plan covers the target spending. A lower return would change that sentence."
                } else {
                    "${Formatters.money(max(0.0, capitalNeeded - projectedAtRetire))} short at ${i.retireAge}. Contributions and time are the two levers that move this."
                }
            ),
            Movement(
                id = MovementId.COVER,
                label = "Protection if the income stops",
                pct = min(100.0, coverPct),
                headline = "${coverPct.roundToInt()}% of a ten-times-income target",
                detail = if (coverPct >= 100.0) {
                    "Cover meets the rule-of-thumb target. Whether the policy is priced well is a separate question."
                } else {
                    "${Formatters.money(max(0.0, i.annualIncome * INCOME_MULTIPLE_FOR_COVER - i.lifeCover))} of cover would close the rule-of-thumb gap. Underwriting decides the real answer."
                }
            )
        )

        return HouseholdPicture(
            netWorth = netWorth,
            annualSavings = annualSavings,
            savingsRatePct = savingsRatePct,
            yearsToRetire = yearsToRetire,
            projectedAtRetire = projectedAtRetire,
            capitalNeeded = capitalNeeded,
            readinessPct = readinessPct,
            floorCoversPct = floorCoversPct,
            coverPct = coverPct,
            monthlySpending = monthlySpending,
            monthlyFloor = monthlyFloor,
            monthlyGap = monthlyGap,
            riskScore = riskScore,
            riskLabel = riskLabel,
            taxWindow = taxWindow,
            movements = movements,
            parts = parts
        )
    }

    /** Stable FNV-1a receipt matching picture.ts */
    fun pictureReceipt(picture: HouseholdPicture): String {
        val payload = "${picture.netWorth.toLong()}|${picture.readinessPct.roundToInt()}|${picture.riskScore}|${picture.projectedAtRetire.roundToInt()}"
        var h = 2166136261u
        for (ch in payload) {
            h = h xor ch.code.toUInt()
            h = h * 16777619u
        }
        return h.toString(16).uppercase().padStart(8, '0')
    }

    fun isConsentValid(consent: HandoffConsent): Boolean =
        consent.sharePicture && consent.shareContact && consent.acknowledgeScope
}
