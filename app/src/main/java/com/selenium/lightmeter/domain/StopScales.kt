package com.selenium.lightmeter.domain

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * Canonical photographic ISO, Aperture, and Shutter speed tables supporting
 * Full (1 EV), Half (1/2 EV), and Third (1/3 EV) stops.
 */
object StopScales {

    private fun log2(x: Double): Double = ln(x) / ln(2.0)

    // --- ISO TABLES (ISO 6 to 12800) ---
    private val isoFullValues = listOf(
        6, 12, 25, 50, 100, 200, 400, 800, 1600, 3200, 6400, 12800
    )

    private val isoHalfValues = listOf(
        6, 8, 12, 16, 25, 32, 50, 64, 100, 140, 200, 280, 400, 560,
        800, 1100, 1600, 2200, 3200, 4500, 6400, 9000, 12800
    )

    private val isoThirdValues = listOf(
        6, 8, 10, 12, 16, 20, 25, 32, 40, 50, 64, 80,
        100, 125, 160, 200, 250, 320, 400, 500, 640, 800,
        1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400,
        8000, 10000, 12800
    )

    // --- APERTURE TABLES (f/1.0 to f/64) ---
    // Pairs of (canonical display label, exact stopValue Av = log2(N^2))
    private val apertureFullRaw = listOf(
        "1.0" to 0.0,
        "1.4" to 1.0,
        "2" to 2.0,
        "2.8" to 3.0,
        "4" to 4.0,
        "5.6" to 5.0,
        "8" to 6.0,
        "11" to 7.0,
        "16" to 8.0,
        "22" to 9.0,
        "32" to 10.0,
        "45" to 11.0,
        "64" to 12.0
    )

    private val apertureHalfRaw = listOf(
        "1.0" to 0.0, "1.2" to 0.5,
        "1.4" to 1.0, "1.7" to 1.5,
        "2" to 2.0, "2.4" to 2.5,
        "2.8" to 3.0, "3.3" to 3.5,
        "4" to 4.0, "4.8" to 4.5,
        "5.6" to 5.0, "6.7" to 5.5,
        "8" to 6.0, "9.5" to 6.5,
        "11" to 7.0, "13" to 7.5,
        "16" to 8.0, "19" to 8.5,
        "22" to 9.0, "27" to 9.5,
        "32" to 10.0, "38" to 10.5,
        "45" to 11.0, "54" to 11.5,
        "64" to 12.0
    )

    private val apertureThirdRaw = listOf(
        "1.0" to 0.0, "1.1" to 1.0 / 3.0, "1.2" to 2.0 / 3.0,
        "1.4" to 1.0, "1.6" to 4.0 / 3.0, "1.8" to 5.0 / 3.0,
        "2" to 2.0, "2.2" to 7.0 / 3.0, "2.5" to 8.0 / 3.0,
        "2.8" to 3.0, "3.2" to 10.0 / 3.0, "3.5" to 11.0 / 3.0,
        "4" to 4.0, "4.5" to 13.0 / 3.0, "5.0" to 14.0 / 3.0,
        "5.6" to 5.0, "6.3" to 16.0 / 3.0, "7.1" to 17.0 / 3.0,
        "8" to 6.0, "9" to 19.0 / 3.0, "10" to 20.0 / 3.0,
        "11" to 7.0, "13" to 22.0 / 3.0, "14" to 23.0 / 3.0,
        "16" to 8.0, "18" to 25.0 / 3.0, "20" to 26.0 / 3.0,
        "22" to 9.0, "25" to 28.0 / 3.0, "29" to 29.0 / 3.0,
        "32" to 10.0, "36" to 31.0 / 3.0, "40" to 32.0 / 3.0,
        "45" to 11.0, "51" to 34.0 / 3.0, "57" to 35.0 / 3.0,
        "64" to 12.0
    )

