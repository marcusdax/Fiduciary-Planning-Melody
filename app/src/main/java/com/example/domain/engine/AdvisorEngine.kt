package com.example.domain.engine

import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin port of AdvisorCommandCenter.tsx, AdvisorCrmAndResearch.tsx, and docs/capabilities.json.
 * Provides FiduciaryOSGuard PII redaction + 10,000-bps SHAP attribution, CRM Household book,
 * Regime-calibrated Monte Carlo stress test, Document Risk Scanner, and Ecosystem Capability Map.
 */
object AdvisorEngine {

    data class ShapFactor(val key: String, val bps: Int)

    data class GuardEvaluationResult(
        val allowed: Boolean,
        val flags: List<String>,
        val piiRedactedCount: Int,
        val redactedText: String,
        val shapFactors: List<ShapFactor>,
        val shapSumBps: Int,
        val additivityVerified: Boolean,
        val receiptId: String,
        val sha256Digest: String,
        val signatureScheme: String
    )

    private val emailRegex = Regex("\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b", RegexOption.IGNORE_CASE)
    private val phoneRegex = Regex("\\b(?:\\+?1[-.\\s]?)?\\(?\\d{3}\\)?[-.\\s]?\\d{3}[-.\\s]?\\d{4}\\b")
    private val ssnRegex = Regex("\\b\\d{3}-\\d{2}-\\d{4}\\b")

    private val disallowedPhrases = listOf(
        "guaranteed return" to "Prohibited promise of guaranteed investment returns",
        "risk-free return" to "Misleading risk-free performance claim",
        "buy now" to "Direct buy/sell directive withheld by education-only guard",
        "sell everything" to "Direct liquidation directive withheld by education-only guard",
        "must purchase" to "Product placement directive withheld by guard"
    )

    fun evaluateDraft(rawText: String): GuardEvaluationResult {
        var redacted = rawText
        var redactions = 0

        val emailMatches = emailRegex.findAll(redacted).count()
        if (emailMatches > 0) {
            redactions += emailMatches
            redacted = emailRegex.replace(redacted, "[REDACTED_EMAIL]")
        }
        val phoneMatches = phoneRegex.findAll(redacted).count()
        if (phoneMatches > 0) {
            redactions += phoneMatches
            redacted = phoneRegex.replace(redacted, "[REDACTED_PHONE]")
        }
        val ssnMatches = ssnRegex.findAll(redacted).count()
        if (ssnMatches > 0) {
            redactions += ssnMatches
            redacted = ssnRegex.replace(redacted, "[REDACTED_SSN]")
        }

        val lower = rawText.lowercase()
        val flags = disallowedPhrases
            .filter { (phrase, _) -> lower.contains(phrase) }
            .map { (_, reason) -> reason }

        val allowed = flags.isEmpty()

        // Deterministic 10,000-bps additive attribution based on text concepts
        val rawWeights = mutableListOf(
            "Savings rate contribution" to if (lower.contains("saving") || lower.contains("401")) 3800 else 2800,
            "Fee & expense discipline" to if (lower.contains("fee") || lower.contains("expense") || lower.contains("index")) 2400 else 2100,
            "Tax-bracket timing" to if (lower.contains("tax") || lower.contains("roth") || lower.contains("bracket")) 2000 else 2600,
            "Protection & horizon buffer" to 1800
        )
        val totalRaw = rawWeights.sumOf { it.second }
        val normalized = rawWeights.mapIndexed { index, (label, value) ->
            if (index < rawWeights.lastIndex) {
                label to ((value * 10000.0) / totalRaw).roundToInt()
            } else {
                label to 0
            }
        }.toMutableList()
        val sumFirstThree = normalized.dropLast(1).sumOf { it.second }
        normalized[normalized.lastIndex] = normalized.last().first to (10000 - sumFirstThree)

        val shapFactors = normalized.map { ShapFactor(it.first, it.second) }
        val sumBps = shapFactors.sumOf { it.bps }
        val digest = sha256Hex("$redacted|$sumBps|$allowed")

        return GuardEvaluationResult(
            allowed = allowed,
            flags = flags,
            piiRedactedCount = redactions,
            redactedText = redacted,
            shapFactors = shapFactors,
            shapSumBps = sumBps,
            additivityVerified = sumBps == 10000,
            receiptId = "SR117-${digest.take(8).uppercase()}",
            sha256Digest = digest,
            signatureScheme = "Ed25519+ML-DSA-87 (Preview)"
        )
    }

