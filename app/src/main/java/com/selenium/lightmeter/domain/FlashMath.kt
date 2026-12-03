package com.selenium.lightmeter.domain

import kotlin.math.ln
import kotlin.math.sqrt

enum class FlashPower(
    val fraction: Double,
    val label: String,
    val stopsFromFull: Double
) {
    FULL(1.0, "1/1", 0.0),
    HALF(0.5, "1/2", -1.0),
    QUARTER(0.25, "1/4", -2.0),
    EIGHTH(0.125, "1/8", -3.0),
    SIXTEENTH(1.0 / 16.0, "1/16", -4.0),
    THIRTY_SECOND(1.0 / 32.0, "1/32", -5.0),
    SIXTY_FOURTH(1.0 / 64.0, "1/64", -6.0),
    ONE_TWENTY_EIGHTH(1.0 / 128.0, "1/128", -7.0)
}

data class FlashExposureResult(
    val guideNumberIso100Meters: Double,
    val effectiveGnMeters: Double,
    val distanceMeters: Double,
    val iso: Int,
    val power: FlashPower,
    val exactAperture: Double,
    val recommendedAperture: ApertureStop,
    val evDeviation: Double,
    val isOutOfRangeLow: Boolean,
    val isOutOfRangeHigh: Boolean
)

/**
 * Pure Guide Number exposure solver for manual electronic flashes.
 *
 * Formulas (all distances in meters):
 *   GN_eff = GN_100 * sqrt(ISO / 100) * sqrt(powerFraction)
 *   N_exact = GN_eff / distance
 *   Av_exact = log2(N_exact^2) = 2 * log2(N_exact)
 */
object FlashMath {

    private fun log2(x: Double): Double = ln(x) / ln(2.0)

    fun effectiveGuideNumberMeters(
        guideNumberIso100Meters: Double,
        iso: Int,
        power: FlashPower
    ): Double {
        val safeGn = guideNumberIso100Meters.coerceAtLeast(0.1)
        val safeIso = iso.coerceAtLeast(1)
        return safeGn * sqrt(safeIso.toDouble() / 100.0) * sqrt(power.fraction)
    }

    fun solveAperture(
        guideNumberIso100Meters: Double,
        iso: Int,
        power: FlashPower,
        distanceMeters: Double,
        increment: StopIncrement
    ): FlashExposureResult {
        val safeDist = distanceMeters.coerceIn(0.2, 100.0)
        val effGn = effectiveGuideNumberMeters(guideNumberIso100Meters, iso, power)
        val exactN = (effGn / safeDist).coerceAtLeast(0.05)
        val exactAv = 2.0 * log2(exactN)

        val stops = StopScales.apertureStops(increment)
        val minStop = stops.first()
        val maxStop = stops.last()
        val recommended = StopScales.nearestAperture(exactAv, increment)

        return FlashExposureResult(
            guideNumberIso100Meters = guideNumberIso100Meters.coerceAtLeast(0.1),
            effectiveGnMeters = effGn,
            distanceMeters = safeDist,
            iso = iso,
            power = power,
            exactAperture = exactN,
            recommendedAperture = recommended,
            evDeviation = exactAv - recommended.stopValue,
            isOutOfRangeLow = exactAv < minStop.stopValue - 0.15,
            isOutOfRangeHigh = exactAv > maxStop.stopValue + 0.15
        )
    }
}
