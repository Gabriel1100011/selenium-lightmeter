package com.selenium.lightmeter.ui.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.DialEdge
import com.selenium.lightmeter.ui.components.DialTick
import com.selenium.lightmeter.ui.components.HalfCircleCoupledDial
import com.selenium.lightmeter.ui.components.HalfCircleDial
import com.selenium.lightmeter.ui.components.ShutterHoldButton
import com.selenium.lightmeter.ui.components.leatheretteTexture

/**
 * Theme 2: Matte Black & Cream Vintage Handheld Meter (Gossen Luna-Pro / Sekonic L-398 inspired).
 * Large right-edge half-circle concentric coupled Shutter/Aperture calculator dial +
 * bottom-left ISO half-circle dial, EV/pair readout, and quick-read equivalent pairs ribbon.
 */
@Composable
fun HandheldMeterFaceplate(
    state: MeterUiState,
    palette: VintagePalette,
    onSelectIsoIndex: (Int) -> Unit,
    onSelectCoupledPairIndex: (Int) -> Unit,
    onSelectExposureComp: (Double) -> Unit,
    onToggleHold: () -> Unit,
    onOpenReciprocityTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inc = state.settings.stopIncrement
    val isoStops = remember(inc) { StopScales.isoStops(inc) }
    val isoTicks = remember(isoStops) { isoStops.map { DialTick(label = it.label) } }
    val compValues = remember(inc) { StopScales.exposureCompValues(inc) }
    val isoIdx = isoStops.indexOfFirst { it.iso == state.isoStop.iso }.coerceAtLeast(0)
    val pairs = state.evaluation.equivalentPairs
    val activePair = pairs.getOrNull(state.selectedCoupledIndex.coerceIn(0, (pairs.lastIndex).coerceAtLeast(0)))

    val majorInterval = when (inc) {
        StopIncrement.FULL -> 1
        StopIncrement.HALF -> 2
        StopIncrement.THIRD -> 3
    }
    val isoStepDeg = when (inc) {
        StopIncrement.FULL -> 28f
        StopIncrement.HALF -> 18f
        StopIncrement.THIRD -> 14f
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .leatheretteTexture(palette)
            .border(1.5.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp)
    ) {
        val headerH = 30.dp
        val ribbonH = if (pairs.isNotEmpty()) 46.dp else 0.dp
        val availHeight = (maxHeight - headerH - ribbonH - 12.dp).coerceAtLeast(220.dp)
        val maxCoupledByWidth = (maxWidth * 0.48f).coerceAtLeast(88.dp)
        val coupledRadius = ((availHeight * 0.62f) / 2f)
            .coerceIn(82.dp, 128.dp)
            .coerceAtMost(maxCoupledByWidth)
        val isoRadius = ((availHeight * 0.36f) / 2f).coerceIn(52.dp, 78.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top header bar: Instrument nameplate + Reciprocity + Exposure Comp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LUNA • COUPLED DIAL",
                    color = palette.accentBrass,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )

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

            // Middle row: EV & Active Pair Readout (left) + Coupled Half-Circle Dial (right edge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF141311))
                        .border(1.dp, palette.accentBrass.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "EV ${"%.1f".format(state.evaluation.targetEv)}",
                            color = palette.accentAmberLed,
                            fontSize = 13.sp,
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

                    Spacer(modifier = Modifier.height(2.dp))

                    if (activePair != null) {
                        Text(
                            text = activePair.aperture.label,
                            color = Color(0xFFF7F2E7),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = activePair.shutter.label,
                            color = palette.accentOrange,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Text(
                            text = "OUT OF RANGE",
                            color = palette.accentRedLed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "ISO ${state.isoStop.label} • ${pairs.size} PAIRS",
                        color = palette.secondaryText,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                HalfCircleCoupledDial(
                    edge = DialEdge.RIGHT,
                    pairs = pairs,
                    selectedIndex = state.selectedCoupledIndex,
                    onSelectIndex = onSelectCoupledPairIndex,
                    palette = palette,
                    radius = coupledRadius
                )
            }

            // Equivalent pairs quick-read ribbon (tap any aligned pair to jump immediately)
            if (pairs.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(pairs) { idx, pair ->
                        val selected = idx == state.selectedCoupledIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (selected) palette.accentOrange.copy(alpha = 0.22f)
                                    else Color(0xFF211F1C)
                                )
                                .border(
                                    1.dp,
                                    if (selected) palette.accentOrange else palette.borderSubtle,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { onSelectCoupledPairIndex(idx) }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = pair.aperture.label,
                                color = if (selected) palette.accentOrange else Color(0xFFF3EBDC),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = pair.shutter.label,
                                color = if (selected) Color(0xFFFFE7D8) else palette.secondaryText,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Bottom control row: ISO Half-Circle Dial (left) + Status + Shutter Hold Button (right)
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
                        text = "EQUIVALENT PAIRS",
                        color = palette.secondaryText,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "${pairs.size} MATCHED",
                        color = palette.accentBrass,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "ROTATE RING TO SELECT",
                        color = palette.secondaryText.copy(alpha = 0.7f),
                        fontSize = 8.sp,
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
