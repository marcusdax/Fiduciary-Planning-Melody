package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.CalculationsEngine
import com.example.domain.engine.CalculationsEngine.AnnuityProduct
import com.example.domain.engine.CalculationsEngine.ColaRider
import com.example.domain.engine.CalculationsEngine.FilingStatus
import com.example.domain.engine.CalculationsEngine.HealthClass
import com.example.domain.engine.CalculationsEngine.JointLifeOption
import com.example.domain.engine.CalculationsEngine.LifeTerm
import com.example.domain.engine.Formatters
import com.example.domain.engine.WorkflowEngine.PlanningStage
import com.example.ui.components.DisclosureFooter
import com.example.ui.components.EtchedSectionHeader
import com.example.ui.components.MachinedPlate
import com.example.ui.components.PlanningSlider
import com.example.ui.components.RecessedWell
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.SignalTone
import com.example.ui.components.StatusReadoutPill
import com.example.ui.state.CalculatorTab
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.state.PlanningSubMode
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import kotlin.math.roundToInt

@Composable
fun PlanningScreen(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val state by viewModel.planning.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MachinedPlate(accentRim = true) {
                Text("PLANNING TOOLS & ACTION RECORD", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                Text("Compare choices, then track steps", style = MaterialTheme.typography.headlineSmall, color = tokens.ink)
                Spacer(Modifier.height(10.dp))
                SegmentedSelector(
                    options = PlanningSubMode.entries,
                    selected = state.subMode,
                    labelOf = { it.label },
                    onSelect = { viewModel.openPlanning(it) },
                    tagPrefix = "planning_mode"
                )
            }
        }

        if (state.subMode == PlanningSubMode.CALCULATORS) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalculatorTab.entries.forEach { tab ->
                        FilterChip(
                            selected = state.calculatorTab == tab,
                            onClick = { viewModel.selectCalculatorTab(tab) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("calc_tab_${tab.name}")
                        )
                    }
                }
            }

            item {
                when (state.calculatorTab) {
                    CalculatorTab.HORIZON -> HorizonCalculatorCard(viewModel)
                    CalculatorTab.ANNUITY -> AnnuityCalculatorCard(viewModel)
                    CalculatorTab.PROTECTION -> ProtectionCalculatorCard(viewModel)
                    CalculatorTab.TAX -> TaxCalculatorCard(viewModel)
                }
            }
        } else {
            item { NextStepsWorkflowSection(viewModel) }
        }

        item {
            DisclosureFooter(CalculationsEngine.DISCLAIMER)
        }
    }
}

@Composable
private fun HorizonCalculatorCard(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val state by viewModel.planning.collectAsStateWithLifecycle()
    MachinedPlate {
        EtchedSectionHeader("01", "Planning Horizon Comparison", "Simple annual draw over 1–60 years before taxes or growth.")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            RecessedWell(
                label = "Simple annual draw",
                value = Formatters.money(state.horizonResult.annualDraw, currency = currency),
                receipt = "${Formatters.money(state.horizonAssets, currency = currency)} / ${state.horizonYears} yrs",
                modifier = Modifier.weight(1f)
            )
            RecessedWell(
                label = "Annual gap",
                value = Formatters.money(state.horizonResult.annualGap, currency = currency),
                receipt = "spending minus draw",
                modifier = Modifier.weight(1f),
                valueColor = if (state.horizonResult.annualGap > 0) tokens.warn else tokens.ok
            )
        }
        Spacer(Modifier.height(10.dp))
        PlanningSlider(
            label = "Planning assets",
            valueText = Formatters.money(state.horizonAssets, currency = currency),
            value = state.horizonAssets.toFloat(),
            range = 50_000f..3_000_000f,
            testTag = "horizon_assets",
            onValueChange = { viewModel.updateHorizon(assets = it.toDouble()) }
        )
        PlanningSlider(
            label = "Target annual spending",
            valueText = Formatters.money(state.horizonSpending, currency = currency),
            value = state.horizonSpending.toFloat(),
            range = 12_000f..250_000f,
            testTag = "horizon_spending",
            onValueChange = { viewModel.updateHorizon(spending = it.toDouble()) }
        )
        PlanningSlider(
            label = "Horizon",
            valueText = "${state.horizonYears} years",
            value = state.horizonYears.toFloat(),
            range = 1f..60f,
            testTag = "horizon_years",
            onValueChange = { viewModel.updateHorizon(years = it.roundToInt()) }
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = viewModel::captureHorizonAsAction,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("horizon_capture_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.accentInk)
        ) {
            Text("Capture as Next Step Discussion")
        }
    }
}

