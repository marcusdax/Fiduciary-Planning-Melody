package com.example.domain.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * ODASI Real Estate, Demographic Intelligence & Ultra-Efficient Renovation ROI Engine.
 *
 * Synthesizes:
 * - ODASI Real Estate & Renovation Strategist profile (ACS/Census demographics with MOE propagation,
 *   cost-efficient renovation ROI matrix, incentive & subsidy mining, zoning/code pre-checking)
 * - MASTERNEX.os AuctumInsightsEngine & FacetBuildingVerifier deterministic rule checks
 * - Nature Cities (2025) & Nature Energy residential retrofit affordability/energy-burden framing
 *
 * Strictly educational & illustrative: every figure is a planning estimate on example datasets.
 */
object RenovationRoiEngine {

    const val ENGINE_VERSION = "odasi-renovation-roi@1.0.0"
    const val MAX_INCENTIVE_DISCOUNT_PCT = 25.0

    enum class InterventionCategory(val label: String) {
        COSMETIC("Cosmetic Reset"),
        ENERGY_ESG("Energy & ESG"),
        INTERIOR("Interior Reconfig"),
        KITCHEN_BATH("Kitchen & Bath"),
        CURB_APPEAL("Curb & Exterior"),
        ACCESSIBILITY("Accessibility / ADA"),
        ADU_STRUCTURAL("ADU & Expansion")
    }

    enum class DemographicCohort(val id: String, val label: String) {
        YOUNG_PROFESSIONALS("young_prof", "Young Professionals & WFH"),
        GROWING_FAMILIES("families", "Growing Families"),
        VALUE_RENTERS("value_renters", "Cost-Conscious Workforce"),
        ACTIVE_SENIORS("seniors", "Active Seniors / Aging-in-Place"),
        SHORT_TERM_GUESTS("str_guests", "Short-Term / Leisure Guests")
    }

    data class RenovationIntervention(
        val id: String,
        val label: String,
        val category: InterventionCategory,
        val costLow: Double,
        val costMid: Double,
        val costHigh: Double,
        val rentLiftPct: Double,
        val valueLiftPct: Double,
        val opexDeltaPct: Double = 0.0,
        val bestCohorts: Set<DemographicCohort>,
        val permitRequired: Boolean = false,
        val structuralChange: Boolean = false,
        val incentiveTags: Set<String> = emptySet(),
        val teach: String
    )

    data class DemographicIntelProfile(
        val marketId: String,
        val fips: String,
        val msaName: String,
        val medianIncome: Double,
        val medianIncomeMoe: Double,
        val populationGrowthPct: Double,
        val populationGrowthMoe: Double,
        val medianAge: Double,
        val collegeDegreePct: Double,
        val wfhSharePct: Double,
        val energyBurdenPct: Double,
        val rentToIncomePct: Double,
        val dominantCohort: DemographicCohort,
        val opportunityZoneEligible: Boolean,
        val hubZoneAdjacent: Boolean,
        val tifOrCraActive: Boolean,
        val aduStateFriendly: Boolean,
        val sourceNote: String
    )

    data class IncentiveOpportunity(
        val id: String,
        val name: String,
        val level: String,
        val estimatedDiscountPct: Double,
        val estimatedDollarSavings: Double,
        val eligibilityNote: String
    )

    data class ZoningCheckItem(
        val ruleId: String,
        val title: String,
        val severity: String, // "PASS" | "REVIEW" | "PERMIT_REQUIRED"
        val detail: String,
        val pathway: String
    )

    data class RankedIntervention(
        val intervention: RenovationIntervention,
        val demographicFitMultiplier: Double,
        val adjustedRentLiftPct: Double,
        val adjustedRentLiftLowPct: Double,
        val adjustedRentLiftHighPct: Double,
        val monthlyRentGain: Double,
        val paybackMonths: Double,
        val annualRoiPct: Double,
        val netCostAfterIncentives: Double
    )

