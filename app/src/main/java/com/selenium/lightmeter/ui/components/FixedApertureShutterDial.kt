package com.selenium.lightmeter.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.domain.ApertureStop
import com.selenium.lightmeter.domain.ShutterStop
import com.selenium.lightmeter.domain.SlrLockMode
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.VintagePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class ShutterRingPlacement(
    val index: Int,
    val angleDeg: Float,
    val cosA: Float,
    val sinA: Float,
    val labelX: Float,
    val labelY: Float,
    val isMajor: Boolean,
    val isCurrent: Boolean,
    val showLabel: Boolean
)

/**
 * Pure-Kotlin geometry and alignment math for Theme 1's Fixed Aperture Arch + Rotating Shutter Ring dial.
 *
 * Alignment invariant:
 *   When Av + Tv == referenceEv, shutterAngleDeg(Tv, referenceEv) == apertureAngleDeg(Av),
 *   so every equivalent f/stop and shutter speed align radially across the bezel seam.
 */
object FixedApertureDialMath {
    const val CENTER_APERTURE_AV = 5.0 // f/5.6 sits at 12 o'clock (-90°)
    const val MIN_ARCH_AV = 1.0        // f/1.4
    const val MAX_ARCH_AV = 9.0        // f/22
    const val DEG_PER_EV = 15.0f

    fun apertureAngleDeg(apertureStopValue: Double): Float =
        -90f + ((apertureStopValue - CENTER_APERTURE_AV) * DEG_PER_EV).toFloat()

    fun shutterAngleDeg(shutterStopValue: Double, referenceEv: Double): Float =
        -90f + ((referenceEv - CENTER_APERTURE_AV - shutterStopValue) * DEG_PER_EV).toFloat()

    fun archApertureStops(allApertures: List<ApertureStop>): List<Pair<Int, ApertureStop>> =
        allApertures.mapIndexedNotNull { idx, stop ->
            if (stop.stopValue in (MIN_ARCH_AV - 0.05)..(MAX_ARCH_AV + 0.05)) idx to stop else null
        }

    fun nearestArchApertureGlobalIndex(
        touchAngleDeg: Float,
        archStops: List<Pair<Int, ApertureStop>>
    ): Int? {
        if (archStops.isEmpty()) return null
        var a = touchAngleDeg
        while (a > 90f) a -= 360f
        while (a < -270f) a += 360f
        val targetAv = CENTER_APERTURE_AV + (a + 90f) / DEG_PER_EV
        return archStops.minByOrNull { (_, stop) -> abs(stop.stopValue - targetAv) }?.first
    }

    fun computeShutterPlacements(
        shutterStops: List<ShutterStop>,
        referenceEv: Double,
        selectedShutterIndex: Int,
        majorLabelInterval: Int,
        centerX: Float,
        centerY: Float,
        shutterTextRadius: Float
    ): List<ShutterRingPlacement> {
        if (shutterStops.isEmpty()) return emptyList()
        val safeInterval = majorLabelInterval.coerceAtLeast(1)

        return shutterStops.mapIndexed { idx, stop ->
            val deg = shutterAngleDeg(stop.stopValue, referenceEv)
            val rad = deg * PI / 180.0
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val isMajor = idx % safeInterval == 0
            ShutterRingPlacement(
                index = idx,
                angleDeg = deg,
                cosA = cosA,
                sinA = sinA,
                labelX = centerX + cosA * shutterTextRadius,
                labelY = centerY + sinA * shutterTextRadius,
                isMajor = isMajor,
                isCurrent = idx == selectedShutterIndex,
                showLabel = isMajor
            )
        }
    }
}

/**
 * Theme 1 centerpiece dial inspired by classic analog light meters:
 * - Fixed brushed-chrome upper aperture arch (f/1.4 – f/22) with tap/scrub selection
 * - Rotating matte-black shutter ring aligned to the measured EV (in Av/Tv) or manual override (in M)
 * - Brushed-chrome center hub housing a recessed ISO window and live EV readout
 */
