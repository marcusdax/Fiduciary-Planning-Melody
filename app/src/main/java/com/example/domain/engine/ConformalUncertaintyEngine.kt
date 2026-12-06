package com.example.domain.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Distribution-Free Conformal Prediction & Wilson Score Confidence Interval Engine.
 *
 * Grounded in:
 * - Angelopoulos & Bates (2022) "A Gentle Introduction to Conformal Prediction"
 * - Nature / Scientific Reports Personalized Uncertainty Quantification principles
 * - MASTERNEX.os masternex/evaluation.py honest-by-construction 95% CI reporting
 */
object ConformalUncertaintyEngine {

    const val ENGINE_VERSION = "conformal-uq@1.0.0"
    private const val Z_95 = 1.959963984540054

    data class WilsonInterval(
        val pointPct: Double,
        val lowPct: Double,
        val highPct: Double,
        val sampleSize: Int,
        val confidencePct: Int = 95
    )

    data class ConformalBand(
        val pointEstimate: Double,
        val low90: Double,
        val high90: Double,
        val low95: Double,
        val high95: Double,
        val calibrationSamples: Int,
        val regimeShiftActive: Boolean,
        val exchangeabilityNote: String
    )

    /**
     * Wilson score binomial confidence interval (in percentage points, 0..100).
     * Numerically stable even at extreme survival probabilities (0% or 100%).
     */
    fun wilsonInterval(successes: Int, total: Int, z: Double = Z_95): WilsonInterval {
        if (total <= 0) {
            return WilsonInterval(0.0, 0.0, 0.0, 0)
        }
        val k = successes.coerceIn(0, total).toDouble()
        val n = total.toDouble()
        val p = k / n
        val z2 = z * z
        val denom = 1.0 + z2 / n
        val center = (p + z2 / (2.0 * n)) / denom
        val margin = (z / denom) * sqrt((p * (1.0 - p) / n) + (z2 / (4.0 * n * n)))
        val low = max(0.0, center - margin) * 100.0
        val high = min(1.0, center + margin) * 100.0
        return WilsonInterval(
            pointPct = p * 100.0,
            lowPct = low,
            highPct = high,
            sampleSize = total
        )
    }

    /**
     * Split-conformal prediction band from empirical simulation residuals:
     * q_hat = sorted_residuals[ceil((n + 1) * (1 - alpha)) - 1]
     * When [regimeShiftActive] is true, widens finite-sample coverage slightly and emits
     * an explicit exchangeability warning per non-exchangeable conformal theory.
     */
    fun conformalBandFromSamples(
        samples: DoubleArray,
        pointEstimate: Double,
        regimeShiftActive: Boolean = false,
        floorZero: Boolean = true
    ): ConformalBand {
        if (samples.isEmpty()) {
            return ConformalBand(
                pointEstimate = pointEstimate,
                low90 = pointEstimate,
                high90 = pointEstimate,
                low95 = pointEstimate,
                high95 = pointEstimate,
                calibrationSamples = 0,
                regimeShiftActive = regimeShiftActive,
                exchangeabilityNote = "No calibration samples available."
            )
        }
        val residuals = DoubleArray(samples.size) { i -> abs(samples[i] - pointEstimate) }
        residuals.sort()
        val n = residuals.size
        // Non-exchangeable regime shift applies a conservative 1.10x weighted conformal cushion
        val shiftFactor = if (regimeShiftActive) 1.10 else 1.0

        val idx90 = (ceil((n + 1) * 0.90).toInt() - 1).coerceIn(0, n - 1)
        val idx95 = (ceil((n + 1) * 0.95).toInt() - 1).coerceIn(0, n - 1)

        val q90 = residuals[idx90] * shiftFactor
        val q95 = residuals[idx95] * shiftFactor

        val rawLow90 = pointEstimate - q90
        val rawLow95 = pointEstimate - q95

        return ConformalBand(
            pointEstimate = pointEstimate,
            low90 = if (floorZero) max(0.0, rawLow90) else rawLow90,
            high90 = pointEstimate + q90,
            low95 = if (floorZero) max(0.0, rawLow95) else rawLow95,
            high95 = pointEstimate + q95,
            calibrationSamples = n,
            regimeShiftActive = regimeShiftActive,
            exchangeabilityNote = if (regimeShiftActive) {
                "Regime-shift active: weighted conformal cushion (+10%) applied because historical exchangeability is stressed."
            } else {
                "Distribution-free finite-sample conformal band calibrated on $n synthetic paths (illustrative)."
            }
        )
    }
}
