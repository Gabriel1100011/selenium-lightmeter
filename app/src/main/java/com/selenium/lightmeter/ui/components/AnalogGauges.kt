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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.ui.VintagePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a subtle 1970s camera vulcanite leatherette pebbled texture behind any composable.
 */
fun Modifier.leatheretteTexture(palette: VintagePalette): Modifier = this.drawBehind {
    drawRect(color = palette.leatherette)
    val step = 10.dp.toPx()
    val dotR = 1.1.dp.toPx()
    var y = 0f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) 0f else step * 0.5f
        while (x < size.width) {
            drawCircle(
                color = palette.leatheretteGrain.copy(alpha = 0.55f),
                radius = dotR,
                center = Offset(x, y)
            )
            x += step
        }
        y += step * 0.85f
        row++
    }
}

/**
 * Recessed 1970s SLR analog galvanometer match-needle gauge (Pentax K1000 / Nikon FM style).
 * Deviation range: -3.0 EV (underexposed, left) .. 0 (balanced center) .. +3.0 EV (overexposed, right).
 */
@Composable
fun GalvanometerMatchNeedle(
    deviationEv: Double,
    palette: VintagePalette,
    modifier: Modifier = Modifier
) {
    val clamped = deviationEv.coerceIn(-3.2, 3.2).toFloat()
    val animatedDev by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(
            dampingRatio = 0.58f, // Subtle classic analog galvanometer settle
            stiffness = Spring.StiffnessLow
        ),
        label = "galvanometer_needle"
    )
    val isBalanced = abs(deviationEv) <= 0.25

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF141311))
            .border(1.5.dp, palette.dialRimDark, RoundedCornerShape(8.dp))
            .padding(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            val w = size.width
            val h = size.height

            // Warm vintage champagne/parchment meter window background
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE7DFCB), Color(0xFFD6CCB4), Color(0xFFC5B99E))
                )
            )

            // Pivot located below the window bottom for realistic sweeping arc
            val pivot = Offset(w / 2f, h * 2.15f)
            val arcRadius = h * 1.72f
            val maxAngleDeg = 32f

            // Center green balanced bracket zone
            val centerBracketW = w * 0.055f
            drawRoundRect(
                color = if (isBalanced) Color(0xFF288B4E).copy(alpha = 0.26f) else Color(0xFF288B4E).copy(alpha = 0.12f),
                topLeft = Offset(w / 2f - centerBracketW / 2f, h * 0.14f),
                size = Size(centerBracketW, h * 0.56f),
                cornerRadius = CornerRadius(4f, 4f)
            )

            val labelPaint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = (h * 0.22f).coerceIn(20f, 28f)
            }

            // Scale ticks from -3 to +3 in 0.5 EV steps
            for (stepHalf in -6..6) {
                val ev = stepHalf * 0.5f
                val frac = ev / 3.0f
                val angleDeg = -90f + frac * maxAngleDeg
                val rad = angleDeg * PI / 180.0
                val ca = cos(rad).toFloat()
                val sa = sin(rad).toFloat()

                val isMajor = stepHalf % 2 == 0
                val rOuter = arcRadius + h * 0.12f
                val rInner = if (isMajor) arcRadius - h * 0.14f else arcRadius - h * 0.04f

                drawLine(
                    color = when {
                        stepHalf == 0 -> Color(0xFF1D7A42)
                        abs(stepHalf) == 6 -> Color(0xFFB72E1E)
                        else -> Color(0xFF26231F)
                    },
                    start = Offset(pivot.x + ca * rInner, pivot.y + sa * rInner),
                    end = Offset(pivot.x + ca * rOuter, pivot.y + sa * rOuter),
                    strokeWidth = if (stepHalf == 0) 4.2f else if (isMajor) 2.6f else 1.5f,
                    cap = StrokeCap.Round
                )

                if (isMajor) {
                    val label = when (stepHalf / 2) {
                        -3 -> "-3"
                        -2 -> "-2"
                        -1 -> "-1"
                        0 -> "0"
                        1 -> "+1"
                        2 -> "+2"
                        3 -> "+3"
                        else -> ""
                    }
                    labelPaint.color = when {
                        stepHalf == 0 -> Color(0xFF166936).toArgb()
                        abs(stepHalf) == 6 -> Color(0xFFB72E1E).toArgb()
                        else -> Color(0xFF28241E).toArgb()
                    }
                    val lr = arcRadius + h * 0.30f
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        pivot.x + ca * lr,
                        pivot.y + sa * lr + labelPaint.textSize * 0.25f,
                        labelPaint
                    )
                }
            }

            // Sweeping crimson/black analog needle
            val needleAngleDeg = -90f + (animatedDev / 3.0f) * maxAngleDeg
            val needleRad = needleAngleDeg * PI / 180.0
            val nCos = cos(needleRad).toFloat()
            val nSin = sin(needleRad).toFloat()
            val tip = Offset(pivot.x + nCos * (arcRadius + h * 0.16f), pivot.y + nSin * (arcRadius + h * 0.16f))
            val tail = Offset(pivot.x + nCos * (arcRadius - h * 0.65f), pivot.y + nSin * (arcRadius - h * 0.65f))

            // Needle drop shadow
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(tail.x + 2.5f, tail.y + 2.5f),
                end = Offset(tip.x + 2.5f, tip.y + 2.5f),
                strokeWidth = 3.6f,
                cap = StrokeCap.Round
            )
            // Needle body
            drawLine(
                color = if (isBalanced) Color(0xFF1E8748) else Color(0xFFD6321F),
                start = tail,
                end = tip,
                strokeWidth = 3.4f,
                cap = StrokeCap.Round
            )

            // Subtle top glass inner shadow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.28f
                )
            )
        }
    }
}

