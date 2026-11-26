package com.cadmium.lightmeter.ui.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadmium.lightmeter.data.AppSettings
import com.cadmium.lightmeter.domain.MeterTheme
import com.cadmium.lightmeter.domain.StopIncrement
import com.cadmium.lightmeter.ui.VintagePalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    currentTheme: MeterTheme,
    palette: VintagePalette,
    onSelectTheme: (MeterTheme) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1917)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "SELECT 1970s INSTRUMENT THEME",
                color = palette.accentBrass,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp
            )

            MeterTheme.entries.forEach { theme ->
                val selected = theme == currentTheme
                val swatch = when (theme) {
                    MeterTheme.CHROME_SLR -> Color(0xFFD0CCC2)
                    MeterTheme.HANDHELD_METER -> Color(0xFFEDE2CB)
                    MeterTheme.BLACK_BRASS_SLR -> Color(0xFFD2AE60)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) palette.accentOrange.copy(alpha = 0.16f) else Color(0xFF23211E))
                        .border(
                            1.5.dp,
                            if (selected) palette.accentOrange else palette.borderSubtle,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            onSelectTheme(theme)
                            onDismiss()
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .fillMaxWidth(0.06f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(swatch)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${theme.displayName} — ${theme.subtitle}",
                            color = palette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = theme.inspiration,
                            color = palette.secondaryText,
                            fontSize = 11.sp
                        )
                    }
                    if (selected) {
                        Text(
                            text = "ACTIVE",
                            color = palette.accentOrange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    palette: VintagePalette,
    onSelectTheme: (MeterTheme) -> Unit,
    onOpenLogFrame: () -> Unit,
    onSelectStopIncrement: (StopIncrement) -> Unit,
    onSetReflectedCal: (Double) -> Unit,
    onSetIncidentCal: (Double) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetSoundClicks: (Boolean) -> Unit,
    onSetGpsDefault: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1917)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CADMIUM",
                        color = palette.primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Serif,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "CdS",
                        color = palette.accentOrange,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF121110))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accentOrange)
                        .clickable {
                            onDismiss()
                            onOpenLogFrame()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "+ LOG FRAME",
                        color = Color(0xFF141210),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Instrument Theme selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "INSTRUMENT THEME",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MeterTheme.entries.forEach { theme ->
                        val selected = theme == settings.theme
                        val shortLabel = when (theme) {
                            MeterTheme.CHROME_SLR -> "Chrome"
                            MeterTheme.HANDHELD_METER -> "Luna"
                            MeterTheme.BLACK_BRASS_SLR -> "Brass"
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) palette.accentOrange.copy(alpha = 0.2f) else Color(0xFF262421))
                                .border(
                                    1.2.dp,
                                    if (selected) palette.accentOrange else palette.borderSubtle,
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable { onSelectTheme(theme) }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = shortLabel,
                                color = if (selected) palette.accentOrange else palette.primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = theme.inspiration.substringBefore(" /"),
                                color = palette.secondaryText,
                                fontSize = 8.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            Text(
                text = "CALIBRATION & INSTRUMENT SETTINGS",
                color = palette.accentBrass,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp
            )

            // Stop increment selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "DIAL STOP INCREMENTS",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StopIncrement.entries.forEach { inc ->
                        val selected = inc == settings.stopIncrement
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) palette.accentOrange else Color(0xFF262421))
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(7.dp))
                                .clickable { onSelectStopIncrement(inc) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = inc.label,
                                color = if (selected) Color(0xFF141210) else palette.primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Independent Reflected & Incident Calibration Offsets
            CalibrationSliderRow(
                title = "REFLECTED (CAMERA) CALIBRATION",
                valueEv = settings.reflectedCalibrationEv,
                palette = palette,
                onChange = onSetReflectedCal
            )

            CalibrationSliderRow(
                title = "INCIDENT (LUX SENSOR) CALIBRATION",
                valueEv = settings.incidentCalibrationEv,
                palette = palette,
                onChange = onSetIncidentCal
            )

            HorizontalDivider(color = palette.borderSubtle)

            SettingsToggleRow(
                title = "Mechanical Haptic Detents",
                subtitle = "Crisp tactile tick on every dial stop",
                checked = settings.hapticsEnabled,
                palette = palette,
                onCheckedChange = onSetHaptics
            )

            SettingsToggleRow(
                title = "Analog Dial Click Audio",
                subtitle = "Synthesized machined-metal dial & switch clicks",
                checked = settings.soundClicksEnabled,
                palette = palette,
                onCheckedChange = onSetSoundClicks
            )

            SettingsToggleRow(
                title = "Default GPS Tagging in Film Log",
                subtitle = "Pre-enable offline location tagging when logging frames",
                checked = settings.gpsTaggingEnabled,
                palette = palette,
                onCheckedChange = onSetGpsDefault
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF121110))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "HARDWARE TIP: Press Volume Up or Volume Down on the meter screen to Hold/Lock or release a reading one-handed.",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CalibrationSliderRow(
    title: String,
    valueEv: Double,
    palette: VintagePalette,
    onChange: (Double) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = palette.secondaryText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val sign = if (valueEv > 0.01) "+" else ""
                Text(
                    text = "$sign${"%.1f".format(valueEv)} EV",
                    color = if (kotlin.math.abs(valueEv) > 0.05) palette.accentOrange else palette.primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "RESET",
                    color = palette.accentBrass,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF272522))
                        .clickable { onChange(0.0) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = valueEv.toFloat().coerceIn(-3f, 3f),
            onValueChange = { raw ->
                val snapped = (raw * 10f).roundToInt() / 10.0
                onChange(snapped)
            },
            valueRange = -3f..3f,
            steps = 59,
            colors = SliderDefaults.colors(
                thumbColor = palette.accentOrange,
                activeTrackColor = palette.accentOrange
            )
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: VintagePalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = palette.secondaryText,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = palette.accentOrange)
        )
    }
}
