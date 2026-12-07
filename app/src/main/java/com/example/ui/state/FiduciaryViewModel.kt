package com.example.ui.state

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AgentActionCommand
import com.example.ai.AgentActionType
import com.example.ai.AgentChatMessage
import com.example.ai.AgentPersonaCatalog
import com.example.ai.AgentRequestState
import com.example.ai.FiduciaryAiRepository
import com.example.ai.GoalsAiRepository
import com.example.data.preferences.HouseholdPreferencesStore
import com.example.data.preferences.ThemePolarity
import com.example.domain.engine.Formatters
import com.example.domain.engine.PreferredCurrency
import com.example.domain.engine.AdvisorEngine
import com.example.domain.engine.AdvisorEngine.CrmHousehold
import com.example.domain.engine.AdvisorEngine.DocumentScanResult
import com.example.domain.engine.AdvisorEngine.GuardEvaluationResult
import com.example.domain.engine.AdvisorEngine.MacroRegime
import com.example.domain.engine.AdvisorEngine.RegimeMonteCarloResult
import com.example.domain.engine.CalculationsEngine
import com.example.domain.engine.CalculationsEngine.AnnuityProduct
import com.example.domain.engine.CalculationsEngine.AnnuityResult
import com.example.domain.engine.CalculationsEngine.ColaRider
import com.example.domain.engine.CalculationsEngine.FederalTaxResult
import com.example.domain.engine.CalculationsEngine.FilingStatus
import com.example.domain.engine.CalculationsEngine.HealthClass
import com.example.domain.engine.CalculationsEngine.HorizonComparison
import com.example.domain.engine.CalculationsEngine.JointLifeOption
import com.example.domain.engine.CalculationsEngine.LifeProtectionResult
import com.example.domain.engine.CalculationsEngine.LifeTerm
import com.example.domain.engine.HouseholdPictureEngine
import com.example.domain.engine.HouseholdPictureEngine.ConsentRetention
import com.example.domain.engine.HouseholdPictureEngine.HandoffConsent
import com.example.domain.engine.HouseholdPictureEngine.HouseholdInputs
import com.example.domain.engine.HouseholdPictureEngine.HouseholdPicture
import com.example.domain.engine.PropertyUnderwritingEngine
import com.example.domain.engine.PropertyUnderwritingEngine.DealScore
import com.example.domain.engine.PropertyUnderwritingEngine.DoeSummary
import com.example.domain.engine.PropertyUnderwritingEngine.DscrGrid
import com.example.domain.engine.PropertyUnderwritingEngine.PortfolioTotals
import com.example.domain.engine.PropertyUnderwritingEngine.PropertyDeal
import com.example.domain.engine.PropertyUnderwritingEngine.StrategyId
import com.example.domain.engine.PropertyUnderwritingEngine.UnderwritingInput
import com.example.domain.engine.PropertyUnderwritingEngine.UnderwritingResult
import com.example.domain.engine.BehavioralBoostEngine
import com.example.domain.engine.FiduciaryAttestationEngine
import com.example.domain.engine.FiduciaryAttestationEngine.FiduciaryAttestationBundle
import com.example.domain.engine.FiduciaryAttestationEngine.VerificationResult
import com.example.domain.engine.RenovationRoiEngine
import com.example.domain.engine.RenovationRoiEngine.DemographicCohort
import com.example.domain.engine.RenovationRoiEngine.RenovationOptimizationPlan
import com.example.domain.engine.WorkflowEngine
import com.example.domain.engine.WorkflowEngine.PlanningAction
import com.example.domain.engine.WorkflowEngine.PlanningStage
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val route: String, val label: String) {
    GOALS("goals", "Goals"),
    PORTAL("portal", "Portal"),
    HOUSEHOLD("household", "Household"),
    INSIGHTS("insights", "Insights"),
    PLANNING("planning", "Planning"),
    ADVISOR("advisor", "Advisor")
}

enum class PlanningSubMode(val label: String) {
    CALCULATORS("Calculators"),
    NEXT_STEPS("Next steps")
}

enum class CalculatorTab(val label: String) {
    HORIZON("Horizon"),
    ANNUITY("Annuity"),
    PROTECTION("Protection"),
    TAX("2024 Tax")
}

enum class AdvisorTab(val label: String) {
    GUARD("Guard & SHAP"),
    CRM("CRM Book"),
    STRESS("Regimes & Scan")
}

