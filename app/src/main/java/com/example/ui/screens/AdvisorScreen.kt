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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.engine.AdvisorEngine
import com.example.domain.engine.AdvisorEngine.MacroRegime
import com.example.domain.engine.Formatters
import com.example.ui.components.DisclosureFooter
import com.example.ui.components.EtchedSectionHeader
import com.example.ui.components.FactorProgressRow
import com.example.ui.components.MachinedPlate
import com.example.ui.components.RecessedWell
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.SignalTone
import com.example.ui.components.StatusReadoutPill
import com.example.ui.state.AdvisorTab
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency

@Composable
fun AdvisorScreen(viewModel: FiduciaryViewModel) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val state by viewModel.advisor.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MachinedPlate(accentRim = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TRUST INFRASTRUCTURE LAYER", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                        Text("Advisor Command Center", style = MaterialTheme.typography.headlineSmall, color = tokens.ink)
                    }
                    StatusReadoutPill("SR 11-7 Preview", SignalTone.ACCENT)
                }
                Spacer(Modifier.height(10.dp))
                SegmentedSelector(
                    options = AdvisorTab.entries,
                    selected = state.tab,
                    labelOf = { it.label },
                    onSelect = viewModel::selectAdvisorTab,
                    tagPrefix = "advisor_tab"
                )
                if (state.crmScreenMessage.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(state.crmScreenMessage, style = MaterialTheme.typography.bodySmall, color = tokens.ok)
                }
            }
        }

        when (state.tab) {
            AdvisorTab.GUARD -> {
                item {
                    MachinedPlate {
                        EtchedSectionHeader(
                            "01",
                            "FiduciaryOSGuard & 10,000-bps SHAP",
                            "Screens advisory text for education-only compliance, redacts PII, and decomposes drivers."
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.guardDraft,
                            onValueChange = viewModel::updateGuardDraft,
                            label = { Text("Advisory draft to screen") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("advisor_guard_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = viewModel::runGuardEvaluation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("advisor_guard_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.accentInk)
                        ) {
                            Text("Evaluate & Sign Receipt")
                        }
                        Spacer(Modifier.height(12.dp))
                        val eval = state.guardResult
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            RecessedWell(
                                label = "Compliance gate",
                                value = if (eval.allowed) "PASS" else "WITHHELD",
                                receipt = "${eval.piiRedactedCount} PII redacted",
                                modifier = Modifier.weight(1f),
                                valueColor = if (eval.allowed) tokens.ok else tokens.crit
                            )
                            RecessedWell(
                                label = "SHAP sum",
                                value = "${eval.shapSumBps} bps",
                                receipt = if (eval.additivityVerified) "additivity verified" else "mismatch",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (eval.flags.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            eval.flags.forEach { flag ->
                                StatusReadoutPill(flag, SignalTone.CRIT)
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("REDACTED EGRESS TEXT", style = MaterialTheme.typography.labelSmall, color = tokens.muted)
                        Text(eval.redactedText, style = MaterialTheme.typography.bodySmall, color = tokens.ink2)
                        Spacer(Modifier.height(10.dp))
                        eval.shapFactors.forEach { factor ->
                            FactorProgressRow(
                                label = factor.key,
                                value = factor.bps / 100.0,
                                weightPct = factor.bps / 100
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${eval.receiptId} · ${eval.signatureScheme} · SHA256 ${eval.sha256Digest.take(18)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.gold
                        )
                    }
                }

                item {
                    val latestBundle = state.attestationChain.lastOrNull()
                    MachinedPlate {
                        EtchedSectionHeader(
                            "02",
                            "Offline Merkle Attestation Chain",
                            "Tamper-evident SHA-256 Merkle receipts over non-PII inputs & outputs (ported from k-dense-byok)."
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            RecessedWell(
                                label = "Chain Integrity",
                                value = if (state.chainIntegrityValid) "INTACT" else "TAMPERED",
                                receipt = "${state.attestationChain.size} linked receipt(s)",
                                modifier = Modifier.weight(1f),
                                valueColor = if (state.chainIntegrityValid) tokens.ok else tokens.crit
                            )
                            RecessedWell(
                                label = "Latest Receipt",
                                value = latestBundle?.analysisId?.take(12) ?: "NONE",
                                receipt = latestBundle?.analysisType?.label ?: "Run any model",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (latestBundle != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Input Merkle Root: ${latestBundle.inputRoot.take(24)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.ink2
                            )
                            Text(
                                text = "Attestation Hash: ${latestBundle.attestationHash.take(24)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.gold
                            )
                        }
                        state.latestVerification?.let { ver ->
                            Spacer(Modifier.height(6.dp))
                            StatusReadoutPill(
                                label = if (ver.valid) "Verified Offline" else "Verification Failed",
                                tone = if (ver.valid) SignalTone.OK else SignalTone.CRIT
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(ver.reason, style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = viewModel::verifyLatestAttestation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("advisor_verify_merkle_btn")
                        ) {
                            Text("Verify Offline Merkle Chain")
                        }
                    }
                }
            }

            AdvisorTab.CRM -> {
                items(AdvisorEngine.EXAMPLE_HOUSEHOLDS, key = { it.id }) { household ->
                    val isSelected = household.id == state.selectedHouseholdId
                    MachinedPlate(
                        accentRim = isSelected,
                        modifier = Modifier
                            .clickable { viewModel.loadCrmHousehold(household) }
                            .testTag("crm_${household.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(household.name, style = MaterialTheme.typography.titleMedium, color = tokens.ink)
                                Text(
                                    "Age ${household.age} · ${household.state} · Net worth ${Formatters.money(household.netWorth, currency = currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.muted
                                )
                            }
                            StatusReadoutPill("DNA ${household.dnaScore}", SignalTone.ACCENT)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Trigger: ${household.trigger}", style = MaterialTheme.typography.bodyMedium, color = tokens.gold)
                        Text(household.emailPreview, style = MaterialTheme.typography.bodySmall, color = tokens.ink2)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.loadCrmHousehold(household) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Load into Guard")
                            }
                            Button(
                                onClick = { viewModel.screenSelectedHouseholdOutreach(household) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.accentInk)
                            ) {
                                Text("Screen Outreach")
                            }
                        }
                    }
                }
            }

            AdvisorTab.STRESS -> {
                item {
                    MachinedPlate {
                        EtchedSectionHeader(
                            "01",
                            "Regime-Calibrated Monte Carlo & Conformal UQ",
                            "250-path seeded simulation over 25 years (${Formatters.compactMoney(750_000.0, currency)} start, ${Formatters.compactMoney(40_000.0, currency)}/yr draw)."
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MacroRegime.entries.forEach { reg ->
                                FilterChip(
                                    selected = state.selectedRegime == reg,
                                    onClick = { viewModel.runRegimeStress(reg) },
                                    label = { Text(reg.label.substringBefore(" /")) },
                                    modifier = Modifier.testTag("regime_${reg.id}")
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val mc = state.monteCarloResult
                        val ci = mc.wilson95
                        val band = mc.conformalTerminalBand
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            RecessedWell(
                                label = "Durability (95% Wilson CI)",
                                value = Formatters.pct(mc.successProbabilityPct, 1),
                                receipt = "95% CI: ${"%.1f".format(ci.lowPct)}%–${"%.1f".format(ci.highPct)}% (n=${ci.sampleSize})",
                                modifier = Modifier.weight(1f),
                                valueColor = if (mc.successProbabilityPct >= 80) tokens.ok else tokens.warn
                            )
                            RecessedWell(
                                label = "P50 Terminal",
                                value = Formatters.money(mc.p50TerminalBalance, currency = currency),
                                receipt = "P10 ${Formatters.money(mc.p10TerminalBalance, currency = currency)} · P90 ${Formatters.money(mc.p90TerminalBalance, currency = currency)}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            RecessedWell(
                                label = "Conformal 90% Band",
                                value = "${Formatters.compactMoney(band.low90, currency)}–${Formatters.compactMoney(band.high90, currency)}",
                                receipt = "Distribution-free finite-sample",
                                modifier = Modifier.weight(1f)
                            )
                            RecessedWell(
                                label = "Conformal 95% Band",
                                value = "${Formatters.compactMoney(band.low95, currency)}–${Formatters.compactMoney(band.high95, currency)}",
                                receipt = if (band.regimeShiftActive) "+10% shift cushion" else "Exchangeable baseline",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        StatusReadoutPill(
                            label = if (band.regimeShiftActive) "Regime-Shift UQ Cushion Active" else "Conformal Calibration Nominal",
                            tone = if (band.regimeShiftActive) SignalTone.WARN else SignalTone.OK
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(band.exchangeabilityNote, style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                    }
                }

                item {
                    MachinedPlate {
                        EtchedSectionHeader(
                            "02",
                            "Document Risk Scanner",
                            "Deterministic policy/statement term extraction and liquidity/fee flag detection."
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.docFilename,
                            onValueChange = { viewModel.updateDocScanInputs(filename = it) },
                            label = { Text("Document filename") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.docText,
                            onValueChange = { viewModel.updateDocScanInputs(text = it) },
                            label = { Text("Extracted statement text") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("advisor_doc_text")
                        )
                        Spacer(Modifier.height(10.dp))
                        val doc = state.docScanResult
                        Text("Category: ${doc.category}", style = MaterialTheme.typography.titleSmall, color = tokens.accent)
                        Text(
                            "Terms: ${doc.dollarAmounts.joinToString(", ").ifEmpty { "None" }} | Rates: ${doc.percentages.joinToString(", ").ifEmpty { "None" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.ink2
                        )
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = tokens.rule)
                        Spacer(Modifier.height(6.dp))
                        doc.riskFlags.forEach { flag ->
                            val tone = when (flag.severity) {
                                "HIGH" -> SignalTone.CRIT
                                "MEDIUM" -> SignalTone.WARN
                                else -> SignalTone.OK
                            }
                            StatusReadoutPill("${flag.severity} · ${flag.category}", tone)
                            Spacer(Modifier.height(4.dp))
                            Text(flag.rationale, style = MaterialTheme.typography.bodySmall, color = tokens.muted)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text("Vault anchor: ${doc.sha256Anchor.take(24)}...", style = MaterialTheme.typography.labelSmall, color = tokens.gold)
                    }
                }
            }
        }

        item {
            DisclosureFooter(stringResource(R.string.disclosure_banner))
        }
    }
}