    data class RenovationOptimizationPlan(
        val marketProfile: DemographicIntelProfile,
        val targetCohort: DemographicCohort,
        val budgetCap: Double,
        val rankedAll: List<RankedIntervention>,
        val selectedBundle: List<RankedIntervention>,
        val totalGrossCost: Double,
        val totalIncentiveSavings: Double,
        val effectiveDiscountPct: Double,
        val totalNetCost: Double,
        val combinedMonthlyRentGain: Double,
        val combinedRentGainLow: Double,
        val combinedRentGainHigh: Double,
        val combinedPaybackMonths: Double,
        val incentives: List<IncentiveOpportunity>,
        val zoningChecks: List<ZoningCheckItem>
    )

    val INTERVENTIONS: List<RenovationIntervention> = listOf(
        RenovationIntervention(
            id = "systems",
            label = "LED + smart thermostat",
            category = InterventionCategory.ENERGY_ESG,
            costLow = 1_800.0,
            costMid = 2_400.0,
            costHigh = 3_200.0,
            rentLiftPct = 1.5,
            valueLiftPct = 3.0,
            opexDeltaPct = -1.5,
            bestCohorts = setOf(DemographicCohort.VALUE_RENTERS, DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.SHORT_TERM_GUESTS),
            incentiveTags = setOf("IRA_25C", "UTILITY_REBATE"),
            teach = "Cuts utility load and renter energy burden while qualifying for utility/IRA rebates."
        ),
        RenovationIntervention(
            id = "cosmetic_paint_light",
            label = "Interior paint & designer lighting reset",
            category = InterventionCategory.COSMETIC,
            costLow = 3_200.0,
            costMid = 4_500.0,
            costHigh = 6_000.0,
            rentLiftPct = 3.8,
            valueLiftPct = 4.8,
            bestCohorts = setOf(DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.GROWING_FAMILIES, DemographicCohort.SHORT_TERM_GUESTS),
            teach = "Fastest perceived-class lift with zero permit delay; highest payback velocity across metros."
        ),
        RenovationIntervention(
            id = "wfh_nook",
            label = "WFH acoustic nook & fiber pre-wire",
            category = InterventionCategory.INTERIOR,
            costLow = 2_500.0,
            costMid = 3_600.0,
            costHigh = 5_000.0,
            rentLiftPct = 3.2,
            valueLiftPct = 3.5,
            bestCohorts = setOf(DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.SHORT_TERM_GUESTS),
            teach = "Matches high-WFH census tracts without moving load-bearing walls."
        ),
        RenovationIntervention(
            id = "curb",
            label = "Curb appeal, drought landscaping & lighting",
            category = InterventionCategory.CURB_APPEAL,
            costLow = 4_800.0,
            costMid = 6_500.0,
            costHigh = 8_500.0,
            rentLiftPct = 3.5,
            valueLiftPct = 5.5,
            bestCohorts = setOf(DemographicCohort.GROWING_FAMILIES, DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.ACTIVE_SENIORS),
            incentiveTags = setOf("MUNICIPAL_WATER"),
            teach = "Compresses exit cap rate and lowers lease-up vacancy days."
        ),
        RenovationIntervention(
            id = "lvp_flooring",
            label = "Waterproof LVP flooring overlay",
            category = InterventionCategory.COSMETIC,
            costLow = 4_500.0,
            costMid = 6_200.0,
            costHigh = 8_200.0,
            rentLiftPct = 3.4,
            valueLiftPct = 4.5,
            opexDeltaPct = -0.6,
            bestCohorts = setOf(DemographicCohort.GROWING_FAMILIES, DemographicCohort.VALUE_RENTERS, DemographicCohort.SHORT_TERM_GUESTS),
            teach = "Eliminates carpet-turnover CapEx while elevating perceived finish tier."
        ),
        RenovationIntervention(
            id = "heat_pump_hvac",
            label = "High-efficiency heat-pump HVAC retrofit",
            category = InterventionCategory.ENERGY_ESG,
            costLow = 7_500.0,
            costMid = 9_800.0,
            costHigh = 12_500.0,
            rentLiftPct = 2.8,
            valueLiftPct = 5.2,
            opexDeltaPct = -2.8,
            bestCohorts = setOf(DemographicCohort.VALUE_RENTERS, DemographicCohort.GROWING_FAMILIES, DemographicCohort.ACTIVE_SENIORS),
            permitRequired = true,
            incentiveTags = setOf("IRA_25C", "UTILITY_REBATE"),
            teach = "Deep energy retrofit that slashes OpEx and unlocks federal IRA §25C / state heat-pump rebates."
        ),
        RenovationIntervention(
            id = "ada_aging_upgrade",
            label = "Zero-step entry & ADA bath accessibility kit",
            category = InterventionCategory.ACCESSIBILITY,
            costLow = 5_200.0,
            costMid = 7_400.0,
            costHigh = 10_000.0,
            rentLiftPct = 2.9,
            valueLiftPct = 4.2,
            bestCohorts = setOf(DemographicCohort.ACTIVE_SENIORS),
            permitRequired = true,
            incentiveTags = setOf("ADA_CREDIT", "LOCAL_GRANT"),
            teach = "Unlocks senior-cohort retention and local accessibility tax credits where eligible."
        ),
        RenovationIntervention(
            id = "pet_laundry_pack",
            label = "In-unit compact laundry & pet wash station",
            category = InterventionCategory.INTERIOR,
            costLow = 3_800.0,
            costMid = 5_200.0,
            costHigh = 7_000.0,
            rentLiftPct = 4.4,
            valueLiftPct = 4.0,
            bestCohorts = setOf(DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.GROWING_FAMILIES),
            permitRequired = true,
            teach = "High-frequency renter amenity that supports monthly pet/laundry rent premium."
        ),
        RenovationIntervention(
            id = "kitchen",
            label = "Kitchen & bath cabinet refacing + quartz",
            category = InterventionCategory.KITCHEN_BATH,
            costLow = 14_000.0,
            costMid = 18_000.0,
            costHigh = 23_500.0,
            rentLiftPct = 7.0,
            valueLiftPct = 9.0,
            bestCohorts = setOf(DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.GROWING_FAMILIES, DemographicCohort.SHORT_TERM_GUESTS),
            teach = "Refacing captures ~80% of full-gut rent lift at ~45% of the cost and avoids structural permits."
        ),
        RenovationIntervention(
            id = "bedroom_reconfig",
            label = "Non-structural flex room to legal bedroom",
            category = InterventionCategory.INTERIOR,
            costLow = 9_500.0,
            costMid = 13_500.0,
            costHigh = 18_000.0,
            rentLiftPct = 9.2,
            valueLiftPct = 10.5,
            bestCohorts = setOf(DemographicCohort.GROWING_FAMILIES, DemographicCohort.VALUE_RENTERS),
            permitRequired = true,
            structuralChange = false,
            teach = "Adding a compliant egress + closet shifts unit comp tier (e.g., 2BR -> 3BR) with strong payback."
        ),
        RenovationIntervention(
            id = "solar_weatherization",
            label = "Attic air-seal, insulation & rooftop solar",
            category = InterventionCategory.ENERGY_ESG,
            costLow = 16_000.0,
            costMid = 21_500.0,
            costHigh = 27_000.0,
            rentLiftPct = 3.6,
            valueLiftPct = 7.5,
            opexDeltaPct = -3.8,
            bestCohorts = setOf(DemographicCohort.GROWING_FAMILIES, DemographicCohort.ACTIVE_SENIORS),
            permitRequired = true,
            incentiveTags = setOf("IRA_25D", "UTILITY_REBATE"),
            teach = "Combines envelope weatherization with solar to hedge utility inflation; verify IRA §25D eligibility."
        ),
        RenovationIntervention(
            id = "adu",
            label = "ADU / garage-conversion bonus unit",
            category = InterventionCategory.ADU_STRUCTURAL,
            costLow = 62_000.0,
            costMid = 74_000.0,
            costHigh = 95_000.0,
            rentLiftPct = 22.0,
            valueLiftPct = 26.0,
            bestCohorts = setOf(DemographicCohort.VALUE_RENTERS, DemographicCohort.YOUNG_PROFESSIONALS, DemographicCohort.ACTIVE_SENIORS),
            permitRequired = true,
            structuralChange = true,
            incentiveTags = setOf("OZ_CAPEX", "TIF_CRA"),
            teach = "Largest NOI lever and largest entitlement risk. Verify setback, parking, and HOA covenants first."
        )
    )

