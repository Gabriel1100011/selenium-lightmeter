package com.selenium.lightmeter.ui.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.domain.SlrLockMode
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.FixedApertureShutterDial
import com.selenium.lightmeter.ui.components.GalvanometerEvNeedle
import com.selenium.lightmeter.ui.components.ShutterHoldButton
import com.selenium.lightmeter.ui.components.leatheretteTexture
import kotlin.math.abs

/**
 * Theme 1: Brushed Chrome 1970s Meter Faceplate.
 * - Top: Analog EV Galvanometer Needle (0..18 EV)
 * - Center: Fixed Brushed-Chrome Aperture Arch (f/1.4–f/22) + Rotating Matte-Black Shutter Ring
 *           with recessed ISO window in the center chrome hub
 * - Bottom: Engraved exposure summary plaque + Machined Chrome Shutter Hold button
 */
@Composable
fun ChromeSlrFaceplate(
    state: MeterUiState,
    palette: VintagePalette,
    onSelectIsoIndex: (Int) -> Unit,
    onSelectApertureIndex: (Int) -> Unit,
    onSelectShutterIndex: (Int) -> Unit,
    onSelectExposureComp: (Double) -> Unit,
    onSelectSlrLockMode: (SlrLockMode) -> Unit,
    onToggleHold: () -> Unit,
    onOpenReciprocityTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inc = state.settings.stopIncrement
    val isoStops = remember(inc) { StopScales.isoStops(inc) }
    val apertureStops = remember(inc) { StopScales.apertureStops(inc) }
    val shutterStops = remember(inc) { StopScales.shutterStops(inc) }
    val compValues = remember(inc) { StopScales.exposureCompValues(inc) }

    val majorInterval = when (inc) {
        StopIncrement.FULL -> 1
        StopIncrement.HALF -> 2
        StopIncrement.THIRD -> 3
    }

    val isoIdx = isoStops.indexOfFirst { it.iso == state.isoStop.iso }.coerceAtLeast(0)
    val apIdx = apertureStops.indexOfFirst { it.label == state.effectiveAperture.label }.coerceAtLeast(0)
    val shIdx = shutterStops.indexOfFirst { it.label == state.effectiveShutter.label }.coerceAtLeast(0)

    val referenceEv = when (state.slrLockMode) {
        SlrLockMode.APERTURE_LOCK, SlrLockMode.SHUTTER_LOCK -> state.evaluation.targetEv
        SlrLockMode.MANUAL_NEEDLE -> state.effectiveAperture.stopValue + state.effectiveShutter.stopValue
    }
    val shownDeviation = state.evaluation.targetEv - (state.effectiveAperture.stopValue + state.effectiveShutter.stopValue)

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .leatheretteTexture(palette)
            .border(1.5.dp, palette.dialRimDark, RoundedCornerShape(14.dp))
    ) {
        // Brushed satin silver chrome top deck strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(palette.topPlateStart, palette.topPlateMid, palette.topPlateEnd)
                    )
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // M / Av / Tv SLR Lock Mode Selector
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF1F1E1C))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SlrLockMode.entries.forEach { mode ->
                    val selected = state.slrLockMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) palette.accentOrange else Color.Transparent)
                            .clickable { onSelectSlrLockMode(mode) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) Color(0xFF151311) else Color(0xFFDAD5CA),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // Moved exposure readout pill (replacing FM • EV METER)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            ) {
                val statusText = when (state.slrLockMode) {
                    SlrLockMode.APERTURE_LOCK -> "AUTO Av • EV ${"%.1f".format(state.evaluation.targetEv)}"
                    SlrLockMode.SHUTTER_LOCK -> "AUTO Tv • EV ${"%.1f".format(state.evaluation.targetEv)}"
                    SlrLockMode.MANUAL_NEEDLE -> {
                        if (abs(shownDeviation) <= 0.2) "MANUAL • BALANCED"
                        else "MANUAL • ${if (shownDeviation > 0) "+" else ""}${"%.1f".format(shownDeviation)} EV"
                    }
                }
                val statusColor = when {
                    state.slrLockMode != SlrLockMode.MANUAL_NEEDLE -> palette.accentGreen
                    abs(shownDeviation) <= 0.2 -> palette.accentGreen
                    else -> palette.accentOrange
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF1A1917))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${state.effectiveAperture.label} • ${state.effectiveShutter.label}",
                        color = palette.primaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }

            // Exposure Compensation compact stepper
            ExposureCompPill(
                currentEv = state.exposureCompEv,
                values = compValues,
                onSelect = onSelectExposureComp,
                palette = palette,
                darkTextOnLightPlate = false
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val availBelowNeedle = (maxHeight - 74.dp).coerceAtLeast(220.dp)
            val dialDiameter = (availBelowNeedle - 18.dp)
                .coerceAtMost(maxWidth - 4.dp)
                .coerceIn(220.dp, 372.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Analog EV Galvanometer Needle (0..18 EV)
                GalvanometerEvNeedle(
                    targetEv = state.evaluation.targetEv,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Enlarged circular dial + corner-nested Hold button & Reciprocity badge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    FixedApertureShutterDial(
                        apertureStops = apertureStops,
                        shutterStops = shutterStops,
                        selectedApertureIndex = apIdx,
                        selectedShutterIndex = shIdx,
                        isoLabel = state.isoStop.label,
                        referenceEv = referenceEv,
                        targetEv = state.evaluation.targetEv,
                        slrLockMode = state.slrLockMode,
                        majorLabelInterval = majorInterval,
                        stepEv = inc.stepEv,
                        palette = palette,
                        diameter = dialDiameter,
                        modifier = Modifier.align(Alignment.TopCenter),
                        onSelectApertureIndex = { idx ->
                            if (state.slrLockMode == SlrLockMode.SHUTTER_LOCK) {
                                onSelectSlrLockMode(SlrLockMode.APERTURE_LOCK)
                            }
                            onSelectApertureIndex(idx)
                        },
                        onStepShutterBy = { delta ->
                            if (state.slrLockMode == SlrLockMode.APERTURE_LOCK) {
                                onSelectSlrLockMode(SlrLockMode.MANUAL_NEEDLE)
                            }
                            val nextIdx = (shIdx + delta).coerceIn(0, shutterStops.lastIndex)
                            onSelectShutterIndex(nextIdx)
                        },
                        onStepIsoBy = { delta ->
                            val nextIso = (isoIdx + delta).coerceIn(0, isoStops.lastIndex)
                            onSelectIsoIndex(nextIso)
                        }
                    )

                    if (state.needsReciprocityAlert) {
                        ReciprocityAlertBadge(
                            palette = palette,
                            onClick = onOpenReciprocityTimer,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 4.dp, bottom = 8.dp)
                        )
                    }

                    ShutterHoldButton(
                        isHeld = state.isHeld,
                        onClick = onToggleHold,
                        palette = palette,
                        size = 54.dp,
                        brassFinish = false,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 4.dp, bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExposureCompPill(
    currentEv: Double,
    values: List<Double>,
    onSelect: (Double) -> Unit,
    palette: VintagePalette,
    darkTextOnLightPlate: Boolean = false
) {
    val curIdx = values.indices.minByOrNull { abs(values[it] - currentEv) } ?: (values.size / 2)
    val bg = if (darkTextOnLightPlate) Color(0xFF282623) else Color(0xFF1A1917)
    val isNonZero = abs(currentEv) >= 0.05

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(
                1.dp,
                if (isNonZero) palette.accentOrange else palette.borderSubtle,
                RoundedCornerShape(5.dp)
            )
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) {
        Text(
            text = "−",
            color = palette.primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable {
                    if (curIdx > 0) onSelect(values[curIdx - 1])
                }
                .padding(horizontal = 6.dp, vertical = 1.dp)
        )
        Text(
            text = "EC ${StopScales.formatEvComp(currentEv)}",
            color = if (isNonZero) palette.accentOrange else palette.primaryText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .clickable { onSelect(0.0) }
                .padding(horizontal = 2.dp)
        )
        Text(
            text = "+",
            color = palette.primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable {
                    if (curIdx < values.lastIndex) onSelect(values[curIdx + 1])
                }
                .padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun ReciprocityAlertBadge(
    palette: VintagePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF1F1E1C))
            .border(1.dp, palette.accentAmberLed, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = "RECIP >1s ▸",
            color = palette.accentAmberLed,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
    }
}
