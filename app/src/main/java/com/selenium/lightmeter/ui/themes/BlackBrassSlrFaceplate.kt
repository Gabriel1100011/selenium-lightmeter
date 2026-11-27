package com.selenium.lightmeter.ui.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import com.selenium.lightmeter.domain.PriorityMode
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.DialEdge
import com.selenium.lightmeter.ui.components.DialTick
import com.selenium.lightmeter.ui.components.HalfCircleDial
import com.selenium.lightmeter.ui.components.ShutterHoldButton
import com.selenium.lightmeter.ui.components.VintageLedScaleReadout
import com.selenium.lightmeter.ui.components.VintageRockerSwitch
import com.selenium.lightmeter.ui.components.leatheretteTexture

/**
 * Theme 3: Black Paint & Brass Electronic 1970s SLR (Canon AE-1 / Olympus OM-2 inspired).
 * Av / Tv priority rocker, large right-edge brass-trimmed half-circle control dial,
 * bottom-left ISO half-circle dial, and warm 70s red/amber LED readout window.
 */
@Composable
fun BlackBrassSlrFaceplate(
    state: MeterUiState,
    palette: VintagePalette,
    onSelectIsoIndex: (Int) -> Unit,
    onSelectApertureIndex: (Int) -> Unit,
    onSelectShutterIndex: (Int) -> Unit,
    onSelectExposureComp: (Double) -> Unit,
    onSelectPriorityMode: (PriorityMode) -> Unit,
    onToggleHold: () -> Unit,
    onOpenReciprocityTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inc = state.settings.stopIncrement
    val isoStops = remember(inc) { StopScales.isoStops(inc) }
    val apertureStops = remember(inc) { StopScales.apertureStops(inc) }
    val shutterStops = remember(inc) { StopScales.shutterStops(inc) }
    val compValues = remember(inc) { StopScales.exposureCompValues(inc) }

    val isoTicks = remember(isoStops) { isoStops.map { DialTick(label = it.label) } }
    val apertureTicks = remember(apertureStops) {
        apertureStops.map { DialTick(label = StopScales.formatApertureCompact(it.label)) }
    }
    val shutterTicks = remember(shutterStops, palette) {
        shutterStops.map { st ->
            val accent = when {
                st.label == "1/60" -> palette.accentOrange
                st.seconds >= 1.0 -> palette.accentGreen
                else -> null
            }
            DialTick(label = StopScales.formatShutterCompact(st.label), accentColor = accent)
        }
    }

    val majorInterval = when (inc) {
        StopIncrement.FULL -> 1
        StopIncrement.HALF -> 2
        StopIncrement.THIRD -> 3
    }
    val primaryStepDeg = when (inc) {
        StopIncrement.FULL -> 26f
        StopIncrement.HALF -> 17f
        StopIncrement.THIRD -> 13f
    }
    val isoStepDeg = when (inc) {
        StopIncrement.FULL -> 28f
        StopIncrement.HALF -> 18f
        StopIncrement.THIRD -> 14f
    }

    val isoIdx = isoStops.indexOfFirst { it.iso == state.isoStop.iso }.coerceAtLeast(0)
    val apIdx = apertureStops.indexOfFirst { it.label == state.apertureStop.label }.coerceAtLeast(0)
    val shIdx = shutterStops.indexOfFirst { it.label == state.shutterStop.label }.coerceAtLeast(0)

    val isAv = state.priorityMode == PriorityMode.APERTURE_PRIORITY

    // Check if the calculated counterpart exceeds the physical dial bounds
    val neededTv = state.evaluation.targetEv - state.apertureStop.stopValue
    val neededAv = state.evaluation.targetEv - state.shutterStop.stopValue
    val isOver = if (isAv) {
        neededTv > shutterStops.first().stopValue + 0.35
    } else {
        neededAv > apertureStops.last().stopValue + 0.35
    }
    val isUnder = if (isAv) {
        neededTv < shutterStops.last().stopValue - 0.35
    } else {
        neededAv < apertureStops.first().stopValue - 0.35
    }
    val residualError = state.evaluation.targetEv -
        (state.effectiveAperture.stopValue + state.effectiveShutter.stopValue)

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .leatheretteTexture(palette)
            .border(1.5.dp, palette.accentBrass.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
    ) {
        // Black enamel & subtle brass top deck strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(palette.topPlateStart, palette.topPlateMid, palette.topPlateEnd)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VintageRockerSwitch(
                leftLabel = "Av",
                rightLabel = "Tv",
                isRightSelected = !isAv,
                onToggle = { isTv ->
                    onSelectPriorityMode(
                        if (isTv) PriorityMode.SHUTTER_PRIORITY else PriorityMode.APERTURE_PRIORITY
                    )
                },
                palette = palette
            )

            if (state.needsReciprocityAlert) {
                ReciprocityAlertBadge(palette = palette, onClick = onOpenReciprocityTimer)
            } else {
                Text(
                    text = if (isAv) "APERTURE PRIORITY" else "SHUTTER PRIORITY",
                    color = palette.accentBrass,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            ExposureCompPill(
                currentEv = state.exposureCompEv,
                values = compValues,
                onSelect = onSelectExposureComp,
                palette = palette
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp)
        ) {
            val ledHeight = 96.dp
            val availHeight = (maxHeight - ledHeight - 10.dp).coerceAtLeast(220.dp)
            val maxPrimaryByWidth = (maxWidth * 0.44f).coerceAtLeast(76.dp)
            val primaryRadius = ((availHeight * 0.60f) / 2f)
                .coerceIn(76.dp, 124.dp)
                .coerceAtMost(maxPrimaryByWidth)
            val isoRadius = ((availHeight * 0.37f) / 2f).coerceIn(52.dp, 80.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Smoked-glass 70s LED Telemetry Readout Window
                VintageLedScaleReadout(
                    primaryLabel = if (isAv) "AUTO SHUTTER SPEED" else "AUTO APERTURE",
                    primaryValue = if (isAv) state.effectiveShutter.label else state.effectiveAperture.label,
                    secondaryLabel = if (isAv) "DIALED APERTURE" else "DIALED SHUTTER",
                    secondaryValue = if (isAv) state.effectiveAperture.label else state.effectiveShutter.label,
                    deviationEv = residualError,
                    isOver = isOver,
                    isUnder = isUnder,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                // Middle row: Large Telemetry Block (left) + Large Brass-Trimmed Half-Circle Priority Dial (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp, end = 12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E0D0C))
                            .border(1.dp, palette.accentBrass.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isAv) "APERTURE LOCKED (Av)" else "SHUTTER LOCKED (Tv)",
                            color = palette.accentBrass,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (isAv) state.apertureStop.label else state.shutterStop.label,
                            color = palette.primaryText,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAv) "AUTO ${state.effectiveShutter.label}" else "AUTO ${state.effectiveAperture.label}",
                                color = if (isOver || isUnder) palette.accentRedLed else palette.accentAmberLed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = if (state.isHeld) "HOLD" else "LIVE",
                                color = if (state.isHeld) palette.accentOrange else palette.accentGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = "DRAG OR TAP RIGHT DIAL",
                            color = palette.secondaryText.copy(alpha = 0.7f),
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.5.sp
                        )
                    }

                    if (isAv) {
                        HalfCircleDial(
                            edge = DialEdge.RIGHT,
                            title = "APERTURE",
                            ticks = apertureTicks,
                            selectedIndex = apIdx,
                            onSelectIndex = onSelectApertureIndex,
                            palette = palette,
                            radius = primaryRadius,
                            centerValueOverride = state.apertureStop.label,
                            brassTrim = true,
                            degreesPerStep = primaryStepDeg,
                            majorLabelInterval = majorInterval
                        )
                    } else {
                        HalfCircleDial(
                            edge = DialEdge.RIGHT,
                            title = "SHUTTER",
                            ticks = shutterTicks,
                            selectedIndex = shIdx,
                            onSelectIndex = onSelectShutterIndex,
                            palette = palette,
                            radius = primaryRadius,
                            centerValueOverride = state.shutterStop.label,
                            brassTrim = true,
                            degreesPerStep = primaryStepDeg,
                            majorLabelInterval = majorInterval
                        )
                    }
                }

                // Bottom row: ISO Half-Circle Dial (left) + Electronic Target EV Readout + Black/Brass Shutter Hold Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HalfCircleDial(
                        edge = DialEdge.LEFT,
                        title = "ASA / ISO",
                        ticks = isoTicks,
                        selectedIndex = isoIdx,
                        onSelectIndex = onSelectIsoIndex,
                        palette = palette,
                        radius = isoRadius,
                        centerValueOverride = state.isoStop.label,
                        brassTrim = true,
                        degreesPerStep = isoStepDeg,
                        majorLabelInterval = majorInterval
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "AE-1 • BRASS",
                            color = palette.accentBrass,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "EV ${"%.1f".format(state.evaluation.targetEv)}",
                            color = palette.primaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "ISO ${state.isoStop.label}",
                            color = palette.secondaryText,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    ShutterHoldButton(
                        isHeld = state.isHeld,
                        onClick = onToggleHold,
                        palette = palette,
                        size = 62.dp,
                        brassFinish = true,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            }
        }
    }
}