    val DEMOGRAPHIC_PROFILES: Map<String, DemographicIntelProfile> = mapOf(
        "dallas" to DemographicIntelProfile(
            marketId = "dallas",
            fips = "48113",
            msaName = "Dallas–Fort Worth, TX",
            medianIncome = 82_400.0,
            medianIncomeMoe = 2_850.0,
            populationGrowthPct = 1.6,
            populationGrowthMoe = 0.25,
            medianAge = 35.4,
            collegeDegreePct = 37.8,
            wfhSharePct = 18.4,
            energyBurdenPct = 4.6,
            rentToIncomePct = 31.0,
            dominantCohort = DemographicCohort.GROWING_FAMILIES,
            opportunityZoneEligible = true,
            hubZoneAdjacent = true,
            tifOrCraActive = true,
            aduStateFriendly = false,
            sourceNote = "Illustrative ACS 5-year shaped benchmark (FIPS 48113); verify against latest Census release."
        ),
        "austin" to DemographicIntelProfile(
            marketId = "austin",
            fips = "48453",
            msaName = "Austin–Round Rock, TX",
            medianIncome = 98_900.0,
            medianIncomeMoe = 3_400.0,
            populationGrowthPct = 2.4,
            populationGrowthMoe = 0.30,
            medianAge = 34.1,
            collegeDegreePct = 51.2,
            wfhSharePct = 29.6,
            energyBurdenPct = 3.4,
            rentToIncomePct = 34.0,
            dominantCohort = DemographicCohort.YOUNG_PROFESSIONALS,
            opportunityZoneEligible = true,
            hubZoneAdjacent = false,
            tifOrCraActive = true,
            aduStateFriendly = true,
            sourceNote = "Illustrative ACS 5-year shaped benchmark (FIPS 48453); verify against latest Census & Austin HOME rules."
        ),
        "phoenix" to DemographicIntelProfile(
            marketId = "phoenix",
            fips = "04013",
            msaName = "Phoenix–Mesa–Chandler, AZ",
            medianIncome = 78_200.0,
            medianIncomeMoe = 2_600.0,
            populationGrowthPct = 1.9,
            populationGrowthMoe = 0.28,
            medianAge = 37.6,
            collegeDegreePct = 34.9,
            wfhSharePct = 20.1,
            energyBurdenPct = 5.4,
            rentToIncomePct = 33.0,
            dominantCohort = DemographicCohort.VALUE_RENTERS,
            opportunityZoneEligible = true,
            hubZoneAdjacent = true,
            tifOrCraActive = false,
            aduStateFriendly = true,
            sourceNote = "Illustrative ACS 5-year shaped benchmark (FIPS 04013); AZ statewide ADU rules apply subject to HOA."
        ),
        "tampa" to DemographicIntelProfile(
            marketId = "tampa",
            fips = "12103",
            msaName = "Tampa–St. Petersburg, FL",
            medianIncome = 71_600.0,
            medianIncomeMoe = 2_450.0,
            populationGrowthPct = 1.4,
            populationGrowthMoe = 0.24,
            medianAge = 42.8,
            collegeDegreePct = 33.4,
            wfhSharePct = 17.8,
            energyBurdenPct = 5.1,
            rentToIncomePct = 36.0,
            dominantCohort = DemographicCohort.ACTIVE_SENIORS,
            opportunityZoneEligible = true,
            hubZoneAdjacent = false,
            tifOrCraActive = true,
            aduStateFriendly = false,
            sourceNote = "Illustrative ACS 5-year shaped benchmark (FIPS 12103); coastal insurance & CRA boundaries must be verified."
        )
    )