@Composable
fun FixedApertureShutterDial(
    apertureStops: List<ApertureStop>,
    shutterStops: List<ShutterStop>,
    selectedApertureIndex: Int,
    selectedShutterIndex: Int,
    isoLabel: String,
    referenceEv: Double,
    targetEv: Double,
    slrLockMode: SlrLockMode,
    majorLabelInterval: Int,
    stepEv: Double,
    palette: VintagePalette,
    onSelectApertureIndex: (Int) -> Unit,
    onStepShutterBy: (Int) -> Unit,
    onStepIsoBy: (Int) -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 276.dp
) {
    val archStops = remember(apertureStops) { FixedApertureDialMath.archApertureStops(apertureStops) }
    val currentApIdx by rememberUpdatedState(selectedApertureIndex)
    val currentOnSelectAp by rememberUpdatedState(onSelectApertureIndex)
    val currentOnStepSh by rememberUpdatedState(onStepShutterBy)
    val currentOnStepIso by rememberUpdatedState(onStepIsoBy)
    val currentArchStops by rememberUpdatedState(archStops)

    val animatedRefEv by animateFloatAsState(
        targetValue = referenceEv.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "shutter_ring_ev"
    )

    val density = LocalDensity.current
    val diameterPx = with(density) { diameter.toPx() }
    val radiusPx = diameterPx / 2f
    val shutterTextSizePx = with(density) { (diameter * 0.039f).value.coerceIn(10.0f, 13.5f).sp.toPx() }
    val apTextSizePx = with(density) { (diameter * 0.050f).value.coerceIn(13.0f, 17.5f).sp.toPx() }

    val shutterPaint = remember(shutterTextSizePx) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = shutterTextSizePx
            textScaleX = 0.78f
        }
    }
    val aperturePaint = remember(apTextSizePx) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = apTextSizePx
        }
    }

    val shutterLabels = remember(shutterStops) {
        shutterStops.map { StopScales.formatShutterCompact(it.label) }
    }

    var dragAccumDeg by remember { mutableFloatStateOf(0f) }
    var draggingArch by remember { mutableStateOf(false) }
    val degPerStep = (stepEv * FixedApertureDialMath.DEG_PER_EV).toFloat()

    val hubDiameterDp = diameter * 0.425f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(diameter)
            .pointerInput(apertureStops.size, degPerStep) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                detectTapGestures { offset ->
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val dist = hypot(dx, dy)
                    val angleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat()

                    // Upper sector across the fixed f/1.4..f/22 arch (or upper shutter ring) picks aperture
                    if (dist >= radiusPx * 0.50f && angleDeg in -165f..-15f) {
                        FixedApertureDialMath.nearestArchApertureGlobalIndex(angleDeg, currentArchStops)
                            ?.let { idx ->
                                if (idx != currentApIdx) currentOnSelectAp(idx)
                            }
                    } else if (dist >= radiusPx * 0.50f) {
                        // Lower ring tap steps shutter +/- 1
                        if (dx < 0) currentOnStepSh(-1) else currentOnStepSh(1)
                    }
                }
            }
            .pointerInput(apertureStops.size, degPerStep) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                detectDragGestures(
                    onDragStart = { startOffset ->
                        dragAccumDeg = 0f
                        val dx = startOffset.x - cx
                        val dy = startOffset.y - cy
                        val dist = hypot(dx, dy)
                        val angleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat()
                        draggingArch = dist >= radiusPx * 0.76f && angleDeg in -165f..-15f
                    },
                    onDragEnd = {
                        dragAccumDeg = 0f
                        draggingArch = false
                    },
                    onDragCancel = {
                        dragAccumDeg = 0f
                        draggingArch = false
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val prev = change.previousPosition
                        val curr = change.position
                        val dist = hypot(curr.x - cx, curr.y - cy)
                        if (dist < radiusPx * 0.45f) return@detectDragGestures

                        val angleCurr = (atan2(curr.y - cy, curr.x - cx) * 180.0 / PI).toFloat()
                        if (draggingArch) {
                            FixedApertureDialMath.nearestArchApertureGlobalIndex(angleCurr, currentArchStops)
                                ?.let { idx ->
                                    if (idx != currentApIdx) currentOnSelectAp(idx)
                                }
                        } else {
                            val a1 = atan2(prev.y - cy, prev.x - cx)
                            val a2 = atan2(curr.y - cy, curr.x - cx)
                            var dAngle = a2 - a1
                            while (dAngle > PI) dAngle -= (2 * PI).toFloat()
                            while (dAngle < -PI) dAngle += (2 * PI).toFloat()
                            val deg = (dAngle * 180.0 / PI).toFloat()
                            // Shutter ring order runs faster->slower clockwise (-Tv increases clockwise)
                            // Dragging clockwise (deg > 0) moves ring clockwise -> brings faster speeds (lower index) into view
                            dragAccumDeg += deg
                            val whole = (dragAccumDeg / degPerStep).toInt()
                            if (whole != 0) {
                                dragAccumDeg -= whole * degPerStep
                                currentOnStepSh(-whole)
                            }
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.size(diameter)) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Soft cast shadow under dial housing
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(center.x, center.y + r * 0.04f),
                    radius = r * 1.02f
                ),
                radius = r * 1.02f,
                center = Offset(center.x, center.y + r * 0.04f)
            )

            // Outer brushed-chrome bezel chassis
            val outerBezelR = r * 0.97f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE0DDD5), Color(0xFF8A867E), Color(0xFFD2CEC5)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                radius = outerBezelR,
                center = center
            )

            // Subtle knurled edge on rotating shutter drum peeking along lower rim
            val shutterOuterR = r * 0.765f
            val knurlOuterR = r * 0.93f
            val rotDeg = (animatedRefEv - FixedApertureDialMath.CENTER_APERTURE_AV.toFloat()) *
                FixedApertureDialMath.DEG_PER_EV

            // Dark recessed trough around lower rim where knurled shutter ring sits
            drawCircle(color = Color(0xFF171615), radius = r * 0.92f, center = center)

            // Rotating knurling notches around the shutter ring perimeter (visible below the top arch)
            val notchCount = 80
            for (i in 0 until notchCount) {
                val deg = ((i * 360f / notchCount) + rotDeg) % 360f
                val rad = deg * PI / 180.0
                val ca = cos(rad).toFloat()
                val sa = sin(rad).toFloat()
                drawLine(
                    color = if (i % 2 == 0) Color(0xFF4A4844) else Color(0xFF101010),
                    start = Offset(center.x + ca * shutterOuterR, center.y + sa * shutterOuterR),
                    end = Offset(center.x + ca * knurlOuterR, center.y + sa * knurlOuterR),
                    strokeWidth = 2.2f
                )
            }

            // Matte-black anodized rotating shutter ring face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF282725), Color(0xFF171615)),
                    center = center,
                    radius = shutterOuterR
                ),
                radius = shutterOuterR,
                center = center
            )
            drawCircle(
                color = Color(0xFF54514B),
                radius = shutterOuterR,
                center = center,
                style = Stroke(width = 1.6f)
            )

            // Rotating Shutter Scale ticks & curved tangential numbers (always visible at every angle)
            val shutterTextR = r * 0.635f
            val placements = FixedApertureDialMath.computeShutterPlacements(
                shutterStops = shutterStops,
                referenceEv = animatedRefEv.toDouble(),
                selectedShutterIndex = selectedShutterIndex,
                majorLabelInterval = majorLabelInterval,
                centerX = center.x,
                centerY = center.y,
                shutterTextRadius = shutterTextR
            )

            placements.forEach { p ->
                val stop = shutterStops[p.index]
                val isSync = stop.label == "1/60"
                val isSlow = stop.seconds >= 1.0
                val color = when {
                    p.isCurrent -> palette.accentOrange
                    isSync -> palette.accentOrange.copy(alpha = 0.9f)
                    isSlow -> palette.accentGreen
                    else -> Color(0xFFF3EFE6)
                }

                // Tick mark pointing outward toward the f/ arch
                val tickInner = if (p.isCurrent) r * 0.705f else if (p.isMajor) r * 0.720f else r * 0.735f
                drawLine(
                    color = color.copy(alpha = if (p.isCurrent) 1f else if (p.isMajor) 0.9f else 0.5f),
                    start = Offset(center.x + p.cosA * tickInner, center.y + p.sinA * tickInner),
                    end = Offset(center.x + p.cosA * (shutterOuterR - 1.5f), center.y + p.sinA * (shutterOuterR - 1.5f)),
                    strokeWidth = if (p.isCurrent) 3.4f else if (p.isMajor) 2.0f else 1.2f,
                    cap = StrokeCap.Round
                )

                if (p.showLabel) {
                    shutterPaint.color = color.toArgb()
                    drawContext.canvas.nativeCanvas.save()
                    drawContext.canvas.nativeCanvas.rotate(p.angleDeg + 90f, p.labelX, p.labelY)
                    drawContext.canvas.nativeCanvas.drawText(
                        shutterLabels[p.index],
                        p.labelX,
                        p.labelY + shutterPaint.textSize * 0.34f,
                        shutterPaint
                    )
                    drawContext.canvas.nativeCanvas.restore()
                }
            }

            // Fixed Brushed-Chrome Upper Aperture Arch Plate (spans -166° to -14°)
            val archOuterR = outerBezelR
            val archInnerR = shutterOuterR + 1.5f
            val archStartDeg = -166f
            val archSweepDeg = 152f
            val archPath = Path().apply {
                arcTo(
                    rect = Rect(center.x - archOuterR, center.y - archOuterR, center.x + archOuterR, center.y + archOuterR),
                    startAngleDegrees = archStartDeg,
                    sweepAngleDegrees = archSweepDeg,
                    forceMoveTo = true
                )
                arcTo(
                    rect = Rect(center.x - archInnerR, center.y - archInnerR, center.x + archInnerR, center.y + archInnerR),
                    startAngleDegrees = archStartDeg + archSweepDeg,
                    sweepAngleDegrees = -archSweepDeg,
                    forceMoveTo = false
                )
                close()
            }
            drawPath(
                path = archPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE7E4DC), Color(0xFFC5C1B8), Color(0xFFA7A39A)),
                    startY = center.y - archOuterR,
                    endY = center.y - archInnerR * 0.2f
                )
            )
            drawPath(
                path = archPath,
                color = Color(0xFF2D2B28),
                style = Stroke(width = 2.0f)
            )

            // Engraved "f/" symbol on left shoulder of arch
            val fLabelAngleRad = (-158.5) * PI / 180.0
            val fLabelR = r * 0.875f
            val fPaint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                textSize = apTextSizePx * 1.15f
                color = Color(0xFF1F1E1C).toArgb()
            }
            drawContext.canvas.nativeCanvas.drawText(
                "f/",
                center.x + cos(fLabelAngleRad).toFloat() * fLabelR,
                center.y + sin(fLabelAngleRad).toFloat() * fLabelR + fPaint.textSize * 0.32f,
                fPaint
            )

            // Status LED dot on right shoulder of arch (green = auto-aligned, orange = manual M)
            val ledAngleRad = (-21.5) * PI / 180.0
            val ledCenter = Offset(
                center.x + cos(ledAngleRad).toFloat() * fLabelR,
                center.y + sin(ledAngleRad).toFloat() * fLabelR
            )
            val ledColor = if (slrLockMode == SlrLockMode.MANUAL_NEEDLE) palette.accentOrange else palette.accentGreen
            drawCircle(color = Color(0xFF232220), radius = r * 0.032f, center = ledCenter)
            drawCircle(color = ledColor, radius = r * 0.022f, center = ledCenter)

            // Fixed Aperture Arch ticks & numbers (f/1.4 .. f/22)
            val apTextR = r * 0.885f
            archStops.forEach { (globalIdx, apStop) ->
                val angleDeg = FixedApertureDialMath.apertureAngleDeg(apStop.stopValue)
                val rad = angleDeg * PI / 180.0
                val ca = cos(rad).toFloat()
                val sa = sin(rad).toFloat()
                val isMajor = globalIdx % majorLabelInterval == 0
                val isSelectedAp = globalIdx == selectedApertureIndex

                val tickStart = archInnerR + 2f
                val tickEnd = if (isSelectedAp) archInnerR + r * 0.048f else if (isMajor) archInnerR + r * 0.040f else archInnerR + r * 0.024f
                drawLine(
                    color = if (isSelectedAp) palette.accentOrange else Color(0xFF201E1B),
                    start = Offset(center.x + ca * tickStart, center.y + sa * tickStart),
                    end = Offset(center.x + ca * tickEnd, center.y + sa * tickEnd),
                    strokeWidth = if (isSelectedAp) 3.6f else if (isMajor) 2.4f else 1.5f,
                    cap = StrokeCap.Round
                )

                if (isMajor) {
                    val label = StopScales.formatApertureCompact(apStop.label)
                    aperturePaint.color = if (isSelectedAp) palette.accentOrange.toArgb() else Color(0xFF1A1917).toArgb()
                    val tx = center.x + ca * apTextR
                    val ty = center.y + sa * apTextR
                    drawContext.canvas.nativeCanvas.save()
                    drawContext.canvas.nativeCanvas.rotate(angleDeg + 90f, tx, ty)
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        tx,
                        ty + aperturePaint.textSize * 0.33f,
                        aperturePaint
                    )
                    drawContext.canvas.nativeCanvas.restore()
                }

                // Active witness triangle pointing from selected f/stop directly to aligned shutter speed
                if (isSelectedAp) {
                    val tipR = archInnerR - r * 0.025f
                    val baseR = archInnerR + r * 0.025f
                    val perpAngle = rad + PI / 2.0
                    val halfW = r * 0.025f
                    val triPath = Path().apply {
                        moveTo(center.x + ca * tipR, center.y + sa * tipR)
                        lineTo(
                            center.x + ca * baseR + cos(perpAngle).toFloat() * halfW,
                            center.y + sa * baseR + sin(perpAngle).toFloat() * halfW
                        )
                        lineTo(
                            center.x + ca * baseR - cos(perpAngle).toFloat() * halfW,
                            center.y + sa * baseR - sin(perpAngle).toFloat() * halfW
                        )
                        close()
                    }
                    drawPath(path = triPath, color = palette.accentOrange)
                }
            }

            // Brushed-Chrome Center Hub
            val hubR = r * 0.435f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFDFDCD4), Color(0xFFBBB7AE), Color(0xFF969289)),
                    start = Offset(center.x - hubR, center.y - hubR),
                    end = Offset(center.x + hubR, center.y + hubR)
                ),
                radius = hubR,
                center = center
            )
            drawCircle(
                color = Color(0xFF33312E),
                radius = hubR,
                center = center,
                style = Stroke(width = 2.2f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.35f),
                radius = hubR - 2.5f,
                center = center,
                style = Stroke(width = 1.0f)
            )
        }

        // Hub Contents: Brand engraving + Recessed ISO Window (swipe/tap) + Live EV Readout
        var isoDragAccum by remember { mutableFloatStateOf(0f) }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .size(hubDiameterDp)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = "SELENIUM",
                color = Color(0xFF1F1E1C),
                fontSize = (diameter * 0.042f).value.coerceIn(11f, 14.5f).sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Serif,
                letterSpacing = 1.8.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Recessed ISO drum window (tap < / > or drag horizontally to change ISO)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFEDE7D5))
                    .border(1.2.dp, Color(0xFF47433B), RoundedCornerShape(6.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { isoDragAccum = 0f },
                            onDragEnd = { isoDragAccum = 0f },
                            onDragCancel = { isoDragAccum = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                isoDragAccum += dragAmount
                                val threshold = 28f
                                val steps = (isoDragAccum / threshold).toInt()
                                if (steps != 0) {
                                    isoDragAccum -= steps * threshold
                                    currentOnStepIso(-steps)
                                }
                            }
                        )
                    }
                    .padding(horizontal = 3.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "‹",
                    color = Color(0xFF3A3730),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { currentOnStepIso(-1) }
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = isoLabel,
                        color = Color(0xFF171614),
                        fontSize = (diameter * 0.046f).value.coerceIn(12f, 16f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                    Text(
                        text = "ISO",
                        color = Color(0xFF5A554B),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
                    )
                }
                Text(
                    text = "›",
                    color = Color(0xFF3A3730),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { currentOnStepIso(1) }
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Recessed EV readout pill inside hub
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF1B1A18))
                    .border(1.dp, Color(0xFF47433B), RoundedCornerShape(5.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "EV ${"%.1f".format(targetEv)}",
                    color = palette.accentOrange,
                    fontSize = (diameter * 0.035f).value.coerceIn(10f, 12.5f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}
