package com.selenium.lightmeter.domain

import kotlin.math.abs
import kotlin.math.ln

/**
 * Pure optical and photographic exposure mathematics following ISO 2720 / APEX conventions.
 */
object ExposureMath {

    /** ISO 2720 flat-receptor incident calibration constant C = 250 lx·s. */
    const val INCIDENT_CONSTANT_C = 250.0

    /** Reference middle-gray linear reflectance (18% gray card). */
    const val MIDDLE_GRAY_LINEAR = 0.18

    private fun log2(x: Double): Double = ln(x) / ln(2.0)

    /**
     * Computes EV100 from Camera2 CaptureResult hardware metadata.
     *
     * EV100 = log2(N^2 / t) - log2(ISO / 100)
     */
    fun reflectedEv100FromMetadata(
        apertureFNumber: Double,
        exposureTimeSeconds: Double,
        isoSensitivity: Int
    ): Double {
        if (apertureFNumber <= 0.0 || exposureTimeSeconds <= 0.0 || isoSensitivity <= 0) {
            return 0.0
        }
        val evAtIso = log2((apertureFNumber * apertureFNumber) / exposureTimeSeconds)
        val isoOffset = log2(isoSensitivity.toDouble() / 100.0)
        return evAtIso - isoOffset
    }

    /**
     * Computes an EV delta from measured Y-plane linearized luminance relative to the frame's
     * middle-gray target (for responsive center-weighted or tap-to-spot metering).
     */
    fun spotLumaDeltaEv(
        roiLinearLuma: Double,
        frameLinearLuma: Double
    ): Double {
        val safeRoi = roiLinearLuma.coerceIn(0.002, 1.0)
        val safeFrame = frameLinearLuma.coerceIn(0.002, 1.0)
        return log2(safeRoi / safeFrame).coerceIn(-4.0, 4.0)
    }

    /**
     * Converts an 8-bit sRGB Y luma byte value [0..255] into approximate linear reflectance [0..1].
     */
    fun srgbLumaToLinear(yByte: Double): Double {
        val s = (yByte / 255.0).coerceIn(0.0, 1.0)
        return if (s <= 0.04045) {
            s / 12.92
        } else {
            Math.pow((s + 0.055) / 1.055, 2.4)
        }
    }

    /**
     * Computes EV100 from ambient illuminance in lux using ISO 2720:
     *   2^EV100 = (E * 100) / C  =>  EV100 = log2(E / (C / 100)) = log2(E / 2.5)
     *
     * Returns null if lux is non-positive (pitch black / invalid).
     */
    fun incidentEv100FromLux(
        lux: Double,
        calibrationConstantC: Double = INCIDENT_CONSTANT_C
    ): Double? {
        if (lux <= 0.0 || calibrationConstantC <= 0.0 || lux.isNaN()) return null
        return log2((lux * 100.0) / calibrationConstantC)
    }

    /**
     * Target exposure value (Av + Tv) for the given scene EV100, film ISO, calibration offset,
     * and photographer exposure compensation.
     *
     * Sign convention:
     * - Higher ISO -> higher target EV (faster shutter / smaller aperture).
     * - Positive Exposure Comp (+1 EV = brighten film 1 stop) -> lower target EV
     *   (slower shutter / wider aperture).
     */
    fun targetExposureEv(
        ev100: Double,
        iso: Int,
        calibrationOffsetEv: Double = 0.0,
        exposureCompEv: Double = 0.0
    ): Double {
        val isoShift = log2(iso.coerceAtLeast(1) / 100.0)
        return ev100 + calibrationOffsetEv + isoShift - exposureCompEv
    }

    /**
     * Evaluates exposure state, match-needle deviation, recommended Av/Tv counterparts,
     * out-of-range flags, and all equivalent Shutter/Aperture pairs for the coupled dial.
     *
     * Match-needle deviation sign:
     *   deviationEv = targetEv - (dialedAperture.stopValue + dialedShutter.stopValue)
     *   +deviation -> OVEREXPOSED (dialed settings let in MORE light than metered)
     *   -deviation -> UNDEREXPOSED (dialed settings let in LESS light than metered)
     */
    fun evaluateExposure(
        ev100: Double,
        iso: Int,
        dialedAperture: ApertureStop,
        dialedShutter: ShutterStop,
        increment: StopIncrement,
        calibrationOffsetEv: Double = 0.0,
        exposureCompEv: Double = 0.0
    ): ExposureEvaluation {
        val targetEv = targetExposureEv(
            ev100 = ev100,
            iso = iso,
            calibrationOffsetEv = calibrationOffsetEv,
            exposureCompEv = exposureCompEv
        )

        val apertures = StopScales.apertureStops(increment)
        val shutters = StopScales.shutterStops(increment)

        // Required shutter Tv given dialed aperture: Av + Tv = targetEv => Tv = targetEv - Av
        val neededTv = targetEv - dialedAperture.stopValue
        val recShutter = StopScales.nearestShutter(neededTv, increment)

        // Required aperture Av given dialed shutter: Av = targetEv - Tv
        val neededAv = targetEv - dialedShutter.stopValue
        val recAperture = StopScales.nearestAperture(neededAv, increment)

        val dialedEv = dialedAperture.stopValue + dialedShutter.stopValue
        val deviationEv = targetEv - dialedEv

        // Out-of-range detection against entire shutter/aperture envelope
        val minPossibleEv = apertures.first().stopValue + shutters.last().stopValue // f/1.0 @ 60" = -6 EV
        val maxPossibleEv = apertures.last().stopValue + shutters.first().stopValue // f/64 @ 1/8000 = +25 EV
        val isLow = targetEv < minPossibleEv - 0.25
        val isHigh = targetEv > maxPossibleEv + 0.25

        // Build all equivalent (Aperture, Shutter) pairs within the valid shutter range
        val maxShutterTv = shutters.first().stopValue
        val minShutterTv = shutters.last().stopValue
        val tolerance = increment.stepEv * 0.55

        val pairs = apertures.mapNotNull { ap ->
            val idealTv = targetEv - ap.stopValue
            if (idealTv in (minShutterTv - tolerance)..(maxShutterTv + tolerance)) {
                val matchedShutter = StopScales.nearestShutter(idealTv, increment)
                val err = targetEv - (ap.stopValue + matchedShutter.stopValue)
                if (abs(err) <= tolerance + 0.05) {
                    ExposurePair(aperture = ap, shutter = matchedShutter, evError = err)
                } else null
            } else null
        }

        return ExposureEvaluation(
            targetEv = targetEv,
            dialedEv = dialedEv,
            deviationEv = deviationEv,
            recommendedShutter = recShutter,
            recommendedAperture = recAperture,
            isOutOfRangeLow = isLow,
            isOutOfRangeHigh = isHigh,
            equivalentPairs = pairs
        )
    }

    /**
     * Computes 35mm-equivalent focal length of a smartphone camera from physical sensor
     * dimensions (mm) and physical lens focal length (mm).
     */
    fun equivalent35mmFocalLength(
        physicalFocalLengthMm: Float,
        sensorWidthMm: Float,
        sensorHeightMm: Float
    ): Float {
        if (physicalFocalLengthMm <= 0f || sensorWidthMm <= 0f || sensorHeightMm <= 0f) {
            return 24f
        }
        val sensorDiagonal = kotlin.math.sqrt(
            (sensorWidthMm * sensorWidthMm + sensorHeightMm * sensorHeightMm).toDouble()
        )
        val cropFactor = 43.2666 / sensorDiagonal
        return (physicalFocalLengthMm * cropFactor).toFloat()
    }
}
