package com.example.ai

import com.example.data.preferences.ThemePolarity
import com.example.domain.engine.AdvisorEngine
import com.example.domain.engine.Formatters
import com.example.domain.engine.HouseholdPictureEngine
import com.example.domain.engine.PropertyUnderwritingEngine
import com.example.ui.state.AdvisorUiState
import com.example.ui.state.AppDestination
import com.example.ui.state.InsightsUiState
import com.example.ui.state.PlanningUiState

sealed interface AgentRequestState {
    data object Idle : AgentRequestState
    data object Loading : AgentRequestState
    data class Streaming(val streamedChars: Int) : AgentRequestState
    data class Success(val lastModelUsed: String) : AgentRequestState
    data class Error(val message: String) : AgentRequestState
}

enum class AgentActionType {
    NAVIGATE,
    SET_THEME,
    SET_TEACH_ME,
    UPDATE_HOUSEHOLD,
    RESET_HOUSEHOLD,
    SELECT_PROPERTY,
    SET_INSIGHTS_STRATEGY,
    TOGGLE_RENOVATION_LEVER,
    UPDATE_INSIGHTS_INPUTS,
    OPEN_PLANNING_CALCULATOR,
    UPDATE_HORIZON,
    CAPTURE_HORIZON_ACTION,
    UPDATE_TAX_INPUTS,
    ADD_WORKFLOW_ACTION,
    RUN_REGIME_STRESS,
    LOAD_CRM_HOUSEHOLD,
    RUN_GUARD_EVAL,
    OPTIMIZE_RENOVATION_BUNDLE,
    VERIFY_ATTESTATION_RECEIPT,
    SIMULATE_SMART_ESCALATION
}

data class AgentActionCommand(
    val command: AgentActionType,
    val summary: String,
    val targetScreen: String? = null,
    val themeId: String? = null,
    val teachMeEnabled: Boolean? = null,
    val propertyId: String? = null,
    val strategyId: String? = null,
    val leverId: String? = null,
    val calculatorTab: String? = null,
    val regimeId: String? = null,
    val householdId: String? = null,
    val actionTitle: String? = null,
    val actionCategory: String? = null,
    val guardDraft: String? = null,
    val age: Int? = null,
    val retireAge: Int? = null,
    val investableAssets: Double? = null,
    val annualIncome: Double? = null,
    val annualSpending: Double? = null,
    val guaranteedIncome: Double? = null,
    val lifeCover: Double? = null,
    val debts: Double? = null,
    val riskTolerance: Int? = null,
    val price: Double? = null,
    val rent: Double? = null,
    val downPct: Double? = null,
    val rate: Double? = null,
    val opexPct: Double? = null,
    val rehab: Double? = null,
    val horizonAssets: Double? = null,
    val horizonSpending: Double? = null,
    val horizonYears: Int? = null,
    val taxIncome: Double? = null,
    val tax401k: Double? = null,
    val taxHsa: Double? = null,
    val taxRothConv: Double? = null,
    val renovationBudgetCap: Double? = null,
    val demographicCohortId: String? = null,
    val smartRaiseCommitPct: Double? = null
)

data class ParsedAgentReply(
    val reply: String,
    val teachingPoint: String?,
    val actions: List<AgentActionCommand>
)

data class AgentChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val teachingPoint: String? = null,
    val actions: List<AgentActionCommand> = emptyList(),
    val appliedActionCount: Int = 0,
    val applied: Boolean = false,
    val modelUsed: String? = null
)

object AgentPersonaCatalog {