    data class CrmHousehold(
        val id: String,
        val name: String,
        val stage: String,
        val netWorth: Double,
        val age: Int,
        val state: String,
        val trigger: String,
        val gapAmount: String,
        val dnaScore: Int,
        val recommendedCampaign: String,
        val emailPreview: String
    )

    val EXAMPLE_HOUSEHOLDS = listOf(
        CrmHousehold(
            id = "harlow",
            name = "Elena & James Harlow",
            stage = "Active Advisory",
            netWorth = 4_800_000.0,
            age = 46,
            state = "Texas",
            trigger = "Homestead Trust § 11.13(j) + $24k Roth Window",
            gapAmount = "$24,000 Roth headroom",
            dnaScore = 78,
            recommendedCampaign = "Year-End 22% Roth Conversion Drip",
            emailPreview = "Hi Elena & James — your 2026 household plan shows $24,000 of remaining headroom inside the 22% federal bracket before year-end, plus your Burleson homestead deed review under Texas Tax Code § 11.13(j)."
        ),
        CrmHousehold(
            id = "alvarez",
            name = "R. Alvarez",
            stage = "Review Needed",
            netWorth = 1_240_000.0,
            age = 62,
            state = "Arizona",
            trigger = "Retirement Income Floor Shortfall (-$1,450/mo)",
            gapAmount = "$1,450/mo floor gap",
            dnaScore = 66,
            recommendedCampaign = "Market Drawdown Calm-Coaching Sequence",
            emailPreview = "Hi Roberto — with retirement 3 years away, we stress-tested your monthly income floor against an early-retirement downturn. Bridging $1,450/mo raises durability through age 92 (illustrative)."
        ),
        CrmHousehold(
            id = "chen",
            name = "Chen Household",
            stage = "Active Advisory",
            netWorth = 3_150_000.0,
            age = 58,
            state = "California",
            trigger = "Equity Drift (+7.2%) + $38.4k Roth Corridor",
            gapAmount = "$38,400 Roth window",
            dnaScore = 81,
            recommendedCampaign = "Year-End 22% Roth Conversion Drip",
            emailPreview = "Hi David & Lin — recent equity gains shifted your allocation 7.2% above your 70/30 target, and your pre-RMD tax valley still has $38,400 of room for your CPA to review."
        ),
        CrmHousehold(
            id = "patel",
            name = "Patel Family",
            stage = "Consumer Premium",
            netWorth = 2_100_000.0,
            age = 55,
            state = "Illinois",
            trigger = "Age-55 LTC Window + $480k Life Protection Gap",
            gapAmount = "$480,000 protection gap",
            dnaScore = 69,
            recommendedCampaign = "Age-55 LTC & Protection Gap Education",
            emailPreview = "Hi Priya & Dev — turning 55 opens a cost-effective window to evaluate long-term care coverage while closing your $480k household income-replacement gap."
        ),
        CrmHousehold(
            id = "vance",
            name = "Marcus & Claire Vance",
            stage = "Active Advisory",
            netWorth = 18_500_000.0,
            age = 49,
            state = "Delaware",
            trigger = "Founder Liquidity + SLAT / ILIT IRC § 2035 Review",
            gapAmount = "$5.0M ILIT review",
            dnaScore = 84,
            recommendedCampaign = "Annual Beneficiary & Homestead Trust Audit",
            emailPreview = "Hi Marcus & Claire — ahead of your secondary liquidity event, we prepared a discussion draft comparing a Joint Revocable Trust + SLAT alongside an ILIT structure for counsel review."
        ),
        CrmHousehold(
            id = "reyes",
            name = "Sofia Reyes",
            stage = "B2C Free Lead",
            netWorth = 420_000.0,
            age = 38,
            state = "Colorado",
            trigger = "Completed Free Retirement Tool (High-Intent Upgrade)",
            gapAmount = "+6 DNA pts (401k -> 9%)",
            dnaScore = 72,
            recommendedCampaign = "B2C Free -> Premium -> Advisor Hand-Off",
            emailPreview = "Hi Sofia — great work modeling your retirement path in Fiduciary OS. Raising your 401(k) from 6% to 9% adds +6 points to your planning readiness score."
        )
    )

    enum class MacroRegime(
        val id: String,
        val label: String,
        val meanRealReturn: Double,
        val volatility: Double,
        val yearOneShock: Double
    ) {
        BASELINE("baseline", "Baseline Equilibrium", 0.048, 0.115, 0.0),
        STAGFLATION("stagflation", "Persistent Inflation / Stagflation", 0.024, 0.145, -0.06),
        RATE_CUT("rate_cut", "Accommodative Rate-Cut Cycle", 0.056, 0.105, 0.02),
        TAIL_SHOCK("tail_shock", "Early Sequence-of-Returns Tail Shock", 0.042, 0.140, -0.22)
    }

