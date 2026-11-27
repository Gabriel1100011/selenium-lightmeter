package com.selenium.lightmeter.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.domain.ExposurePair
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.VintagePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class DialEdge {
    LEFT,
    RIGHT
}

data class DialTick(
    val label: String,
    val accentColor: Color? = null
)

data class DialRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun overlaps(other: DialRect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

data class ArcTickPlacement(
    val index: Int,
    val offsetDeg: Float,
    val angleDeg: Float,
    val cosA: Float,
    val sinA: Float,
    val labelX: Float,
    val labelY: Float,
    val isMajor: Boolean,
    val isCurrent: Boolean,
    val showLabel: Boolean,
    val edgeFade: Float
)

/**
 * Pure-Kotlin geometry & collision-free upright-label placement solver for side-mounted
 * half-circle dials. Guarantees zero overlapping labels and prevents labels from being
 * sliced across the straight bezel slot edge.
 */
object HalfCircleDialGeometry {

    fun computeArcPlacements(
        edge: DialEdge,
        tickCount: Int,
        animatedStep: Float,
        selectedIndex: Int,
        degreesPerStep: Float,
        majorLabelInterval: Int,
        centerX: Float,
        centerY: Float,
        canvasWidth: Float,
        labelRadius: Float,
        labelWidths: List<Float>,
        labelHeight: Float,
        maxVisibleHalfArcDeg: Float = 84f,
        slotMarginPx: Float = 6f,
        minClearancePx: Float = 4f
    ): List<ArcTickPlacement> {
        if (tickCount <= 0) return emptyList()

        val safeInterval = majorLabelInterval.coerceAtLeast(1)

        data class Candidate(
            val index: Int,
            val offsetDeg: Float,
            val angleDeg: Float,
            val cosA: Float,
            val sinA: Float,
            val lx: Float,
            val ly: Float,
            val isMajor: Boolean,
            val isCurrent: Boolean,
            val edgeFade: Float
        )

        val visible = ArrayList<Candidate>(16)
        for (idx in 0 until tickCount) {
            val relStep = idx - animatedStep
            val offsetDeg = relStep * degreesPerStep
            if (abs(offsetDeg) <= maxVisibleHalfArcDeg) {
                val angleDeg = when (edge) {
                    DialEdge.LEFT -> offsetDeg
                    DialEdge.RIGHT -> 180f - offsetDeg
                }
                val rad = angleDeg * PI / 180.0
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val lx = centerX + cosA * labelRadius
                val ly = centerY + sinA * labelRadius
                val isMajor = idx % safeInterval == 0
                val isCurrent = idx == selectedIndex
                val fadeStart = 60f
                val edgeFade = if (abs(offsetDeg) <= fadeStart) {
                    1f
                } else {
                    (1f - (abs(offsetDeg) - fadeStart) / (maxVisibleHalfArcDeg - fadeStart))
                        .coerceIn(0.18f, 1f)
                }
                visible.add(
                    Candidate(
                        index = idx,
                        offsetDeg = offsetDeg,
                        angleDeg = angleDeg,
                        cosA = cosA,
                        sinA = sinA,
                        lx = lx,
                        ly = ly,
                        isMajor = isMajor,
                        isCurrent = isCurrent,
                        edgeFade = edgeFade
                    )
                )
            }
        }

        // Prioritize major ticks closest to the witness triangle so the central arc always wins
        val labelAllowed = BooleanArray(visible.size)
        val placedRects = ArrayList<DialRect>(visible.size)

        val priorityOrder = visible.indices
            .filter { visible[it].isMajor }
            .sortedBy { abs(visible[it].offsetDeg) }

        for (vIdx in priorityOrder) {
            val c = visible[vIdx]
            val w = labelWidths.getOrElse(c.index) { 24f }
            val halfW = w / 2f + minClearancePx
            val halfH = labelHeight / 2f + minClearancePx * 0.75f
            val rect = DialRect(
                left = c.lx - halfW,
                top = c.ly - halfH,
                right = c.lx + halfW,
                bottom = c.ly + halfH
            )

            // Keep labels cleanly inside the straight chassis slot edge (never sliced mid-digit)
            val clearsSlot = when (edge) {
                DialEdge.LEFT -> rect.left >= slotMarginPx
                DialEdge.RIGHT -> rect.right <= canvasWidth - slotMarginPx
            }
            if (!clearsSlot) continue

            val collides = placedRects.any { it.overlaps(rect) }
            if (!collides) {
                placedRects.add(rect)
                labelAllowed[vIdx] = true
            }
        }

        return visible.mapIndexed { vIdx, c ->
            ArcTickPlacement(
                index = c.index,
                offsetDeg = c.offsetDeg,
                angleDeg = c.angleDeg,
                cosA = c.cosA,
                sinA = c.sinA,
                labelX = c.lx,
                labelY = c.ly,
                isMajor = c.isMajor,
                isCurrent = c.isCurrent,
                showLabel = labelAllowed[vIdx],
                edgeFade = c.edgeFade
            )
        }
    }
}

/**
 * Tactile 1970s machined-metal side-mounted half-circle dial (thumbwheel style) with
 * flush bezel slot shadow, rotating knurled drum, upright horizontal anti-overlap scale labels,
 * witness triangle at 3 o'clock (LEFT) or 9 o'clock (RIGHT), and top/bottom tap + vertical drag physics.
 */
@Composable
fun HalfCircleDial(
    edge: DialEdge,
    title: String,
    ticks: List<DialTick>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    palette: VintagePalette,
    modifier: Modifier = Modifier,
    radius: Dp = 112.dp,
    centerValueOverride: String? = null,
    isAutoCoupled: Boolean = false,
    brassTrim: Boolean = false,
    degreesPerStep: Float = 26f,
    majorLabelInterval: Int = 1
) {
    val safeIndex = selectedIndex.coerceIn(0, (ticks.lastIndex).coerceAtLeast(0))
    val currentSelected by rememberUpdatedState(safeIndex)
    val currentOnSelect by rememberUpdatedState(onSelectIndex)
    val maxIdx by rememberUpdatedState((ticks.lastIndex).coerceAtLeast(0))

    val animatedStep by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "half_dial_rotation"
    )

    var accumSteps by remember { mutableFloatStateOf(0f) }
    val witnessPad = 12.dp
    val boxWidth = radius + witnessPad
    val boxHeight = radius * 2

    val density = LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    val labelTextSizePx = with(density) {
        (if (radius >= 100.dp) 11.5.sp else 9.0.sp).toPx()
    }

    val textPaint = remember(labelTextSizePx, radius) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = labelTextSizePx
            textScaleX = if (radius >= 100.dp) 0.88f else 0.82f
        }
    }

    val labelWidths = remember(ticks, labelTextSizePx, radius) {
        ticks.map { textPaint.measureText(it.label) }
    }

    val faceRadiusDp = radius * (0.94f * 0.88f)
    val hubFraction = if (radius >= 100.dp) 0.46f else 0.48f
    val hubRadiusDp = faceRadiusDp * hubFraction

    Box(
        modifier = modifier
            .size(width = boxWidth, height = boxHeight)
            .clipToBounds()
            .pointerInput(ticks.size, degreesPerStep, edge) {
                detectTapGestures { offset ->
                    val cy = size.height / 2f
                    if (offset.y < cy * 0.86f && currentSelected > 0) {
                        currentOnSelect(currentSelected - 1)
                    } else if (offset.y > cy * 1.14f && currentSelected < maxIdx) {
                        currentOnSelect(currentSelected + 1)
                    }
                }
            }
            .pointerInput(ticks.size, degreesPerStep, edge) {
                val cx = if (edge == DialEdge.LEFT) 0f else size.width.toFloat()
                val cy = size.height / 2f
                detectDragGestures(
                    onDragStart = { accumSteps = 0f },
                    onDragEnd = { accumSteps = 0f },
                    onDragCancel = { accumSteps = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val prev = change.previousPosition
                        val curr = change.position
                        val distFromCenter = hypot(curr.x - cx, curr.y - cy)

                        val stepDelta = if (distFromCenter > radiusPx * 0.36f) {
                            val a1 = atan2(prev.y - cy, prev.x - cx)
                            val a2 = atan2(curr.y - cy, curr.x - cx)
                            var dAngle = a2 - a1
                            while (dAngle > PI) dAngle -= (2 * PI).toFloat()
                            while (dAngle < -PI) dAngle += (2 * PI).toFloat()
                            val deg = (dAngle * 180.0 / PI).toFloat()
                            // Dragging thumb UP advances index (+1) on both LEFT and RIGHT edges
                            when (edge) {
                                DialEdge.LEFT -> -deg / degreesPerStep
                                DialEdge.RIGHT -> deg / degreesPerStep
                            }
                        } else {
                            -dragAmount.y / (radiusPx * 0.34f)
                        }

                        accumSteps += stepDelta
                        val wholeSteps = accumSteps.toInt()
                        if (wholeSteps != 0) {
                            accumSteps -= wholeSteps
                            val nextIdx = (currentSelected + wholeSteps).coerceIn(0, maxIdx)
                            if (nextIdx != currentSelected) {
                                currentOnSelect(nextIdx)
                            }
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.size(width = boxWidth, height = boxHeight)) {
            val r = size.height / 2f
            val center = Offset(
                x = if (edge == DialEdge.LEFT) 0f else size.width,
                y = size.height / 2f
            )

            // Soft cast shadow under machined drum
            val shadowXOffset = if (edge == DialEdge.LEFT) r * 0.04f else -r * 0.04f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(center.x + shadowXOffset, center.y + r * 0.04f),
                    radius = r * 1.01f
                ),
                radius = r * 1.01f,
                center = Offset(center.x + shadowXOffset, center.y + r * 0.04f)
            )

            // Outer knurled metal drum
            val outerRadius = r * 0.94f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(palette.dialRimLight, palette.dialRimDark, palette.dialRimLight),
                    start = Offset(center.x - outerRadius, center.y - outerRadius),
                    end = Offset(center.x + outerRadius, center.y + outerRadius)
                ),
                radius = outerRadius,
                center = center
            )

            // Rotating knurling notches around the drum perimeter
            val rotationDeg = when (edge) {
                DialEdge.LEFT -> -animatedStep * degreesPerStep
                DialEdge.RIGHT -> animatedStep * degreesPerStep
            }
            val notchCount = 72
            rotate(degrees = rotationDeg, pivot = center) {
                for (i in 0 until notchCount) {
                    val angleRad = (i * 360.0 / notchCount) * PI / 180.0
                    val cosA = cos(angleRad).toFloat()
                    val sinA = sin(angleRad).toFloat()
                    val p1 = Offset(center.x + cosA * outerRadius * 0.89f, center.y + sinA * outerRadius * 0.89f)
                    val p2 = Offset(center.x + cosA * outerRadius * 0.99f, center.y + sinA * outerRadius * 0.99f)
                    drawLine(
                        color = if (i % 2 == 0) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.25f),
                        start = p1,
                        end = p2,
                        strokeWidth = (r * 0.018f).coerceAtLeast(1.2f)
                    )
                }
            }

            // Main engraved dial top face
            val faceRadius = outerRadius * 0.88f
            val highlightOffsetX = if (edge == DialEdge.LEFT) faceRadius * 0.22f else -faceRadius * 0.22f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.dialFace.copy(alpha = 1f),
                        Color(0xFF101010)
                    ),
                    center = Offset(center.x + highlightOffsetX, center.y - faceRadius * 0.2f),
                    radius = faceRadius * 1.25f
                ),
                radius = faceRadius,
                center = center
            )

            // Subtle metallic chamfer ring (brass or satin chrome)
            drawCircle(
                color = if (brassTrim) palette.accentBrass.copy(alpha = 0.65f) else palette.dialRimLight.copy(alpha = 0.35f),
                radius = faceRadius,
                center = center,
                style = Stroke(width = 1.6f)
            )

            // Upright horizontal labels & crisp radial ticks
            val labelRadius = faceRadius * if (radius >= 100.dp) 0.68f else 0.685f
            val placements = HalfCircleDialGeometry.computeArcPlacements(
                edge = edge,
                tickCount = ticks.size,
                animatedStep = animatedStep,
                selectedIndex = safeIndex,
                degreesPerStep = degreesPerStep,
                majorLabelInterval = majorLabelInterval,
                centerX = center.x,
                centerY = center.y,
                canvasWidth = size.width,
                labelRadius = labelRadius,
                labelWidths = labelWidths,
                labelHeight = labelTextSizePx * 0.95f,
                slotMarginPx = 6.dp.toPx(),
                minClearancePx = 3.dp.toPx()
            )

            placements.forEach { p ->
                val tick = ticks[p.index]
                val baseColor = when {
                    p.isCurrent -> palette.accentOrange
                    tick.accentColor != null -> tick.accentColor
                    else -> Color(0xFFE9E4D8)
                }
                val tickAlpha = if (p.isCurrent) 1f else p.edgeFade * if (p.isMajor) 0.88f else 0.48f
                val innerFrac = if (p.isCurrent) 0.87f else if (p.isMajor) 0.89f else 0.92f
                drawLine(
                    color = baseColor.copy(alpha = tickAlpha),
                    start = Offset(center.x + p.cosA * faceRadius * innerFrac, center.y + p.sinA * faceRadius * innerFrac),
                    end = Offset(center.x + p.cosA * faceRadius * 0.985f, center.y + p.sinA * faceRadius * 0.985f),
                    strokeWidth = if (p.isCurrent) 3.4f else if (p.isMajor) 2.0f else 1.3f,
                    cap = StrokeCap.Round
                )

                if (p.showLabel) {
                    textPaint.color = baseColor.toArgb()
                    textPaint.alpha = if (p.isCurrent) 255 else (235 * p.edgeFade).toInt().coerceIn(45, 235)
                    drawContext.canvas.nativeCanvas.drawText(
                        tick.label,
                        p.labelX,
                        p.labelY + textPaint.textSize * 0.34f,
                        textPaint
                    )
                }
            }

            // Recessed machined center half-hub
            val hubRadius = faceRadius * hubFraction
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF343330), Color(0xFF161514)),
                    start = Offset(center.x - hubRadius, center.y - hubRadius),
                    end = Offset(center.x + hubRadius, center.y + hubRadius)
                ),
                radius = hubRadius,
                center = center
            )
            drawCircle(
                color = if (isAutoCoupled) palette.accentGreen.copy(alpha = 0.85f)
                else if (brassTrim) palette.accentBrass.copy(alpha = 0.58f)
                else palette.dialRimLight.copy(alpha = 0.35f),
                radius = hubRadius,
                center = center,
                style = Stroke(width = 1.6f)
            )

            // Recessed chassis slot shadow + machined bezel lip along the straight border
            drawStraightSlotBezel(edge = edge, outerRadius = outerRadius, palette = palette, brassTrim = brassTrim)

            // Fixed witness triangle at 3 o'clock (LEFT) or 9 o'clock (RIGHT)
            drawSideWitnessTriangle(
                edge = edge,
                center = center,
                outerRadius = outerRadius,
                r = r,
                color = palette.accentOrange
            )
        }

        // Crisp live center readout inside visible half-hub
        val centerDisplay = centerValueOverride ?: ticks.getOrNull(safeIndex)?.label.orEmpty()
        val displayTitle = when {
            isAutoCoupled -> "AUTO"
            radius < 90.dp && title.contains("ISO") -> "ISO"
            else -> title
        }
        val valueFontSize = when {
            radius >= 100.dp && centerDisplay.length >= 6 -> 11.sp
            radius >= 100.dp -> 14.sp
            centerDisplay.length >= 5 -> 8.5.sp
            centerDisplay.length == 4 -> 10.sp
            else -> 11.5.sp
        }
        val titleFontSize = if (radius >= 100.dp) 7.5.sp else 6.5.sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(if (edge == DialEdge.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                .width(hubRadiusDp)
                .padding(
                    start = if (edge == DialEdge.LEFT) 2.dp else 0.dp,
                    end = if (edge == DialEdge.RIGHT) 2.dp else 0.dp
                )
        ) {
            Text(
                text = centerDisplay,
                color = if (isAutoCoupled) palette.accentGreen else Color(0xFFF6F1E6),
                fontSize = valueFontSize,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = displayTitle,
                color = if (isAutoCoupled) palette.accentGreen.copy(alpha = 0.85f) else palette.secondaryText,
                fontSize = titleFontSize,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (radius >= 100.dp) 0.5.sp else 0.3.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Large side-mounted half-circle concentric calculator dial (Gossen Luna-Pro / Sekonic L-398 inspired).
 * Displays matched Shutter (outer matte-black ring) & Aperture (inner warm-cream ring) combinations
 * with upright horizontal anti-overlap labels, radial pairing ticks, and vertical drag / tap stepping.
 */
@Composable
fun HalfCircleCoupledDial(
    edge: DialEdge,
    pairs: List<ExposurePair>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    palette: VintagePalette,
    modifier: Modifier = Modifier,
    radius: Dp = 114.dp
) {
    val safeIndex = if (pairs.isEmpty()) 0 else selectedIndex.coerceIn(0, pairs.lastIndex)
    val currentSelected by rememberUpdatedState(safeIndex)
    val currentOnSelect by rememberUpdatedState(onSelectIndex)
    val maxIdx by rememberUpdatedState((pairs.lastIndex).coerceAtLeast(0))

    val stepDeg = if (pairs.size <= 16) 25f else 22f

    val animatedStep by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "half_coupled_rotation"
    )

    var accumSteps by remember { mutableFloatStateOf(0f) }
    val witnessPad = 12.dp
    val boxWidth = radius + witnessPad
    val boxHeight = radius * 2

    val density = LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    val labelSizePx = with(density) { (if (radius >= 108.dp) 10.5.sp else 9.5.sp).toPx() }

    val shutterPaint = remember(labelSizePx) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = labelSizePx
            textScaleX = 0.88f
        }
    }
    val aperturePaint = remember(labelSizePx) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = labelSizePx
            textScaleX = 0.90f
        }
    }

    val shutterLabels = remember(pairs) {
        pairs.map { StopScales.formatShutterCompact(it.shutter.label) }
    }
    val apertureLabels = remember(pairs) {
        pairs.map { StopScales.formatApertureCompact(it.aperture.label) }
    }
    val shutterWidths = remember(shutterLabels, labelSizePx) {
        shutterLabels.map { shutterPaint.measureText(it) }
    }
    val apertureWidths = remember(apertureLabels, labelSizePx) {
        apertureLabels.map { aperturePaint.measureText(it) }
    }

    val hubRadiusDp = radius * 0.37f

    Box(
        modifier = modifier
            .size(width = boxWidth, height = boxHeight)
            .clipToBounds()
            .pointerInput(pairs.size, edge) {
                detectTapGestures { offset ->
                    val cy = size.height / 2f
                    if (offset.y < cy * 0.86f && currentSelected > 0) {
                        currentOnSelect(currentSelected - 1)
                    } else if (offset.y > cy * 1.14f && currentSelected < maxIdx) {
                        currentOnSelect(currentSelected + 1)
                    }
                }
            }
            .pointerInput(pairs.size, stepDeg, edge) {
                val cx = if (edge == DialEdge.LEFT) 0f else size.width.toFloat()
                val cy = size.height / 2f
                detectDragGestures(
                    onDragStart = { accumSteps = 0f },
                    onDragEnd = { accumSteps = 0f },
                    onDragCancel = { accumSteps = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val prev = change.previousPosition
                        val curr = change.position
                        val distFromCenter = hypot(curr.x - cx, curr.y - cy)

                        val stepDelta = if (distFromCenter > radiusPx * 0.32f) {
                            val a1 = atan2(prev.y - cy, prev.x - cx)
                            val a2 = atan2(curr.y - cy, curr.x - cx)
                            var dAngle = a2 - a1
                            while (dAngle > PI) dAngle -= (2 * PI).toFloat()
                            while (dAngle < -PI) dAngle += (2 * PI).toFloat()
                            val deg = (dAngle * 180.0 / PI).toFloat()
                            when (edge) {
                                DialEdge.LEFT -> -deg / stepDeg
                                DialEdge.RIGHT -> deg / stepDeg
                            }
                        } else {
                            -dragAmount.y / (radiusPx * 0.34f)
                        }

                        accumSteps += stepDelta
                        val whole = accumSteps.toInt()
                        if (whole != 0) {
                            accumSteps -= whole
                            val next = (currentSelected + whole).coerceIn(0, maxIdx)
                            if (next != currentSelected) currentOnSelect(next)
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.size(width = boxWidth, height = boxHeight)) {
            val r = size.height / 2f
            val center = Offset(
                x = if (edge == DialEdge.LEFT) 0f else size.width,
                y = size.height / 2f
            )

            // Outer shadow & satin chrome housing bezel
            val shadowX = if (edge == DialEdge.LEFT) 4f else -4f
            drawCircle(
                color = Color.Black.copy(alpha = 0.6f),
                radius = r * 0.98f,
                center = Offset(center.x + shadowX, center.y + 4f)
            )
            val bezelOuterR = r * 0.95f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFDEDAD0), Color(0xFF6D6960), Color(0xFFC8C3B8)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                radius = bezelOuterR,
                center = center
            )

            // Rotating knurled outer shutter ring (matte black anodized)
            val outerRingR = r * 0.90f
            drawCircle(color = Color(0xFF1F1E1C), radius = outerRingR, center = center)

            val rotDeg = when (edge) {
                DialEdge.LEFT -> -animatedStep * stepDeg
                DialEdge.RIGHT -> animatedStep * stepDeg
            }
            rotate(degrees = rotDeg, pivot = center) {
                for (i in 0 until 72) {
                    val a = (i * 5.0) * PI / 180.0
                    val ca = cos(a).toFloat()
                    val sa = sin(a).toFloat()
                    drawLine(
                        color = if (i % 2 == 0) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.55f),
                        start = Offset(center.x + ca * outerRingR * 0.94f, center.y + sa * outerRingR * 0.94f),
                        end = Offset(center.x + ca * outerRingR * 1.00f, center.y + sa * outerRingR * 1.00f),
                        strokeWidth = 2f
                    )
                }
            }

            // Inner warm cream vintage aperture ring
            val creamRingR = r * 0.65f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF6EEDF), Color(0xFFE3D7BE)),
                    center = center,
                    radius = creamRingR
                ),
                radius = creamRingR,
                center = center
            )
            drawCircle(
                color = Color(0xFF3C3831),
                radius = creamRingR,
                center = center,
                style = Stroke(width = 2.4f)
            )

            // Upright horizontal Shutter (outer dark ring) & Aperture (inner cream ring) placements
            val shutterTextR = r * 0.775f
            val apertureTextR = r * 0.515f
            val slotMargin = 6.dp.toPx()

            val shutterPlacements = HalfCircleDialGeometry.computeArcPlacements(
                edge = edge,
                tickCount = pairs.size,
                animatedStep = animatedStep,
                selectedIndex = safeIndex,
                degreesPerStep = stepDeg,
                majorLabelInterval = 1,
                centerX = center.x,
                centerY = center.y,
                canvasWidth = size.width,
                labelRadius = shutterTextR,
                labelWidths = shutterWidths,
                labelHeight = labelSizePx * 0.95f,
                maxVisibleHalfArcDeg = 82f,
                slotMarginPx = slotMargin,
                minClearancePx = 3.dp.toPx()
            )
            val aperturePlacements = HalfCircleDialGeometry.computeArcPlacements(
                edge = edge,
                tickCount = pairs.size,
                animatedStep = animatedStep,
                selectedIndex = safeIndex,
                degreesPerStep = stepDeg,
                majorLabelInterval = 1,
                centerX = center.x,
                centerY = center.y,
                canvasWidth = size.width,
                labelRadius = apertureTextR,
                labelWidths = apertureWidths,
                labelHeight = labelSizePx * 0.95f,
                maxVisibleHalfArcDeg = 82f,
                slotMarginPx = slotMargin,
                minClearancePx = 3.dp.toPx()
            )

            shutterPlacements.forEachIndexed { vIdx, sp ->
                val pair = pairs[sp.index]
                val isSelected = sp.isCurrent
                val ap = aperturePlacements.getOrNull(vIdx)

                // Radial pairing line connecting matching Shutter <-> Aperture across the ring seam
                drawLine(
                    color = if (isSelected) palette.accentOrange else Color(0xFF6B655B).copy(alpha = 0.55f * sp.edgeFade),
                    start = Offset(center.x + sp.cosA * (creamRingR - 6f), center.y + sp.sinA * (creamRingR - 6f)),
                    end = Offset(center.x + sp.cosA * (creamRingR + 8f), center.y + sp.sinA * (creamRingR + 8f)),
                    strokeWidth = if (isSelected) 4f else 1.8f
                )

                if (sp.showLabel) {
                    val isSlow = pair.shutter.seconds >= 1.0
                    shutterPaint.color = when {
                        isSelected -> palette.accentOrange.toArgb()
                        isSlow -> Color(0xFF53C884).toArgb()
                        else -> Color(0xFFF3ECE0).toArgb()
                    }
                    shutterPaint.alpha = if (isSelected) 255 else (235 * sp.edgeFade).toInt().coerceIn(50, 235)
                    drawContext.canvas.nativeCanvas.drawText(
                        shutterLabels[sp.index],
                        sp.labelX,
                        sp.labelY + shutterPaint.textSize * 0.34f,
                        shutterPaint
                    )
                }

                if (ap != null && ap.showLabel) {
                    aperturePaint.color = if (isSelected) palette.accentOrange.toArgb() else Color(0xFF1F1D1A).toArgb()
                    aperturePaint.alpha = if (isSelected) 255 else (235 * ap.edgeFade).toInt().coerceIn(50, 235)
                    drawContext.canvas.nativeCanvas.drawText(
                        apertureLabels[ap.index],
                        ap.labelX,
                        ap.labelY + aperturePaint.textSize * 0.34f,
                        aperturePaint
                    )
                }
            }

            // Center dark instrument half-hub
            val hubR = r * 0.37f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2B2926), Color(0xFF141311)),
                    center = center,
                    radius = hubR
                ),
                radius = hubR,
                center = center
            )
            drawCircle(
                color = palette.accentBrass.copy(alpha = 0.7f),
                radius = hubR,
                center = center,
                style = Stroke(width = 2.0f)
            )

            // Recessed bezel slot shadow along the straight border
            drawStraightSlotBezel(edge = edge, outerRadius = bezelOuterR, palette = palette, brassTrim = true)

            // Highlight witness triangle at 9 o'clock (RIGHT) or 3 o'clock (LEFT)
            drawSideWitnessTriangle(
                edge = edge,
                center = center,
                outerRadius = bezelOuterR,
                r = r,
                color = palette.accentOrange
            )
        }

        // Hub readout inside the visible half-hub
        val activePair = pairs.getOrNull(safeIndex)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(if (edge == DialEdge.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                .width(hubRadiusDp)
                .padding(
                    start = if (edge == DialEdge.LEFT) 4.dp else 0.dp,
                    end = if (edge == DialEdge.RIGHT) 4.dp else 0.dp
                )
        ) {
            if (activePair != null) {
                Text(
                    text = activePair.aperture.label,
                    color = Color(0xFFF7F2E7),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = activePair.shutter.label,
                    color = palette.accentOrange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = "COUPLED",
                    color = palette.secondaryText,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Text(
                    text = "OUT OF",
                    color = palette.accentRedLed,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                Text(
                    text = "RANGE",
                    color = palette.accentRedLed,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}

private fun DrawScope.drawStraightSlotBezel(
    edge: DialEdge,
    outerRadius: Float,
    palette: VintagePalette,
    brassTrim: Boolean
) {
    val slotShadowW = 10.dp.toPx()
    val lipColor = if (brassTrim) palette.accentBrass.copy(alpha = 0.55f) else palette.dialRimLight.copy(alpha = 0.45f)
    val topY = (size.height / 2f - outerRadius).coerceAtLeast(0f)
    val spanH = (outerRadius * 2f).coerceAtMost(size.height)

    when (edge) {
        DialEdge.LEFT -> {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    startX = 0f,
                    endX = slotShadowW
                ),
                topLeft = Offset(0f, topY),
                size = Size(slotShadowW, spanH)
            )
            drawLine(
                color = lipColor,
                start = Offset(1.dp.toPx(), topY),
                end = Offset(1.dp.toPx(), topY + spanH),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        DialEdge.RIGHT -> {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                    startX = size.width - slotShadowW,
                    endX = size.width
                ),
                topLeft = Offset(size.width - slotShadowW, topY),
                size = Size(slotShadowW, spanH)
            )
            drawLine(
                color = lipColor,
                start = Offset(size.width - 1.dp.toPx(), topY),
                end = Offset(size.width - 1.dp.toPx(), topY + spanH),
                strokeWidth = 1.5.dp.toPx()
            )
        }
    }
}

private fun DrawScope.drawSideWitnessTriangle(
    edge: DialEdge,
    center: Offset,
    outerRadius: Float,
    r: Float,
    color: Color
) {
    val halfBase = (r * 0.065f).coerceIn(5.dp.toPx(), 9.dp.toPx())
    val depth = (r * 0.11f).coerceIn(8.dp.toPx(), 13.dp.toPx())
    val path = when (edge) {
        DialEdge.LEFT -> {
            val tipX = center.x + outerRadius - r * 0.015f
            val baseX = tipX + depth
            Path().apply {
                moveTo(tipX, center.y)
                lineTo(baseX, center.y - halfBase)
                lineTo(baseX, center.y + halfBase)
                close()
            }
        }
        DialEdge.RIGHT -> {
            val tipX = center.x - outerRadius + r * 0.015f
            val baseX = tipX - depth
            Path().apply {
                moveTo(tipX, center.y)
                lineTo(baseX, center.y - halfBase)
                lineTo(baseX, center.y + halfBase)
                close()
            }
        }
    }
    drawPath(path = path, color = color)
}
