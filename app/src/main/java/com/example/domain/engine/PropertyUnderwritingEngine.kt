package com.example.domain.engine

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin port of apps/atlas-insights/public/js/underwriting.js and data.js.
 * Deterministic property underwriting, 8-run DOE stress test, 5x5 DSCR sensitivity grid,
 * renovation value-engineering levers, and 6-factor weighted planning score.
 */
object PropertyUnderwritingEngine {

    const val ENGINE_VERSION = "auctum-insights-underwriting@1.0.0"
    const val APPRECIATION_PCT = 4.0
    const val RENT_GROWTH_PCT = 3.0
    const val AMORTIZATION_MONTHS = 360
    const val CLOSING_COST_PCT = 3.0
    const val REHAB_RECOVERY = 0.60

    const val DISCLOSURE =
        "Illustrative underwriting on example data. Not an appraisal, not a rent survey, not investment, tax or legal advice. Every figure is a planning estimate that a licensed professional must verify before a purchase or a client presentation."

    enum class StrategyId(
        val id: String,
        val label: String,
        val blurb: String,
        val rentFactor: Double,
        val opexDelta: Double,
        val arvFactor: Double
    ) {
        HOLD("hold", "Hold", "Buy, stabilise, keep. Rent at market, no forced appreciation.", 1.0, 0.0, 1.0),
        BRRRR("brrrr", "Value-add", "Rehab, rent up, refinance. Carrying costs rise while the work runs.", 1.04, 4.0, 1.12),
        STR("str", "Short-term", "Higher gross, higher operating load for turnover and hosting.", 1.32, 14.0, 1.05)
    }

    data class PropertyDeal(
        val id: String,
        val shortName: String,
        val address: String,
        val marketId: String,
        val price: Double,
        val rent: Double,
        val downPct: Double,
        val rate: Double,
        val opexPct: Double,
        val rehab: Double,
        val strategy: StrategyId,
        val locationScore: Int,
        val note: String
    )

    data class MarketIncentive(
        val name: String,
        val kind: String,
        val note: String
    )

    data class MarketProfile(
        val id: String,
        val fips: String,
        val name: String,
        val medianIncome: Double,
        val populationGrowthPct: Double,
        val rentToIncomePct: Double,
        val vacancyPct: Double,
        val incentives: List<MarketIncentive>,
        val source: String
    )

    data class RenovationLever(
        val id: String,
        val label: String,
        val cost: Double,
        val rentLiftPct: Double,
        val valueLiftPct: Double,
        val opexDelta: Double = 0.0,
        val teach: String
    )

    data class GlossaryEntry(
        val term: String,
        val plain: String,
        val formula: String,
        val caution: String
    )

    val PROPERTIES = listOf(
        PropertyDeal(
            id = "dallas-elmwood",
            shortName = "Elmwood duplex",
            address = "2318 Elmwood Blvd, Dallas, TX 75216",
            marketId = "dallas",
            price = 285_000.0,
            rent = 2_950.0,
            downPct = 20.0,
            rate = 6.375,
            opexPct = 33.0,
            rehab = 28_000.0,
            strategy = StrategyId.HOLD,
            locationScore = 64,
            note = "1962 brick duplex. Original kitchens, roof replaced 2019, one HVAC at end of life."
        ),
        PropertyDeal(
            id = "austin-cedar",
            shortName = "Cedar Park SFR",
            address = "8704 Cedar Bend, Austin, TX 78745",
            marketId = "austin",
            price = 412_000.0,
            rent = 3_150.0,
            downPct = 25.0,
            rate = 6.50,
            opexPct = 31.0,
            rehab = 18_000.0,
            strategy = StrategyId.HOLD,
            locationScore = 78,
            note = "Single family, 3/2, walkable to transit. Low rehab; the story is location, not work."
        ),
        PropertyDeal(
            id = "phoenix-sunridge",
            shortName = "Sunridge 4-plex",
            address = "1502 E Sunridge Dr, Phoenix, AZ 85032",
            marketId = "phoenix",
            price = 640_000.0,
            rent = 6_400.0,
            downPct = 30.0,
            rate = 6.75,
            opexPct = 36.0,
            rehab = 65_000.0,
            strategy = StrategyId.BRRRR,
            locationScore = 71,
            note = "Four units, three below market. Refinance story depends on the rent lift holding."
        ),
        PropertyDeal(
            id = "stpete-harbor",
            shortName = "Harborview cottage",
            address = "1140 Harbor View Ln, St. Petersburg, FL 33705",
            marketId = "tampa",
            price = 389_000.0,
            rent = 3_900.0,
            downPct = 25.0,
            rate = 6.875,
            opexPct = 44.0,
            rehab = 40_000.0,
            strategy = StrategyId.STR,
            locationScore = 69,
            note = "Two blocks from the water. Short-term gross looks strong; the operating load is real."
        )
    )

