package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.engine.Formatters
import com.example.domain.engine.PropertyUnderwritingEngine
import com.example.domain.engine.PropertyUnderwritingEngine.DscrStatus
import com.example.domain.engine.PropertyUnderwritingEngine.StrategyId
import com.example.domain.engine.RenovationRoiEngine
import com.example.domain.engine.RenovationRoiEngine.DemographicCohort
import com.example.ui.components.DisclosureFooter
import com.example.ui.components.EtchedSectionHeader
import com.example.ui.components.FactorProgressRow
import com.example.ui.components.MachinedPlate
import com.example.ui.components.PlanningSlider
import com.example.ui.components.RecessedWell
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.SignalTone
import com.example.ui.components.StatusReadoutPill
import com.example.ui.components.TenYearEquityChart
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val state by viewModel.insights.collectAsStateWithLifecycle()
    val teachMe by viewModel.teachMe.collectAsStateWithLifecycle()
    var showProof by remember { mutableStateOf(false) }

    val selectedProperty = remember(state.selectedPropertyId) {
        PropertyUnderwritingEngine.PROPERTIES.firstOrNull { it.id == state.selectedPropertyId }
            ?: PropertyUnderwritingEngine.PROPERTIES.first()
    }
    val market = remember(selectedProperty.marketId) {
        PropertyUnderwritingEngine.MARKETS.getValue(selectedProperty.marketId)
    }
    val res = state.result
    val dscrTone = when {
        res.dscr >= 1.25 -> SignalTone.OK
        res.dscr >= 1.20 -> SignalTone.ACCENT
        res.dscr >= 1.00 -> SignalTone.WARN
        else -> SignalTone.CRIT
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Property Studio Hero Banner + Deal Score
        item {
            MachinedPlate(accentRim = true) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_property_banner_1796264951954),
                        contentDescription = "Property architecture twilight banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x44050D1B), Color(0xEA050D1B))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "AUCTUM.INSIGHTS · PROPERTY & RENOVATION STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE0B86B)
                        )
                        Text(
                            text = selectedProperty.shortName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFEEF4FF)
                        )
                        Text(
                            text = selectedProperty.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC9D9EF)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(selectedProperty.note, style = MaterialTheme.typography.bodyMedium, color = tokens.ink2)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusReadoutPill("Illustrative Model", SignalTone.ILLUSTRATIVE)
                    OutlinedButton(
                        onClick = { showProof = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("insights_proof_btn")
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Glossary & Proof")
                    }
                }
            }
        }

        // Seeded Property Picker + Portfolio Strip
        item {
            EtchedSectionHeader(
                "01",
                "Seeded Book (${state.portfolioTotals.count} Deals)",
                "Blended cap ${Formatters.pct(state.portfolioTotals.blendedCap, 1)} · Blended DSCR ${Formatters.ratio(state.portfolioTotals.blendedDscr)}"
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PropertyUnderwritingEngine.PROPERTIES.forEach { prop ->
                    FilterChip(
                        selected = prop.id == state.selectedPropertyId,
                        onClick = { viewModel.selectProperty(prop) },
                        label = { Text(prop.shortName) },
                        modifier = Modifier.testTag("prop_chip_${prop.id}")
                    )
                }
            }
        }

        // Deal Score Breakdown
        item {
            MachinedPlate {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("DEAL SCORE", style = MaterialTheme.typography.labelSmall, color = tokens.muted)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${state.score.score}",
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
                    StatusReadoutPill(state.score.verdict, dscrTone)
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.score.parts.forEach { factor ->
                        FactorProgressRow(
                            label = factor.key,
                            value = factor.value,
                            weightPct = (factor.weight * 100).roundToInt()
                        )
                    }
                }
            }
        }

        // Underwriting Controls & Metrics
        item {
            EtchedSectionHeader("02", "Underwriting & Strategy", state.strategy.blurb)
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                SegmentedSelector(
                    options = StrategyId.entries,
                    selected = state.strategy,
                    labelOf = { it.label },
                    onSelect = viewModel::selectInsightsStrategy,
                    tagPrefix = "uw_strategy"
                )
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Cap rate",
                        value = Formatters.pct(res.capRate, 2),
                        receipt = "NOI / price · unlevered",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Cash-on-cash",
                        value = Formatters.pct(res.coc, 1),
                        receipt = "annual CF / ${Formatters.money(res.cashIn, currency = currency)} in",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Net monthly",
                        value = Formatters.money(res.mCf, showPositiveSign = true, currency = currency),
                        receipt = "after ${Formatters.money(res.mDebt, currency = currency)} debt svc",
                        modifier = Modifier.weight(1f),
                        valueColor = if (res.mCf >= 0) tokens.ok else tokens.crit
                    )
                    RecessedWell(
                        label = "DSCR",
                        value = Formatters.ratio(res.dscr),
                        receipt = PropertyUnderwritingEngine.dscrState(res.dscr).word + " · 1.20x floor",
                        modifier = Modifier.weight(1f),
                        valueColor = if (res.dscr >= 1.2) tokens.ok else tokens.warn
                    )
                }

                Spacer(Modifier.height(12.dp))
                PlanningSlider(
                    label = "Purchase price",
                    valueText = Formatters.money(state.input.price, currency = currency),
                    value = state.input.price.toFloat(),
                    range = 80_000f..1_200_000f,
                    teachNote = "Before 3% closing costs and rehab budget.",
                    showTeach = teachMe,
                    testTag = "uw_slider_price",
                    onValueChange = { v -> viewModel.updateInsightsInput { it.copy(price = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Monthly contract rent",
                    valueText = Formatters.money(state.input.rent, currency = currency),
                    value = state.input.rent.toFloat(),
                    range = 600f..12_000f,
                    teachNote = "Strategy & renovation levers apply multipliers on top of contract rent.",
                    showTeach = teachMe,
                    testTag = "uw_slider_rent",
                    onValueChange = { v -> viewModel.updateInsightsInput { it.copy(rent = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Down payment",
                    valueText = "${state.input.downPct.roundToInt()}%",
                    value = state.input.downPct.toFloat(),
                    range = 5f..100f,
                    testTag = "uw_slider_down",
                    onValueChange = { v -> viewModel.updateInsightsInput { it.copy(downPct = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Note rate",
                    valueText = Formatters.pct(state.input.rate, 2),
                    value = state.input.rate.toFloat(),
                    range = 3f..11f,
                    testTag = "uw_slider_rate",
                    onValueChange = { v -> viewModel.updateInsightsInput { it.copy(rate = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Operating load",
                    valueText = "${state.input.opexPct.roundToInt()}%",
                    value = state.input.opexPct.toFloat(),
                    range = 15f..65f,
                    teachNote = "Taxes, insurance, management, maintenance, and vacancy share.",
                    showTeach = teachMe,
                    testTag = "uw_slider_opex",
                    onValueChange = { v -> viewModel.updateInsightsInput { it.copy(opexPct = v.toDouble()) } }
                )
                PlanningSlider(
                    label = "Base rehab budget",
                    valueText = Formatters.money(state.input.rehab, currency = currency),
                    value = state.input.rehab.toFloat(),
                    range = 0f..200_000f,
                    testTag = "uw_slider_rehab",
                    onValueChange = { v -> viewModel.updateInsightsInput { it.copy(rehab = v.toDouble()) } }
                )
            }
        }

        // Renovation Value Engineering Levers
        item {
            EtchedSectionHeader(
                "03",
                "Renovation Value Engineering",
                "Toggle interventions to see rent lift, ARV impact, and operating load changes."
            )
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                PropertyUnderwritingEngine.RENOVATION_LEVERS.forEachIndexed { idx, lever ->
                    val checked = state.selectedLevers.contains(lever.id)
                    if (idx > 0) HorizontalDivider(color = tokens.rule, modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { viewModel.toggleRenovationLever(lever.id) }
                            .testTag("lever_${lever.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { viewModel.toggleRenovationLever(lever.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lever.label, style = MaterialTheme.typography.titleSmall, color = tokens.ink)
                            Text(
                                text = "${Formatters.money(lever.cost, currency = currency)} · +${lever.rentLiftPct}% rent · +${lever.valueLiftPct}% value" +
                                    if (lever.opexDelta != 0.0) " · ${lever.opexDelta}% opex" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accent
                            )
                            if (teachMe) {
                                Text(lever.teach, style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "All-in basis",
                        value = Formatters.money(res.allInBasis, currency = currency),
                        receipt = "price + ${Formatters.money(res.rehab, currency = currency)} rehab",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Estimated ARV",
                        value = Formatters.money(res.arv, currency = currency),
                        receipt = "${Formatters.pct(res.ltv, 0)} LTV · ${String.format("%.2fx", res.equityMultiple)} eq. mult",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 10-Year Equity Projection Chart
        item {
            EtchedSectionHeader(
                "04",
                "10-Year Equity & Cash Flow",
                "4.0% annual appreciation · 3.0% rent growth · 30-yr amortizing debt."
            )
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                TenYearEquityChart(projection = res.projection)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = tokens.rule)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Year", style = MaterialTheme.typography.labelSmall, color = tokens.muted, modifier = Modifier.width(38.dp))
                    Text("Value", style = MaterialTheme.typography.labelSmall, color = tokens.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text("Equity", style = MaterialTheme.typography.labelSmall, color = tokens.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text("Loan", style = MaterialTheme.typography.labelSmall, color = tokens.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
                listOf(0, 2, 4, 6, 9).forEach { idx ->
                    val yr = res.projection[idx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Yr ${yr.year}", style = MaterialTheme.typography.bodySmall, color = tokens.ink2, modifier = Modifier.width(38.dp))
                        Text(Formatters.money(yr.propertyValue, currency = currency), style = MaterialTheme.typography.bodySmall, color = tokens.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(Formatters.money(yr.equity, currency = currency), style = MaterialTheme.typography.bodySmall, color = tokens.accent, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(Formatters.money(yr.loanBalance, currency = currency), style = MaterialTheme.typography.bodySmall, color = tokens.gold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    }
                }
            }
        }

        // 8-Run DOE Stress + 5x5 DSCR Grid
        item {
            EtchedSectionHeader(
                "05",
                "Lender Stress & DSCR Sensitivity",
                "8-run DOE stress (+/-0.5% rate, +/-20% rehab, +/-4% opex): ${state.doe.passCount}/8 pass 1.20x floor."
            )
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "DOE Pass Rate",
                        value = "${state.doe.passCount} / 8",
                        receipt = "mean DSCR ${Formatters.ratio(state.doe.mean)}",
                        modifier = Modifier.weight(1f),
                        valueColor = if (state.doe.passCount >= 6) tokens.ok else tokens.warn
                    )
                    RecessedWell(
                        label = "Break-even occ.",
                        value = Formatters.pct(res.breakEvenOccupancy, 0),
                        receipt = "(opex + debt) / gross",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "DSCR GRID: NOTE RATE (ROWS) x OPERATING LOAD (COLS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.muted
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Rate", style = MaterialTheme.typography.labelSmall, color = tokens.faint, modifier = Modifier.width(46.dp))
                    state.dscrGrid.opexSteps.forEach { op ->
                        Text(
                            text = "${op.roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.faint,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                state.dscrGrid.rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format("%.2f%%", row.rate),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.ink2,
                            modifier = Modifier.width(46.dp)
                        )
                        row.cells.forEach { cell ->
                            val (bg, fg) = when (cell.status) {
                                DscrStatus.COMFORTABLE -> tokens.okSoft to tokens.ok
                                DscrStatus.PASS -> tokens.accent.copy(alpha = 0.14f) to tokens.accent
                                DscrStatus.TIGHT -> tokens.warnSoft to tokens.warn
                                DscrStatus.FAIL -> tokens.critSoft to tokens.crit
                                DscrStatus.UNKNOWN -> tokens.wellHi to tokens.muted
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = String.format("%.2f", cell.dscr),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = fg
                                )
                                Text(
                                    text = cell.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        }

        // Submarket Evidence & Incentives
        item {
            EtchedSectionHeader(
                "06",
                "Submarket Evidence · ${market.name}",
                "FIPS ${market.fips} · ${market.source}"
            )
            Spacer(Modifier.height(10.dp))
            MachinedPlate {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Median income",
                        value = Formatters.money(market.medianIncome, currency = currency),
                        receipt = "pop. growth ${market.populationGrowthPct}%/yr",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Vacancy / Rent load",
                        value = "${market.vacancyPct}%",
                        receipt = "${market.rentToIncomePct}% rent-to-income",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                market.incentives.forEach { inc ->
                    Spacer(Modifier.height(6.dp))
                    Text("${inc.name} (${inc.kind})", style = MaterialTheme.typography.titleSmall, color = tokens.gold)
                    Text(inc.note, style = MaterialTheme.typography.bodySmall, color = tokens.ink2)
                }
            }
        }

        // ODASI Demographic Intelligence & Ultra-Efficient Renovation ROI Optimizer
        item {
            val plan = state.renovationPlan
            val demo = plan.marketProfile
            EtchedSectionHeader(
                "07",
                "ODASI Renovation ROI & Demographic Intel",
                "ACS MOE uncertainty propagation, payback-ranked interventions, incentive mining (≤25%), and zoning pre-checks."
            )
            Spacer(Modifier.height(10.dp))
            MachinedPlate(accentRim = true) {
                Text("TARGET OCCUPANT COHORT", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DemographicCohort.entries.forEach { cohort ->
                        FilterChip(
                            selected = state.selectedCohort == cohort,
                            onClick = { viewModel.selectDemographicCohort(cohort) },
                            label = { Text(cohort.label) },
                            modifier = Modifier.testTag("cohort_${cohort.id}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PlanningSlider(
                    label = "Renovation budget cap",
                    value = state.renovationBudgetCap.toFloat(),
                    valueText = Formatters.money(state.renovationBudgetCap, currency = currency),
                    range = 5_000f..95_000f,
                    steps = 17,
                    onValueChange = { viewModel.updateRenovationBudget(it.toDouble()) },
                    testTag = "insights_odasi_budget_slider"
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "ACS Income (±MOE)",
                        value = Formatters.compactMoney(demo.medianIncome, currency),
                        receipt = "±${Formatters.compactMoney(demo.medianIncomeMoe, currency)} · WFH ${demo.wfhSharePct}%",
                        modifier = Modifier.weight(1f)
                    )
                    RecessedWell(
                        label = "Net Bundle Cost",
                        value = Formatters.money(plan.totalNetCost, currency = currency),
                        receipt = "Incentives -${Formatters.money(plan.totalIncentiveSavings, currency = currency)} (${"%.1f".format(plan.effectiveDiscountPct)}%)",
                        modifier = Modifier.weight(1f),
                        valueColor = tokens.ok
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecessedWell(
                        label = "Est. Rent Lift (MOE)",
                        value = "+${Formatters.money(plan.combinedMonthlyRentGain, currency = currency)}/mo",
                        receipt = "Range +${Formatters.money(plan.combinedRentGainLow, currency = currency)}–+${Formatters.money(plan.combinedRentGainHigh, currency = currency)}",
                        modifier = Modifier.weight(1f),
                        valueColor = tokens.accent
                    )
                    RecessedWell(
                        label = "Blended Payback",
                        value = if (plan.combinedPaybackMonths > 0.0) "${"%.1f".format(plan.combinedPaybackMonths)} mo" else "—",
                        receipt = "${plan.selectedBundle.size} of ${plan.rankedAll.size} ranked selected",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (plan.selectedBundle.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("CHEAPEST, HIGHEST-RETURN BUNDLE", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                    Spacer(Modifier.height(4.dp))
                    plan.selectedBundle.take(5).forEachIndexed { idx, ranked ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${idx + 1}. ${ranked.intervention.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.ink
                                )
                                Text(
                                    "${ranked.intervention.category.label} · Net ${Formatters.money(ranked.netCostAfterIncentives, currency = currency)} · +${Formatters.money(ranked.monthlyRentGain, currency = currency)}/mo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.muted
                                )
                            }
                            StatusReadoutPill("${"%.0f".format(ranked.paybackMonths)}m payback", SignalTone.OK)
                        }
                    }
                }
                if (plan.zoningChecks.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = tokens.rule)
                    Spacer(Modifier.height(8.dp))
                    Text("ZONING & CODE PRE-CHECK", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                    Spacer(Modifier.height(4.dp))
                    plan.zoningChecks.forEach { z ->
                        val tone = when (z.severity) {
                            "PERMIT_REQUIRED" -> SignalTone.WARN
                            "REVIEW" -> SignalTone.ACCENT
                            else -> SignalTone.OK
                        }
                        StatusReadoutPill("${z.ruleId} · ${z.title}", tone)
                        Spacer(Modifier.height(3.dp))
                        Text("${z.detail} ${z.pathway}", style = MaterialTheme.typography.bodySmall, color = tokens.ink2)
                        Spacer(Modifier.height(6.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::applyOptimizedRenovations,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("insights_apply_odasi_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = tokens.accentInk
                    )
                ) {
                    Text("Apply Matching Levers & Sign Merkle Receipt")
                }
            }
        }

        item {
            DisclosureFooter(PropertyUnderwritingEngine.DISCLOSURE)
        }
    }

    if (showProof) {
        AlertDialog(
            onDismissRequest = { showProof = false },
            title = { Text("Underwriting Glossary & Assumptions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Engine: ${PropertyUnderwritingEngine.ENGINE_VERSION}", style = MaterialTheme.typography.labelMedium)
                    HorizontalDivider()
                    PropertyUnderwritingEngine.GLOSSARY.forEach { g ->
                        Column {
                            Text(g.term, fontWeight = FontWeight.SemiBold)
                            Text("${g.plain} (${g.formula})", style = MaterialTheme.typography.bodySmall)
                            Text("Caution: ${g.caution}", style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProof = false }) { Text("Close") }
            }
        )
    }
}
