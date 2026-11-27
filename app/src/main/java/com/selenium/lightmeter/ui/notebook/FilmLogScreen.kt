package com.selenium.lightmeter.ui.notebook

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.data.RollExporter
import com.selenium.lightmeter.data.db.FilmRollEntity
import com.selenium.lightmeter.data.db.FilmRollWithCount
import com.selenium.lightmeter.data.db.LoggedFrameEntity
import com.selenium.lightmeter.domain.FilmFormat
import com.selenium.lightmeter.domain.ReciprocityEngine
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.VintagePalette
import com.selenium.lightmeter.ui.components.leatheretteTexture
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FilmLogScreen(
    rolls: List<FilmRollWithCount>,
    selectedRollId: Long?,
    frames: List<LoggedFrameEntity>,
    palette: VintagePalette,
    onSelectRoll: (Long) -> Unit,
    onCreateRoll: (String, String, Int, Int, FilmFormat, String) -> Unit,
    onDeleteRoll: (FilmRollEntity) -> Unit,
    onDeleteFrame: (LoggedFrameEntity) -> Unit,
    onGetFramesAsc: suspend (Long) -> List<LoggedFrameEntity>,
    onQuickLogCurrent: () -> Unit,
    modifier: Modifier = Modifier,
    onSyncRollIsoToMeter: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showNewRollDialog by remember { mutableStateOf(false) }

    val activeRoll = rolls.find { it.roll.id == selectedRollId }?.roll ?: rolls.firstOrNull()?.roll

    Column(
        modifier = modifier
            .fillMaxSize()
            .leatheretteTexture(palette)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "FILM ROLL NOTEBOOK",
                    color = palette.accentBrass,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "${rolls.size} ROLLS • LOCAL EXPOSURE ARCHIVE",
                    color = palette.secondaryText,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accentOrange)
                        .clickable { showNewRollDialog = true }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Roll",
                            tint = Color(0xFF141210),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "NEW ROLL",
                            color = Color(0xFF141210),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Roll Selector Strip
        if (rolls.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardSurface)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NO FILM ROLLS LOADED",
                        color = palette.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Create a roll or tap Log Frame on the meter to start tracking exposures.",
                        color = palette.secondaryText,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showNewRollDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "LOAD FIRST ROLL",
                            color = Color(0xFF141210),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(rolls, key = { it.roll.id }) { item ->
                    val selected = item.roll.id == activeRoll?.id
                    Column(
                        modifier = Modifier
                            .width(178.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (selected) palette.accentBrass.copy(alpha = 0.22f)
                                else palette.cardSurface
                            )
                            .border(
                                1.2.dp,
                                if (selected) palette.accentBrass else palette.borderSubtle,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { onSelectRoll(item.roll.id) }
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.roll.name,
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                            Text(
                                text = "${item.frameCount}/${item.roll.maxFrames}",
                                color = palette.accentOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${item.roll.filmStock} • ISO ${item.roll.ratedIso}",
                            color = palette.secondaryText,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                        if (item.roll.cameraBody.isNotBlank()) {
                            Text(
                                text = item.roll.cameraBody,
                                color = palette.secondaryText.copy(alpha = 0.75f),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Active roll toolbar: Log Frame + Export CSV / TXT + Delete Roll
            if (activeRoll != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallVintageActionChip(
                            label = "+ LOG",
                            accent = palette.accentGreen,
                            palette = palette,
                            onClick = onQuickLogCurrent
                        )
                        SmallVintageActionChip(
                            label = "ISO ${activeRoll.ratedIso}→METER",
                            accent = palette.accentOrange,
                            palette = palette,
                            onClick = { onSyncRollIsoToMeter(activeRoll.ratedIso) }
                        )
                        SmallVintageActionChip(
                            label = "CSV",
                            accent = palette.accentBrass,
                            palette = palette,
                            icon = Icons.Default.Share,
                            onClick = {
                                scope.launch {
                                    val asc = onGetFramesAsc(activeRoll.id)
                                    RollExporter.shareRoll(context, activeRoll, asc, asCsv = true)
                                }
                            }
                        )
                        SmallVintageActionChip(
                            label = "TXT",
                            accent = palette.accentBrass,
                            palette = palette,
                            icon = Icons.Default.Share,
                            onClick = {
                                scope.launch {
                                    val asc = onGetFramesAsc(activeRoll.id)
                                    RollExporter.shareRoll(context, activeRoll, asc, asCsv = false)
                                }
                            }
                        )
                    }

                    IconButton(
                        onClick = { onDeleteRoll(activeRoll) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Roll",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Logged frames list
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (frames.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardSurface)
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "NO FRAMES LOGGED ON THIS ROLL YET",
                                color = palette.secondaryText,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                } else {
                    items(frames, key = { it.id }) { frame ->
                        FrameLogCard(
                            frame = frame,
                            palette = palette,
                            onDelete = { onDeleteFrame(frame) }
                        )
                    }
                }
            }
        }
    }

    if (showNewRollDialog) {
        NewRollDialog(
            palette = palette,
            nextRollNum = rolls.size + 1,
            onDismiss = { showNewRollDialog = false },
            onCreate = { name, stock, boxIso, ratedIso, format, body ->
                onCreateRoll(name, stock, boxIso, ratedIso, format, body)
                showNewRollDialog = false
            }
        )
    }
}

@Composable
private fun SmallVintageActionChip(
    label: String,
    accent: Color,
    palette: VintagePalette,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.cardSurface)
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun FrameLogCard(
    frame: LoggedFrameEntity,
    palette: VintagePalette,
    onDelete: () -> Unit
) {
    val thumbBitmap = remember(frame.referencePhotoPath) {
        frame.referencePhotoPath?.let { path ->
            val f = File(path)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() else null
        }
    }
    val timeStr = remember(frame.timestampEpochMs) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(frame.timestampEpochMs))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(palette.cardSurface)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(9.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Sprocket-style frame counter badge
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF141312))
                .border(1.dp, palette.accentBrass.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
        ) {
            Text(
                text = "#%02d".format(frame.frameNumber),
                color = palette.accentAmberLed,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${frame.apertureLabel}  •  ${frame.shutterLabel}",
                    color = palette.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "ISO ${frame.iso}",
                    color = palette.accentOrange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            val metaParts = buildList {
                add("EV ${"%.1f".format(frame.ev100)} ${frame.meteringMode.take(3)}")
                if (kotlin.math.abs(frame.exposureCompEv) >= 0.05) {
                    add("EC ${StopScales.formatEvComp(frame.exposureCompEv)}")
                }
                frame.focalLengthMm?.let { add("${it}mm") }
                frame.reciprocitySeconds?.let { add("Recip ${ReciprocityEngine.formatDuration(it)}") }
            }.joinToString(" • ")

            Text(
                text = metaParts,
                color = palette.secondaryText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timeStr,
                    color = palette.secondaryText.copy(alpha = 0.75f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                if (frame.latitude != null && frame.longitude != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "GPS",
                        tint = palette.accentGreen,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "%.4f, %.4f".format(Locale.US, frame.latitude, frame.longitude),
                        color = palette.accentGreen,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (frame.notes.isNotBlank()) {
                Text(
                    text = frame.notes,
                    color = palette.primaryText.copy(alpha = 0.88f),
                    fontSize = 11.sp
                )
            }
        }

        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap,
                contentDescription = "Reference thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(6.dp))
            )
        }

        IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Delete Frame",
                tint = palette.secondaryText.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun NewRollDialog(
    palette: VintagePalette,
    nextRollNum: Int,
    onDismiss: () -> Unit,
    onCreate: (String, String, Int, Int, FilmFormat, String) -> Unit
) {
    var name by remember { mutableStateOf("Roll #%02d".format(nextRollNum)) }
    var filmStock by remember { mutableStateOf("Ilford HP5 Plus 400") }
    var boxIso by remember { mutableStateOf("400") }
    var ratedIso by remember { mutableStateOf("400") }
    var cameraBody by remember { mutableStateOf("Pentax K1000") }
    var format by remember { mutableStateOf(FilmFormat.MM35_36) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1F1E1C),
        title = {
            Text(
                text = "LOAD NEW FILM ROLL",
                color = palette.accentBrass,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Roll Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = filmStock,
                    onValueChange = { filmStock = it },
                    label = { Text("Film Stock") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = boxIso,
                        onValueChange = { boxIso = it.filter(Char::isDigit) },
                        label = { Text("Box ISO") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ratedIso,
                        onValueChange = { ratedIso = it.filter(Char::isDigit) },
                        label = { Text("Rated ISO") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = cameraBody,
                    onValueChange = { cameraBody = it },
                    label = { Text("Camera Body") },
                    singleLine = true
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FilmFormat.entries) { f ->
                        val sel = f == format
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) palette.accentOrange else Color(0xFF2B2926))
                                .clickable { format = f }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = f.displayName,
                                color = if (sel) Color(0xFF141210) else palette.primaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name,
                        filmStock,
                        boxIso.toIntOrNull() ?: 400,
                        ratedIso.toIntOrNull() ?: 400,
                        format,
                        cameraBody
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange)
            ) {
                Text("CREATE", color = Color(0xFF141210), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = palette.secondaryText)
            }
        }
    )
}