@Composable
private fun AnnuityCalculatorCard(viewModel: FiduciaryViewModel) {
    val currency = LocalPreferredCurrency.current
    val state by viewModel.planning.collectAsStateWithLifecycle()
    val res = state.annuityResult
    MachinedPlate {
        EtchedSectionHeader("02", "Annuity Income Estimator", "Assumed illustrative payout rates; not a carrier quote.")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            RecessedWell(
                label = "Monthly estimate",
                value = Formatters.money(res.monthlyIncome, currency = currency),
                receipt = "${Formatters.pct(res.yieldRatePct, 1)} base rate",
                modifier = Modifier.weight(1f)
            )
            RecessedWell(
                label = "10-year cumulative",
                value = Formatters.money(res.tenYearTotal, currency = currency),
                receipt = "${Formatters.money(res.annualIncome, currency = currency)}/yr",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        PlanningSlider(
            label = "Principal",
            valueText = Formatters.money(state.annuityPrincipal, currency = currency),
            value = state.annuityPrincipal.toFloat(),
            range = 25_000f..1_500_000f,
            testTag = "annuity_principal",
            onValueChange = { viewModel.updateAnnuity(principal = it.toDouble()) }
        )
        PlanningSlider(
            label = "Deferral period",
            valueText = "${state.annuityDeferral} years",
            value = state.annuityDeferral.toFloat(),
            range = 0f..20f,
            testTag = "annuity_deferral",
            onValueChange = { viewModel.updateAnnuity(deferral = it.roundToInt()) }
        )
        Text("Product Type", style = MaterialTheme.typography.labelSmall)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AnnuityProduct.entries.forEach { p ->
                FilterChip(
                    selected = state.annuityProduct == p,
                    onClick = { viewModel.updateAnnuity(product = p) },
                    label = { Text(p.label) }
                )
            }
        }
        Text("Joint Life & COLA Rider", style = MaterialTheme.typography.labelSmall)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            JointLifeOption.entries.forEach { j ->
                FilterChip(
                    selected = state.annuityJoint == j,
                    onClick = { viewModel.updateAnnuity(joint = j) },
                    label = { Text(j.label) }
                )
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ColaRider.entries.forEach { c ->
                FilterChip(
                    selected = state.annuityCola == c,
                    onClick = { viewModel.updateAnnuity(cola = c) },
                    label = { Text(c.label) }
                )
            }
        }
    }
}

