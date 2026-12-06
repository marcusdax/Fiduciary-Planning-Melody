package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InnovationEnginesTests {

    @Test
    fun renovationRoiEngine_ranksByPaybackCapsIncentivesAndPropagatesMoe() {
        val plan = RenovationRoiEngine.optimizeRenovationBundle(
            marketId = "austin",
            baseMonthlyRent = 3_150.0,
            budgetCap = 25_000.0,
            targetCohort = RenovationRoiEngine.DemographicCohort.YOUNG_PROFESSIONALS
        )

        assertEquals(12, plan.rankedAll.size)
        // Strictly non-decreasing payback order
        for (i in 1 until plan.rankedAll.size) {
            assertTrue(plan.rankedAll[i - 1].paybackMonths <= plan.rankedAll[i].paybackMonths)
        }
        assertTrue(plan.selectedBundle.isNotEmpty())
        assertTrue(plan.totalNetCost <= 25_000.0)
        assertTrue(plan.effectiveDiscountPct <= RenovationRoiEngine.MAX_INCENTIVE_DISCOUNT_PCT + 1e-6)
        assertTrue(plan.combinedRentGainLow < plan.combinedMonthlyRentGain)
        assertTrue(plan.combinedMonthlyRentGain < plan.combinedRentGainHigh)
        assertTrue(plan.zoningChecks.isNotEmpty())

        // High budget including ADU triggers ADU zoning gate
        val aduPlan = RenovationRoiEngine.optimizeRenovationBundle(
            marketId = "dallas",
            baseMonthlyRent = 2_950.0,
            budgetCap = 180_000.0
        )
        assertTrue(aduPlan.zoningChecks.any { it.ruleId == "ZN-ADU-01" })
    }

    @Test
    fun fiduciaryAttestationEngine_stripsPiiVerifiesChainAndDetectsTamper() {
        val b1 = FiduciaryAttestationEngine.attestAnalysis(
            analysisType = FiduciaryAttestationEngine.AnalysisType.TAX_COMPUTATION,
            params = mapOf(
                "name" to "Jane Doe",
                "ssn" to "123-45-6789",
                "income" to 185_000.0,
                "contribution401k" to 23_000.0
            ),
            results = mapOf("totalSavings" to 5_400.0, "effectiveRatePct" to 16.2),
            chainPrevHash = "GENESIS",
            timestampEpochMs = 1_760_000_000_000L
        )

        assertFalse(b1.paramsSummary.containsKey("name"))
        assertFalse(b1.paramsSummary.containsKey("ssn"))
        assertTrue(b1.paramsSummary.containsKey("income"))
        assertTrue(FiduciaryAttestationEngine.verifyBundle(b1).valid)

        val b2 = FiduciaryAttestationEngine.attestAnalysis(
            analysisType = FiduciaryAttestationEngine.AnalysisType.MONTE_CARLO_RUN,
            params = mapOf("portfolio" to 750_000.0, "regime" to "tail_shock"),
            results = mapOf("survivalPct" to 72.4),
            chainPrevHash = b1.attestationHash,
            timestampEpochMs = 1_760_000_001_000L
        )
        assertTrue(FiduciaryAttestationEngine.verifyChain(listOf(b1, b2)))

        // 1-bit tamper in resultsSummary must fail verification
        val tampered = b2.copy(resultsSummary = mapOf("survivalPct" to "99.9"))
        assertFalse(FiduciaryAttestationEngine.verifyBundle(tampered).valid)
        assertFalse(FiduciaryAttestationEngine.verifyChain(listOf(b1, tampered)))
    }

    @Test
    fun conformalUncertaintyEngine_wilsonAndConformalBandsAreMonotonic() {
        val ci = ConformalUncertaintyEngine.wilsonInterval(successes = 200, total = 250)
        assertEquals(80.0, ci.pointPct, 0.01)
        assertTrue(ci.lowPct in 0.0..ci.pointPct)
        assertTrue(ci.highPct in ci.pointPct..100.0)

        val mcBase = AdvisorEngine.runRegimeMonteCarlo(regime = AdvisorEngine.MacroRegime.BASELINE)
        assertFalse(mcBase.conformalTerminalBand.regimeShiftActive)
        assertTrue(mcBase.conformalTerminalBand.low95 <= mcBase.conformalTerminalBand.low90)
        assertTrue(mcBase.conformalTerminalBand.high90 <= mcBase.conformalTerminalBand.high95)

        val mcShock = AdvisorEngine.runRegimeMonteCarlo(regime = AdvisorEngine.MacroRegime.TAIL_SHOCK)
        assertTrue(mcShock.conformalTerminalBand.regimeShiftActive)
        assertTrue(mcShock.wilson95.lowPct <= mcShock.successProbabilityPct)
        assertTrue(mcShock.successProbabilityPct <= mcShock.wilson95.highPct)
    }

    @Test
    fun behavioralBoostEngine_smartEscalationIsMonotonicAndMasteryTracksProgress() {
        val inputs = HouseholdPictureEngine.DEFAULT_INPUTS
        val zero = BehavioralBoostEngine.simulateSmartEscalation(inputs, raiseCommitmentPct = 0.0)
        val twoPct = BehavioralBoostEngine.simulateSmartEscalation(inputs, raiseCommitmentPct = 2.0)
        val fourPct = BehavioralBoostEngine.simulateSmartEscalation(inputs, raiseCommitmentPct = 4.0)

        assertEquals(0.0, zero.incrementalWealthDelta, 0.01)
        assertTrue(twoPct.incrementalWealthDelta > 0.0)
        assertTrue(fourPct.incrementalWealthDelta >= twoPct.incrementalWealthDelta)
        assertTrue(twoPct.boostedReadinessScore >= twoPct.baselineReadinessScore)

        val picture = HouseholdPictureEngine.buildPicture(inputs)
        val mastery = BehavioralBoostEngine.evaluateMastery(
            picture = picture,
            goals = emptyList(),
            hasOptimizedRenovation = true,
            hasVerifiedAttestation = true,
            hasSimulatedSmart = true,
            hasReviewedConsent = true
        )
        assertEquals(5, mastery.completedCount)
        assertEquals(6, mastery.totalCount)
        assertEquals("Disciplined Strategist", mastery.tierLabel)
    }
}
