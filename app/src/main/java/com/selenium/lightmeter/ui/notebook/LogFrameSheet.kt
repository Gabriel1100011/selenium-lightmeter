package com.selenium.lightmeter.ui.notebook

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selenium.lightmeter.data.db.FilmRollWithCount
import com.selenium.lightmeter.domain.MeteringMode
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.sensors.ReflectedCameraMeter
import com.selenium.lightmeter.ui.MeterUiState
import com.selenium.lightmeter.ui.VintagePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogFrameSheet(
    state: MeterUiState,
    rolls: List<FilmRollWithCount>,
    selectedRollId: Long?,
    hasLocationPermission: Boolean,
    canCaptureSnapshot: Boolean,
    palette: VintagePalette,
    captureViewfinderBitmap: () -> Bitmap?,
    onSelectRoll: (Long) -> Unit,
    onConfirmLog: (rollId: Long?, notes: String, photoPath: String?, includeGps: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf("") }
    var includePhoto by remember(canCaptureSnapshot) {
        mutableStateOf(canCaptureSnapshot && state.settings.meteringMode == MeteringMode.REFLECTED)
    }
    var includeGps by remember { mutableStateOf(state.settings.gpsTaggingEnabled) }
    var locationGranted by remember { mutableStateOf(hasLocationPermission) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted = ok
        includeGps = ok
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1B19)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "LOG EXPOSURE FRAME",
                color = palette.accentBrass,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp
            )

            // Metered exposure summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF121110))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${state.effectiveAperture.label}   ${state.effectiveShutter.label}",
                        color = palette.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "ISO ${state.isoStop.label} • EV ${"%.1f".format(state.activeEv100)} (${state.settings.meteringMode.label}) • EC ${StopScales.formatEvComp(state.exposureCompEv)}",
                        color = palette.secondaryText,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                state.settings.frameline.focalLengthMm?.let { mm ->
                    Text(
                        text = "${mm}mm",
                        color = palette.accentAmberLed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Target roll picker
            if (rolls.isNotEmpty()) {
                Text(
                    text = "TARGET FILM ROLL",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rolls) { item ->
                        val sel = item.roll.id == (selectedRollId ?: rolls.first().roll.id)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) palette.accentOrange else Color(0xFF282623))
                                .clickable { onSelectRoll(item.roll.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${item.roll.name} (#${item.frameCount + 1})",
                                color = if (sel) Color(0xFF141210) else palette.primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Will automatically create Roll #01 (ISO ${state.isoStop.iso}).",
                    color = palette.secondaryText,
                    fontSize = 11.sp
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Shot notes (subject, filter, lighting)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )

            // Reference thumbnail toggle (Reflected mode when viewfinder is live)
            if (canCaptureSnapshot && state.settings.meteringMode == MeteringMode.REFLECTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Attach viewfinder snapshot",
                            color = palette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Saves a small local reference JPEG thumbnail",
                            color = palette.secondaryText,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = includePhoto,
                        onCheckedChange = { includePhoto = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = palette.accentOrange)
                    )
                }
            }

            // Optional GPS coordinates toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tag GPS coordinates",
                        color = palette.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (locationGranted) "Uses device GPS/network offline" else "Requests location permission once",
                        color = palette.secondaryText,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = includeGps,
                    onCheckedChange = { want ->
                        if (want && !locationGranted) {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            includeGps = want
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.accentGreen)
                )
            }

            Button(
                onClick = {
                    val photoPath = if (includePhoto && state.settings.meteringMode == MeteringMode.REFLECTED) {
                        captureViewfinderBitmap()?.let { bmp ->
                            ReflectedCameraMeter.saveReferenceThumbnail(context, bmp)
                        }
                    } else null
                    onConfirmLog(
                        selectedRollId ?: rolls.firstOrNull()?.roll?.id,
                        notes,
                        photoPath,
                        includeGps && locationGranted
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "SAVE FRAME TO ROLL",
                    color = Color(0xFF141210),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