object EvNeedleMath {
    const val MIN_EV = 0.0
    const val MAX_EV = 18.0
    const val MID_EV = 9.0
    const val MAX_ANGLE_DEG = 24f

    fun evToAngleDeg(ev: Double): Float {
        val clamped = ev.coerceIn(MIN_EV - 0.4, MAX_EV + 0.4)
        val frac = ((clamped - MID_EV) / (MAX_EV - MID_EV)).toFloat()
        return -90f + frac * MAX_ANGLE_DEG
    }
}

/**
 * Recessed 1970s analog EV galvanometer needle window (0 .. +18 EV scale).
 * Displays the live or held Target EV at the active ISO and Exposure Compensation.
 */
@Composable
fun GalvanometerEvNeedle(
    targetEv: Double,
    palette: VintagePalette,
    modifier: Modifier = Modifier
) {
    val clamped = targetEv.coerceIn(EvNeedleMath.MIN_EV - 0.4, EvNeedleMath.MAX_EV + 0.4).toFloat()
    val animatedEv by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessLow
        ),
        label = "ev_galvanometer_needle"
    )
    val isOutOfScale = targetEv < EvNeedleMath.MIN_EV || targetEv > EvNeedleMath.MAX_EV

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF141311))
            .border(1.5.dp, palette.dialRimDark, RoundedCornerShape(8.dp))
            .padding(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            val w = size.width
            val h = size.height

            // Warm vintage champagne/parchment meter window background
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE7DFCB), Color(0xFFD6CCB4), Color(0xFFC5B99E))
                )
            )

            // Wide sweeping pivot well below window bottom
            val pivot = Offset(w / 2f, h * 4.60f)
            val arcRadius = h * 4.15f

            val labelPaint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = (h * 0.20f).coerceIn(18f, 26f)
            }

            // Scale ticks from 0 to 18 EV in 1 EV steps (labels every 2 EV)
            for (evInt in 0..18) {
                val angleDeg = EvNeedleMath.evToAngleDeg(evInt.toDouble())
                val rad = angleDeg * PI / 180.0
                val ca = cos(rad).toFloat()
                val sa = sin(rad).toFloat()

                val isMajor = evInt % 2 == 0
                val isEdge = evInt == 0 || evInt == 18
                val rOuter = arcRadius + h * 0.06f
                val rInner = if (isMajor) arcRadius - h * 0.14f else arcRadius - h * 0.05f

                drawLine(
                    color = when {
                        isEdge -> Color(0xFFB72E1E)
                        evInt == 10 || evInt == 12 -> Color(0xFF1D7A42)
                        else -> Color(0xFF26231F)
                    },
                    start = Offset(pivot.x + ca * rInner, pivot.y + sa * rInner),
                    end = Offset(pivot.x + ca * rOuter, pivot.y + sa * rOuter),
                    strokeWidth = if (isMajor) 2.6f else 1.5f,
                    cap = StrokeCap.Round
                )

                if (isMajor) {
                    labelPaint.color = if (isEdge) Color(0xFFB72E1E).toArgb() else Color(0xFF28241E).toArgb()
                    val lr = arcRadius + h * 0.23f
                    drawContext.canvas.nativeCanvas.drawText(
                        evInt.toString(),
                        pivot.x + ca * lr,
                        pivot.y + sa * lr + labelPaint.textSize * 0.28f,
                        labelPaint
                    )
                }
            }

            // Corner "EV" stamp (top-left) and live EV readout (top-right)
            val cornerPaint = Paint().apply {
                isAntiAlias = true
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = (h * 0.19f).coerceIn(17f, 24f)
            }
            cornerPaint.textAlign = Paint.Align.LEFT
            cornerPaint.color = Color(0xFF3E3A33).toArgb()
            drawContext.canvas.nativeCanvas.drawText("EV", 14.dp.toPx(), h * 0.30f, cornerPaint)

            cornerPaint.textAlign = Paint.Align.RIGHT
            cornerPaint.color = if (isOutOfScale) Color(0xFFB72E1E).toArgb() else Color(0xFF28241E).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                "%.1f".format(targetEv),
                w - 14.dp.toPx(),
                h * 0.30f,
                cornerPaint
            )

            // Sweeping crimson analog needle pointing to measured Target EV
            val needleAngleDeg = EvNeedleMath.evToAngleDeg(animatedEv.toDouble())
            val needleRad = needleAngleDeg * PI / 180.0
            val nCos = cos(needleRad).toFloat()
            val nSin = sin(needleRad).toFloat()
            val tip = Offset(pivot.x + nCos * (arcRadius + h * 0.12f), pivot.y + nSin * (arcRadius + h * 0.12f))
            val tail = Offset(pivot.x + nCos * (arcRadius - h * 0.55f), pivot.y + nSin * (arcRadius - h * 0.55f))

            // Needle drop shadow
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(tail.x + 2.5f, tail.y + 2.5f),
                end = Offset(tip.x + 2.5f, tip.y + 2.5f),
                strokeWidth = 3.6f,
                cap = StrokeCap.Round
            )
            // Needle body
            drawLine(
                color = Color(0xFFD6321F),
                start = tail,
                end = tip,
                strokeWidth = 3.4f,
                cap = StrokeCap.Round
            )

            // Subtle top glass inner shadow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.28f
                )
            )
        }
    }
}