    val MARKETS = mapOf(
        "dallas" to MarketProfile(
            id = "dallas",
            fips = "48113",
            name = "Dallas–Fort Worth, TX",
            medianIncome = 82_400.0,
            populationGrowthPct = 1.6,
            rentToIncomePct = 31.0,
            vacancyPct = 6.2,
            incentives = listOf(
                MarketIncentive("Opportunity Zone tracts", "Federal", "Capital-gains deferral where the tract qualifies — designation alone does not."),
                MarketIncentive("Chapter 380 abatement", "Municipal", "Case-by-case; requires a development agreement and council approval."),
                MarketIncentive("TIRZ / Chapter 311", "Municipal", "Incremental tax reinvestment inside a defined zone.")
            ),
            source = "Example dataset shaped on ACS-style fields; verify against the current ACS release."
        ),
        "austin" to MarketProfile(
            id = "austin",
            fips = "48453",
            name = "Austin–Round Rock, TX",
            medianIncome = 98_900.0,
            populationGrowthPct = 2.4,
            rentToIncomePct = 34.0,
            vacancyPct = 7.1,
            incentives = listOf(
                MarketIncentive("Homestead cap (10%)", "State", "Applies to a homestead you occupy — not to a pure rental."),
                MarketIncentive("Smart Housing fee waiver", "Municipal", "Density-bonus programme; affordability covenants attach."),
                MarketIncentive("Opportunity Zone tracts", "Federal", "Confirm the parcel sits inside the designated tract.")
            ),
            source = "Example dataset; confirm against the current ACS release and Austin housing records."
        ),
        "phoenix" to MarketProfile(
            id = "phoenix",
            fips = "04013",
            name = "Phoenix–Mesa–Chandler, AZ",
            medianIncome = 78_200.0,
            populationGrowthPct = 1.9,
            rentToIncomePct = 33.0,
            vacancyPct = 5.8,
            incentives = listOf(
                MarketIncentive("GPLET abatement", "Municipal", "Government property lease excise tax treatment; mostly commercial."),
                MarketIncentive("ADU allowance", "State", "Statewide accessory-dwelling rules changed in the 2020s; check statute and HOA."),
                MarketIncentive("Opportunity Zone tracts", "Federal", "Tract-level; verify the parcel.")
            ),
            source = "Example dataset; confirm against the current ACS release and Maricopa County records."
        ),
        "tampa" to MarketProfile(
            id = "tampa",
            fips = "12103",
            name = "Tampa–St. Petersburg, FL",
            medianIncome = 71_600.0,
            populationGrowthPct = 1.4,
            rentToIncomePct = 36.0,
            vacancyPct = 6.6,
            incentives = listOf(
                MarketIncentive("Community Redevelopment Area", "Municipal", "TIF-backed improvements inside a CRA boundary."),
                MarketIncentive("Florida homestead exemption", "State", "Owner-occupied only; a rental does not qualify."),
                MarketIncentive("Opportunity Zone tracts", "Federal", "Confirm the tract before underwriting the benefit.")
            ),
            source = "Example dataset; confirm against the current ACS release and Pinellas County records."
        )
    )

    val RENOVATION_LEVERS = listOf(
        RenovationLever(
            id = "curb",
            label = "Curb appeal & landscape",
            cost = 6_500.0,
            rentLiftPct = 3.5,
            valueLiftPct = 5.5,
            teach = "The cheapest perceived-class lift. Paint, lighting, numbers, a clean line of sight from the street."
        ),
        RenovationLever(
            id = "systems",
            label = "LED + smart thermostat",
            cost = 2_400.0,
            rentLiftPct = 1.5,
            valueLiftPct = 3.0,
            opexDelta = -1.5,
            teach = "Cuts the operating load rather than the rent. Shows up in NOI, not in the listing."
        ),
        RenovationLever(
            id = "kitchen",
            label = "Kitchen & bath refresh",
            cost = 18_000.0,
            rentLiftPct = 7.0,
            valueLiftPct = 9.0,
            teach = "Reface and hardware, not a gut. The return comes from rent, not from the photos."
        ),
        RenovationLever(
            id = "adu",
            label = "ADU / bonus unit",
            cost = 74_000.0,
            rentLiftPct = 22.0,
            valueLiftPct = 26.0,
            teach = "The largest lever and the largest permit risk. Zoning and HOA decide this before the budget does."
        )
    )