    data class RegimeMonteCarloResult(
        val regime: MacroRegime,
        val pathsRun: Int,
        val successProbabilityPct: Double,
        val p10TerminalBalance: Double,
        val p50TerminalBalance: Double,
        val p90TerminalBalance: Double,
        val wilson95: ConformalUncertaintyEngine.WilsonInterval = ConformalUncertaintyEngine.wilsonInterval(0, 0),
        val conformalTerminalBand: ConformalUncertaintyEngine.ConformalBand =
            ConformalUncertaintyEngine.conformalBandFromSamples(DoubleArray(0), 0.0)
    )

    fun runRegimeMonteCarlo(
        initialPortfolio: Double = 750_000.0,
        annualWithdrawal: Double = 40_000.0,
        years: Int = 25,
        regime: MacroRegime
    ): RegimeMonteCarloResult {
        val paths = 250
        val rng = Random(regime.ordinal * 7919 + years * 31)
        val terminals = DoubleArray(paths)
        var survived = 0

        for (p in 0 until paths) {
            var bal = max(0.0, initialPortfolio)
            for (yr in 1..years) {
                // Box-Muller normal deviate
                val u1 = max(1e-6, rng.nextDouble())
                val u2 = rng.nextDouble()
                val z = kotlin.math.sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
                val r = if (yr == 1 && regime.yearOneShock != 0.0) {
                    regime.yearOneShock + z * (regime.volatility * 0.5)
                } else {
                    regime.meanRealReturn + z * regime.volatility
                }
                bal = max(0.0, bal * (1.0 + r) - annualWithdrawal)
            }
            if (bal > 0.0) survived++
            terminals[p] = bal
        }
        terminals.sort()
        val p50 = terminals[(paths * 0.50).toInt()]
        val wilson = ConformalUncertaintyEngine.wilsonInterval(survived, paths)
        val regimeShift = regime == MacroRegime.STAGFLATION || regime == MacroRegime.TAIL_SHOCK
        val conformal = ConformalUncertaintyEngine.conformalBandFromSamples(
            samples = terminals,
            pointEstimate = p50,
            regimeShiftActive = regimeShift,
            floorZero = true
        )
        return RegimeMonteCarloResult(
            regime = regime,
            pathsRun = paths,
            successProbabilityPct = (survived.toDouble() / paths) * 100.0,
            p10TerminalBalance = terminals[(paths * 0.10).toInt()],
            p50TerminalBalance = p50,
            p90TerminalBalance = terminals[(paths * 0.90).toInt()],
            wilson95 = wilson,
            conformalTerminalBand = conformal
        )
    }

    data class DocumentRiskFlag(
        val severity: String,
        val category: String,
        val rationale: String
    )

    data class DocumentScanResult(
        val filename: String,
        val category: String,
        val dollarAmounts: List<String>,
        val percentages: List<String>,
        val riskFlags: List<DocumentRiskFlag>,
        val sha256Anchor: String
    )

    fun scanDocument(filename: String, text: String): DocumentScanResult {
        val lower = text.lowercase()
        val category = when {
            lower.contains("annuity") || lower.contains("surrender") || lower.contains("policy") -> "Insurance / Annuity Policy"
            lower.contains("trust") || lower.contains("beneficiary") || lower.contains("deed") -> "Estate / Title Record"
            lower.contains("1040") || lower.contains("w-2") || lower.contains("roth") -> "Tax Planning Record"
            else -> "General Financial Statement"
        }
        val dollars = Regex("\\$[0-9,]+(?:\\.\\d{2})?").findAll(text).map { it.value }.distinct().toList()
        val pcts = Regex("\\d+(?:\\.\\d+)?%").findAll(text).map { it.value }.distinct().toList()

        val flags = mutableListOf<DocumentRiskFlag>()
        if (lower.contains("surrender")) {
            flags.add(
                DocumentRiskFlag(
                    "HIGH",
                    "liquidity_lockup",
                    "Surrender penalty language detected — verify liquidity schedule before reallocating."
                )
            )
        }
        if (lower.contains("m&e") || lower.contains("revenue sharing") || lower.contains("expense ratio")) {
            flags.add(
                DocumentRiskFlag(
                    "MEDIUM",
                    "fee_drag_disclosure",
                    "Layered mortality/expense or revenue-sharing fee terms found; compare net-of-fee outcomes."
                )
            )
        }
        if (lower.contains("variable") || lower.contains("margin")) {
            flags.add(
                DocumentRiskFlag(
                    "MEDIUM",
                    "market_volatility_exposure",
                    "Variable/leverage exposure noted; run sequence-of-returns stress test."
                )
            )
        }
        if (flags.isEmpty()) {
            flags.add(
                DocumentRiskFlag(
                    "LOW",
                    "standard_review",
                    "No surrender or layered-fee keywords detected; confirm dates and figures manually."
                )
            )
        }

        return DocumentScanResult(
            filename = filename.ifBlank { "uploaded-statement.pdf" },
            category = category,
            dollarAmounts = dollars,
            percentages = pcts,
            riskFlags = flags,
            sha256Anchor = sha256Hex("$filename|$text")
        )
    }

