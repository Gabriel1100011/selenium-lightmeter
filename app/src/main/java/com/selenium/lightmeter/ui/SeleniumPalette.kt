package com.selenium.lightmeter.ui

import androidx.compose.ui.graphics.Color
import com.selenium.lightmeter.domain.MeterTheme

/**
 * Tactile 1970s material palettes tailored to each of the 3 vintage camera faceplates.
 */
data class VintagePalette(
    val bodySurface: Color,
    val topPlateStart: Color,
    val topPlateMid: Color,
    val topPlateEnd: Color,
    val leatherette: Color,
    val leatheretteGrain: Color,
    val dialFace: Color,
    val dialRimLight: Color,
    val dialRimDark: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val topPlateText: Color,
    val accentOrange: Color,
    val accentGreen: Color,
    val accentBrass: Color,
    val accentRedLed: Color,
    val accentAmberLed: Color,
    val cardSurface: Color,
    val borderSubtle: Color
)

object SeleniumPalettes {

    val ChromeSlr = VintagePalette(
        bodySurface = Color(0xFF181818),
        topPlateStart = Color(0xFFDCD9D2),
        topPlateMid = Color(0xFFC5C1B8),
        topPlateEnd = Color(0xFF9E9A91),
        leatherette = Color(0xFF1A1A1B),
        leatheretteGrain = Color(0xFF252527),
        dialFace = Color(0xFF212122),
        dialRimLight = Color(0xFFE7E4DC),
        dialRimDark = Color(0xFF77746D),
        primaryText = Color(0xFFF3F0E8),
        secondaryText = Color(0xFFA5A199),
        topPlateText = Color(0xFF1E1D1B),
        accentOrange = Color(0xFFE65A2B),
        accentGreen = Color(0xFF39A96B),
        accentBrass = Color(0xFFC5A25A),
        accentRedLed = Color(0xFFFF3B2F),
        accentAmberLed = Color(0xFFFFA52C),
        cardSurface = Color(0xFF232325),
        borderSubtle = Color(0xFF3A3A3D)
    )

    val HandheldMeter = VintagePalette(
        bodySurface = Color(0xFF1B1A18),
        topPlateStart = Color(0xFF2C2A27),
        topPlateMid = Color(0xFF23211E),
        topPlateEnd = Color(0xFF1A1816),
        leatherette = Color(0xFF191816),
        leatheretteGrain = Color(0xFF262420),
        dialFace = Color(0xFFF0E7D4), // Warm vintage cream dial plate
        dialRimLight = Color(0xFFD7D2C8),
        dialRimDark = Color(0xFF5D5952),
        primaryText = Color(0xFFF3EBDC),
        secondaryText = Color(0xFFB5AC9B),
        topPlateText = Color(0xFFEDE4D2),
        accentOrange = Color(0xFFD94A27),
        accentGreen = Color(0xFF2E8B57),
        accentBrass = Color(0xFFC9A65B),
        accentRedLed = Color(0xFFE33E2B),
        accentAmberLed = Color(0xFFE59D2E),
        cardSurface = Color(0xFF262421),
        borderSubtle = Color(0xFF423E38)
    )

    val BlackBrassSlr = VintagePalette(
        bodySurface = Color(0xFF121110),
        topPlateStart = Color(0xFF282623),
        topPlateMid = Color(0xFF1B1917),
        topPlateEnd = Color(0xFF11100E),
        leatherette = Color(0xFF141312),
        leatheretteGrain = Color(0xFF201E1C),
        dialFace = Color(0xFF181715),
        dialRimLight = Color(0xFF504A3F),
        dialRimDark = Color(0xFF0E0D0C),
        primaryText = Color(0xFFF5EFE2),
        secondaryText = Color(0xFFAEA490),
        topPlateText = Color(0xFFD8BA75), // Subtle warm brass engraving
        accentOrange = Color(0xFFFF662A),
        accentGreen = Color(0xFF46B874),
        accentBrass = Color(0xFFD4B064),
        accentRedLed = Color(0xFFFF2A22),
        accentAmberLed = Color(0xFFFF981A),
        cardSurface = Color(0xFF1E1C19),
        borderSubtle = Color(0xFF3E3628)
    )

    fun forTheme(theme: MeterTheme): VintagePalette = when (theme) {
        MeterTheme.CHROME_SLR -> ChromeSlr
        MeterTheme.HANDHELD_METER -> HandheldMeter
        MeterTheme.BLACK_BRASS_SLR -> BlackBrassSlr
    }
}