/**
 * 1973 Minolta SR-T 102 Black follow-needle ("lollipop") galvanometer window.
 * Draws the live/held Meter Needle (targetEv, crimson-orange) and the coupled
 * Lollipop Follower Needle (dialedEv, dark gunmetal ring). Aligning the lollipop
 * ring over the meter needle tip indicates balanced exposure (|ΔEV| <= 0.25).
 */
@Composable
fun LollipopMatchNeedleGauge(
    targetEv: Double,
    dialedEv: Double,
    palette: VintagePalette,
    modifier: Modifier = Modifier
) {
    val clampedTarget = targetEv.coerceIn(EvNeedleMath.MIN_EV - 0.4, EvNeedleMath.MAX_EV + 0.4).toFloat()
    val clampedDialed = dialedEv.coerceIn(EvNeedleMath.MIN_EV - 0.4, EvNeedleMath.MAX_EV + 0.4).toFloat()

    val animatedTargetEv by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessLow
        ),
        label = "srt_meter_needle"
    )
    val animatedDialedEv by animateFloatAsState(
        targetValue = clampedDialed,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "srt_lollipop_needle"
    )

    val deviationEv = targetEv - dialedEv
    val isBalanced = abs(deviationEv) <= 0.25
    val isOutOfScale = targetEv < EvNeedleMath.MIN_EV || targetEv > EvNeedleMath.MAX_EV

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF141311))
            .border(1.4.dp, palette.dialRimLight.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .padding(3.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            val w = size.width
            val h = size.height

            // Warm vintage parchment meter window
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE7DFCB), Color(0xFFD6CCB4), Color(0xFFC5B99E))
                )
            )

            val pivot = Offset(w / 2f, h * 2.15f)
            val arcRadius = h * 1.70f

            val labelPaint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = (h * 0.21f).coerceIn(18f, 26f)
            }

            // 0 .. 18 EV scale ticks
            for (evInt in 0..18) {
                val angleDeg = EvNeedleMath.evToAngleDeg(evInt.toDouble())
                val rad = angleDeg * PI / 180.0
                val ca = cos(rad).toFloat()
                val sa = sin(rad).toFloat()

                val isMajor = evInt % 2 == 0
                val isEdge = evInt <= 2 || evInt >= 16
                val rOuter = arcRadius + h * 0.11f
                val rInner = if (isMajor) arcRadius - h * 0.12f else arcRadius - h * 0.03f

                drawLine(
                    color = when {
                        isEdge -> Color(0xFFB72E1E)
                        else -> Color(0xFF26231F)
                    },
                    start = Offset(pivot.x + ca * rInner, pivot.y + sa * rInner),
                    end = Offset(pivot.x + ca * rOuter, pivot.y + sa * rOuter),
                    strokeWidth = if (isMajor) 2.4f else 1.4f,
                    cap = StrokeCap.Round
                )

                if (isMajor) {
                    labelPaint.color = if (isEdge) Color(0xFFB72E1E).toArgb() else Color(0xFF28241E).toArgb()
                    val lr = arcRadius + h * 0.22f
                    drawContext.canvas.nativeCanvas.drawText(
                        evInt.toString(),
                        pivot.x + ca * lr,
                        pivot.y + sa * lr + labelPaint.textSize * 0.28f,
                        labelPaint
                    )
                }
            }

            // Corner "CLC EV" stamp (top-left) and match status (top-right)
            val cornerPaint = Paint().apply {
                isAntiAlias = true
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = (h * 0.18f).coerceIn(16f, 22f)
            }
            cornerPaint.textAlign = Paint.Align.LEFT
            cornerPaint.color = Color(0xFF3E3A33).toArgb()
            drawContext.canvas.nativeCanvas.drawText("EV", 12.dp.toPx(), h * 0.28f, cornerPaint)

            cornerPaint.textAlign = Paint.Align.RIGHT
            cornerPaint.color = when {
                isOutOfScale -> Color(0xFFB72E1E).toArgb()
                isBalanced -> Color(0xFF1D7A42).toArgb()
                else -> Color(0xFF3E3A33).toArgb()
            }
            val rightLabel = when {
                isBalanced -> "OK • ${"%.1f".format(targetEv)}"
                deviationEv > 0 -> "+${"%.1f".format(deviationEv)} EV"
                else -> "${"%.1f".format(deviationEv)} EV"
            }
            drawContext.canvas.nativeCanvas.drawText(
                rightLabel,
                w - 12.dp.toPx(),
                h * 0.28f,
                cornerPaint
            )

            // 1. Live Meter Needle (Target EV) — thin crimson-orange pointer
            val meterRad = EvNeedleMath.evToAngleDeg(animatedTargetEv.toDouble()) * PI / 180.0
            val mCos = cos(meterRad).toFloat()
            val mSin = sin(meterRad).toFloat()
            val mTip = Offset(pivot.x + mCos * (arcRadius + h * 0.10f), pivot.y + mSin * (arcRadius + h * 0.10f))
            val mTail = Offset(pivot.x + mCos * (arcRadius - h * 0.55f), pivot.y + mSin * (arcRadius - h * 0.55f))

            drawLine(
                color = Color.Black.copy(alpha = 0.18f),
                start = Offset(mTail.x + 2f, mTail.y + 2f),
                end = Offset(mTip.x + 2f, mTip.y + 2f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFD94226),
                start = mTail,
                end = mTip,
                strokeWidth = 3.0f,
                cap = StrokeCap.Round
            )

            // 2. Lollipop Follower Needle (Dialed EV) — shaft + open ring at tip
            val lolliRad = EvNeedleMath.evToAngleDeg(animatedDialedEv.toDouble()) * PI / 180.0
            val lCos = cos(lolliRad).toFloat()
            val lSin = sin(lolliRad).toFloat()
            val ringRadius = (h * 0.105f).coerceIn(5.5f, 8.5f)
            val ringCenter = Offset(
                pivot.x + lCos * (arcRadius + h * 0.04f),
                pivot.y + lSin * (arcRadius + h * 0.04f)
            )
            val lShaftEnd = Offset(
                ringCenter.x - lCos * ringRadius,
                ringCenter.y - lSin * ringRadius
            )
            val lTail = Offset(
                pivot.x + lCos * (arcRadius - h * 0.55f),
                pivot.y + lSin * (arcRadius - h * 0.55f)
            )
            val lolliColor = if (isBalanced) Color(0xFF1D7A42) else Color(0xFF1F1E1C)

            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(lTail.x + 2.5f, lTail.y + 2.5f),
                end = Offset(lShaftEnd.x + 2.5f, lShaftEnd.y + 2.5f),
                strokeWidth = 3.0f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = lolliColor,
                start = lTail,
                end = lShaftEnd,
                strokeWidth = 2.8f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.20f),
                radius = ringRadius,
                center = Offset(ringCenter.x + 2f, ringCenter.y + 2f),
                style = Stroke(width = 2.8f)
            )
            drawCircle(
                color = lolliColor,
                radius = ringRadius,
                center = ringCenter,
                style = Stroke(width = 2.6f)
            )

            // Subtle top glass inner shadow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.28f
                )
            )
        }
    }
}