@Composable
private fun ProtectionCalculatorCard(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val state by viewModel.planning.collectAsStateWithLifecycle()
    val res = state.lifeResult
    MachinedPlate {
        EtchedSectionHeader("03", "Life Protection Gap Estimator", "10x annual income convention; illustrative only.")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            RecessedWell(
                label = "Protection gap",
                value = Formatters.money(res.protectionGap, currency = currency),
                receipt = "target ${Formatters.money(res.targetNeed, currency = currency)}",
                modifier = Modifier.weight(1f),
                valueColor = if (res.protectionGap > 0) tokens.warn else tokens.ok
            )
            RecessedWell(
                label = "Illustrative monthly",
                value = Formatters.money(res.monthlyEstimate, currency = currency),
                receipt = "${state.lifeTerm.label} · ${state.lifeHealth.label}",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        PlanningSlider(
            label = "Current age",
            valueText = "${state.lifeAge}",
            value = state.lifeAge.toFloat(),
            range = 25f..70f,
            testTag = "life_age",
            onValueChange = { viewModel.updateLifeProtection(age = it.roundToInt()) }
        )
        PlanningSlider(
            label = "Annual income",
            valueText = Formatters.money(state.lifeIncome, currency = currency),
            value = state.lifeIncome.toFloat(),
            range = 30_000f..500_000f,
            testTag = "life_income",
            onValueChange = { viewModel.updateLifeProtection(income = it.toDouble()) }
        )
        PlanningSlider(
            label = "Existing coverage",
            valueText = Formatters.money(state.lifeExisting, currency = currency),
            value = state.lifeExisting.toFloat(),
            range = 0f..2_500_000f,
            testTag = "life_existing",
            onValueChange = { viewModel.updateLifeProtection(existing = it.toDouble()) }
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LifeTerm.entries.forEach { t ->
                FilterChip(selected = state.lifeTerm == t, onClick = { viewModel.updateLifeProtection(term = t) }, label = { Text(t.label) })
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HealthClass.entries.forEach { h ->
                FilterChip(selected = state.lifeHealth == h, onClick = { viewModel.updateLifeProtection(health = h) }, label = { Text(h.label) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Tobacco user", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = state.lifeTobacco, onCheckedChange = { viewModel.updateLifeProtection(tobacco = it) })
        }
    }
}

@Composable
private fun TaxCalculatorCard(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val state by viewModel.planning.collectAsStateWithLifecycle()
    val res = state.taxResult
    MachinedPlate {
        EtchedSectionHeader("04", "2024 Federal Tax Bracket Estimator", "IRS Rev. Proc. 2023-34 federal brackets + standard deduction.")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            RecessedWell(
                label = "After-strategy tax",
                value = Formatters.money(res.taxAfterStrategy, currency = currency),
                receipt = "baseline ${Formatters.money(res.baselineLiability, currency = currency)}",
                modifier = Modifier.weight(1f)
            )
            RecessedWell(
                label = "Estimated savings",
                value = Formatters.money(res.totalSavings, currency = currency),
                receipt = "marginal ${Formatters.pct(res.marginalRatePct, 0)} · eff ${Formatters.pct(res.effectiveRatePct, 1)}",
                modifier = Modifier.weight(1f),
                valueColor = tokens.ok
            )
        }
        if (res.niitApplies) {
            Spacer(Modifier.height(8.dp))
            StatusReadoutPill("Income > ${currency.symbol}250k · NIIT threshold note", SignalTone.WARN)
        }
        Spacer(Modifier.height(10.dp))
        SegmentedSelector(
            options = FilingStatus.entries,
            selected = state.taxStatus,
            labelOf = { it.label.substringBefore(" ") },
            onSelect = { viewModel.updateFederalTax(status = it) },
            tagPrefix = "tax_status"
        )
        Spacer(Modifier.height(8.dp))
        PlanningSlider(
            label = "Gross annual income",
            valueText = Formatters.money(state.taxIncome, currency = currency),
            value = state.taxIncome.toFloat(),
            range = 25_000f..800_000f,
            testTag = "tax_income",
            onValueChange = { viewModel.updateFederalTax(income = it.toDouble()) }
        )
        PlanningSlider(
            label = "401(k) pre-tax deferral",
            valueText = Formatters.money(state.tax401k, currency = currency),
            value = state.tax401k.toFloat(),
            range = 0f..30_500f,
            testTag = "tax_401k",
            onValueChange = { viewModel.updateFederalTax(c401k = it.toDouble()) }
        )
        PlanningSlider(
            label = "HSA contribution",
            valueText = Formatters.money(state.taxHsa, currency = currency),
            value = state.taxHsa.toFloat(),
            range = 0f..8_300f,
            testTag = "tax_hsa",
            onValueChange = { viewModel.updateFederalTax(hsa = it.toDouble()) }
        )
        PlanningSlider(
            label = "Roth conversion amount",
            valueText = Formatters.money(state.taxRothConv, currency = currency),
            value = state.taxRothConv.toFloat(),
            range = 0f..150_000f,
            testTag = "tax_roth",
            onValueChange = { viewModel.updateFederalTax(rothConv = it.toDouble()) }
        )
    }
}

@Composable
private fun NextStepsWorkflowSection(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val state by viewModel.planning.collectAsStateWithLifecycle()
    var newTitle by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("INCOME") }
    var confirmAuth by remember { mutableStateOf(false) }
    var evidenceText by remember { mutableStateOf("") }
    var reviewDateText by remember { mutableStateOf("") }

    val selected = state.actions.firstOrNull { it.id == state.selectedActionId } ?: state.actions.first()
    val nextStage = selected.stage.next()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Add custom planning item
        MachinedPlate {
            EtchedSectionHeader("01", "Add Planning Action", "Sequential 6-stage record with authorization and evidence gates.")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                label = { Text("Action title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workflow_new_title")
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("INCOME", "PROTECTION", "LEGACY").forEach { cat ->
                    FilterChip(
                        selected = newCategory == cat,
                        onClick = { newCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (newTitle.isNotBlank()) {
                        viewModel.addCustomWorkflowAction(newTitle, newCategory)
                        newTitle = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("workflow_add_btn")
            ) {
                Text("Add to planning record")
            }
        }

        // Action selector list
        MachinedPlate {
            EtchedSectionHeader("02", "Action Queue (${state.actions.size})")
            Spacer(Modifier.height(8.dp))
            state.actions.forEachIndexed { idx, act ->
                if (idx > 0) HorizontalDivider(color = tokens.rule, modifier = Modifier.padding(vertical = 6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            viewModel.selectWorkflowAction(act.id)
                            confirmAuth = false
                            evidenceText = ""
                            reviewDateText = act.reviewDate
                        }
                        .testTag("workflow_item_${act.id}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(act.title, style = MaterialTheme.typography.titleSmall, color = if (act.id == selected.id) tokens.accent else tokens.ink)
                        Text("${act.category} · Stage ${act.stage.stepNumber}/6: ${act.stage.label}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                    }
                    StatusReadoutPill(
                        label = if (act.stage == PlanningStage.VERIFIED_COMPLETE) "Complete" else if (act.authorized) "Authorized" else "Open",
                        tone = if (act.stage == PlanningStage.VERIFIED_COMPLETE) SignalTone.OK else if (act.authorized) SignalTone.ACCENT else SignalTone.ILLUSTRATIVE
                    )
                }
            }
        }

        // Selected Action Detail + Gates
        MachinedPlate(accentRim = true) {
            Text(selected.category, style = MaterialTheme.typography.labelSmall, color = tokens.gold)
            Text(selected.title, style = MaterialTheme.typography.titleMedium, color = tokens.ink)
            Spacer(Modifier.height(4.dp))
            Text(selected.outcome, style = MaterialTheme.typography.bodyMedium, color = tokens.ink2)
            Spacer(Modifier.height(8.dp))
            Text("Source: ${selected.source}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
            Text("Assumptions: ${selected.assumptions}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
            Text("Alternatives: ${selected.alternatives}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
            Text("Costs: ${selected.costs}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)

            if (state.workflowNotice.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                StatusReadoutPill(state.workflowNotice, SignalTone.ACCENT)
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = reviewDateText,
                onValueChange = { reviewDateText = it },
                label = { Text("Sample review date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { viewModel.scheduleSelectedReview(reviewDateText) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save sample review date")
            }

            if (selected.stage == PlanningStage.WAITING_FOR_APPROVAL && !selected.authorized) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { confirmAuth = !confirmAuth },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = confirmAuth, onCheckedChange = { confirmAuth = it })
                    Text("Confirm demo authorization separately for this action.", style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { viewModel.authorizeSelectedAction(confirmAuth) },
                    enabled = confirmAuth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("workflow_authorize_btn")
                ) {
                    Text("Record demo authorization")
                }
            }

            if (nextStage == PlanningStage.VERIFIED_COMPLETE) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = evidenceText,
                    onValueChange = { evidenceText = it },
                    label = { Text("Completion evidence note (required)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_evidence_input")
                )
            }

            if (nextStage != null) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.advanceSelectedAction(nextStage, evidenceText)
                        evidenceText = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("workflow_advance_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.accentInk)
                ) {
                    Text("Advance to Stage ${nextStage.stepNumber}: ${nextStage.label}")
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("APPEND-ONLY RECORD HISTORY", style = MaterialTheme.typography.labelSmall, color = tokens.muted)
            selected.history.forEach { entry ->
                Text("• $entry", style = MaterialTheme.typography.bodySmall, color = tokens.ink2)
            }
        }
    }
}