data class InsightsUiState(
    val selectedPropertyId: String = PropertyUnderwritingEngine.PROPERTIES.first().id,
    val input: UnderwritingInput = PropertyUnderwritingEngine.PROPERTIES.first().let {
        UnderwritingInput(it.price, it.rent, it.downPct, it.rate, it.opexPct, it.rehab, it.locationScore)
    },
    val strategy: StrategyId = PropertyUnderwritingEngine.PROPERTIES.first().strategy,
    val selectedLevers: Set<String> = emptySet(),
    val result: UnderwritingResult = PropertyUnderwritingEngine.calcUW(
        PropertyUnderwritingEngine.PROPERTIES.first().let {
            UnderwritingInput(it.price, it.rent, it.downPct, it.rate, it.opexPct, it.rehab, it.locationScore)
        },
        PropertyUnderwritingEngine.PROPERTIES.first().strategy
    ),
    val doe: DoeSummary = PropertyUnderwritingEngine.computeDOERuns(
        PropertyUnderwritingEngine.PROPERTIES.first().let {
            UnderwritingInput(it.price, it.rent, it.downPct, it.rate, it.opexPct, it.rehab, it.locationScore)
        },
        PropertyUnderwritingEngine.PROPERTIES.first().strategy
    ),
    val dscrGrid: DscrGrid = PropertyUnderwritingEngine.dscrGrid(
        PropertyUnderwritingEngine.PROPERTIES.first().let {
            UnderwritingInput(it.price, it.rent, it.downPct, it.rate, it.opexPct, it.rehab, it.locationScore)
        },
        PropertyUnderwritingEngine.PROPERTIES.first().strategy
    ),
    val score: DealScore = PropertyUnderwritingEngine.scoreDeal(
        PropertyUnderwritingEngine.calcUW(
            PropertyUnderwritingEngine.PROPERTIES.first().let {
                UnderwritingInput(it.price, it.rent, it.downPct, it.rate, it.opexPct, it.rehab, it.locationScore)
            },
            PropertyUnderwritingEngine.PROPERTIES.first().strategy
        ),
        PropertyUnderwritingEngine.computeDOERuns(
            PropertyUnderwritingEngine.PROPERTIES.first().let {
                UnderwritingInput(it.price, it.rent, it.downPct, it.rate, it.opexPct, it.rehab, it.locationScore)
            },
            PropertyUnderwritingEngine.PROPERTIES.first().strategy
        ),
        PropertyUnderwritingEngine.PROPERTIES.first().locationScore
    ),
    val portfolioTotals: PortfolioTotals = PropertyUnderwritingEngine.portfolioTotals(
        PropertyUnderwritingEngine.PROPERTIES.map { p ->
            PropertyUnderwritingEngine.calcUW(
                UnderwritingInput(p.price, p.rent, p.downPct, p.rate, p.opexPct, p.rehab, p.locationScore),
                p.strategy
            )
        }
    ),
    val renovationBudgetCap: Double = 25_000.0,
    val selectedCohort: DemographicCohort = RenovationRoiEngine.profileForMarket(
        PropertyUnderwritingEngine.PROPERTIES.first().marketId
    ).dominantCohort,
    val renovationPlan: RenovationOptimizationPlan = RenovationRoiEngine.optimizeRenovationBundle(
        marketId = PropertyUnderwritingEngine.PROPERTIES.first().marketId,
        baseMonthlyRent = PropertyUnderwritingEngine.PROPERTIES.first().rent,
        budgetCap = 25_000.0
    )
)

data class PlanningUiState(
    val subMode: PlanningSubMode = PlanningSubMode.CALCULATORS,
    val calculatorTab: CalculatorTab = CalculatorTab.HORIZON,
    // Horizon
    val horizonAssets: Double = 600_000.0,
    val horizonSpending: Double = 48_000.0,
    val horizonYears: Int = 25,
    val horizonResult: HorizonComparison = CalculationsEngine.compareIncome(600_000.0, 48_000.0, 25),
    // Annuity
    val annuityPrincipal: Double = 250_000.0,
    val annuityDeferral: Int = 5,
    val annuityProduct: AnnuityProduct = AnnuityProduct.FIXED,
    val annuityJoint: JointLifeOption = JointLifeOption.NO,
    val annuityCola: ColaRider = ColaRider.NONE,
    val annuityResult: AnnuityResult = CalculationsEngine.calculateAnnuity(
        250_000.0, 5, AnnuityProduct.FIXED, JointLifeOption.NO, ColaRider.NONE
    ),
    // Life Protection
    val lifeAge: Int = 44,
    val lifeIncome: Double = 148_000.0,
    val lifeExisting: Double = 650_000.0,
    val lifeTerm: LifeTerm = LifeTerm.Y20,
    val lifeHealth: HealthClass = HealthClass.PREFERRED,
    val lifeFemale: Boolean = false,
    val lifeTobacco: Boolean = false,
    val lifeResult: LifeProtectionResult = CalculationsEngine.calculateLifeProtection(
        44, 148_000.0, 650_000.0, LifeTerm.Y20, HealthClass.PREFERRED, false, false
    ),
    // Federal Tax
    val taxStatus: FilingStatus = FilingStatus.MARRIED,
    val taxIncome: Double = 185_000.0,
    val tax401k: Double = 23_000.0,
    val taxHsa: Double = 4_150.0,
    val taxRothConv: Double = 15_000.0,
    val taxLossHarvest: Double = 3_000.0,
    val taxQcd: Double = 0.0,
    val taxResult: FederalTaxResult = CalculationsEngine.calculateFederalTax(
        FilingStatus.MARRIED, 185_000.0, 23_000.0, 15_000.0, 3_000.0, 4_150.0, 0.0
    ),
    // Workflow
    val actions: List<PlanningAction> = WorkflowEngine.sampleActions,
    val selectedActionId: String = WorkflowEngine.sampleActions.first().id,
    val workflowNotice: String = ""
)

data class AdvisorUiState(
    val tab: AdvisorTab = AdvisorTab.GUARD,
    val guardDraft: String =
        "Educational review for client@example.com: compare increasing 401(k) savings rate, lowering index expense ratios, and tax-deferred compounding.",
    val guardResult: GuardEvaluationResult = AdvisorEngine.evaluateDraft(
        "Educational review for client@example.com: compare increasing 401(k) savings rate, lowering index expense ratios, and tax-deferred compounding."
    ),
    val selectedHouseholdId: String = AdvisorEngine.EXAMPLE_HOUSEHOLDS.first().id,
    val crmScreenMessage: String = "",
    val selectedRegime: MacroRegime = MacroRegime.STAGFLATION,
    val monteCarloPortfolio: Double = 750_000.0,
    val monteCarloWithdrawal: Double = 40_000.0,
    val monteCarloResult: RegimeMonteCarloResult = AdvisorEngine.runRegimeMonteCarlo(
        750_000.0, 40_000.0, 25, MacroRegime.STAGFLATION
    ),
    val docFilename: String = "variable-annuity-statement.pdf",
    val docText: String =
        "Policy #VA-44810 balance $320,000. Includes 6.5% surrender charge schedule and 1.25% M&E fee with revenue sharing disclosure.",
    val docScanResult: DocumentScanResult = AdvisorEngine.scanDocument(
        "variable-annuity-statement.pdf",
        "Policy #VA-44810 balance $320,000. Includes 6.5% surrender charge schedule and 1.25% M&E fee with revenue sharing disclosure."
    ),
    val attestationChain: List<FiduciaryAttestationBundle> = listOf(
        FiduciaryAttestationEngine.attestAnalysis(
            analysisType = FiduciaryAttestationEngine.AnalysisType.MONTE_CARLO_RUN,
            params = mapOf(
                "portfolio" to 750_000.0,
                "withdrawal" to 40_000.0,
                "years" to 25,
                "regime" to MacroRegime.STAGFLATION.id
            ),
            results = mapOf(
                "regime" to MacroRegime.STAGFLATION.id,
                "paths" to 250
            ),
            chainPrevHash = "GENESIS",
            timestampEpochMs = 1_760_000_000_000L
        )
    ),
    val latestVerification: VerificationResult? = null,
    val chainIntegrityValid: Boolean = true
)

class FiduciaryViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsStore = HouseholdPreferencesStore(application.applicationContext)
    private val aiRepository = FiduciaryAiRepository()
    private val aiHistory = mutableListOf<Content>()

    private val _polarity = MutableStateFlow(ThemePolarity.COBALT)
    val polarity: StateFlow<ThemePolarity> = _polarity.asStateFlow()

    private val _currency = MutableStateFlow(PreferredCurrency.USD)
    val currency: StateFlow<PreferredCurrency> = _currency.asStateFlow()

    init {
        viewModelScope.launch {
            prefsStore.polarityFlow.collect { saved -> _polarity.value = saved }
        }
        viewModelScope.launch {
            prefsStore.currencyFlow.collect { saved ->
                Formatters.activeCurrency = saved
                _currency.value = saved
            }
        }
    }

    val teachMe: StateFlow<Boolean> = prefsStore.teachMeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val agentPersona: StateFlow<String?> = prefsStore.agentPersonaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val agentAutoApply: StateFlow<Boolean> = prefsStore.agentAutoApplyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val householdInputs: StateFlow<HouseholdInputs> = prefsStore.householdInputsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HouseholdPictureEngine.DEFAULT_INPUTS)

    private val _handoffConsent = MutableStateFlow(HandoffConsent())
    val handoffConsent: StateFlow<HandoffConsent> = _handoffConsent.asStateFlow()

    private val _handoffRef = MutableStateFlow<String?>(null)
    val handoffRef: StateFlow<String?> = _handoffRef.asStateFlow()

    private val _smartRaiseCommitPct = MutableStateFlow(2.0)
    val smartRaiseCommitPct: StateFlow<Double> = _smartRaiseCommitPct.asStateFlow()

    private val _hasSimulatedSmart = MutableStateFlow(false)
    val hasSimulatedSmart: StateFlow<Boolean> = _hasSimulatedSmart.asStateFlow()

    private val _hasOptimizedRenovation = MutableStateFlow(false)
    val hasOptimizedRenovation: StateFlow<Boolean> = _hasOptimizedRenovation.asStateFlow()

    private val _hasVerifiedAttestation = MutableStateFlow(false)
    val hasVerifiedAttestation: StateFlow<Boolean> = _hasVerifiedAttestation.asStateFlow()

    fun setSmartRaiseCommitPct(pct: Double) {
        _smartRaiseCommitPct.value = pct.coerceIn(0.0, 5.0)
        if (pct > 0.0) _hasSimulatedSmart.value = true
    }

    private val _insights = MutableStateFlow(InsightsUiState())
    val insights: StateFlow<InsightsUiState> = _insights.asStateFlow()

    private val _planning = MutableStateFlow(PlanningUiState())
    val planning: StateFlow<PlanningUiState> = _planning.asStateFlow()

    private val _advisor = MutableStateFlow(AdvisorUiState())
    val advisor: StateFlow<AdvisorUiState> = _advisor.asStateFlow()

    private val _portalVerdictFilter = MutableStateFlow("All")
    val portalVerdictFilter: StateFlow<String> = _portalVerdictFilter.asStateFlow()

    private val _portalSurfaceFilter = MutableStateFlow("All")
    val portalSurfaceFilter: StateFlow<String> = _portalSurfaceFilter.asStateFlow()

    private val _currentDestination = MutableStateFlow(AppDestination.PORTAL)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _pendingNavigation = MutableStateFlow<AppDestination?>(null)
    val pendingNavigation: StateFlow<AppDestination?> = _pendingNavigation.asStateFlow()

    private val _agentSheetOpen = MutableStateFlow(false)
    val agentSheetOpen: StateFlow<Boolean> = _agentSheetOpen.asStateFlow()

    private val _agentState = MutableStateFlow<AgentRequestState>(AgentRequestState.Idle)
    val agentState: StateFlow<AgentRequestState> = _agentState.asStateFlow()

    private val _agentMessages = MutableStateFlow<List<AgentChatMessage>>(emptyList())
    val agentMessages: StateFlow<List<AgentChatMessage>> = _agentMessages.asStateFlow()

    fun setPolarity(polarity: ThemePolarity) {
        _polarity.value = polarity
        viewModelScope.launch { prefsStore.savePolarity(polarity) }
    }

    fun setCurrency(currency: PreferredCurrency) {
        Formatters.activeCurrency = currency
        _currency.value = currency
        viewModelScope.launch { prefsStore.saveCurrency(currency) }
    }

    fun setTeachMe(enabled: Boolean) {
        viewModelScope.launch { prefsStore.saveTeachMe(enabled) }
    }

    fun setCurrentDestination(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun consumePendingNavigation() {
        _pendingNavigation.value = null
    }

    fun setAgentSheetOpen(open: Boolean) {
        _agentSheetOpen.value = open
    }

    fun saveAgentPersona(persona: String) {
        viewModelScope.launch { prefsStore.saveAgentPersona(persona.trim()) }
    }

    fun resetAgentPersona() {
        viewModelScope.launch { prefsStore.saveAgentPersona("") }
    }

    fun setAgentAutoApply(enabled: Boolean) {
        viewModelScope.launch { prefsStore.saveAgentAutoApply(enabled) }
    }

    fun clearAgentConversation() {
        aiHistory.clear()
        _agentMessages.value = emptyList()
        _agentState.value = AgentRequestState.Idle
    }

    fun setPortalVerdictFilter(verdict: String) {
        _portalVerdictFilter.value = verdict
    }

    fun setPortalSurfaceFilter(surface: String) {
        _portalSurfaceFilter.value = surface
    }

    fun buildHouseholdPicture(inputs: HouseholdInputs): HouseholdPicture =
        HouseholdPictureEngine.buildPicture(inputs)

    fun updateHouseholdInputs(transform: (HouseholdInputs) -> HouseholdInputs) {
        val next = HouseholdPictureEngine.clampInputs(transform(householdInputs.value))
        viewModelScope.launch { prefsStore.saveHouseholdInputs(next) }
    }

    fun resetHouseholdToSample() {
        viewModelScope.launch { prefsStore.saveHouseholdInputs(HouseholdPictureEngine.DEFAULT_INPUTS) }
    }

    fun updateHandoffConsent(
        sharePicture: Boolean? = null,
        shareContact: Boolean? = null,
        acknowledgeScope: Boolean? = null,
        retention: ConsentRetention? = null
    ) {
        _handoffConsent.update { c ->
            c.copy(
                sharePicture = sharePicture ?: c.sharePicture,
                shareContact = shareContact ?: c.shareContact,
                acknowledgeScope = acknowledgeScope ?: c.acknowledgeScope,
                retention = retention ?: c.retention
            )
        }
    }

    fun submitHandoffRequest(picture: HouseholdPicture) {
        if (HouseholdPictureEngine.isConsentValid(_handoffConsent.value)) {
            val receipt = HouseholdPictureEngine.pictureReceipt(picture)
            _handoffRef.value = "RV-$receipt"
        }
    }

    fun clearHandoffRequest() {
        _handoffRef.value = null
        _handoffConsent.value = HandoffConsent()
    }

    // ---- AUCTUM.Insights ----

    fun selectProperty(deal: PropertyDeal) {
        val input = UnderwritingInput(
            price = deal.price,
            rent = deal.rent,
            downPct = deal.downPct,
            rate = deal.rate,
            opexPct = deal.opexPct,
            rehab = deal.rehab,
            locationScore = deal.locationScore
        )
        recomputeInsights(
            selectedPropertyId = deal.id,
            input = input,
            strategy = deal.strategy,
            levers = emptySet()
        )
    }

    fun updateInsightsInput(transform: (UnderwritingInput) -> UnderwritingInput) {
        val cur = _insights.value
        recomputeInsights(
            selectedPropertyId = cur.selectedPropertyId,
            input = transform(cur.input),
            strategy = cur.strategy,
            levers = cur.selectedLevers
        )
    }

    fun selectInsightsStrategy(strategy: StrategyId) {
        val cur = _insights.value
        recomputeInsights(cur.selectedPropertyId, cur.input, strategy, cur.selectedLevers)
    }

    fun toggleRenovationLever(leverId: String) {
        val cur = _insights.value
        val nextLevers = if (cur.selectedLevers.contains(leverId)) {
            cur.selectedLevers - leverId
        } else {
            cur.selectedLevers + leverId
        }
        recomputeInsights(cur.selectedPropertyId, cur.input, cur.strategy, nextLevers)
    }

    private fun recomputeInsights(
        selectedPropertyId: String,
        input: UnderwritingInput,
        strategy: StrategyId,
        levers: Set<String>,
        budgetCap: Double? = null,
        cohort: DemographicCohort? = null
    ) {
        val cur = _insights.value
        val deal = PropertyUnderwritingEngine.PROPERTIES.firstOrNull { it.id == selectedPropertyId }
            ?: PropertyUnderwritingEngine.PROPERTIES.first()
        val effectiveBudget = (budgetCap ?: cur.renovationBudgetCap).coerceIn(2_500.0, 100_000.0)
        val effectiveCohort = cohort ?: if (selectedPropertyId != cur.selectedPropertyId) {
            RenovationRoiEngine.profileForMarket(deal.marketId).dominantCohort
        } else {
            cur.selectedCohort
        }
        val res = PropertyUnderwritingEngine.calcUW(input, strategy, levers)
        val doe = PropertyUnderwritingEngine.computeDOERuns(input, strategy, levers)
        val grid = PropertyUnderwritingEngine.dscrGrid(input, strategy, levers)
        val score = PropertyUnderwritingEngine.scoreDeal(res, doe, input.locationScore)
        val renoPlan = RenovationRoiEngine.optimizeRenovationBundle(
            marketId = deal.marketId,
            baseMonthlyRent = input.rent,
            budgetCap = effectiveBudget,
            targetCohort = effectiveCohort
        )
        _insights.update {
            it.copy(
                selectedPropertyId = selectedPropertyId,
                input = input,
                strategy = strategy,
                selectedLevers = levers,
                result = res,
                doe = doe,
                dscrGrid = grid,
                score = score,
                renovationBudgetCap = effectiveBudget,
                selectedCohort = effectiveCohort,
                renovationPlan = renoPlan
            )
        }
    }

    fun updateRenovationBudget(budgetCap: Double) {
        val cur = _insights.value
        _hasOptimizedRenovation.value = true
        recomputeInsights(
            selectedPropertyId = cur.selectedPropertyId,
            input = cur.input,
            strategy = cur.strategy,
            levers = cur.selectedLevers,
            budgetCap = budgetCap,
            cohort = cur.selectedCohort
        )
    }

    fun selectDemographicCohort(cohort: DemographicCohort) {
        val cur = _insights.value
        _hasOptimizedRenovation.value = true
        recomputeInsights(
            selectedPropertyId = cur.selectedPropertyId,
            input = cur.input,
            strategy = cur.strategy,
            levers = cur.selectedLevers,
            budgetCap = cur.renovationBudgetCap,
            cohort = cohort
        )
    }

    fun applyOptimizedRenovations() {
        val cur = _insights.value
        val classicMatches = RenovationRoiEngine.matchingClassicLeverIds(cur.renovationPlan)
        _hasOptimizedRenovation.value = true
        recomputeInsights(
            selectedPropertyId = cur.selectedPropertyId,
            input = cur.input,
            strategy = cur.strategy,
            levers = classicMatches,
            budgetCap = cur.renovationBudgetCap,
            cohort = cur.selectedCohort
        )
        recordAttestation(
            analysisType = FiduciaryAttestationEngine.AnalysisType.PROPERTY_UNDERWRITING,
            params = mapOf(
                "propertyId" to cur.selectedPropertyId,
                "budgetCap" to cur.renovationBudgetCap,
                "cohort" to cur.selectedCohort.id,
                "levers" to classicMatches.sorted().joinToString(",")
            ),
            results = mapOf(
                "netCost" to cur.renovationPlan.totalNetCost.toInt(),
                "monthlyRentGain" to cur.renovationPlan.combinedMonthlyRentGain.toInt(),
                "paybackMonths" to "%.1f".format(cur.renovationPlan.combinedPaybackMonths)
            )
        )
    }

    // ---- Planning & Workflow ----

    fun openPlanning(subMode: PlanningSubMode, calculatorTab: CalculatorTab? = null) {
        _planning.update {
            it.copy(
                subMode = subMode,
                calculatorTab = calculatorTab ?: it.calculatorTab
            )
        }
    }

    fun selectCalculatorTab(tab: CalculatorTab) {
        _planning.update { it.copy(calculatorTab = tab) }
    }

    fun updateHorizon(assets: Double? = null, spending: Double? = null, years: Int? = null) {
        _planning.update { s ->
            val a = (assets ?: s.horizonAssets).coerceAtLeast(0.0)
            val sp = (spending ?: s.horizonSpending).coerceAtLeast(0.0)
            val yr = (years ?: s.horizonYears).coerceIn(1, 60)
            s.copy(
                horizonAssets = a,
                horizonSpending = sp,
                horizonYears = yr,
                horizonResult = CalculationsEngine.compareIncome(a, sp, yr)
            )
        }
    }

    fun captureHorizonAsAction() {
        _planning.update { s ->
            val id = "cmp-${System.currentTimeMillis()}"
            val created = WorkflowEngine.createComparisonAction(
                id = id,
                assets = s.horizonAssets,
                spending = s.horizonSpending,
                years = s.horizonYears
            )
            s.copy(
                actions = listOf(created) + s.actions,
                selectedActionId = id,
                subMode = PlanningSubMode.NEXT_STEPS,
                workflowNotice = "Captured horizon comparison as a discussion action."
            )
        }
    }

    fun updateAnnuity(
        principal: Double? = null,
        deferral: Int? = null,
        product: AnnuityProduct? = null,
        joint: JointLifeOption? = null,
        cola: ColaRider? = null
    ) {
        _planning.update { s ->
            val p = (principal ?: s.annuityPrincipal).coerceAtLeast(0.0)
            val d = (deferral ?: s.annuityDeferral).coerceIn(0, 30)
            val pr = product ?: s.annuityProduct
            val j = joint ?: s.annuityJoint
            val c = cola ?: s.annuityCola
            s.copy(
                annuityPrincipal = p,
                annuityDeferral = d,
                annuityProduct = pr,
                annuityJoint = j,
                annuityCola = c,
                annuityResult = CalculationsEngine.calculateAnnuity(p, d, pr, j, c)
            )
        }
    }

    fun updateLifeProtection(
        age: Int? = null,
        income: Double? = null,
        existing: Double? = null,
        term: LifeTerm? = null,
        health: HealthClass? = null,
        female: Boolean? = null,
        tobacco: Boolean? = null
    ) {
        _planning.update { s ->
            val a = (age ?: s.lifeAge).coerceIn(25, 70)
            val inc = (income ?: s.lifeIncome).coerceAtLeast(10_000.0)
            val ex = (existing ?: s.lifeExisting).coerceAtLeast(0.0)
            val t = term ?: s.lifeTerm
            val h = health ?: s.lifeHealth
            val f = female ?: s.lifeFemale
            val tb = tobacco ?: s.lifeTobacco
            s.copy(
                lifeAge = a,
                lifeIncome = inc,
                lifeExisting = ex,
                lifeTerm = t,
                lifeHealth = h,
                lifeFemale = f,
                lifeTobacco = tb,
                lifeResult = CalculationsEngine.calculateLifeProtection(a, inc, ex, t, h, f, tb)
            )
        }
    }

    fun updateFederalTax(
        status: FilingStatus? = null,
        income: Double? = null,
        c401k: Double? = null,
        hsa: Double? = null,
        rothConv: Double? = null,
        lossHarvest: Double? = null,
        qcd: Double? = null
    ) {
        _planning.update { s ->
            val st = status ?: s.taxStatus
            val inc = (income ?: s.taxIncome).coerceAtLeast(0.0)
            val k = (c401k ?: s.tax401k).coerceAtLeast(0.0)
            val h = (hsa ?: s.taxHsa).coerceAtLeast(0.0)
            val rc = (rothConv ?: s.taxRothConv).coerceAtLeast(0.0)
            val lh = (lossHarvest ?: s.taxLossHarvest).coerceAtLeast(0.0)
            val q = (qcd ?: s.taxQcd).coerceAtLeast(0.0)
            s.copy(
                taxStatus = st,
                taxIncome = inc,
                tax401k = k,
                taxHsa = h,
                taxRothConv = rc,
                taxLossHarvest = lh,
                taxQcd = q,
                taxResult = CalculationsEngine.calculateFederalTax(st, inc, k, rc, lh, h, q)
            )
        }
    }

    fun selectWorkflowAction(id: String) {
        _planning.update { it.copy(selectedActionId = id, workflowNotice = "") }
    }

    fun addCustomWorkflowAction(title: String, category: String) {
        val id = "act-${System.currentTimeMillis()}"
        val action = WorkflowEngine.createCustomAction(id, title, category)
        _planning.update {
            it.copy(
                actions = listOf(action) + it.actions,
                selectedActionId = id,
                workflowNotice = "Added '${action.title}' to planning record."
            )
        }
    }

    fun authorizeSelectedAction(confirmed: Boolean) {
        _planning.update { s ->
            val target = s.actions.firstOrNull { it.id == s.selectedActionId } ?: return@update s
            try {
                val updated = WorkflowEngine.authorizeDemo(target, confirmed)
                s.copy(
                    actions = s.actions.map { if (it.id == updated.id) updated else it },
                    workflowNotice = "Demo planning authorization recorded separately."
                )
            } catch (e: Exception) {
                s.copy(workflowNotice = e.message ?: "Unable to authorize.")
            }
        }
    }

    fun advanceSelectedAction(targetStage: PlanningStage, evidence: String) {
        _planning.update { s ->
            val current = s.actions.firstOrNull { it.id == s.selectedActionId } ?: return@update s
            try {
                val updated = WorkflowEngine.transition(current, targetStage, evidence)
                s.copy(
                    actions = s.actions.map { if (it.id == updated.id) updated else it },
                    workflowNotice = "${updated.title}: moved to ${updated.stage.label}."
                )
            } catch (e: Exception) {
                s.copy(workflowNotice = e.message ?: "Transition blocked.")
            }
        }
    }

    fun scheduleSelectedReview(date: String) {
        _planning.update { s ->
            val current = s.actions.firstOrNull { it.id == s.selectedActionId } ?: return@update s
            try {
                val updated = WorkflowEngine.scheduleReview(current, date)
                s.copy(
                    actions = s.actions.map { if (it.id == updated.id) updated else it },
                    workflowNotice = if (date.isBlank()) "Review date cleared." else "Sample review date set to $date."
                )
            } catch (e: Exception) {
                s.copy(workflowNotice = e.message ?: "Invalid review date.")
            }
        }
    }

    // ---- Advisor Command Center ----

    fun selectAdvisorTab(tab: AdvisorTab) {
        _advisor.update { it.copy(tab = tab) }
    }

    fun updateGuardDraft(text: String) {
        _advisor.update { it.copy(guardDraft = text) }
    }

    fun runGuardEvaluation() {
        _advisor.update { s ->
            s.copy(guardResult = AdvisorEngine.evaluateDraft(s.guardDraft))
        }
    }

    fun loadCrmHousehold(household: CrmHousehold) {
        val eval = AdvisorEngine.evaluateDraft(household.emailPreview)
        _advisor.update {
            it.copy(
                selectedHouseholdId = household.id,
                guardDraft = household.emailPreview,
                guardResult = eval,
                crmScreenMessage = "Loaded ${household.name} (${household.trigger}) into Guard evaluator."
            )
        }
    }

    fun screenSelectedHouseholdOutreach(household: CrmHousehold) {
        val eval = AdvisorEngine.evaluateDraft(household.emailPreview)
        _advisor.update {
            it.copy(
                crmScreenMessage = if (eval.allowed) {
                    "Compliance & Privacy Screen PASSED for ${household.name}: ${eval.piiRedactedCount} PII item(s) redacted, receipt ${eval.receiptId} logged."
                } else {
                    "Outreach WITHHELD for ${household.name}: ${eval.flags.joinToString("; ")}"
                }
            )
        }
    }

    fun runRegimeStress(regime: MacroRegime) {
        val mc = AdvisorEngine.runRegimeMonteCarlo(
            _advisor.value.monteCarloPortfolio,
            _advisor.value.monteCarloWithdrawal,
            25,
            regime
        )
        _advisor.update { s ->
            s.copy(
                selectedRegime = regime,
                monteCarloResult = mc
            )
        }
        recordAttestation(
            analysisType = FiduciaryAttestationEngine.AnalysisType.MONTE_CARLO_RUN,
            params = mapOf(
                "portfolio" to _advisor.value.monteCarloPortfolio,
                "withdrawal" to _advisor.value.monteCarloWithdrawal,
                "years" to 25,
                "regime" to regime.id
            ),
            results = mapOf(
                "survivalPct" to "%.2f".format(mc.successProbabilityPct),
                "wilson95Low" to "%.2f".format(mc.wilson95.lowPct),
                "wilson95High" to "%.2f".format(mc.wilson95.highPct),
                "p50Terminal" to mc.p50TerminalBalance.toLong()
            )
        )
    }

    fun recordAttestation(
        analysisType: FiduciaryAttestationEngine.AnalysisType,
        params: Map<String, Any?>,
        results: Map<String, Any?>
    ) {
        _advisor.update { s ->
            val prev = s.attestationChain.lastOrNull()?.attestationHash ?: "GENESIS"
            val bundle = FiduciaryAttestationEngine.attestAnalysis(
                analysisType = analysisType,
                params = params,
                results = results,
                chainPrevHash = prev
            )
            val updatedChain = s.attestationChain + bundle
            s.copy(
                attestationChain = updatedChain,
                chainIntegrityValid = FiduciaryAttestationEngine.verifyChain(updatedChain)
            )
        }
    }

    fun verifyLatestAttestation() {
        val cur = _advisor.value
        val latest = cur.attestationChain.lastOrNull() ?: return
        val verification = FiduciaryAttestationEngine.verifyBundle(latest)
        val chainOk = FiduciaryAttestationEngine.verifyChain(cur.attestationChain)
        _hasVerifiedAttestation.value = verification.valid && chainOk
        _advisor.update {
            it.copy(
                latestVerification = verification,
                chainIntegrityValid = chainOk,
                crmScreenMessage = if (verification.valid && chainOk) {
                    "Offline Merkle verification PASSED for ${latest.analysisId} (chain of ${cur.attestationChain.size} receipts intact)."
                } else {
                    "Attestation verification FAILED: ${verification.reason}"
                }
            )
        }
    }

    fun updateDocScanInputs(filename: String? = null, text: String? = null) {
        _advisor.update { s ->
            val f = filename ?: s.docFilename
            val t = text ?: s.docText
            s.copy(
                docFilename = f,
                docText = t,
                docScanResult = AdvisorEngine.scanDocument(f, t)
            )
        }
    }

    // ---- Gemini Page-Aware Educator & Feature Automation ----

    fun askCopilot(promptText: String) {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.isEmpty()) return

        val userMsg = AgentChatMessage(
            id = "u-${System.currentTimeMillis()}",
            isUser = true,
            text = cleanPrompt
        )
        _agentMessages.update { it + userMsg }
        _agentState.value = AgentRequestState.Loading

        val persona = agentPersona.value?.takeIf { it.isNotBlank() }
            ?: AgentPersonaCatalog.DEFAULT_PERSONA
        val curInputs = householdInputs.value
        val curPicture = HouseholdPictureEngine.buildPicture(curInputs)
        val liveContext = AgentPersonaCatalog.buildLiveAppContext(
            currentDestination = _currentDestination.value,
            polarity = polarity.value,
            teachMe = teachMe.value,
            householdInputs = curInputs,
            householdPicture = curPicture,
            insights = _insights.value,
            planning = _planning.value,
            advisor = _advisor.value
        )

        viewModelScope.launch {
            try {
                val (parsed, modelUsed) = aiRepository.askCopilot(
                    persona = persona,
                    history = aiHistory.toList(),
                    liveContext = liveContext,
                    userPrompt = cleanPrompt,
                    onStreamChunk = { chars ->
                        _agentState.value = AgentRequestState.Streaming(chars)
                    }
                )

                aiHistory.add(content("user") { text(cleanPrompt) })
                aiHistory.add(content("model") { text(parsed.reply) })

                val shouldAutoApply = agentAutoApply.value && parsed.actions.isNotEmpty()
                val appliedCount = if (shouldAutoApply) applyAgentActions(parsed.actions) else 0

                val assistantMsg = AgentChatMessage(
                    id = "a-${System.currentTimeMillis()}",
                    isUser = false,
                    text = parsed.reply,
                    teachingPoint = parsed.teachingPoint,
                    actions = parsed.actions,
                    appliedActionCount = appliedCount,
                    applied = shouldAutoApply,
                    modelUsed = modelUsed
                )
                _agentMessages.update { it + assistantMsg }
                _agentState.value = AgentRequestState.Success(modelUsed)
            } catch (e: TimeoutCancellationException) {
                Log.e("FiduciaryAiVm", "Gemini request timed out after primary and fallback attempts", e)
                _agentState.value = AgentRequestState.Error(
                    "Request timed out after trying primary and fallback models. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FiduciaryAiVm", "Gemini inference failed", e)
                _agentState.value = AgentRequestState.Error(
                    GoalsAiRepository.formatGeminiUserError(
                        error = e,
                        fallbackMessage = "Gemini request failed."
                    )
                )
            }
        }
    }

    fun applyActionsForMessage(messageId: String) {
        val target = _agentMessages.value.firstOrNull { it.id == messageId } ?: return
        if (target.applied || target.actions.isEmpty()) return
        val count = applyAgentActions(target.actions)
        _agentMessages.update { list ->
            list.map { msg ->
                if (msg.id == messageId) msg.copy(applied = true, appliedActionCount = count) else msg
            }
        }
    }

    private fun applyAgentActions(actions: List<AgentActionCommand>): Int {
        var applied = 0
        actions.forEach { cmd ->
            when (cmd.command) {
                AgentActionType.NAVIGATE -> {
                    val dest = AppDestination.entries.firstOrNull {
                        it.name.equals(cmd.targetScreen, ignoreCase = true) ||
                            it.route.equals(cmd.targetScreen, ignoreCase = true)
                    }
                    if (dest != null) {
                        _pendingNavigation.value = dest
                        applied++
                    }
                }
                AgentActionType.SET_THEME -> {
                    val pol = ThemePolarity.fromId(cmd.themeId)
                    setPolarity(pol)
                    applied++
                }
                AgentActionType.SET_TEACH_ME -> {
                    cmd.teachMeEnabled?.let {
                        setTeachMe(it)
                        applied++
                    }
                }
                AgentActionType.UPDATE_HOUSEHOLD -> {
                    updateHouseholdInputs { cur ->
                        cur.copy(
                            age = cmd.age ?: cur.age,
                            retireAge = cmd.retireAge ?: cur.retireAge,
                            investableAssets = cmd.investableAssets ?: cur.investableAssets,
                            annualIncome = cmd.annualIncome ?: cur.annualIncome,
                            annualSpending = cmd.annualSpending ?: cur.annualSpending,
                            guaranteedIncome = cmd.guaranteedIncome ?: cur.guaranteedIncome,
                            lifeCover = cmd.lifeCover ?: cur.lifeCover,
                            debts = cmd.debts ?: cur.debts,
                            riskTolerance = cmd.riskTolerance ?: cur.riskTolerance
                        )
                    }
                    applied++
                }
                AgentActionType.RESET_HOUSEHOLD -> {
                    resetHouseholdToSample()
                    applied++
                }
                AgentActionType.SELECT_PROPERTY -> {
                    val deal = PropertyUnderwritingEngine.PROPERTIES.firstOrNull {
                        it.id.equals(cmd.propertyId, ignoreCase = true)
                    }
                    if (deal != null) {
                        selectProperty(deal)
                        applied++
                    }
                }
                AgentActionType.SET_INSIGHTS_STRATEGY -> {
                    val strat = StrategyId.entries.firstOrNull {
                        it.id.equals(cmd.strategyId, ignoreCase = true) ||
                            it.name.equals(cmd.strategyId, ignoreCase = true)
                    }
                    if (strat != null) {
                        selectInsightsStrategy(strat)
                        applied++
                    }
                }
                AgentActionType.TOGGLE_RENOVATION_LEVER -> {
                    val lever = cmd.leverId
                    if (lever != null && PropertyUnderwritingEngine.RENOVATION_LEVERS.any { it.id == lever }) {
                        toggleRenovationLever(lever)
                        applied++
                    }
                }
                AgentActionType.UPDATE_INSIGHTS_INPUTS -> {
                    updateInsightsInput { cur ->
                        cur.copy(
                            price = cmd.price ?: cur.price,
                            rent = cmd.rent ?: cur.rent,
                            downPct = cmd.downPct ?: cur.downPct,
                            rate = cmd.rate ?: cur.rate,
                            opexPct = cmd.opexPct ?: cur.opexPct,
                            rehab = cmd.rehab ?: cur.rehab
                        )
                    }
                    applied++
                }
                AgentActionType.OPEN_PLANNING_CALCULATOR -> {
                    val tab = CalculatorTab.entries.firstOrNull {
                        it.name.equals(cmd.calculatorTab, ignoreCase = true)
                    } ?: CalculatorTab.HORIZON
                    openPlanning(PlanningSubMode.CALCULATORS, tab)
                    _pendingNavigation.value = AppDestination.PLANNING
                    applied++
                }
                AgentActionType.UPDATE_HORIZON -> {
                    updateHorizon(
                        assets = cmd.horizonAssets,
                        spending = cmd.horizonSpending,
                        years = cmd.horizonYears
                    )
                    applied++
                }
                AgentActionType.CAPTURE_HORIZON_ACTION -> {
                    captureHorizonAsAction()
                    _pendingNavigation.value = AppDestination.PLANNING
                    applied++
                }
                AgentActionType.UPDATE_TAX_INPUTS -> {
                    updateFederalTax(
                        income = cmd.taxIncome,
                        c401k = cmd.tax401k,
                        hsa = cmd.taxHsa,
                        rothConv = cmd.taxRothConv
                    )
                    applied++
                }
                AgentActionType.ADD_WORKFLOW_ACTION -> {
                    val title = cmd.actionTitle?.takeIf { it.isNotBlank() } ?: "Copilot planning follow-up"
                    val cat = cmd.actionCategory ?: "INCOME"
                    addCustomWorkflowAction(title, cat)
                    openPlanning(PlanningSubMode.NEXT_STEPS)
                    applied++
                }
                AgentActionType.RUN_REGIME_STRESS -> {
                    val regime = MacroRegime.entries.firstOrNull {
                        it.id.equals(cmd.regimeId, ignoreCase = true) ||
                            it.name.equals(cmd.regimeId, ignoreCase = true)
                    }
                    if (regime != null) {
                        selectAdvisorTab(AdvisorTab.STRESS)
                        runRegimeStress(regime)
                        applied++
                    }
                }
                AgentActionType.LOAD_CRM_HOUSEHOLD -> {
                    val hh = AdvisorEngine.EXAMPLE_HOUSEHOLDS.firstOrNull {
                        it.id.equals(cmd.householdId, ignoreCase = true)
                    }
                    if (hh != null) {
                        loadCrmHousehold(hh)
                        selectAdvisorTab(AdvisorTab.GUARD)
                        applied++
                    }
                }
                AgentActionType.RUN_GUARD_EVAL -> {
                    val draft = cmd.guardDraft
                    if (!draft.isNullOrBlank()) {
                        updateGuardDraft(draft)
                        runGuardEvaluation()
                        selectAdvisorTab(AdvisorTab.GUARD)
                        applied++
                    }
                }
                AgentActionType.OPTIMIZE_RENOVATION_BUNDLE -> {
                    cmd.demographicCohortId?.let { cid ->
                        DemographicCohort.entries.firstOrNull {
                            it.id.equals(cid, ignoreCase = true) || it.name.equals(cid, ignoreCase = true)
                        }?.let { selectDemographicCohort(it) }
                    }
                    cmd.renovationBudgetCap?.let { updateRenovationBudget(it) }
                    applyOptimizedRenovations()
                    _pendingNavigation.value = AppDestination.INSIGHTS
                    applied++
                }
                AgentActionType.VERIFY_ATTESTATION_RECEIPT -> {
                    verifyLatestAttestation()
                    selectAdvisorTab(AdvisorTab.GUARD)
                    _pendingNavigation.value = AppDestination.ADVISOR
                    applied++
                }
                AgentActionType.SIMULATE_SMART_ESCALATION -> {
                    setSmartRaiseCommitPct(cmd.smartRaiseCommitPct ?: 2.0)
                    _pendingNavigation.value = AppDestination.HOUSEHOLD
                    applied++
                }
            }
        }
        return applied
    }
}
