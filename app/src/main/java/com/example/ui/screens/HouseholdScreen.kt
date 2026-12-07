package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.BehavioralBoostEngine
import com.example.domain.engine.Formatters
import com.example.domain.engine.HouseholdPictureEngine
import com.example.domain.engine.HouseholdPictureEngine.ConsentRetention
import com.example.ui.components.DisclosureFooter
import com.example.ui.components.EtchedSectionHeader
import com.example.ui.components.FactorProgressRow
import com.example.ui.components.MachinedPlate
import com.example.ui.components.PlanningSlider
import com.example.ui.components.RecessedWell
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.SignalTone
import com.example.ui.components.StatusReadoutPill
import com.example.ui.state.AppDestination
import com.example.ui.state.CalculatorTab
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.state.PlanningSubMode
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HouseholdScreen(
    viewModel: FiduciaryViewModel,
    goals: List<com.example.domain.model.FinancialGoal> = emptyList(),
    onNavigate: (AppDestination) -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val inputs by viewModel.householdInputs.collectAsStateWithLifecycle()
    val teachMe by viewModel.teachMe.collectAsStateWithLifecycle()
    val consent by viewModel.handoffConsent.collectAsStateWithLifecycle()
    val handoffRef by viewModel.handoffRef.collectAsStateWithLifecycle()
    val smartCommitPct by viewModel.smartRaiseCommitPct.collectAsStateWithLifecycle()
    val hasSimulatedSmart by viewModel.hasSimulatedSmart.collectAsStateWithLifecycle()
    val hasOptimizedRenovation by viewModel.hasOptimizedRenovation.collectAsStateWithLifecycle()
    val hasVerifiedAttestation by viewModel.hasVerifiedAttestation.collectAsStateWithLifecycle()
    var showWorkDialog by remember { mutableStateOf(false) }

    val picture = remember(inputs) { viewModel.buildHouseholdPicture(inputs) }
    val receipt = remember(picture) { HouseholdPictureEngine.pictureReceipt(picture) }
    val smartResult = remember(inputs, smartCommitPct) {
        BehavioralBoostEngine.simulateSmartEscalation(inputs, smartCommitPct)
    }
    val mastery = remember(picture, goals, hasOptimizedRenovation, hasVerifiedAttestation, hasSimulatedSmart, consent) {
        BehavioralBoostEngine.evaluateMastery(
            picture = picture,
            goals = goals,
            hasOptimizedRenovation = hasOptimizedRenovation,
            hasVerifiedAttestation = hasVerifiedAttestation,
            hasSimulatedSmart = hasSimulatedSmart,
            hasReviewedConsent = HouseholdPictureEngine.isConsentValid(consent)
        )
    }

    val scoreTone = when {
        picture.riskScore >= 80 -> SignalTone.OK
        picture.riskScore >= 65 -> SignalTone.ACCENT
        picture.riskScore >= 50 -> SignalTone.WARN
        else -> SignalTone.CRIT
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Teach Me + Show Work
        item {
            MachinedPlate(accentRim = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOUR FINANCIAL PICTURE",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.gold
                        )
                        Text(
                            text = "Where the plan stands today",
                            style = MaterialTheme.typography.headlineSmall,
                            color = tokens.ink
                        )
                    }
                    StatusReadoutPill("Saved locally", SignalTone.OK)
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Switch(
                            checked = teachMe,
                            onCheckedChange = viewModel::setTeachMe,
                            modifier = Modifier.testTag("household_teach_switch")
                        )
                        Column {
                            Text("Teach me", style = MaterialTheme.typography.labelLarge, color = tokens.ink)
                            Text("Show the why", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                        }
                    }
                    OutlinedButton(
                        onClick = { showWorkDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("household_show_work_btn")
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Show work")
                    }
                }
            }
        }

        // Household Readiness Score Plate
        item {
            MachinedPlate {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "HOUSEHOLD READINESS",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.muted
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${picture.riskScore}",
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = SpaceGroteskFontFamily),
                                color = tokens.ink
                            )
                            Text(
                                text = " / 100",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.muted,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                    StatusReadoutPill(picture.riskLabel, scoreTone)
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    picture.parts.forEach { part ->
                        FactorProgressRow(
                            label = part.key,
                            value = part.value,
                            weightPct = (part.weight * 100).roundToInt()
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Weighted planning score, not a credit score or advice. Weights: 40% · 25% · 15% · 10% · 10%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.faint
                )
            }
        }

        // Six Instrument Wells (2x3 grid)
        item {
            EtchedSectionHeader("01", "Instrument Readout", "Every figure carries its own arithmetic receipt.")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Net worth",
                        value = Formatters.money(picture.netWorth, currency = currency),
                        receipt = "investable assets - debts",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Savings rate",
                        value = Formatters.pct(picture.savingsRatePct, 1),
                        receipt = "${Formatters.money(picture.annualSavings, currency = currency)} / yr",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Retirement readiness",
                        value = Formatters.pct(picture.readinessPct, 0),
                        receipt = "projected / capital needed",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Guaranteed floor",
                        value = Formatters.pct(picture.floorCoversPct, 0),
                        receipt = "${Formatters.money(picture.monthlyFloor, currency = currency)}/mo covered",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Life cover",
                        value = Formatters.pct(picture.coverPct, 0),
                        receipt = "of 10x income target",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Monthly gap",
                        value = Formatters.money(picture.monthlyGap, currency = currency),
                        receipt = "not covered by floor",
                        modifier = Modifier.weight(1f),
                        valueColor = if (picture.monthlyGap > 0) tokens.warn else tokens.ok
                    )
                }
            }
        }

        // Adjust the Picture Sliders
        item {
            EtchedSectionHeader("02", "Adjust the Picture", "Changes recompute the whole board and persist on device.")
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                PlanningSlider(
                    label = "Investable assets",
                    valueText = Formatters.money(inputs.investableAssets, currency = currency),
                    value = inputs.investableAssets.toFloat(),
                    range = 0f..3_000_000f,
                    teachNote = "Retirement accounts and taxable investments before debts. Excludes primary residence.",
                    showTeach = teachMe,
                    testTag = "slider_assets",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(investableAssets = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Annual income",
                    valueText = Formatters.money(inputs.annualIncome, currency = currency),
                    value = inputs.annualIncome.toFloat(),
                    range = 30_000f..600_000f,
                    teachNote = "Used for savings rate and 10x protection target.",
                    showTeach = teachMe,
                    testTag = "slider_income",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(annualIncome = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Annual spending",
                    valueText = Formatters.money(inputs.annualSpending, currency = currency),
                    value = inputs.annualSpending.toFloat(),
                    range = 20_000f..400_000f,
                    teachNote = "Planned annual spending sets the capital needed at 4% withdrawal convention.",
                    showTeach = teachMe,
                    testTag = "slider_spending",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(annualSpending = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Guaranteed income",
                    valueText = Formatters.money(inputs.guaranteedIncome, currency = currency),
                    value = inputs.guaranteedIncome.toFloat(),
                    range = 0f..200_000f,
                    teachNote = "Social Security and pensions that market downturns do not reduce.",
                    showTeach = teachMe,
                    testTag = "slider_guaranteed",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(guaranteedIncome = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Life cover in force",
                    valueText = Formatters.money(inputs.lifeCover, currency = currency),
                    value = inputs.lifeCover.toFloat(),
                    range = 0f..3_000_000f,
                    teachNote = "Death benefit currently in force.",
                    showTeach = teachMe,
                    testTag = "slider_cover",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(lifeCover = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Debts",
                    valueText = Formatters.money(inputs.debts, currency = currency),
                    value = inputs.debts.toFloat(),
                    range = 0f..1_000_000f,
                    teachNote = "Mortgages, loans, and liabilities subtracted from investable assets.",
                    showTeach = teachMe,
                    testTag = "slider_debts",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(debts = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Age / Target retire age",
                    valueText = "${inputs.age} -> ${inputs.retireAge}",
                    value = inputs.age.toFloat(),
                    range = 22f..85f,
                    teachNote = "Compounding horizon and tax-window phase.",
                    showTeach = teachMe,
                    testTag = "slider_age",
                    onValueChange = { v ->
                        val ageInt = v.roundToInt()
                        viewModel.updateHouseholdInputs {
                            it.copy(age = ageInt, retireAge = max(it.retireAge, ageInt))
                        }
                    }
                )
                PlanningSlider(
                    label = "Target retirement age",
                    valueText = "${inputs.retireAge}",
                    value = inputs.retireAge.toFloat(),
                    range = 40f..85f,
                    testTag = "slider_retire_age",
                    onValueChange = { v -> viewModel.updateHouseholdInputs { it.copy(retireAge = v.roundToInt()) } }
                )

                Spacer(Modifier.height(6.dp))
                Text("RISK POSTURE", style = MaterialTheme.typography.labelSmall, color = tokens.muted)
                Spacer(Modifier.height(6.dp))
                val postures = listOf("Cautious" to 3, "Balanced" to 6, "Growth" to 9)
                val currentPosture = postures.minByOrNull { kotlin.math.abs(it.second - inputs.riskTolerance) } ?: postures[1]
                SegmentedSelector(
                    options = postures,
                    selected = currentPosture,
                    labelOf = { it.first },
                    onSelect = { p -> viewModel.updateHouseholdInputs { it.copy(riskTolerance = p.second) } },
                    tagPrefix = "posture"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Picture $receipt",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.gold
                    )
                    TextButton(
                        onClick = viewModel::resetHouseholdToSample,
                        modifier = Modifier.testTag("household_reset_btn")
                    ) {
                        Text("Reset to sample")
                    }
                }
            }
        }

        // Three Movements + Tax Window
        item {
            EtchedSectionHeader("03", "The Three Movements", "What you have, what it covers, and your tax phase.")
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                picture.movements.forEachIndexed { idx, movement ->
                    if (idx > 0) HorizontalDivider(color = tokens.rule, modifier = Modifier.padding(vertical = 10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(movement.label, style = MaterialTheme.typography.titleSmall, color = tokens.ink)
                        Text("${movement.pct.roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = tokens.accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (movement.pct / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = tokens.accent,
                        trackColor = tokens.wellHi
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(movement.headline, style = MaterialTheme.typography.bodyMedium, color = tokens.ink2)
                    Text(movement.detail, style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                }

                Spacer(Modifier.height(12.dp))
                RecessedWell(
                    label = "Tax window · ${picture.taxWindow.label}",
                    value = "${picture.yearsToRetire} yrs to target",
                    receipt = picture.taxWindow.note,
                    modifier = Modifier.fillMaxWidth(),
                    valueColor = tokens.gold
                )
            }
        }

        // Ranked Next Moves
        item {
            EtchedSectionHeader("04", "Next Moves, In Order")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (picture.readinessPct < 100.0) {
                    NextMoveCard(
                        index = "01",
                        title = "Close the retirement gap",
                        body = "Projected capital is ${Formatters.money(max(0.0, picture.capitalNeeded - picture.projectedAtRetire), currency = currency)} short at age ${inputs.retireAge}. Model horizon & savings shifts.",
                        cta = "Horizon calculator",
                        onClick = {
                            viewModel.openPlanning(PlanningSubMode.CALCULATORS, CalculatorTab.HORIZON)
                            onNavigate(AppDestination.PLANNING)
                        }
                    )
                }
                if (picture.coverPct < 100.0) {
                    NextMoveCard(
                        index = "02",
                        title = "Evaluate protection gap",
                        body = "Current cover is ${Formatters.pct(picture.coverPct, 0)} of a 10x income target. Estimate illustrative term coverage.",
                        cta = "Protection tool",
                        onClick = {
                            viewModel.openPlanning(PlanningSubMode.CALCULATORS, CalculatorTab.PROTECTION)
                            onNavigate(AppDestination.PLANNING)
                        }
                    )
                }
                NextMoveCard(
                    index = "03",
                    title = "Put the next step on the record",
                    body = "Move an item sequentially through Gather, Analyze, Review, Explicit Approval, and Evidence.",
                    cta = "Open next steps",
                    onClick = {
                        viewModel.openPlanning(PlanningSubMode.NEXT_STEPS)
                        onNavigate(AppDestination.PLANNING)
                    }
                )
            }
        }

        // Advisor Review Handoff Consent
        item {
            EtchedSectionHeader("05", "Advisor Review Handoff", "Unbundled consent + retention before sharing.")
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                if (handoffRef != null) {
                    StatusReadoutPill("Review requested · $handoffRef", SignalTone.OK)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Your picture traveled as a planning record ($receipt). No financial product is placed or applied for.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.ink2
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = viewModel::clearHandoffRequest) {
                        Text("Reset handoff request")
                    }
                } else {
                    ConsentCheckRow(
                        checked = consent.sharePicture,
                        label = "Share the financial picture numbers on this screen with my reviewer.",
                        testTag = "consent_picture",
                        onCheckedChange = { viewModel.updateHandoffConsent(sharePicture = it) }
                    )
                    ConsentCheckRow(
                        checked = consent.shareContact,
                        label = "Share my household label so an advisor can reply.",
                        testTag = "consent_contact",
                        onCheckedChange = { viewModel.updateHandoffConsent(shareContact = it) }
                    )
                    ConsentCheckRow(
                        checked = consent.acknowledgeScope,
                        label = "I understand this is an educational planning review, not a product application.",
                        testTag = "consent_scope",
                        onCheckedChange = { viewModel.updateHandoffConsent(acknowledgeScope = it) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("RETENTION WINDOW", style = MaterialTheme.typography.labelSmall, color = tokens.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConsentRetention.entries.forEach { r ->
                            FilterChip(
                                selected = consent.retention == r,
                                onClick = { viewModel.updateHandoffConsent(retention = r) },
                                label = { Text(r.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.submitHandoffRequest(picture) },
                        enabled = HouseholdPictureEngine.isConsentValid(consent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("handoff_submit_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accent,
                            contentColor = tokens.accentInk
                        )
                    ) {
                        Text("Request an advisor review")
                    }
                }
            }
        }

        // Behavioral Science Boost: SMarT Raise Pre-Commitment & Capability Mastery
        item {
            EtchedSectionHeader(
                "05",
                "Behavioral Boost · SMarT Escalator & Mastery",
                "Pre-committing future raises bypasses present bias without cutting today's budget (Thaler & Benartzi; Nature Human Behaviour)."
            )
            Spacer(Modifier.height(10.dp))
            MachinedPlate(accentRim = true) {
                PlanningSlider(
                    label = "Future raise pre-commitment",
                    value = smartCommitPct.toFloat(),
                    valueText = "+${"%.1f".format(smartCommitPct)}% / yr",
                    range = 0f..5f,
                    steps = 9,
                    onValueChange = { viewModel.setSmartRaiseCommitPct(it.toDouble()) },
                    testTag = "household_smart_slider"
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Projected Boost",
                        value = "+${Formatters.money(smartResult.incrementalWealthDelta, currency = currency)}",
                        receipt = "+${Formatters.money(smartResult.extraMonthlyIncomeAt4Pct, currency = currency)}/mo at 4%",
                        modifier = Modifier.weight(1f),
                        valueColor = tokens.ok
                    )
                    RecessedWell(
                        label = "Readiness Lift",
                        value = "${smartResult.baselineReadinessScore} → ${smartResult.boostedReadinessScore}",
                        receipt = "${smartResult.yearsToRetire} yrs · 3% raise model",
                        modifier = Modifier.weight(1f),
                        valueColor = tokens.accent
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(smartResult.behavioralInsight, style = MaterialTheme.typography.bodySmall, color = tokens.ink2)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = tokens.rule)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CAPABILITY MASTERY · ${mastery.tierLabel.uppercase()}", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                    StatusReadoutPill("${mastery.completedCount}/${mastery.totalCount} (${mastery.masteryPct}%)", SignalTone.ACCENT)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (mastery.masteryPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = tokens.accent,
                    trackColor = tokens.wellHi
                )
                Spacer(Modifier.height(8.dp))
                Text("Next smallest boost: ${mastery.nextSmallestBoost}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
            }
        }

        item {
            DisclosureFooter(HouseholdPictureEngine.DISCLOSURE)
        }
    }

    if (showWorkDialog) {
        AlertDialog(
            onDismissRequest = { showWorkDialog = false },
            title = { Text("What this picture assumes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Engine: ${HouseholdPictureEngine.ENGINE_VERSION}", style = MaterialTheme.typography.labelMedium)
                    Text("Receipt Hash: $receipt", style = MaterialTheme.typography.labelMedium)
                    HorizontalDivider()
                    Text("• Real return: ${HouseholdPictureEngine.REAL_RETURN_PCT}% / yr net of inflation.")
                    Text("• ${HouseholdPictureEngine.WITHDRAWAL_NOTE}")
                    Text("• ${HouseholdPictureEngine.COVER_NOTE}")
                    Text("• ${HouseholdPictureEngine.CONTRIBUTIONS_NOTE}")
                    Text("• ${HouseholdPictureEngine.TAX_NOTE}")
                    Text(
                        "Projected at ${inputs.retireAge}: ${Formatters.money(picture.projectedAtRetire, currency = currency)} vs Capital Needed: ${Formatters.money(picture.capitalNeeded, currency = currency)}.",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showWorkDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun NextMoveCard(
    index: String,
    title: String,
    body: String,
    cta: String,
    onClick: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    MachinedPlate(
        modifier = Modifier
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(index, style = MaterialTheme.typography.labelMedium, color = tokens.gold)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = tokens.ink)
                Text(body, style = MaterialTheme.typography.bodySmall, color = tokens.muted)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(cta, style = MaterialTheme.typography.labelLarge, color = tokens.accent)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = cta, tint = tokens.accent)
            }
        }
    }
}

@Composable
private fun ConsentCheckRow(
    checked: Boolean,
    label: String,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalAuctumTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.ink2,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