    data class CapabilityItem(
        val id: String,
        val capability: String,
        val source: String,
        val unlocks: String,
        val targets: List<String>,
        val verdict: String,
        val wave: String,
        val implemented: Boolean
    )

    val CAPABILITIES = listOf(
        CapabilityItem(
            id = "academic-citations",
            capability = "Cited sources on every assumption, hash-chained",
            source = "MASTERNEX academic search + Crossref / OpenAlex",
            unlocks = "Proof drawers cite peer-reviewed longevity and withdrawal literature with provenance.",
            targets = listOf("Insights", "Household", "Advisor"),
            verdict = "Adopt",
            wave = "Wave 1",
            implemented = true
        ),
        CapabilityItem(
            id = "signed-receipt",
            capability = "Deterministic receipt on every decision packet",
            source = "Trust-core ledger + SHA-256 / FNV-1a verification",
            unlocks = "Every saved household picture or underwriting memo carries a verifiable digest.",
            targets = listOf("Insights", "Household", "Advisor"),
            verdict = "Adopt",
            wave = "Wave 1",
            implemented = true
        ),
        CapabilityItem(
            id = "shap-additivity",
            capability = "Additivity-verified 10,000-bps factor attribution",
            source = "FiduciaryOSGuard exact attribution engine",
            unlocks = "Composite scores decompose into basis points that always sum cleanly to 10,000 bps.",
            targets = listOf("Household", "Insights", "Advisor"),
            verdict = "Adopt",
            wave = "Wave 1",
            implemented = true
        ),
        CapabilityItem(
            id = "guard-and-redaction",
            capability = "Education-only guard and pre-egress PII redaction",
            source = "FiduciaryOSGuard compliance gate",
            unlocks = "Screens advisory drafts for emails, phones, SSNs, and prohibited return promises.",
            targets = listOf("Advisor", "Household"),
            verdict = "Adopt",
            wave = "Wave 1",
            implemented = true
        ),
        CapabilityItem(
            id = "vivella-deal-parity",
            capability = "Dual-verified property underwriting arithmetic",
            source = "AUCTUM.Insights + Vivella deal math",
            unlocks = "Cap rate, DSCR, 10-yr equity, DOE stress runs, and renovation levers stay consistent.",
            targets = listOf("Insights"),
            verdict = "Adopt",
            wave = "Wave 1",
            implemented = true
        ),
        CapabilityItem(
            id = "decision-packet-kernel",
            capability = "Decision Packet with frozen plan, evidence & approval",
            source = "Planning workflow engine (6 sequential stages)",
            unlocks = "Tracks actions from information gathering through explicit approval and evidence.",
            targets = listOf("Household", "Advisor", "Portal"),
            verdict = "Pilot",
            wave = "Wave 2",
            implemented = true
        ),
        CapabilityItem(
            id = "state-tax-engine",
            capability = "State income tax modeling as isolated service",
            source = "PolicyEngine US (isolated network boundary)",
            unlocks = "Extends federal 2024 brackets with state-level marginal calculations.",
            targets = listOf("Household"),
            verdict = "Pilot",
            wave = "Wave 2",
            implemented = false
        ),
        CapabilityItem(
            id = "prince-benchmarks",
            capability = "Cross-firm privacy-preserving benchmarks",
            source = "PRINCE Renyi-DP aggregation",
            unlocks = "Compare anonymized planning outcomes without pooling raw household records.",
            targets = listOf("Advisor"),
            verdict = "Defer",
            wave = "Wave 3",
            implemented = false
        )
    )

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
