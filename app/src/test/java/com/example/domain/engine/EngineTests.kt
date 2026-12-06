package com.example.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTests {

    @Test
    fun householdPicture_defaultMetricsAndReceiptAreDeterministic() {
        val picture = HouseholdPictureEngine.buildPicture(HouseholdPictureEngine.DEFAULT_INPUTS)
        assertEquals(435_000.0, picture.netWorth, 0.01)
        assertEquals(52_000.0, picture.annualSavings, 0.01)
        assertEquals(13, picture.yearsToRetire)
        assertEquals(2_400_000.0, picture.capitalNeeded, 0.01)
        assertEquals("Accumulation", picture.taxWindow.label)
        assertEquals(
            "Pre-retirement corridor",
            HouseholdPictureEngine.buildPicture(HouseholdPictureEngine.DEFAULT_INPUTS.copy(age = 58)).taxWindow.label
        )
        assertTrue(picture.riskScore in 0..100)

        val receipt1 = HouseholdPictureEngine.pictureReceipt(picture)
        val receipt2 = HouseholdPictureEngine.pictureReceipt(picture)
        assertEquals(8, receipt1.length)
        assertEquals(receipt1, receipt2)
    }

    @Test
    fun householdConsent_requiresAllThreeUnbundledCheckboxes() {
        val partial = HouseholdPictureEngine.HandoffConsent(
            sharePicture = true,
            shareContact = true,
            acknowledgeScope = false
        )
        assertFalse(HouseholdPictureEngine.isConsentValid(partial))
        val complete = partial.copy(acknowledgeScope = true)
        assertTrue(HouseholdPictureEngine.isConsentValid(complete))
    }

    @Test
    fun propertyUnderwriting_elmwoodBaselineAndDoeStressRunCleanly() {
        val elmwood = PropertyUnderwritingEngine.PROPERTIES.first()
        val input = PropertyUnderwritingEngine.UnderwritingInput(
            price = elmwood.price,
            rent = elmwood.rent,
            downPct = elmwood.downPct,
            rate = elmwood.rate,
            opexPct = elmwood.opexPct,
            rehab = elmwood.rehab,
            locationScore = elmwood.locationScore
        )
        val base = PropertyUnderwritingEngine.calcUW(input, elmwood.strategy)
        assertEquals(10, base.projection.size)
        assertTrue(base.capRate > 7.5 && base.capRate < 9.5)
        assertTrue(base.dscr > 1.2)

        val withKitchen = PropertyUnderwritingEngine.calcUW(input, elmwood.strategy, setOf("kitchen"))
        assertTrue(withKitchen.grossMo > base.grossMo)
        assertTrue(withKitchen.rehab > base.rehab)

        val doe = PropertyUnderwritingEngine.computeDOERuns(input, elmwood.strategy)
        assertEquals(8, doe.runs.size)
        assertTrue(doe.passCount in 0..8)

        val grid = PropertyUnderwritingEngine.dscrGrid(input, elmwood.strategy)
        assertEquals(5, grid.rows.size)
        assertTrue(grid.rows.all { it.cells.size == 5 })

        val score = PropertyUnderwritingEngine.scoreDeal(base, doe, elmwood.locationScore)
        assertTrue(score.score in 0..100)
        assertEquals(6, score.parts.size)
    }

    @Test
    fun calculationsEngine_taxAndAnnuityProduceConsistentEstimates() {
        val horizon = CalculationsEngine.compareIncome(600_000.0, 48_000.0, 20)
        assertEquals(30_000.0, horizon.annualDraw, 0.01)
        assertEquals(18_000.0, horizon.annualGap, 0.01)

        val annuity = CalculationsEngine.calculateAnnuity(
            principal = 300_000.0,
            deferralYears = 5,
            product = CalculationsEngine.AnnuityProduct.FIXED,
            jointLife = CalculationsEngine.JointLifeOption.REDUCED,
            colaRider = CalculationsEngine.ColaRider.NONE
        )
        assertTrue(annuity.monthlyIncome > 1000.0)
        assertEquals(annuity.monthlyIncome * 120.0, annuity.tenYearTotal, 0.01)

        val tax = CalculationsEngine.calculateFederalTax(
            filingStatus = CalculationsEngine.FilingStatus.MARRIED,
            annualIncome = 280_000.0,
            contribution401k = 23_000.0,
            rothConversion = 0.0,
            capitalLossHarvest = 3_000.0,
            hsaContribution = 8_300.0,
            qcdAmount = 0.0
        )
        assertTrue(tax.niitApplies)
        assertTrue(tax.totalSavings > 0.0)
        assertTrue(tax.taxAfterStrategy < tax.baselineLiability)
    }

    @Test(expected = IllegalStateException::class)
    fun workflowEngine_blocksInProgressWithoutAuthorization() {
        val action = WorkflowEngine.sampleActions.first() // ANALYZE_CHOICES
        val ready = WorkflowEngine.transition(action, WorkflowEngine.PlanningStage.READY_FOR_REVIEW, "")
        val waiting = WorkflowEngine.transition(ready, WorkflowEngine.PlanningStage.WAITING_FOR_APPROVAL, "")
        WorkflowEngine.transition(waiting, WorkflowEngine.PlanningStage.IN_PROGRESS, "")
    }

    @Test
    fun workflowEngine_completesWithSeparateAuthorizationAndEvidence() {
        val action = WorkflowEngine.sampleActions.first()
        val ready = WorkflowEngine.transition(action, WorkflowEngine.PlanningStage.READY_FOR_REVIEW, "")
        val waiting = WorkflowEngine.transition(ready, WorkflowEngine.PlanningStage.WAITING_FOR_APPROVAL, "")
        val authorized = WorkflowEngine.authorizeDemo(waiting, confirmed = true)
        val inProgress = WorkflowEngine.transition(authorized, WorkflowEngine.PlanningStage.IN_PROGRESS, "")
        val complete = WorkflowEngine.transition(
            inProgress,
            WorkflowEngine.PlanningStage.VERIFIED_COMPLETE,
            "Reviewed horizon options with planner."
        )
        assertEquals(WorkflowEngine.PlanningStage.VERIFIED_COMPLETE, complete.stage)
        assertTrue(complete.authorized)
    }

    @Test
    fun advisorEngine_redactsPiiBlocksDisallowedClaimsAndSumsShapTo10000Bps() {
        val blocked = AdvisorEngine.evaluateDraft(
            "Reach me at advisor@example.com or 555-123-4567 (SSN 123-45-6789) for a guaranteed return."
        )
        assertFalse(blocked.allowed)
        assertEquals(3, blocked.piiRedactedCount)
        assertTrue(blocked.redactedText.contains("[REDACTED_EMAIL]"))
        assertTrue(blocked.redactedText.contains("[REDACTED_PHONE]"))
        assertTrue(blocked.redactedText.contains("[REDACTED_SSN]"))
        assertEquals(10_000, blocked.shapSumBps)
        assertTrue(blocked.additivityVerified)

        val ok = AdvisorEngine.evaluateDraft("Review your 401k savings rate, fee discipline, and Roth tax bracket.")
        assertTrue(ok.allowed)
        assertEquals(10_000, ok.shapSumBps)
    }

    @Test
    fun advisorEngine_monteCarloAndDocumentScanWorkDeterministically() {
        val baseMc = AdvisorEngine.runRegimeMonteCarlo(regime = AdvisorEngine.MacroRegime.BASELINE)
        val shockMc = AdvisorEngine.runRegimeMonteCarlo(regime = AdvisorEngine.MacroRegime.TAIL_SHOCK)
        assertEquals(250, baseMc.pathsRun)
        assertTrue(baseMc.successProbabilityPct >= shockMc.successProbabilityPct)

        val scan = AdvisorEngine.scanDocument(
            "policy-summary.pdf",
            "Variable annuity with $250,000 balance, 1.45% M&E fee, and 7% surrender charge."
        )
        assertEquals("Insurance / Annuity Policy", scan.category)
        assertTrue(scan.riskFlags.any { it.severity == "HIGH" })
        assertTrue(scan.dollarAmounts.contains("$250,000"))
    }
}