    fun profileForMarket(marketId: String): DemographicIntelProfile =
        DEMOGRAPHIC_PROFILES[marketId] ?: DEMOGRAPHIC_PROFILES.getValue("dallas")

    fun mineIncentives(
        marketProfile: DemographicIntelProfile,
        selected: List<RenovationIntervention>
    ): List<IncentiveOpportunity> {
        if (selected.isEmpty()) return emptyList()
        val grossCost = selected.sumOf { it.costMid }
        val tags = selected.flatMap { it.incentiveTags }.toSet()
        val found = mutableListOf<IncentiveOpportunity>()

        if ("IRA_25C" in tags || "UTILITY_REBATE" in tags) {
            val energyCost = selected
                .filter { "IRA_25C" in it.incentiveTags || "UTILITY_REBATE" in it.incentiveTags }
                .sumOf { it.costMid }
            val est = min(3_200.0, energyCost * 0.22)
            found.add(
                IncentiveOpportunity(
                    id = "ira_25c_utility",
                    name = "Energy Efficiency Rebates & IRA §25C",
                    level = "Federal / Utility",
                    estimatedDiscountPct = (est / max(1.0, grossCost)) * 100.0,
                    estimatedDollarSavings = est,
                    eligibilityNote = "Applies to qualifying heat-pump HVAC, smart controls, and weatherization; verify tax status for rentals."
                )
            )
        }
        if ("IRA_25D" in tags) {
            val solarCost = selected.filter { "IRA_25D" in it.incentiveTags }.sumOf { it.costMid }
            val est = solarCost * 0.20
            found.add(
                IncentiveOpportunity(
                    id = "ira_25d_solar",
                    name = "Clean Energy / Solar Investment Credit",
                    level = "Federal",
                    estimatedDiscountPct = (est / max(1.0, grossCost)) * 100.0,
                    estimatedDollarSavings = est,
                    eligibilityNote = "Confirm residential vs. commercial (§48) clean-energy credit pathway with a CPA."
                )
            )
        }
        if ("ADA_CREDIT" in tags) {
            val adaCost = selected.filter { "ADA_CREDIT" in it.incentiveTags }.sumOf { it.costMid }
            val est = min(5_000.0, adaCost * 0.20)
            found.add(
                IncentiveOpportunity(
                    id = "ada_accessibility",
                    name = "Accessibility Modification Credit / Grant",
                    level = "Federal / Municipal",
                    estimatedDiscountPct = (est / max(1.0, grossCost)) * 100.0,
                    estimatedDollarSavings = est,
                    eligibilityNote = "Check municipal aging-in-place grants and barrier-removal deductions."
                )
            )
        }
        if (marketProfile.tifOrCraActive && grossCost >= 10_000.0) {
            val est = grossCost * 0.08
            found.add(
                IncentiveOpportunity(
                    id = "tif_cra_facade",
                    name = "Municipal TIF / CRA Revitalization Rebate",
                    level = "Municipal",
                    estimatedDiscountPct = 8.0,
                    estimatedDollarSavings = est,
                    eligibilityNote = "Requires parcel verification inside active TIRZ/CRA district and pre-work application."
                )
            )
        }
        if (marketProfile.opportunityZoneEligible && selected.any { it.structuralChange }) {
            val est = grossCost * 0.06
            found.add(
                IncentiveOpportunity(
                    id = "oz_substantial_improvement",
                    name = "Opportunity Zone Substantial-Improvement Alignment",
                    level = "Federal",
                    estimatedDiscountPct = 6.0,
                    estimatedDollarSavings = est,
                    eligibilityNote = "Illustrative tax-deferral value proxy; requires QOF structure and parcel-level tract verification."
                )
            )
        }
        return found
    }