    val DEFAULT_PERSONA = """
You are the Fiduciary OS Educator & Automation Copilot inside the AUCTUM Android workspace.
Voice & Persona:
- Calm, plain-English, transparent, math-first fiduciary educator (never salesy, never vague).
- Strictly educational & illustrative: explain formulas, assumptions, and trade-offs honestly, and explicitly note when any figure is an illustrative planning estimate rather than investment, tax, legal, or insurance advice.
- Never promise guaranteed returns or tell the user to buy/sell a specific security or policy.
Capabilities:
1. Page & Function Mastery: Always ground answers in the screen the user is currently viewing, explaining what every metric, gauge, stress test, and button does.
2. Live Feature Automation: When the user asks to model a "what-if", switch workspaces, change theme polarity, toggle Teach Me, run property stress tests, select deals/renovation levers, update tax/horizon calculators, add Next Steps actions, or run the Guard/Monte Carlo engine, populate the `actions` array cleanly so the app updates in real time.
3. Precision: Only emit `actions` that genuinely match the user's request; if the user only asks a question, leave `actions` empty and focus on teaching clearly.
    """.trimIndent()

    fun quickPromptsFor(destination: AppDestination): List<String> = when (destination) {
        AppDestination.GOALS -> listOf(
            "How should I prioritize Retirement vs House Down Payment?",
            "Explain required monthly pace vs planned contribution",
            "Take me to Planning tax calculator"
        )
        AppDestination.PORTAL -> listOf(
            "Explain this workspace & all 5 screens",
            "Switch finish to Machined Chrome",
            "Take me to Household and turn on Teach Me"
        )
        AppDestination.HOUSEHOLD -> listOf(
            "Explain my Readiness Score & Three Movements",
            "Simulate a +2% SMarT future-raise pre-commitment",
            "Turn on Teach Me and explain my tax window"
        )
        AppDestination.INSIGHTS -> listOf(
            "Rank cheapest high-ROI renovations under $25k",
            "Explain ACS demographic MOE & incentive savings",
            "Switch to Sunridge 4-plex Value-add"
        )
        AppDestination.PLANNING -> listOf(
            "Explain 2024 federal tax bracket savings",
            "Model $25k 401k + $15k Roth conversion",
            "Capture a 25-year horizon into Next Steps"
        )
        AppDestination.ADVISOR -> listOf(
            "Verify my offline Merkle attestation receipt",
            "Explain Wilson 95% CI & conformal bands on Tail Shock",
            "Load Alvarez household into Guard evaluator"
        )
    }

