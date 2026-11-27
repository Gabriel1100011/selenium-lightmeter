package com.selenium.lightmeter.ui.timer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.domain.ReciprocityEngine
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.leatheretteTexture
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ReciprocityTimerScreen(
    state: MeterUiState,
    palette: VintagePalette,
    onLoadCurrentShutter: () -> Unit,
    onSetMeteredSeconds: (Double) -> Unit,
    onSelectStock: (String) -> Unit,
    onSetCustomP: (Double) -> Unit,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timer = state.timer
    val selectedStock = ReciprocityEngine.findById(timer.stockId)
    val view = LocalView.current

    // Keep screen awake during long exposure countdowns
    DisposableEffect(timer.isRunning) {
        if (timer.isRunning) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val presetSeconds = listOf(1.0, 2.0, 4.0, 8.0, 15.0, 30.0, 60.0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .leatheretteTexture(palette)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + pull current metered shutter button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "RECIPROCITY & TIMER",
                    color = palette.accentBrass,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "SCHWARZSCHILD LONG-EXPOSURE COMPENSATOR",
                    color = palette.secondaryText,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.cardSurface)
                    .border(1.dp, palette.accentOrange.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onLoadCurrentShutter)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = "Pull metered speed",
                    tint = palette.accentOrange,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "USE ${state.effectiveShutter.label}",
                    color = palette.primaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Analog mechanical stopwatch countdown dial
        val progress = if (timer.totalMs > 0L) {
            (timer.remainingMs.toFloat() / timer.totalMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(216.dp)
        ) {
            Canvas(modifier = Modifier.size(216.dp)) {
                val r = size.minDimension / 2f
                val c = Offset(r, r)

                // Brushed chrome stopwatch bezel
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(palette.dialRimLight, palette.dialRimDark, palette.dialRimLight),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    ),
                    radius = r * 0.96f,
                    center = c
                )
                // Dial face
                drawCircle(color = Color(0xFF161514), radius = r * 0.89f, center = c)

                // 60 engraved stopwatch second ticks
                for (i in 0 until 60) {
                    val ang = (i * 6.0 - 90.0) * PI / 180.0
                    val ca = cos(ang).toFloat()
                    val sa = sin(ang).toFloat()
                    val major = i % 5 == 0
                    val rIn = if (major) r * 0.74f else r * 0.80f
                    val rOut = r * 0.86f
                    drawLine(
                        color = if (major) Color(0xFFE7DFCF) else Color(0xFF6B665D),
                        start = Offset(c.x + ca * rIn, c.y + sa * rIn),
                        end = Offset(c.x + ca * rOut, c.y + sa * rOut),
                        strokeWidth = if (major) 2.5f else 1.3f,
                        cap = StrokeCap.Round
                    )
                }

                // Remaining sweep arc
                val arcInset = r * 0.14f
                drawArc(
                    color = if (timer.isFinished) palette.accentGreen else palette.accentOrange,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = Size(size.width - arcInset * 2, size.height - arcInset * 2),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (timer.isFinished) "SHUTTER CLOSE" else if (timer.isRunning) "EXPOSING" else "CORRECTED",
                    color = if (timer.isFinished) palette.accentGreen else palette.accentBrass,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatMillisStopwatch(timer.remainingMs),
                    color = Color(0xFFF7F2E6),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "METERED ${ReciprocityEngine.formatDuration(timer.meteredSeconds)} → ${ReciprocityEngine.formatDuration(timer.correctedSeconds)}",
                    color = palette.secondaryText,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Start / Pause & Reset tactile buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onToggleStartPause,
                modifier = Modifier.weight(1f).height(46.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (timer.isRunning) palette.accentAmberLed else palette.accentOrange
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = if (timer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF141210)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (timer.isRunning) "PAUSE" else if (timer.isFinished) "RESTART" else "START EXPOSURE",
                    color = Color(0xFF141210),
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }

            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.height(46.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset",
                    tint = palette.primaryText
                )
            }
        }

        // Metered base shutter duration selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.cardSurface)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "METERED BASE TIME",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = ReciprocityEngine.formatDuration(timer.meteredSeconds),
                    color = palette.accentOrange,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(presetSeconds) { sec ->
                    val selected = kotlin.math.abs(timer.meteredSeconds - sec) < 0.1
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) palette.accentOrange else Color(0xFF181715))
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(6.dp))
                            .clickable { onSetMeteredSeconds(sec) }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${sec.toInt()}\"",
                            color = if (selected) Color(0xFF141210) else palette.primaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Slider(
                value = timer.meteredSeconds.toFloat().coerceIn(1f, 120f),
                onValueChange = { onSetMeteredSeconds(it.toDouble()) },
                valueRange = 1f..120f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accentOrange,
                    activeTrackColor = palette.accentOrange
                )
            )
        }

        // Film Stock Reciprocity Profile selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.cardSurface)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "FILM STOCK PROFILE",
                color = palette.secondaryText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReciprocityEngine.builtinStocks) { stock ->
                    val selected = stock.id == selectedStock.id
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) palette.accentBrass.copy(alpha = 0.24f)
                                else Color(0xFF171614)
                            )
                            .border(
                                1.dp,
                                if (selected) palette.accentBrass else palette.borderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectStock(stock.id) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = stock.manufacturer.uppercase(),
                            color = palette.accentBrass,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = stock.name,
                            color = palette.primaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Text(
                text = selectedStock.notes,
                color = palette.secondaryText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )

            if (selectedStock.id == "custom") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "CUSTOM EXPONENT (p)",
                        color = palette.secondaryText,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "%.2f".format(timer.customP),
                        color = palette.accentOrange,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Slider(
                    value = timer.customP.toFloat().coerceIn(1.0f, 1.8f),
                    onValueChange = { onSetCustomP(it.toDouble()) },
                    valueRange = 1.0f..1.8f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accentOrange,
                        activeTrackColor = palette.accentOrange
                    )
                )
            }
        }
    }
}

private fun formatMillisStopwatch(ms: Long): String {
    val totalTenths = (ms + 50L) / 100L
    val tenths = totalTenths % 10L
    val totalSec = totalTenths / 10L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return if (mins > 0L) {
        "%02d:%02d.%d".format(mins, secs, tenths)
    } else {
        "%02d.%ds".format(secs, tenths)
    }
}