    // --- SHUTTER TABLES (1/8000s down to 60s) ---
    // Ordered slowest -> fastest or fastest -> slowest?
    // Ordered fastest (Tv = +13) to slowest (Tv = -6) so spinning clockwise decreases speed
    // or matches classic shutter dial progression (1/8000 .. 1/1000 .. 1/60 .. 1" .. 60").
    private val shutterFullRaw = listOf(
        "1/8000" to 13.0,
        "1/4000" to 12.0,
        "1/2000" to 11.0,
        "1/1000" to 10.0,
        "1/500" to 9.0,
        "1/250" to 8.0,
        "1/125" to 7.0,
        "1/60" to 6.0,
        "1/30" to 5.0,
        "1/15" to 4.0,
        "1/8" to 3.0,
        "1/4" to 2.0,
        "1/2" to 1.0,
        "1\"" to 0.0,
        "2\"" to -1.0,
        "4\"" to -2.0,
        "8\"" to -3.0,
        "15\"" to -4.0,
        "30\"" to -5.0,
        "60\"" to -6.0
    )

    private val shutterHalfRaw = listOf(
        "1/8000" to 13.0, "1/6000" to 12.5,
        "1/4000" to 12.0, "1/3000" to 11.5,
        "1/2000" to 11.0, "1/1500" to 10.5,
        "1/1000" to 10.0, "1/750" to 9.5,
        "1/500" to 9.0, "1/350" to 8.5,
        "1/250" to 8.0, "1/180" to 7.5,
        "1/125" to 7.0, "1/90" to 6.5,
        "1/60" to 6.0, "1/45" to 5.5,
        "1/30" to 5.0, "1/20" to 4.5,
        "1/15" to 4.0, "1/10" to 3.5,
        "1/8" to 3.0, "1/6" to 2.5,
        "1/4" to 2.0, "1/3" to 1.5,
        "1/2" to 1.0, "0.7\"" to 0.5,
        "1\"" to 0.0, "1.5\"" to -0.5,
        "2\"" to -1.0, "3\"" to -1.5,
        "4\"" to -2.0, "6\"" to -2.5,
        "8\"" to -3.0, "10\"" to -3.5,
        "15\"" to -4.0, "20\"" to -4.5,
        "30\"" to -5.0, "45\"" to -5.5,
        "60\"" to -6.0
    )

    private val shutterThirdRaw = listOf(
        "1/8000" to 13.0, "1/6400" to 38.0 / 3.0, "1/5000" to 37.0 / 3.0,
        "1/4000" to 12.0, "1/3200" to 35.0 / 3.0, "1/2500" to 34.0 / 3.0,
        "1/2000" to 11.0, "1/1600" to 32.0 / 3.0, "1/1250" to 31.0 / 3.0,
        "1/1000" to 10.0, "1/800" to 29.0 / 3.0, "1/640" to 28.0 / 3.0,
        "1/500" to 9.0, "1/400" to 26.0 / 3.0, "1/320" to 25.0 / 3.0,
        "1/250" to 8.0, "1/200" to 23.0 / 3.0, "1/160" to 22.0 / 3.0,
        "1/125" to 7.0, "1/100" to 20.0 / 3.0, "1/80" to 19.0 / 3.0,
        "1/60" to 6.0, "1/50" to 17.0 / 3.0, "1/40" to 16.0 / 3.0,
        "1/30" to 5.0, "1/25" to 14.0 / 3.0, "1/20" to 13.0 / 3.0,
        "1/15" to 4.0, "1/13" to 11.0 / 3.0, "1/10" to 10.0 / 3.0,
        "1/8" to 3.0, "1/6" to 8.0 / 3.0, "1/5" to 7.0 / 3.0,
        "1/4" to 2.0, "1/3" to 5.0 / 3.0, "0.4\"" to 4.0 / 3.0,
        "1/2" to 1.0, "0.6\"" to 2.0 / 3.0, "0.8\"" to 1.0 / 3.0,
        "1\"" to 0.0, "1.3\"" to -1.0 / 3.0, "1.6\"" to -2.0 / 3.0,
        "2\"" to -1.0, "2.5\"" to -4.0 / 3.0, "3.2\"" to -5.0 / 3.0,
        "4\"" to -2.0, "5\"" to -7.0 / 3.0, "6\"" to -8.0 / 3.0,
        "8\"" to -3.0, "10\"" to -10.0 / 3.0, "13\"" to -11.0 / 3.0,
        "15\"" to -4.0, "20\"" to -13.0 / 3.0, "25\"" to -14.0 / 3.0,
        "30\"" to -5.0, "40\"" to -16.0 / 3.0, "50\"" to -17.0 / 3.0,
        "60\"" to -6.0
    )