    fun buildLiveAppContext(
        currentDestination: AppDestination,
        polarity: ThemePolarity,
        teachMe: Boolean,
        householdInputs: HouseholdPictureEngine.HouseholdInputs,
        householdPicture: HouseholdPictureEngine.HouseholdPicture,
        insights: InsightsUiState,
        planning: PlanningUiState,
        advisor: AdvisorUiState
    ): String {
        val currentPageGuide = when (currentDestination) {
            AppDestination.GOALS -> """
                Active Screen: Goals (Financial Goals & Gemini Investment Tips)
                Functions on this screen: Define financial goals (Retirement, House Down Payment, Emergency Fund, Education, Custom) with target amounts, target dates, and planned monthly contributions stored in local memory; inspect the Goal Progress Bar Chart and per-goal Circular Progress Rings linked to manual saved-amount inputs; and generate personalized Gemini investment planning tips.
            """.trimIndent()
            AppDestination.PORTAL -> """
                Active Screen: Portal (AUCTUM Ecosystem Hub)
                Functions on this screen: Surface Finish Polarity switcher (Cobalt BGA, Machined Chrome, Dusk Gunmetal), surface navigation launch cards (Household, Insights, Planning, Advisor), and the Capability Value Map filterable by verdict (Adopt/Pilot/Defer) and target surface.
            """.trimIndent()
            AppDestination.HOUSEHOLD -> """
                Active Screen: Household (Personal Financial Picture + SMarT Behavioral Boost)
                Functions on this screen: Readiness Score ring (5 weighted parts: Readiness 40%, Income floor 25%, Cover 15%, Debt 10%, Posture 10%), 6 instrument wells, interactive sliders, SMarT future-raise pre-commitment simulator, Capability Mastery progress, risk posture control, Three Movements cards, Tax Window indicator, Teach Me educational drawer, Show Work formula & FNV-1a receipt drawer, ranked Next Moves, and unbundled 3-checkbox Advisor Handoff Consent.
            """.trimIndent()
            AppDestination.INSIGHTS -> """
                Active Screen: Insights (AUCTUM.Insights + ODASI Demographic & Renovation ROI Studio)
                Functions on this screen: Property selector (dallas-elmwood, austin-cedar, phoenix-sunridge, stpete-harbor), Strategy switcher (hold, brrrr/Value-add, str/Short-term), 6 underwriting sliders, ODASI 12-intervention Renovation ROI Ranker with ACS demographic MOE propagation, Federal/State/Municipal Incentive Miner (up to 25% net cost reduction), deterministic Zoning & Code Pre-Checker, 6-factor Deal Score, 10-year Equity/Cash/Loan projection chart, 8-run DOE stress test, and 5x5 DSCR sensitivity grid.
            """.trimIndent()
            AppDestination.PLANNING -> """
                Active Screen: Planning (Calculators & 6-Stage Next Steps Workflow)
                Functions on this screen: Two sub-modes — Calculators (Horizon comparison, Annuity income estimator, Life protection gap estimator, 2024 Federal Tax brackets) and Next steps (6 sequential planning stages: Gather information -> Analyze choices -> Ready for review -> Waiting for approval -> In progress -> Verified complete, with separate authorization & completion evidence gates).
            """.trimIndent()
            AppDestination.ADVISOR -> """
                Active Screen: Advisor (Command Center, Merkle Attestation & Conformal Stress)
                Functions on this screen: 3 tabs — Guard & SHAP (PII redaction, education-only claim screening, 10,000-bps SHAP attribution, SHA-256 receipt, Offline Merkle Attestation Chain Verifier), CRM Book (6 example households: harlow, alvarez, chen, patel, vance, reyes), and Regimes & Scan (250-path Macro Regime Monte Carlo with Wilson 95% CIs and distribution-free Conformal 90%/95% terminal bands + deterministic Document Risk Scanner).
            """.trimIndent()
        }

        val currentDeal = PropertyUnderwritingEngine.PROPERTIES.firstOrNull { it.id == insights.selectedPropertyId }
        val activeAction = planning.actions.firstOrNull { it.id == planning.selectedActionId }
        val selectedHousehold = AdvisorEngine.EXAMPLE_HOUSEHOLDS.firstOrNull { it.id == advisor.selectedHouseholdId }
        val renoPlan = insights.renovationPlan
        val mc = advisor.monteCarloResult

        return """
            === LIVE APP STATE SNAPSHOT ===
            $currentPageGuide
            Theme Polarity: ${polarity.label} (${polarity.id}) | Teach Me: $teachMe

            [Household State]
            Name: ${householdInputs.household}, Age: ${householdInputs.age}, RetireAge: ${householdInputs.retireAge}
            Assets: ${Formatters.money(householdInputs.investableAssets)}, Income: ${Formatters.money(householdInputs.annualIncome)}, Spending: ${Formatters.money(householdInputs.annualSpending)}
            Guaranteed Income: ${Formatters.money(householdInputs.guaranteedIncome)}, Life Cover: ${Formatters.money(householdInputs.lifeCover)}, Debts: ${Formatters.money(householdInputs.debts)}, Risk Tolerance: ${householdInputs.riskTolerance}/10
            Derived Picture -> NetWorth: ${Formatters.money(householdPicture.netWorth)}, Readiness: ${householdPicture.readinessPct.toInt()}%, Floor Covers: ${householdPicture.floorCoversPct.toInt()}%, Cover: ${householdPicture.coverPct.toInt()}%, Monthly Gap: ${Formatters.money(householdPicture.monthlyGap)}, Score: ${householdPicture.riskScore}/100 (${householdPicture.riskLabel}), Tax Window: ${householdPicture.taxWindow.label}

            [Insights Studio State]
            Selected Property: ${currentDeal?.shortName ?: insights.selectedPropertyId} (${insights.selectedPropertyId}), Strategy: ${insights.strategy.id} (${insights.strategy.label})
            Inputs -> Price: ${Formatters.money(insights.input.price)}, Rent: ${Formatters.money(insights.input.rent)}/mo, Down: ${insights.input.downPct}%, Rate: ${insights.input.rate}%, OpEx: ${insights.input.opexPct}%, Rehab: ${Formatters.money(insights.input.rehab)}
            Active Levers: ${insights.selectedLevers.joinToString().ifEmpty { "None" }}
            ODASI Plan -> Cohort: ${renoPlan.targetCohort.label}, BudgetCap: ${Formatters.money(renoPlan.budgetCap)}, Selected: ${renoPlan.selectedBundle.size} items, NetCost: ${Formatters.money(renoPlan.totalNetCost)} (Incentives -${Formatters.money(renoPlan.totalIncentiveSavings)}), EstRentGain: +${Formatters.money(renoPlan.combinedMonthlyRentGain)}/mo, Payback: ${"%.1f".format(renoPlan.combinedPaybackMonths)} mo
            Derived -> CapRate: ${Formatters.pct(insights.result.capRate)}, DSCR: ${Formatters.ratio(insights.result.dscr)}, Monthly CF: ${Formatters.money(insights.result.mCf)}, DOE Pass: ${insights.doe.passCount}/8, Deal Score: ${insights.score.score}/100 (${insights.score.verdict})

            [Planning State]
            SubMode: ${planning.subMode.label}, CalculatorTab: ${planning.calculatorTab.label}
            Horizon -> Assets: ${Formatters.money(planning.horizonAssets)}, Spending: ${Formatters.money(planning.horizonSpending)}, Years: ${planning.horizonYears}, Draw: ${Formatters.money(planning.horizonResult.annualDraw)}/yr, Gap: ${Formatters.money(planning.horizonResult.annualGap)}/yr
            2024 Tax -> Status: ${planning.taxStatus.label}, Income: ${Formatters.money(planning.taxIncome)}, 401k: ${Formatters.money(planning.tax401k)}, HSA: ${Formatters.money(planning.taxHsa)}, RothConv: ${Formatters.money(planning.taxRothConv)}, Savings: ${Formatters.money(planning.taxResult.totalSavings)}, Effective: ${Formatters.pct(planning.taxResult.effectiveRatePct)}
            Selected Workflow Action: ${activeAction?.title ?: "None"} (Stage: ${activeAction?.stage?.label ?: "-"}, Authorized: ${activeAction?.authorized ?: false})

            [Advisor State]
            Active Tab: ${advisor.tab.label}, Guard Allowed: ${advisor.guardResult.allowed}, Redactions: ${advisor.guardResult.piiRedactedCount}, Receipt: ${advisor.guardResult.receiptId}
            Merkle Attestation Chain: ${advisor.attestationChain.size} receipt(s), Latest Verified: ${advisor.latestVerification?.valid ?: false}
            Selected CRM Household: ${selectedHousehold?.name ?: advisor.selectedHouseholdId} (${selectedHousehold?.trigger ?: ""})
            Monte Carlo -> Regime: ${advisor.selectedRegime.label}, Survival: ${Formatters.pct(mc.successProbabilityPct)} [95% Wilson CI: ${"%.1f".format(mc.wilson95.lowPct)}%-${"%.1f".format(mc.wilson95.highPct)}%], P50 Terminal: ${Formatters.money(mc.p50TerminalBalance)}, Conformal 90%: [${Formatters.money(mc.conformalTerminalBand.low90)}..${Formatters.money(mc.conformalTerminalBand.high90)}]
        """.trimIndent()
    }
}
