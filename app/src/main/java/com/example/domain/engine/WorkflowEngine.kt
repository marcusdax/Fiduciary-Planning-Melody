package com.example.domain.engine

/**
 * Pure Kotlin port of fiduciary-os/frontend/src/workflow.ts.
 * Sequential 6-stage action board with explicit planning authorization and completion evidence gates.
 */
object WorkflowEngine {

    enum class PlanningStage(val label: String, val stepNumber: Int) {
        GATHER_INFO("Gather information", 1),
        ANALYZE_CHOICES("Analyze choices", 2),
        READY_FOR_REVIEW("Ready for review", 3),
        WAITING_FOR_APPROVAL("Waiting for approval", 4),
        IN_PROGRESS("In progress", 5),
        VERIFIED_COMPLETE("Verified complete", 6);

        fun next(): PlanningStage? = entries.getOrNull(ordinal + 1)
    }

    data class ComparisonSnapshot(
        val assets: Double,
        val spending: Double,
        val years: Int,
        val annualDraw: Double,
        val annualGap: Double
    )

    data class PlanningAction(
        val id: String,
        val title: String,
        val outcome: String,
        val owner: String,
        val category: String,
        val stage: PlanningStage,
        val authorized: Boolean,
        val source: String,
        val assumptions: String,
        val alternatives: String,
        val costs: String,
        val reviewDate: String,
        val evidence: String,
        val history: List<String>,
        val comparisonSnapshot: ComparisonSnapshot? = null
    )

    val sampleActions = listOf(
        PlanningAction(
            id = "income",
            title = "Compare planning horizons",
            outcome = "See how the assumed horizon changes a simple annual draw.",
            owner = "You and your planning team",
            category = "INCOME",
            stage = PlanningStage.ANALYZE_CHOICES,
            authorized = false,
            source = "Illustrative household estimates; not verified",
            assumptions = "Annual spending stays level. No taxes, growth, inflation, fees, or Social Security modeled.",
            alternatives = "Retire later, adjust spending, or review other income sources.",
            costs = "No product has been selected. Any future fees and conflicts need separate disclosure.",
            reviewDate = "",
            evidence = "",
            history = listOf("Example record created; no client recommendation or authorization exists.")
        ),
        PlanningAction(
            id = "protection",
            title = "Confirm your protection needs",
            outcome = "Identify gaps before comparing coverage.",
            owner = "You",
            category = "PROTECTION",
            stage = PlanningStage.GATHER_INFO,
            authorized = false,
            source = "No policy documents connected",
            assumptions = "Existing coverage and premiums are unknown.",
            alternatives = "Review current coverage, seek qualified advice, or defer a product decision.",
            costs = "Premiums, exclusions, surrender charges, and compensation are not yet known.",
            reviewDate = "",
            evidence = "",
            history = listOf("Example record created.")
        ),
        PlanningAction(
            id = "legacy",
            title = "Review beneficiary information",
            outcome = "Prepare questions for your estate professional.",
            owner = "You and your estate professional",
            category = "LEGACY",
            stage = PlanningStage.READY_FOR_REVIEW,
            authorized = false,
            source = "Illustrative checklist; no estate documents reviewed",
            assumptions = "Ownership, jurisdiction, and beneficiary designations need confirmation.",
            alternatives = "Review existing designations and coordinate changes with qualified counsel.",
            costs = "Legal fees and tax consequences require professional review.",
            reviewDate = "",
            evidence = "",
            history = listOf("Example checklist prepared; not legal advice.")
        )
    )

    fun transition(action: PlanningAction, target: PlanningStage, evidence: String): PlanningAction {
        require(target.ordinal == action.stage.ordinal + 1) {
            "Move one step at a time so review and authorization are not skipped."
        }
        if (target == PlanningStage.IN_PROGRESS && !action.authorized) {
            throw IllegalStateException("Record demo authorization separately before starting follow-through.")
        }
        if (target == PlanningStage.VERIFIED_COMPLETE && !action.authorized) {
            throw IllegalStateException("Record demo authorization before completing this sample action.")
        }
        if (target == PlanningStage.VERIFIED_COMPLETE && evidence.isBlank()) {
            throw IllegalStateException("Add completion evidence before marking this action complete.")
        }
        val entry = when (target) {
            PlanningStage.IN_PROGRESS -> "Demo follow-through started; no real action is authorized or executed."
            PlanningStage.VERIFIED_COMPLETE -> "Demo completion evidence: ${evidence.trim()}"
            else -> "Demo status changed to ${target.label}."
        }
        return action.copy(
            stage = target,
            evidence = if (target == PlanningStage.VERIFIED_COMPLETE) evidence.trim() else action.evidence,
            history = action.history + entry
        )
    }

    fun authorizeDemo(action: PlanningAction, confirmed: Boolean): PlanningAction {
        require(action.stage == PlanningStage.WAITING_FOR_APPROVAL && confirmed) {
            "Confirm the specific sample action while waiting for approval."
        }
        return action.copy(
            authorized = true,
            history = action.history + "Demo planning authorization recorded separately; no real action is authorized."
        )
    }

    fun scheduleReview(action: PlanningAction, date: String): PlanningAction {
        val trimmed = date.trim()
        if (trimmed.isNotEmpty()) {
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) {
                "Use YYYY-MM-DD format for the sample review date."
            }
        }
        if (trimmed == action.reviewDate) return action
        val entry = if (trimmed.isNotEmpty()) {
            "Sample review date set to $trimmed; status and authorization unchanged."
        } else {
            "Sample review date cleared; status and authorization unchanged."
        }
        return action.copy(reviewDate = trimmed, history = action.history + entry)
    }

    fun createComparisonAction(
        id: String,
        assets: Double,
        spending: Double,
        years: Int
    ): PlanningAction {
        val result = CalculationsEngine.compareIncome(assets, spending, years)
        return sampleActions[0].copy(
            id = id,
            title = "Horizon check (${years}y · ${Formatters.money(assets)})",
            stage = PlanningStage.ANALYZE_CHOICES,
            authorized = false,
            evidence = "",
            reviewDate = "",
            source = "Editable example inputs captured for this sample discussion; not verified account data.",
            comparisonSnapshot = ComparisonSnapshot(
                assets = assets,
                spending = spending,
                years = years,
                annualDraw = result.annualDraw,
                annualGap = result.annualGap
            ),
            history = listOf(
                "New sample discussion created from captured inputs. Annual draw ${Formatters.money(result.annualDraw)}, gap ${Formatters.money(result.annualGap)}."
            )
        )
    }

    fun createCustomAction(id: String, title: String, category: String): PlanningAction {
        val cleanTitle = title.trim().ifBlank { "Custom planning step" }
        return PlanningAction(
            id = id,
            title = cleanTitle,
            outcome = "Track assumptions, alternatives, and completion evidence on the planning record.",
            owner = "You and your planning team",
            category = category,
            stage = PlanningStage.GATHER_INFO,
            authorized = false,
            source = "Manually added planning item; illustrative record.",
            assumptions = "Confirm underlying balances, costs, and tax rules before review.",
            alternatives = "Defer action or review alternative strategies with a licensed advisor.",
            costs = "No product selected; fees and conflicts require separate disclosure.",
            reviewDate = "",
            evidence = "",
            history = listOf("Planning item added to record.")
        )
    }
}