    private fun buildIsoStops(values: List<Int>): List<IsoStop> =
        values.map { iso -> IsoStop(iso = iso, label = iso.toString(), stopValue = log2(iso / 100.0)) }

    private fun buildApertureStops(raw: List<Pair<String, Double>>): List<ApertureStop> =
        raw.map { (label, av) ->
            ApertureStop(
                fNumber = 2.0.pow(av / 2.0),
                label = "f/$label",
                stopValue = av
            )
        }

    private fun buildShutterStops(raw: List<Pair<String, Double>>): List<ShutterStop> =
        raw.map { (label, tv) ->
            ShutterStop(
                seconds = 2.0.pow(-tv),
                label = label,
                stopValue = tv
            )
        }

    private val isoFull = buildIsoStops(isoFullValues)
    private val isoHalf = buildIsoStops(isoHalfValues)
    private val isoThird = buildIsoStops(isoThirdValues)

    private val apertureFull = buildApertureStops(apertureFullRaw)
    private val apertureHalf = buildApertureStops(apertureHalfRaw)
    private val apertureThird = buildApertureStops(apertureThirdRaw)

    private val shutterFull = buildShutterStops(shutterFullRaw)
    private val shutterHalf = buildShutterStops(shutterHalfRaw)
    private val shutterThird = buildShutterStops(shutterThirdRaw)

    fun isoStops(increment: StopIncrement): List<IsoStop> = when (increment) {
        StopIncrement.FULL -> isoFull
        StopIncrement.HALF -> isoHalf
        StopIncrement.THIRD -> isoThird
    }

    fun apertureStops(increment: StopIncrement): List<ApertureStop> = when (increment) {
        StopIncrement.FULL -> apertureFull
        StopIncrement.HALF -> apertureHalf
        StopIncrement.THIRD -> apertureThird
    }

    fun shutterStops(increment: StopIncrement): List<ShutterStop> = when (increment) {
        StopIncrement.FULL -> shutterFull
        StopIncrement.HALF -> shutterHalf
        StopIncrement.THIRD -> shutterThird
    }

    fun exposureCompValues(increment: StopIncrement): List<Double> {
        val stepsPerEv = when (increment) {
            StopIncrement.FULL -> 1
            StopIncrement.HALF -> 2
            StopIncrement.THIRD -> 3
        }
        val total = 3 * stepsPerEv
        return (-total..total).map { it.toDouble() / stepsPerEv.toDouble() }
    }

    fun nearestIso(iso: Int, increment: StopIncrement): IsoStop {
        val list = isoStops(increment)
        val targetSv = log2(iso.coerceAtLeast(1) / 100.0)
        return list.minBy { abs(it.stopValue - targetSv) }
    }

    fun nearestAperture(av: Double, increment: StopIncrement): ApertureStop {
        val list = apertureStops(increment)
        return list.minBy { abs(it.stopValue - av) }
    }

    fun nearestShutter(tv: Double, increment: StopIncrement): ShutterStop {
        val list = shutterStops(increment)
        return list.minBy { abs(it.stopValue - tv) }
    }

    fun formatShutterCompact(label: String): String =
        if (label.startsWith("1/")) label.removePrefix("1/") else label

    fun formatApertureCompact(label: String): String =
        label.removePrefix("f/")

    fun formatEvComp(ev: Double): String {
        val rounded = kotlin.math.round(ev * 10.0) / 10.0
        if (abs(rounded) < 0.05) return "0.0"
        val sign = if (rounded > 0) "+" else "-"
        val absVal = abs(rounded)
        val whole = absVal.toInt()
        val frac = absVal - whole
        return when {
            frac < 0.1 -> "$sign$whole"
            abs(frac - 0.5) < 0.1 -> if (whole == 0) "${sign}½" else "$sign$whole½"
            abs(frac - 0.33) < 0.1 -> if (whole == 0) "${sign}⅓" else "$sign$whole⅓"
            abs(frac - 0.67) < 0.1 -> if (whole == 0) "${sign}⅔" else "$sign$whole⅔"
            else -> "$sign${"%.1f".format(absVal)}"
        }
    }
}
