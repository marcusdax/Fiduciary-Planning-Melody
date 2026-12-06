package com.example.domain.engine

import java.security.MessageDigest

/**
 * Pure Kotlin port of k-dense-byok/masternex/intel/zk_attest.py (FiduciaryAnalysisProver)
 * and MASTERNEX.os ACPLedger hash-chaining.
 *
 * Produces tamper-evident, Merkle-committed attestation bundles for fiduciary calculations
 * (tax, Monte Carlo, annuity, property underwriting, household picture) with zero PII in
 * summaries and instant offline verification.
 */
object FiduciaryAttestationEngine {

    const val ENGINE_VERSION = "fiduciary-attestation@1.0.0"

    private val PII_KEYS = setOf("name", "ssn", "dob", "email", "phone", "address", "client_id")

    enum class AnalysisType(val wireId: String, val label: String) {
        TAX_COMPUTATION("tax_computation", "Federal Tax Estimation"),
        MONTE_CARLO_RUN("monte_carlo_run", "Regime Monte Carlo"),
        ANNUITY_PRICING("annuity_pricing", "Annuity Illustration"),
        PROPERTY_UNDERWRITING("property_underwriting", "Property Underwriting"),
        HOUSEHOLD_PICTURE("household_picture", "Household Readiness")
    }

    data class FiduciaryAttestationBundle(
        val analysisType: AnalysisType,
        val inputRoot: String,
        val outputHash: String,
        val analysisId: String,
        val paramsSummary: Map<String, String>,
        val resultsSummary: Map<String, String>,
        val attestationHash: String,
        val timestampEpochMs: Long,
        val chainPrevHash: String = "GENESIS",
        val provider: String = "fiduciary-os-android"
    )

    data class VerificationResult(
        val valid: Boolean,
        val reason: String,
        val expectedAttestationHash: String,
        val expectedOutputHash: String
    )

    fun sha256Bytes(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    fun sha256Hex(text: String): String =
        sha256Bytes(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun canonicalMapString(data: Map<String, Any?>): String =
        data.entries
            .sortedBy { it.key }
            .joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
                "\"$k\":\"${v?.toString() ?: "null"}\""
            }

    /**
     * Deterministic binary Merkle root over sorted key:value leaves (standard odd-leaf duplication).
     */
    fun merkleRoot(data: Map<String, Any?>): String {
        if (data.isEmpty()) return sha256Hex("")
        var leaves = data.entries
            .sortedBy { it.key }
            .map { (k, v) ->
                sha256Bytes("$k:${v?.toString() ?: "null"}".toByteArray(Charsets.UTF_8))
            }
            .toMutableList()

        while (leaves.size > 1) {
            if (leaves.size % 2 == 1) {
                leaves.add(leaves.last())
            }
            val nextLevel = mutableListOf<ByteArray>()
            var i = 0
            while (i < leaves.size) {
                val combined = ByteArray(leaves[i].size + leaves[i + 1].size)
                System.arraycopy(leaves[i], 0, combined, 0, leaves[i].size)
                System.arraycopy(leaves[i + 1], 0, combined, leaves[i].size, leaves[i + 1].size)
                nextLevel.add(sha256Bytes(combined))
                i += 2
            }
            leaves = nextLevel
        }
        return leaves.first().joinToString("") { "%02x".format(it) }
    }

    fun attestAnalysis(
        analysisType: AnalysisType,
        params: Map<String, Any?>,
        results: Map<String, Any?>,
        chainPrevHash: String = "GENESIS",
        timestampEpochMs: Long = System.currentTimeMillis()
    ): FiduciaryAttestationBundle {
        val sanitizedParams = params
            .filterKeys { it.lowercase() !in PII_KEYS }
            .mapValues { (_, v) -> v?.toString() ?: "null" }
            .toSortedMap()

        val canonicalResults = results
            .mapValues { (_, v) -> v?.toString() ?: "null" }
            .toSortedMap()

        val inputRoot = merkleRoot(sanitizedParams)
        val outputHash = sha256Hex(canonicalMapString(canonicalResults))
        val analysisId = "${analysisType.wireId.take(4).uppercase()}-${inputRoot.take(12).uppercase()}"
        val attestationHash = computeAttestationHash(
            analysisType = analysisType,
            inputRoot = inputRoot,
            outputHash = outputHash,
            analysisId = analysisId,
            timestampEpochMs = timestampEpochMs,
            chainPrevHash = chainPrevHash
        )

        return FiduciaryAttestationBundle(
            analysisType = analysisType,
            inputRoot = inputRoot,
            outputHash = outputHash,
            analysisId = analysisId,
            paramsSummary = sanitizedParams,
            resultsSummary = canonicalResults,
            attestationHash = attestationHash,
            timestampEpochMs = timestampEpochMs,
            chainPrevHash = chainPrevHash
        )
    }

    private fun computeAttestationHash(
        analysisType: AnalysisType,
        inputRoot: String,
        outputHash: String,
        analysisId: String,
        timestampEpochMs: Long,
        chainPrevHash: String
    ): String = sha256Hex("${analysisType.wireId}|$inputRoot|$outputHash|$analysisId|$timestampEpochMs|$chainPrevHash")

    fun verifyBundle(bundle: FiduciaryAttestationBundle): VerificationResult {
        val expectedInputRoot = merkleRoot(bundle.paramsSummary)
        val expectedOutputHash = sha256Hex(canonicalMapString(bundle.resultsSummary))
        val expectedAttestation = computeAttestationHash(
            analysisType = bundle.analysisType,
            inputRoot = bundle.inputRoot,
            outputHash = bundle.outputHash,
            analysisId = bundle.analysisId,
            timestampEpochMs = bundle.timestampEpochMs,
            chainPrevHash = bundle.chainPrevHash
        )

        return when {
            expectedInputRoot != bundle.inputRoot -> VerificationResult(
                valid = false,
                reason = "Input Merkle root mismatch (parameters altered after signing).",
                expectedAttestationHash = expectedAttestation,
                expectedOutputHash = expectedOutputHash
            )
            expectedOutputHash != bundle.outputHash -> VerificationResult(
                valid = false,
                reason = "Output digest mismatch (results altered after signing).",
                expectedAttestationHash = expectedAttestation,
                expectedOutputHash = expectedOutputHash
            )
            expectedAttestation != bundle.attestationHash -> VerificationResult(
                valid = false,
                reason = "Attestation hash mismatch (envelope or timestamp altered).",
                expectedAttestationHash = expectedAttestation,
                expectedOutputHash = expectedOutputHash
            )
            else -> VerificationResult(
                valid = true,
                reason = "Offline Merkle root & SHA-256 attestation verified.",
                expectedAttestationHash = expectedAttestation,
                expectedOutputHash = expectedOutputHash
            )
        }
    }

    fun verifyChain(bundles: List<FiduciaryAttestationBundle>): Boolean {
        if (bundles.isEmpty()) return true
        var expectedPrev = "GENESIS"
        for (bundle in bundles) {
            if (bundle.chainPrevHash != expectedPrev) return false
            if (!verifyBundle(bundle).valid) return false
            expectedPrev = bundle.attestationHash
        }
        return true
    }
}
