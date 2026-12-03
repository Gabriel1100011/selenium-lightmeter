package com.selenium.lightmeter.ui.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.domain.SlrLockMode
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.DialEdge
import com.selenium.lightmeter.ui.components.DialTick
import com.selenium.lightmeter.ui.components.HalfCircleDial
import com.selenium.lightmeter.ui.components.LollipopMatchNeedleGauge
import com.selenium.lightmeter.ui.components.ShutterHoldButton
import com.selenium.lightmeter.ui.components.leatheretteTexture
import kotlin.math.abs

/**
 * Theme 2: 1973 Minolta SR-T 102 Black.
 * Satin black enamel top plate with brushed chrome bezels, Contrast Light Compensator (CLC)
 * Lollipop Follow-Needle galvanometer window, top-deck M/Av/Tv + recessed ASA/ISO window,
 * and dual side-mounted half-circle Aperture (left) and Shutter (right) dials.
 */
@Composable
fun HandheldMeterFaceplate(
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

    val apertureTicks = remember(apertureStops) {
        apertureStops.map { stop ->
            DialTick(
                label = stop.label.removePrefix("f/"),
                accentColor = if (abs(stop.fNumber - 5.6) < 0.2) palette.accentOrange else null
            )
        }
    }
    val shutterTicks = remember(shutterStops) {
        shutterStops.map { stop ->
            DialTick(
                label = stop.label.removeSuffix("s"),
                accentColor = when {
                    stop.label == "1/60" -> palette.accentOrange
                    stop.seconds >= 1.0 -> palette.accentGreen
                    else -> null
                }
            )
        }
    }

    val isoIdx = isoStops.indexOfFirst { it.iso == state.isoStop.iso }.coerceAtLeast(0)
    val apertureIdx = apertureStops.indexOfFirst { it.label == state.effectiveAperture.label }.coerceAtLeast(0)
    val shutterIdx = shutterStops.indexOfFirst { it.label == state.effectiveShutter.label }.coerceAtLeast(0)

    val majorInterval = when (inc) {
        StopIncrement.FULL -> 1
        StopIncrement.HALF -> 2
        StopIncrement.THIRD -> 3
    }
    val dialStepDeg = when (inc) {
        StopIncrement.FULL -> 25f
        StopIncrement.HALF -> 17f
        StopIncrement.THIRD -> 13f
    }

    val dialedEv = state.effectiveAperture.stopValue + state.effectiveShutter.stopValue
    val isBalanced = abs(state.evaluation.targetEv - dialedEv) <= 0.25

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .leatheretteTexture(palette)
            .border(1.5.dp, palette.dialRimDark, RoundedCornerShape(14.dp))
    ) {
        // 1. Satin black enamel top-deck nameplate strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(palette.topPlateStart, palette.topPlateMid, palette.topPlateEnd)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "MINOLTA SR-T 102",
                    color = palette.topPlateText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "CLC",
                    color = Color(0xFF141311),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.accentOrange)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.needsReciprocityAlert) {
                    ReciprocityAlertBadge(palette = palette, onClick = onOpenReciprocityTimer)
                }
                ExposureCompPill(
                    currentEv = state.exposureCompEv,
                    values = compValues,
                    onSelect = onSelectExposureComp,
                    palette = palette
                )
            }
        }

        // Subtle chrome trim line separating top plate from body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.dialRimLight.copy(alpha = 0.25f))
        )

        // 2. Recessed Lollipop Follow-Needle Galvanometer Window
        LollipopMatchNeedleGauge(
            targetEv = state.evaluation.targetEv,
            dialedEv = dialedEv,
            palette = palette,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )

        // 3. Top-deck controls: M / Av / Tv switch + Recessed ASA/ISO Window + Pair Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // M / Av / Tv Lock Mode Switch
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF0E0E10))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(5.dp))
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
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) Color(0xFF141311) else palette.primaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // Recessed ASA / ISO Window (tap < / > or swipe horizontally)
            var isoDragAccum by remember { mutableFloatStateOf(0f) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFFEDE7D5))
                    .border(1.2.dp, palette.dialRimLight.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                    .pointerInput(isoIdx, isoStops.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { isoDragAccum = 0f },
                            onDragEnd = { isoDragAccum = 0f },
                            onDragCancel = { isoDragAccum = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                isoDragAccum += dragAmount
                                val stepPx = 28f
                                while (isoDragAccum >= stepPx) {
                                    isoDragAccum -= stepPx
                                    if (isoIdx > 0) onSelectIsoIndex(isoIdx - 1)
                                }
                                while (isoDragAccum <= -stepPx) {
                                    isoDragAccum += stepPx
                                    if (isoIdx < isoStops.lastIndex) onSelectIsoIndex(isoIdx + 1)
                                }
                            }
                        )
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "‹",
                    color = Color(0xFF3A3732),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        if (isoIdx > 0) onSelectIsoIndex(isoIdx - 1)
                    }
                )
                Text(
                    text = "ASA ${state.isoStop.label}",
                    color = Color(0xFF181715),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "›",
                    color = Color(0xFF3A3732),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        if (isoIdx < isoStops.lastIndex) onSelectIsoIndex(isoIdx + 1)
                    }
                )
            }

            // Active exposure readout pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF0E0E10))
                    .border(
                        1.dp,
                        if (isBalanced) palette.accentGreen.copy(alpha = 0.7f) else palette.borderSubtle,
                        RoundedCornerShape(5.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${state.effectiveAperture.label} • ${state.effectiveShutter.label}",
                    color = palette.primaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 4. Lower Deck: Dual Side-Mounted Half-Circle Dials (Aperture left, Shutter right) + Chrome Shutter Release
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val maxByHeight = (maxHeight * 0.92f) / 2f
            val maxByWidth = maxWidth * 0.36f
            val sideRadius = minOf(maxByHeight, maxByWidth).coerceIn(72.dp, 124.dp)

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HalfCircleDial(
                    edge = DialEdge.LEFT,
                    title = "APERTURE",
                    ticks = apertureTicks,
                    selectedIndex = apertureIdx,
                    onSelectIndex = onSelectApertureIndex,
                    palette = palette,
                    radius = sideRadius,
                    centerValueOverride = state.effectiveAperture.label,
                    brassTrim = false,
                    degreesPerStep = dialStepDeg,
                    majorLabelInterval = majorInterval
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (state.isHeld) "HOLD" else if (isBalanced) "LOCKED" else "MATCH",
                        color = when {
                            state.isHeld -> palette.accentOrange
                            isBalanced -> palette.accentGreen
                            else -> palette.secondaryText
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )

                    ShutterHoldButton(
                        isHeld = state.isHeld,
                        onClick = onToggleHold,
                        palette = palette,
                        size = 64.dp,
                        brassFinish = false
                    )

                    Text(
                        text = when (state.slrLockMode) {
                            SlrLockMode.MANUAL_NEEDLE -> "MANUAL"
                            SlrLockMode.APERTURE_LOCK -> "Av AUTO"
                            SlrLockMode.SHUTTER_LOCK -> "Tv AUTO"
                        },
                        color = palette.secondaryText.copy(alpha = 0.8f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
                    )
                }

                HalfCircleDial(
                    edge = DialEdge.RIGHT,
                    title = "SHUTTER",
                    ticks = shutterTicks,
                    selectedIndex = shutterIdx,
                    onSelectIndex = onSelectShutterIndex,
                    palette = palette,
                    radius = sideRadius,
                    centerValueOverride = state.effectiveShutter.label,
                    brassTrim = false,
                    degreesPerStep = dialStepDeg,
                    majorLabelInterval = majorInterval
                )
            }
        }
    }
}
