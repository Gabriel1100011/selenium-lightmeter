package com.selenium.lightmeter.ui.tools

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.data.db.ManualFlashEntity
import com.selenium.lightmeter.domain.FlashMath
import com.selenium.lightmeter.domain.FlashPower
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.leatheretteTexture
import java.util.Locale
import kotlin.math.abs

@Composable
fun FlashCalculatorScreen(
    state: MeterUiState,
    flashes: List<ManualFlashEntity>,
    selectedFlashId: Long?,
    palette: VintagePalette,
    onSelectFlash: (Long) -> Unit,
    onCreateFlash: (name: String, guideNumberMeters: Double) -> Unit,
    onUpdateFlash: (ManualFlashEntity) -> Unit,
    onDeleteFlash: (ManualFlashEntity) -> Unit,
    onSelectPower: (FlashPower) -> Unit,
    onSetDistanceMeters: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFlash = flashes.firstOrNull { it.id == selectedFlashId } ?: flashes.firstOrNull()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingFlash by remember { mutableStateOf<ManualFlashEntity?>(null) }

    val distancePresets = listOf(1.0, 1.5, 2.0, 3.0, 5.0, 8.0, 10.0, 15.0)
    val result = activeFlash?.let { flash ->
        FlashMath.solveAperture(
            guideNumberIso100Meters = flash.guideNumberIso100Meters,
            iso = state.isoStop.iso,
            power = state.flash.power,
            distanceMeters = state.flash.distanceMeters,
            increment = state.settings.stopIncrement
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .leatheretteTexture(palette)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Add Flash button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MANUAL FLASH",
                    color = palette.accentBrass,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "GUIDE NUMBER APERTURE SOLVER",
                    color = palette.secondaryText,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.accentOrange)
                    .clickable { showAddDialog = true }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = Color(0xFF141210),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "ADD FLASH",
                    color = Color(0xFF141210),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Saved flashes selector
        if (flashes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardSurface)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FlashOn,
                    contentDescription = null,
                    tint = palette.accentOrange,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "NO MANUAL FLASHES SAVED",
                    color = palette.primaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Add your flash units with their Guide Number (meters at ISO 100) to calculate aperture.",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "+ ADD FIRST FLASH",
                        color = Color(0xFF141210),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(flashes, key = { it.id }) { flash ->
                    val selected = flash.id == activeFlash?.id
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) palette.accentOrange.copy(alpha = 0.18f) else palette.cardSurface)
                            .border(
                                1.2.dp,
                                if (selected) palette.accentOrange else palette.borderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectFlash(flash.id) }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = flash.name,
                            color = if (selected) palette.accentOrange else palette.primaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "GN ${formatGn(flash.guideNumberIso100Meters)} m @ ISO 100",
                            color = palette.secondaryText,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // Active flash action strip (Edit / Delete)
            if (activeFlash != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardSurface)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = activeFlash.name.uppercase(Locale.US),
                            color = palette.primaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "RATED GN ${formatGn(activeFlash.guideNumberIso100Meters)}m (ISO 100)",
                            color = palette.secondaryText,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { editingFlash = activeFlash },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Flash",
                                tint = palette.accentBrass,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteFlash(activeFlash) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Flash",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Solved Aperture Readout Card
        if (result != null) {
            val isExact = abs(result.evDeviation) < 0.05
            val statusColor = when {
                result.isOutOfRangeHigh || result.isOutOfRangeLow -> palette.accentRedLed
                isExact -> palette.accentGreen
                else -> palette.accentAmberLed
            }
            val deviationText = when {
                result.isOutOfRangeHigh -> "OVER MAX (>${result.recommendedAperture.label})"
                result.isOutOfRangeLow -> "UNDER MIN (<${result.recommendedAperture.label})"
                isExact -> "EXACT MATCH"
                else -> "${if (result.evDeviation > 0) "+" else ""}${"%.2f".format(Locale.US, result.evDeviation)} EV"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF141311))
                    .border(1.4.dp, palette.accentBrass.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECOMMENDED APERTURE",
                        color = palette.secondaryText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "ISO ${result.iso} (METER)",
                        color = palette.accentBrass,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = result.recommendedAperture.label,
                        color = if (result.isOutOfRangeHigh || result.isOutOfRangeLow) palette.accentRedLed else Color(0xFFF7F2E7),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "EXACT f/${"%.2f".format(Locale.US, result.exactAperture)}",
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = deviationText,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "EFF GN ${formatGn(result.effectiveGnMeters)} m",
                        color = palette.accentOrange,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${result.power.label} PWR • ${"%.1f".format(Locale.US, result.distanceMeters)} m",
                        color = palette.secondaryText,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Flash Power selector (1/1 down to 1/128)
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "FLASH POWER",
                    color = palette.secondaryText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = state.flash.power.label,
                    color = palette.accentOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            val topRow = FlashPower.entries.take(4)
            val bottomRow = FlashPower.entries.drop(4)
            listOf(topRow, bottomRow).forEach { rowPowers ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowPowers.forEach { pwr ->
                        val selected = pwr == state.flash.power
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) palette.accentOrange else Color(0xFF141311))
                                .border(
                                    1.dp,
                                    if (selected) palette.accentOrange else palette.borderSubtle,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { onSelectPower(pwr) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = pwr.label,
                                color = if (selected) Color(0xFF141210) else palette.primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Subject Distance Control (Meters)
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
                Column {
                    Text(
                        text = "SUBJECT DISTANCE",
                        color = palette.secondaryText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${"%.1f".format(Locale.US, state.flash.distanceMeters)} m",
                        color = palette.primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(-0.5, -0.1, 0.1, 0.5).forEach { delta ->
                        val label = if (delta > 0) "+${delta}" else "$delta"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF141311))
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(5.dp))
                                .clickable { onSetDistanceMeters(state.flash.distanceMeters + delta) }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                color = palette.primaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            Slider(
                value = state.flash.distanceMeters.toFloat(),
                onValueChange = { onSetDistanceMeters(it.toDouble()) },
                valueRange = 0.5f..30.0f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accentOrange,
                    activeTrackColor = palette.accentOrange,
                    inactiveTrackColor = palette.borderSubtle
                )
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(distancePresets) { preset ->
                    val selected = abs(state.flash.distanceMeters - preset) < 0.05
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (selected) palette.accentOrange else Color(0xFF141311))
                            .border(
                                1.dp,
                                if (selected) palette.accentOrange else palette.borderSubtle,
                                RoundedCornerShape(5.dp)
                            )
                            .clickable { onSetDistanceMeters(preset) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        val txt = if (preset % 1.0 == 0.0) "${preset.toInt()}m" else "${preset}m"
                        Text(
                            text = txt,
                            color = if (selected) Color(0xFF141210) else palette.primaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        FlashEditorDialog(
            title = "ADD MANUAL FLASH",
            initialName = "",
            initialGn = "",
            confirmLabel = "SAVE FLASH",
            palette = palette,
            onDismiss = { showAddDialog = false },
            onSave = { name, gn ->
                onCreateFlash(name, gn)
                showAddDialog = false
            }
        )
    }

    editingFlash?.let { target ->
        FlashEditorDialog(
            title = "EDIT MANUAL FLASH",
            initialName = target.name,
            initialGn = formatGn(target.guideNumberIso100Meters),
            confirmLabel = "UPDATE",
            palette = palette,
            onDismiss = { editingFlash = null },
            onSave = { name, gn ->
                onUpdateFlash(target.copy(name = name, guideNumberIso100Meters = gn))
                editingFlash = null
            }
        )
    }
}

private fun formatGn(gn: Double): String {
    return if (abs(gn - gn.toInt()) < 0.05) gn.toInt().toString()
    else "%.1f".format(Locale.US, gn)
}

@Composable
private fun FlashEditorDialog(
    title: String,
    initialName: String,
    initialGn: String,
    confirmLabel: String,
    palette: VintagePalette,
    onDismiss: () -> Unit,
    onSave: (name: String, guideNumberMeters: Double) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var gnText by remember { mutableStateOf(initialGn) }
    val parsedGn = gnText.replace(',', '.').toDoubleOrNull()
    val isValid = name.isNotBlank() && parsedGn != null && parsedGn > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1D1B18),
        title = {
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Flash Name (e.g. Vivitar 283)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gnText,
                    onValueChange = { gnText = it },
                    label = { Text("Guide Number (m @ ISO 100)") },
                    placeholder = { Text("e.g. 36") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    if (parsedGn != null) onSave(name.trim(), parsedGn)
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange)
            ) {
                Text(
                    text = confirmLabel,
                    color = Color(0xFF141210),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = palette.secondaryText, fontFamily = FontFamily.Monospace)
            }
        }
    )
}