    fun checkZoningAndCode(
        marketProfile: DemographicIntelProfile,
        selected: List<RenovationIntervention>
    ): List<ZoningCheckItem> {
        val checks = mutableListOf<ZoningCheckItem>()
        val hasAdu = selected.any { it.id == "adu" }
        val hasPermit = selected.any { it.permitRequired }
        val hasBedroom = selected.any { it.id == "bedroom_reconfig" }
        val hasEnergy = selected.any { it.category == InterventionCategory.ENERGY_ESG }

        if (hasAdu) {
            checks.add(
                ZoningCheckItem(
                    ruleId = "ZN-ADU-01",
                    title = "ADU Zoning & Setback Gate",
                    severity = if (marketProfile.aduStateFriendly) "REVIEW" else "PERMIT_REQUIRED",
                    detail = if (marketProfile.aduStateFriendly) {
                        "${marketProfile.msaName} has state/local ADU allowances, but HOA covenants and rear-lot setbacks still govern."
                    } else {
                        "ADU requires conditional use or zoning-district verification in ${marketProfile.msaName}; verify lot coverage."
                    },
                    pathway = "Request municipal pre-approved ADU plan set to cut permit review time by 30–50%."
                )
            )
        }
        if (hasBedroom) {
            checks.add(
                ZoningCheckItem(
                    ruleId = "CODE-IRC-R310",
                    title = "IRC R310 Egress & Minimum Room Size",
                    severity = "PERMIT_REQUIRED",
                    detail = "Bedroom conversion requires compliant emergency escape window (5.7 sq ft net clear), 70 sq ft floor area, and smoke/CO interconnect.",
                    pathway = "Submit over-the-counter interior alteration sketch to avoid full architectural review."
                )
            )
        }
        if (hasEnergy) {
            checks.add(
                ZoningCheckItem(
                    ruleId = "CODE-IECC-01",
                    title = "IECC Energy Code & Utility Interconnection",
                    severity = if (hasPermit) "REVIEW" else "PASS",
                    detail = "HVAC/solar upgrades require Manual J load sizing and licensed mechanical/electrical sign-off to unlock rebates.",
                    pathway = "Use utility pre-qualified contractor list for instant point-of-sale rebate capture."
                )
            )
        }
        if (checks.isEmpty()) {
            checks.add(
                ZoningCheckItem(
                    ruleId = "ZN-COSMETIC-00",
                    title = "Cosmetic Scope — No Structural Permit Trigger",
                    severity = "PASS",
                    detail = "Selected interventions are non-structural cosmetic/fixture updates with minimal compliance friction.",
                    pathway = "Verify local trade-permit thresholds only if moving plumbing or electrical circuits."
                )
            )
        }
        return checks
    }