    val GLOSSARY = listOf(
        GlossaryEntry(
            term = "Cap rate",
            plain = "What the property earns before the mortgage, as a share of what you paid.",
            formula = "net operating income / purchase price",
            caution = "It ignores debt, capital reserves, and the tax bill. Two identical cap rates can carry very different risk."
        ),
        GlossaryEntry(
            term = "DSCR",
            plain = "How many times the rent covers the mortgage payment.",
            formula = "net operating income / annual debt service",
            caution = "Most lenders want 1.20x or better. Below 1.00x the rent does not cover the loan."
        ),
        GlossaryEntry(
            term = "Cash-on-cash",
            plain = "What your own cash earns each year, after the mortgage.",
            formula = "annual pre-tax cash flow / cash invested",
            caution = "It rewards leverage. A high number can simply mean a thin down payment."
        ),
        GlossaryEntry(
            term = "Forced appreciation",
            plain = "Value you create by improving the property, rather than waiting for the market.",
            formula = "(post-work value - cost of work) / cost of work",
            caution = "Only real if the rent actually rises and the work is finished on budget."
        ),
        GlossaryEntry(
            term = "Operating load",
            plain = "Everything the property spends to stay rentable, as a share of rent.",
            formula = "operating expenses / gross rent",
            caution = "Taxes, insurance, maintenance, management, vacancy. Coastal insurance can move this quickly."
        )
    )

    data class UnderwritingInput(
        val price: Double,
        val rent: Double,
        val downPct: Double,
        val rate: Double,
        val opexPct: Double,
        val rehab: Double,
        val locationScore: Int = 60
    )

    data class ProjectionYear(
        val year: Int,
        val propertyValue: Double,
        val equity: Double,
        val cumulativeCashFlow: Double,
        val loanBalance: Double
    )

    data class UnderwritingResult(
        val price: Double,
        val rent: Double,
        val grossMo: Double,
        val opexMo: Double,
        val noiMo: Double,
        val noi: Double,
        val downPct: Double,
        val rate: Double,
        val opexPct: Double,
        val rehab: Double,
        val leverCost: Double,
        val leverRentLiftPct: Double,
        val leverValueLiftPct: Double,
        val appliedLevers: List<String>,
        val strategy: StrategyId,
        val capRate: Double,
        val loan: Double,
        val mDebt: Double,
        val aDebt: Double,
        val cashIn: Double,
        val aCf: Double,
        val mCf: Double,
        val coc: Double,
        val dscr: Double,
        val breakEvenOccupancy: Double,
        val allInBasis: Double,
        val arv: Double,
        val projection: List<ProjectionYear>,
        val equityMultiple: Double,
        val ltv: Double
    )

    data class DoeRun(
        val id: Int,
        val rate: Double,
        val rehab: Double,
        val opex: Double,
        val capRate: Double,
        val dscr: Double,
        val passed: Boolean
    )

    data class DoeSummary(
        val base: UnderwritingResult,
        val runs: List<DoeRun>,
        val mean: Double,
        val median: Double,
        val iqr: Double,
        val passCount: Int
    )

    enum class DscrStatus(val label: String, val word: String) {
        COMFORTABLE("comfortable", "comfortable"),
        PASS("pass", "pass"),
        TIGHT("tight", "tight"),
        FAIL("fail", "fails"),
        UNKNOWN("n/a", "no debt")
    }

    data class DscrCell(
        val dscr: Double,
        val status: DscrStatus
    )

    data class DscrRow(
        val rate: Double,
        val cells: List<DscrCell>
    )

    data class DscrGrid(
        val rows: List<DscrRow>,
        val opexSteps: List<Double>
    )

    data class DealScoreFactor(
        val key: String,
        val weight: Double,
        val value: Double
    )

    data class DealScore(
        val score: Int,
        val verdict: String,
        val parts: List<DealScoreFactor>
    )

    data class PortfolioTotals(
        val count: Int,
        val capital: Double,
        val monthly: Double,
        val annual: Double,
        val noi: Double,
        val value: Double,
        val debt: Double,
        val blendedCap: Double,
        val blendedDscr: Double
    )

