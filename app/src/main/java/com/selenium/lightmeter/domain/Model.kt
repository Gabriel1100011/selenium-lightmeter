package com.selenium.lightmeter.domain

enum class MeterTheme(
    val displayName: String,
    val subtitle: String,
    val inspiration: String
) {
    CHROME_SLR(
        displayName = "Chrome SLR",
        subtitle = "3-Dial Match-Needle",
        inspiration = "Pentax K1000 / Nikon FM"
    ),
    HANDHELD_METER(
        displayName = "Handheld Meter",
        subtitle = "Coupled Concentric Dial",
        inspiration = "Gossen Luna-Pro / Sekonic L-398"
    ),
    BLACK_BRASS_SLR(
        displayName = "Black & Brass",
        subtitle = "Av / Tv LED Priority",
        inspiration = "Canon AE-1 / Olympus OM-2"
    )
}

enum class MeteringMode(val label: String) {
    REFLECTED("REFLECTED"),
    INCIDENT("INCIDENT")
}

enum class ViewfinderMeteringPattern(val label: String) {
    CENTER_WEIGHTED("CENTER"),
    SPOT("SPOT")
}

enum class PriorityMode(val shortLabel: String, val fullLabel: String) {
    APERTURE_PRIORITY("Av", "Aperture Priority"),
    SHUTTER_PRIORITY("Tv", "Shutter Priority")
}

enum class SlrLockMode(val label: String) {
    MANUAL_NEEDLE("M"),
    APERTURE_LOCK("Av"),
    SHUTTER_LOCK("Tv")
}

enum class StopIncrement(val stepEv: Double, val label: String) {
    FULL(1.0, "1 EV (Full)"),
    HALF(0.5, "1/2 EV"),
    THIRD(1.0 / 3.0, "1/3 EV")
}

enum class FramelineOption(val focalLengthMm: Int?, val label: String) {
    OFF(null, "OFF"),
    MM_35(35, "35mm"),
    MM_45(45, "45mm"),
    MM_50(50, "50mm"),
    MM_135(135, "135mm")
}

enum class FilmFormat(val displayName: String, val defaultFrames: Int) {
    MM35_36("35mm (36 exp)", 36),
    MM35_24("35mm (24 exp)", 24),
    MF_6X45("120 6×4.5 (16 exp)", 16),
    MF_6X6("120 6×6 (12 exp)", 12),
    MF_6X7("120 6×7 (10 exp)", 10),
    LARGE_FORMAT("Large Format", 10)
}

data class IsoStop(
    val iso: Int,
    val label: String,
    val stopValue: Double
)

data class ApertureStop(
    val fNumber: Double,
    val label: String,
    val stopValue: Double
)

data class ShutterStop(
    val seconds: Double,
    val label: String,
    val stopValue: Double
)

data class ExposurePair(
    val aperture: ApertureStop,
    val shutter: ShutterStop,
    val evError: Double
)

data class ExposureEvaluation(
    val targetEv: Double,
    val dialedEv: Double,
    val deviationEv: Double,
    val recommendedShutter: ShutterStop,
    val recommendedAperture: ApertureStop,
    val isOutOfRangeLow: Boolean,
    val isOutOfRangeHigh: Boolean,
    val equivalentPairs: List<ExposurePair>
)