    fun optimizeRenovationBundle(
        marketId: String,
        baseMonthlyRent: Double,
        budgetCap: Double = 25_000.0,
        targetCohort: DemographicCohort? = null
    ): RenovationOptimizationPlan {
        val profile = profileForMarket(marketId)
        val cohort = targetCohort ?: profile.dominantCohort
        val safeRent = max(500.0, baseMonthlyRent)
        val safeBudget = max(0.0, budgetCap)

        // Propagate ACS income & population growth uncertainty (MOE) into rent-lift confidence width
        val incomeRelMoe = (profile.medianIncomeMoe / max(1.0, profile.medianIncome)).coerceIn(0.01, 0.15)
        val popRelMoe = (profile.populationGrowthMoe / max(0.5, profile.populationGrowthPct)).coerceIn(0.05, 0.30)
        val moeUncertaintyFraction = (0.5 * incomeRelMoe + 0.5 * popRelMoe).coerceIn(0.06, 0.22)

        val ranked = INTERVENTIONS.map { item ->
            val cohortMatch = if (cohort in item.bestCohorts) 1.12 else 0.88
            val wfhBoost = if (item.id == "wfh_nook" && profile.wfhSharePct >= 22.0) 1.08 else 1.0
            val energyBoost = if (item.category == InterventionCategory.ENERGY_ESG && profile.energyBurdenPct >= 4.5) 1.06 else 1.0
            val fit = (cohortMatch * wfhBoost * energyBoost).coerceIn(0.80, 1.25)

            val adjRentLift = item.rentLiftPct * fit
            val adjLow = max(0.2, adjRentLift * (1.0 - moeUncertaintyFraction))
            val adjHigh = adjRentLift * (1.0 + moeUncertaintyFraction)

            val monthlyGain = safeRent * (adjRentLift / 100.0) +
                (if (item.opexDeltaPct < 0.0) safeRent * (-item.opexDeltaPct / 100.0) else 0.0)

            val itemIncentives = mineIncentives(profile, listOf(item))
            val rawSavings = itemIncentives.sumOf { it.estimatedDollarSavings }
            val cappedSavings = min(rawSavings, item.costMid * (MAX_INCENTIVE_DISCOUNT_PCT / 100.0))
            val netCost = max(1.0, item.costMid - cappedSavings)
            val paybackMonths = if (monthlyGain > 0.0) netCost / monthlyGain else 999.0
            val annualRoiPct = (monthlyGain * 12.0 / netCost) * 100.0

            RankedIntervention(
                intervention = item,
                demographicFitMultiplier = fit,
                adjustedRentLiftPct = adjRentLift,
                adjustedRentLiftLowPct = adjLow,
                adjustedRentLiftHighPct = adjHigh,
                monthlyRentGain = monthlyGain,
                paybackMonths = paybackMonths,
                annualRoiPct = annualRoiPct,
                netCostAfterIncentives = netCost
            )
        }.sortedBy { it.paybackMonths }

        // Greedy budget selection ordered by fastest payback / highest ROI
        val selected = mutableListOf<RankedIntervention>()
        var remaining = safeBudget
        for (candidate in ranked) {
            if (candidate.netCostAfterIncentives <= remaining) {
                selected.add(candidate)
                remaining -= candidate.netCostAfterIncentives
            }
        }

        val selectedItems = selected.map { it.intervention }
        val totalGross = selectedItems.sumOf { it.costMid }
        val incentives = mineIncentives(profile, selectedItems)
        val rawIncentiveTotal = incentives.sumOf { it.estimatedDollarSavings }
        val maxAllowedSavings = totalGross * (MAX_INCENTIVE_DISCOUNT_PCT / 100.0)
        val cappedSavings = min(rawIncentiveTotal, maxAllowedSavings)
        val effectiveDiscountPct = if (totalGross > 0.0) (cappedSavings / totalGross) * 100.0 else 0.0
        val totalNet = max(0.0, totalGross - cappedSavings)

        val combinedMonthlyGain = selected.sumOf { it.monthlyRentGain }
        val combinedLow = combinedMonthlyGain * (1.0 - moeUncertaintyFraction)
        val combinedHigh = combinedMonthlyGain * (1.0 + moeUncertaintyFraction)
        val combinedPayback = if (combinedMonthlyGain > 0.0) totalNet / combinedMonthlyGain else 0.0

        return RenovationOptimizationPlan(
            marketProfile = profile,
            targetCohort = cohort,
            budgetCap = safeBudget,
            rankedAll = ranked,
            selectedBundle = selected,
            totalGrossCost = totalGross,
            totalIncentiveSavings = cappedSavings,
            effectiveDiscountPct = effectiveDiscountPct,
            totalNetCost = totalNet,
            combinedMonthlyRentGain = combinedMonthlyGain,
            combinedRentGainLow = combinedLow,
            combinedRentGainHigh = combinedHigh,
            combinedPaybackMonths = combinedPayback,
            incentives = incentives,
            zoningChecks = checkZoningAndCode(profile, selectedItems)
        )
    }

    /**
     * Converts an optimized renovation bundle into legacy PropertyUnderwritingEngine lever IDs
     * where they overlap, for seamless one-tap application on InsightsScreen.
     */
    fun matchingClassicLeverIds(plan: RenovationOptimizationPlan): Set<String> {
        val classicIds = PropertyUnderwritingEngine.RENOVATION_LEVERS.map { it.id }.toSet()
        return plan.selectedBundle.map { it.intervention.id }.filter { it in classicIds }.toSet()
    }
}