    fun calcUW(
        input: UnderwritingInput,
        strategy: StrategyId = StrategyId.HOLD,
        levers: Set<String> = emptySet()
    ): UnderwritingResult {
        val appr = APPRECIATION_PCT / 100.0
        val rentGrowth = RENT_GROWTH_PCT / 100.0
        val closing = CLOSING_COST_PCT / 100.0
        val n = AMORTIZATION_MONTHS

        val price = max(1.0, input.price)
        val baseRent = max(0.0, input.rent)
        val downPct = input.downPct.coerceIn(0.0, 100.0) / 100.0
        val rate = max(0.0, input.rate) / 100.0
        val baseRehab = max(0.0, input.rehab)

        val applied = RENOVATION_LEVERS.filter { levers.contains(it.id) }
        val leverCost = applied.sumOf { it.cost }
        val rentLift = applied.sumOf { it.rentLiftPct } / 100.0
        val valueLift = applied.sumOf { it.valueLiftPct } / 100.0
        val opexDelta = applied.sumOf { it.opexDelta }

        val rehab = baseRehab + leverCost
        val opexPct = (input.opexPct + strategy.opexDelta + opexDelta).coerceIn(5.0, 85.0) / 100.0
        val grossMo = baseRent * strategy.rentFactor * (1.0 + rentLift)
        val opexMo = grossMo * opexPct
        val noiMo = grossMo - opexMo
        val noi = noiMo * 12.0

        val capRate = (noi / price) * 100.0
        val loan = price * (1.0 - downPct)
        val mr = rate / 12.0
        val mDebt = if (loan > 0.0 && mr > 0.0) {
            (loan * (mr * (1.0 + mr).pow(n))) / ((1.0 + mr).pow(n) - 1.0)
        } else {
            0.0
        }
        val aDebt = mDebt * 12.0
        val cashIn = max(1.0, price * downPct + price * closing + rehab)
        val aCf = noi - aDebt
        val mCf = aCf / 12.0
        val coc = (aCf / cashIn) * 100.0
        val dscr = if (aDebt > 0.0) noi / aDebt else 9.99
        val breakEvenOccupancy = if (grossMo > 0.0) ((opexMo + mDebt) / grossMo) * 100.0 else 0.0
        val allInBasis = price + rehab
        val valueBase = price + rehab * REHAB_RECOVERY
        val arv = valueBase * strategy.arvFactor * (1.0 + valueLift)

        val projection = mutableListOf<ProjectionYear>()
        var cumCf = 0.0
        for (yr in 1..10) {
            val yrValue = valueBase * strategy.arvFactor * (1.0 + valueLift) * (1.0 + appr).pow(yr)
            val rem = if (loan > 0.0 && mr > 0.0) {
                (loan * ((1.0 + mr).pow(n) - (1.0 + mr).pow(yr * 12))) / ((1.0 + mr).pow(n) - 1.0)
            } else {
                0.0
            }
            cumCf += noi * (1.0 + rentGrowth).pow(yr - 1) - aDebt
            projection.add(
                ProjectionYear(
                    year = yr,
                    propertyValue = yrValue,
                    equity = yrValue - rem,
                    cumulativeCashFlow = cumCf,
                    loanBalance = rem
                )
            )
        }

        val lastYear = projection.last()
        val equityMultiple = if (cashIn > 0.0) (lastYear.equity + lastYear.cumulativeCashFlow) / cashIn else 0.0

        return UnderwritingResult(
            price = price,
            rent = baseRent,
            grossMo = grossMo,
            opexMo = opexMo,
            noiMo = noiMo,
            noi = noi,
            downPct = downPct * 100.0,
            rate = rate * 100.0,
            opexPct = opexPct * 100.0,
            rehab = rehab,
            leverCost = leverCost,
            leverRentLiftPct = rentLift * 100.0,
            leverValueLiftPct = valueLift * 100.0,
            appliedLevers = applied.map { it.id },
            strategy = strategy,
            capRate = capRate,
            loan = loan,
            mDebt = mDebt,
            aDebt = aDebt,
            cashIn = cashIn,
            aCf = aCf,
            mCf = mCf,
            coc = coc,
            dscr = dscr,
            breakEvenOccupancy = breakEvenOccupancy,
            allInBasis = allInBasis,
            arv = arv,
            projection = projection,
            equityMultiple = equityMultiple,
            ltv = if (arv > 0.0) (loan / arv) * 100.0 else 0.0
        )
    }