/**
 * 1970s Canon AE-1 / Olympus OM-2 smoked-glass warm red/amber LED readout strip.
 */
@Composable
fun VintageLedScaleReadout(
    primaryLabel: String,
    primaryValue: String,
    secondaryLabel: String,
    secondaryValue: String,
    deviationEv: Double,
    isOver: Boolean,
    isUnder: Boolean,
    palette: VintagePalette,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0908))
            .border(1.5.dp, palette.accentBrass.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = primaryLabel,
                        color = palette.accentBrass.copy(alpha = 0.7f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = primaryValue,
                        color = if (isOver || isUnder) palette.accentRedLed else palette.accentAmberLed,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = secondaryLabel,
                        color = palette.secondaryText,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = secondaryValue,
                        color = Color(0xFFF2E6D0),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // 11-dot vintage LED exposure bar (-2.5 .. 0 .. +2.5 EV) + OVER/UNDER diodes
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "UNDER",
                    color = if (isUnder) palette.accentRedLed else Color(0xFF422220),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(16.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    val count = 11
                    val spacing = size.width / (count - 1)
                    val cy = size.height / 2f
                    val activePos = ((deviationEv.coerceIn(-2.5, 2.5) + 2.5) / 5.0 * (count - 1)).toFloat()

                    for (i in 0 until count) {
                        val x = i * spacing
                        val dist = abs(i - activePos)
                        val isCenter = i == 5
                        val isLit = dist < 0.65f || (isUnder && i == 0) || (isOver && i == count - 1)
                        val ledColor = when {
                            isCenter -> Color(0xFF39D97A)
                            i == 0 || i == count - 1 -> palette.accentRedLed
                            else -> palette.accentAmberLed
                        }
                        if (isLit) {
                            // Warm 70s diode bloom halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(ledColor.copy(alpha = 0.7f), Color.Transparent),
                                    center = Offset(x, cy),
                                    radius = 16f
                                ),
                                radius = 16f,
                                center = Offset(x, cy)
                            )
                        }
                        drawCircle(
                            color = if (isLit) ledColor else ledColor.copy(alpha = 0.16f),
                            radius = if (isCenter) 5.5f else 4.2f,
                            center = Offset(x, cy)
                        )
                    }
                }

                Text(
                    text = "OVER",
                    color = if (isOver) palette.accentRedLed else Color(0xFF422220),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

/**
 * Concave machined-metal 1970s camera shutter-release Hold/Lock button with cable-release socket
 * and glowing amber/red HOLD jewel lamp.
 */
@Composable
fun ShutterHoldButton(
    isHeld: Boolean,
    onClick: () -> Unit,
    palette: VintagePalette,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    brassFinish: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val r = this.size.minDimension / 2f
                val c = Offset(r, r)

                // Threaded base collar
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = if (brassFinish) {
                            listOf(Color(0xFFDCC07A), Color(0xFF5D4B24), Color(0xFFC5A35A))
                        } else {
                            listOf(Color(0xFFEAE7DF), Color(0xFF6B6861), Color(0xFFD5D1C8))
                        },
                        start = Offset(0f, 0f),
                        end = Offset(this.size.width, this.size.height)
                    ),
                    radius = r * 0.96f,
                    center = c
                )

                // Recessed dark collar gap
                drawCircle(
                    color = Color(0xFF141312),
                    radius = r * 0.78f,
                    center = c
                )

                // Concave shutter release cap
                val capR = if (isHeld) r * 0.67f else r * 0.71f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isHeld) {
                            listOf(palette.accentOrange, Color(0xFF8C2D14))
                        } else if (brassFinish) {
                            listOf(Color(0xFF3A352C), Color(0xFF1D1A15))
                        } else {
                            listOf(Color(0xFFF2EFE8), Color(0xFFA9A59D))
                        },
                        center = Offset(c.x - capR * 0.2f, c.y - capR * 0.2f),
                        radius = capR * 1.4f
                    ),
                    radius = capR,
                    center = c
                )

                // Center cable-release threaded bore
                drawCircle(
                    color = Color(0xFF141312),
                    radius = r * 0.16f,
                    center = c
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.25f),
                    radius = r * 0.17f,
                    center = c,
                    style = Stroke(width = 1.2f)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isHeld) palette.accentRedLed else Color(0xFF3E3B36))
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isHeld) "HOLD" else "METER",
                color = if (isHeld) palette.accentOrange else palette.secondaryText,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }
    }
}

/**
 * Vintage two-position machined rocker toggle switch.
 */
@Composable
fun VintageRockerSwitch(
    leftLabel: String,
    rightLabel: String,
    isRightSelected: Boolean,
    onToggle: (Boolean) -> Unit,
    palette: VintagePalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF121110))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(6.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SwitchHalf(
            label = leftLabel,
            selected = !isRightSelected,
            palette = palette,
            onClick = { if (isRightSelected) onToggle(false) }
        )
        SwitchHalf(
            label = rightLabel,
            selected = isRightSelected,
            palette = palette,
            onClick = { if (!isRightSelected) onToggle(true) }
        )
    }
}

@Composable
private fun SwitchHalf(
    label: String,
    selected: Boolean,
    palette: VintagePalette,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) palette.accentOrange else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF141210) else palette.secondaryText,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.8.sp
        )
    }
}
