package com.selenium.lightmeter.domain

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Film reciprocity failure calculator for long exposures (> 1 second).
 * Uses empirical manufacturer power-law exponents (t_corr = t^p) and
 * specialized piecewise models (e.g., Fuji Neopan Acros 100 II).
 */
data class FilmStockProfile(
    val id: String,
    val name: String,
    val manufacturer: String,
    val iso: Int,
    val exponentP: Double,
    val thresholdSeconds: Double = 1.0,
    val notes: String = ""
)

object ReciprocityEngine {

    val builtinStocks: List<FilmStockProfile> = listOf(
        FilmStockProfile(
            id = "ilford_hp5",
            name = "HP5 Plus 400",
            manufacturer = "Ilford",
            iso = 400,
            exponentP = 1.31,
            notes = "Ilford official p = 1.31 for exposures > 1s"
        ),
        FilmStockProfile(
            id = "ilford_fp4",
            name = "FP4 Plus 125",
            manufacturer = "Ilford",
            iso = 125,
            exponentP = 1.26,
            notes = "Ilford official p = 1.26"
        ),
        FilmStockProfile(
            id = "ilford_delta100",
            name = "Delta 100",
            manufacturer = "Ilford",
            iso = 100,
            exponentP = 1.26,
            notes = "Ilford official p = 1.26"
        ),
        FilmStockProfile(
            id = "ilford_delta400",
            name = "Delta 400",
            manufacturer = "Ilford",
            iso = 400,
            exponentP = 1.41,
            notes = "Ilford official p = 1.41"
        ),
        FilmStockProfile(
            id = "ilford_panf",
            name = "Pan F Plus 50",
            manufacturer = "Ilford",
            iso = 50,
            exponentP = 1.33,
            notes = "Ilford official p = 1.33"
        ),
        FilmStockProfile(
            id = "ilford_xp2",
            name = "XP2 Super 400",
            manufacturer = "Ilford",
            iso = 400,
            exponentP = 1.31,
            notes = "C-41 monochrome, p = 1.31"
        ),
        FilmStockProfile(
            id = "kodak_trix",
            name = "Tri-X 400",
            manufacturer = "Kodak",
            iso = 400,
            exponentP = 1.54,
            notes = "Steep Schwarzschild curve above 1s"
        ),
        FilmStockProfile(
            id = "kodak_tmax100",
            name = "T-Max 100",
            manufacturer = "Kodak",
            iso = 100,
            exponentP = 1.15,
            notes = "Excellent long-exposure reciprocity"
        ),
        FilmStockProfile(
            id = "kodak_tmax400",
            name = "T-Max 400",
            manufacturer = "Kodak",
            iso = 400,
            exponentP = 1.24,
            notes = "Tabular-grain low reciprocity failure"
        ),
        FilmStockProfile(
            id = "kodak_portra400",
            name = "Portra 400",
            manufacturer = "Kodak",
            iso = 400,
            exponentP = 1.35,
            notes = "Color negative empirical p ≈ 1.35"
        ),
        FilmStockProfile(
            id = "kodak_portra160",
            name = "Portra 160",
            manufacturer = "Kodak",
            iso = 160,
            exponentP = 1.32,
            notes = "Color negative empirical p ≈ 1.32"
        ),
        FilmStockProfile(
            id = "kodak_ektar100",
            name = "Ektar 100",
            manufacturer = "Kodak",
            iso = 100,
            exponentP = 1.30,
            notes = "Fine-grain color negative p ≈ 1.30"
        ),
        FilmStockProfile(
            id = "kodak_gold200",
            name = "Gold 200",
            manufacturer = "Kodak",
            iso = 200,
            exponentP = 1.35,
            notes = "Consumer C-41 empirical p ≈ 1.35"
        ),
        FilmStockProfile(
            id = "fuji_acros2",
            name = "Neopan Acros 100 II",
            manufacturer = "Fujifilm",
            iso = 100,
            exponentP = 1.0,
            thresholdSeconds = 120.0,
            notes = "No correction up to 120s; +0.5 stop from 120–1000s"
        ),
        FilmStockProfile(
            id = "fuji_provia100f",
            name = "Provia 100F",
            manufacturer = "Fujifilm",
            iso = 100,
            exponentP = 1.12,
            thresholdSeconds = 128.0,
            notes = "Minimal correction up to 128s"
        ),
        FilmStockProfile(
            id = "fuji_velvia50",
            name = "Velvia 50",
            manufacturer = "Fujifilm",
            iso = 50,
            exponentP = 1.38,
            thresholdSeconds = 4.0,
            notes = "Correction begins around 4s"
        ),
        FilmStockProfile(
            id = "cinestill_800t",
            name = "CineStill 800T",
            manufacturer = "CineStill",
            iso = 800,
            exponentP = 1.30,
            notes = "Tungsten balanced night stock, p ≈ 1.30"
        ),
        FilmStockProfile(
            id = "fomapan_100",
            name = "Fomapan 100 Classic",
            manufacturer = "Foma",
            iso = 100,
            exponentP = 1.56,
            notes = "Strong reciprocity failure above 1s"
        ),
        FilmStockProfile(
            id = "fomapan_400",
            name = "Fomapan 400 Action",
            manufacturer = "Foma",
            iso = 400,
            exponentP = 1.60,
            notes = "Strong reciprocity failure above 1s"
        ),
        FilmStockProfile(
            id = "custom",
            name = "Custom Exponent (p)",
            manufacturer = "Custom",
            iso = 100,
            exponentP = 1.30,
            notes = "User-defined Schwarzschild exponent"
        )
    )

    fun findById(id: String): FilmStockProfile =
        builtinStocks.find { it.id == id } ?: builtinStocks.first()

    /**
     * Computes reciprocity-corrected exposure duration in seconds.
     */
    fun correctedSeconds(
        meteredSeconds: Double,
        stock: FilmStockProfile,
        customExponent: Double = stock.exponentP
    ): Double {
        if (meteredSeconds <= 0.0) return 0.0
        if (stock.id == "fuji_acros2") {
            return when {
                meteredSeconds <= 120.0 -> meteredSeconds
                meteredSeconds <= 1000.0 -> meteredSeconds * 1.4142 // +0.5 stop
                else -> meteredSeconds * 2.0
            }
        }
        if (meteredSeconds <= stock.thresholdSeconds) return meteredSeconds
        val p = if (stock.id == "custom") customExponent.coerceIn(1.0, 2.2) else stock.exponentP
        return meteredSeconds.pow(p)
    }

    fun formatDuration(seconds: Double): String {
        if (seconds < 1.0) {
            val denom = (1.0 / seconds.coerceAtLeast(1e-4)).roundToInt()
            return "1/${denom}s"
        }
        if (seconds < 60.0) {
            return if (seconds < 10.0) "%.1fs".format(seconds) else "${seconds.roundToInt()}s"
        }
        val totalSec = seconds.roundToInt()
        val hrs = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hrs > 0) {
            "%dh %02dm %02ds".format(hrs, mins, secs)
        } else {
            "%dm %02ds".format(mins, secs)
        }
    }
}