    fun computeDOERuns(
        input: UnderwritingInput,
        strategy: StrategyId = StrategyId.HOLD,
        levers: Set<String> = emptySet()
    ): DoeSummary {
        val base = calcUW(input, strategy, levers)
        val runs = mutableListOf<DoeRun>()
        var idx = 1
        for (dr in listOf(-0.5, 0.5)) {
            for (rh in listOf(-20.0, 20.0)) {
                for (op in listOf(-4.0, 4.0)) {
                    val simRate = max(0.0, input.rate + dr)
                    val simRehab = max(0.0, input.rehab * (1.0 + rh / 100.0))
                    val simOpex = input.opexPct + op
                    val sim = calcUW(
                        input.copy(rate = simRate, rehab = simRehab, opexPct = simOpex),
                        strategy,
                        levers
                    )
                    runs.add(
                        DoeRun(
                            id = idx++,
                            rate = simRate,
                            rehab = simRehab,
                            opex = simOpex,
                            capRate = sim.capRate,
                            dscr = sim.dscr,
                            passed = sim.dscr >= 1.2
                        )
                    )
                }
            }
        }
        val dscrs = runs.map { it.dscr }.sorted()
        val mean = dscrs.average()
        val median = (dscrs[3] + dscrs[4]) / 2.0
        val iqr = dscrs[6] - dscrs[1]
        return DoeSummary(
            base = base,
            runs = runs,
            mean = mean,
            median = median,
            iqr = iqr,
            passCount = runs.count { it.passed }
        )
    }

    fun dscrState(dscr: Double): DscrStatus = when {
        !dscr.isFinite() -> DscrStatus.UNKNOWN
        dscr >= 1.25 -> DscrStatus.COMFORTABLE
        dscr >= 1.20 -> DscrStatus.PASS
        dscr >= 1.00 -> DscrStatus.TIGHT
        else -> DscrStatus.FAIL
    }

    fun dscrGrid(
        input: UnderwritingInput,
        strategy: StrategyId = StrategyId.HOLD,
        levers: Set<String> = emptySet()
    ): DscrGrid {
        val rateSteps = listOf(-1.0, -0.5, 0.0, 0.5, 1.0)
        val opexSteps = listOf(-6.0, -3.0, 0.0, 3.0, 6.0)
        val rows = rateSteps.map { dr ->
            val cells = opexSteps.map { dop ->
                val sim = calcUW(
                    input.copy(
                        rate = max(0.0, input.rate + dr),
                        opexPct = input.opexPct + dop
                    ),
                    strategy,
                    levers
                )
                DscrCell(sim.dscr, dscrState(sim.dscr))
            }
            DscrRow(input.rate + dr, cells)
        }
        return DscrGrid(rows = rows, opexSteps = opexSteps.map { input.opexPct + it })
    }

    fun scoreDeal(uw: UnderwritingResult, doe: DoeSummary, locationScore: Int = 60): DealScore {
        val parts = listOf(
            DealScoreFactor("Debt coverage", 0.25, (((uw.dscr - 0.9) / 0.55) * 100.0).coerceIn(0.0, 100.0)),
            DealScoreFactor("Yield spread", 0.18, (((uw.capRate - uw.rate + 1.0) / 3.0) * 100.0).coerceIn(0.0, 100.0)),
            DealScoreFactor("Cash-on-cash", 0.17, (((uw.coc + 2.0) / 14.0) * 100.0).coerceIn(0.0, 100.0)),
            DealScoreFactor("Stress pass rate", 0.17, (doe.passCount / 8.0) * 100.0),
            DealScoreFactor("Rehab intensity", 0.08, ((1.0 - uw.rehab / uw.price / 0.25) * 100.0).coerceIn(10.0, 100.0)),
            DealScoreFactor("Submarket", 0.15, locationScore.toDouble().coerceIn(0.0, 100.0))
        )
        val score = parts.sumOf { it.value * it.weight }.roundToInt()
        val verdict = when {
            score >= 78 -> "Strong underwriting coverage"
            score >= 62 -> "Balanced — verify rent & rehab"
            score >= 46 -> "Tight margins — re-price"
            else -> "Below lender coverage floor"
        }
        return DealScore(score = score, verdict = verdict, parts = parts)
    }

    fun portfolioTotals(results: List<UnderwritingResult>): PortfolioTotals {
        val capital = results.sumOf { it.cashIn }
        val monthly = results.sumOf { it.mCf }
        val noi = results.sumOf { it.noi }
        val value = results.sumOf { it.price }
        val debt = results.sumOf { it.loan }
        val annualDebt = results.sumOf { it.aDebt }
        return PortfolioTotals(
            count = results.size,
            capital = capital,
            monthly = monthly,
            annual = monthly * 12.0,
            noi = noi,
            value = value,
            debt = debt,
            blendedCap = if (value > 0.0) (noi / value) * 100.0 else 0.0,
            blendedDscr = if (annualDebt > 0.0) noi / annualDebt else 9.99
        )
    }
}
