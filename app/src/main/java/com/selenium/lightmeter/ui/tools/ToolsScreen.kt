package com.selenium.lightmeter.ui.tools

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.data.db.ManualFlashEntity
import com.selenium.lightmeter.domain.FlashPower
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.leatheretteTexture
import com.selenium.lightmeter.ui.timer.ReciprocityTimerScreen

enum class ToolMode(val label: String, val icon: ImageVector) {
    RECIPROCITY("RECIPROCITY", Icons.Default.Timer),
    FLASH("FLASH", Icons.Default.FlashOn)
}

@Composable
fun ToolsScreen(
    activeTool: ToolMode,
    onSelectTool: (ToolMode) -> Unit,
    state: MeterUiState,
    flashes: List<ManualFlashEntity>,
    selectedFlashId: Long?,
    palette: VintagePalette,
    onLoadCurrentShutter: () -> Unit,
    onSetMeteredSeconds: (Double) -> Unit,
    onSelectStock: (String) -> Unit,
    onSetCustomP: (Double) -> Unit,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onSelectFlash: (Long) -> Unit,
    onCreateFlash: (name: String, guideNumberMeters: Double) -> Unit,
    onUpdateFlash: (ManualFlashEntity) -> Unit,
    onDeleteFlash: (ManualFlashEntity) -> Unit,
    onSelectPower: (FlashPower) -> Unit,
    onSetDistanceMeters: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .leatheretteTexture(palette)
    ) {
        // Segmented switch between Reciprocity Timer and Manual Flash Calculator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF121110))
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ToolMode.entries.forEach { mode ->
                val selected = mode == activeTool
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) palette.accentOrange else Color.Transparent)
                        .clickable { onSelectTool(mode) }
                        .padding(vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = mode.icon,
                        contentDescription = null,
                        tint = if (selected) Color(0xFF141210) else palette.secondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = mode.label,
                        color = if (selected) Color(0xFF141210) else palette.primaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            Crossfade(targetState = activeTool, label = "tools_submode") { mode ->
                when (mode) {
                    ToolMode.RECIPROCITY -> ReciprocityTimerScreen(
                        state = state,
                        palette = palette,
                        onLoadCurrentShutter = onLoadCurrentShutter,
                        onSetMeteredSeconds = onSetMeteredSeconds,
                        onSelectStock = onSelectStock,
                        onSetCustomP = onSetCustomP,
                        onToggleStartPause = onToggleStartPause,
                        onReset = onReset
                    )

                    ToolMode.FLASH -> FlashCalculatorScreen(
                        state = state,
                        flashes = flashes,
                        selectedFlashId = selectedFlashId,
                        palette = palette,
                        onSelectFlash = onSelectFlash,
                        onCreateFlash = onCreateFlash,
                        onUpdateFlash = onUpdateFlash,
                        onDeleteFlash = onDeleteFlash,
                        onSelectPower = onSelectPower,
                        onSetDistanceMeters = onSetDistanceMeters
                    )
                }
            }
        }
    }
}
