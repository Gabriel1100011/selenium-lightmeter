package com.selenium.lightmeter.ui

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selenium.lightmeter.domain.FramelineOption
import com.selenium.lightmeter.domain.MeterTheme
import com.selenium.lightmeter.ui.components.ViewfinderBay
import com.selenium.lightmeter.ui.notebook.FilmLogScreen
import com.selenium.lightmeter.ui.notebook.LogFrameSheet
import com.selenium.lightmeter.ui.settings.SettingsSheet
import com.selenium.lightmeter.ui.themes.BlackBrassSlrFaceplate
import com.selenium.lightmeter.ui.themes.ChromeSlrFaceplate
import com.selenium.lightmeter.ui.themes.HandheldMeterFaceplate
import com.selenium.lightmeter.ui.tools.ToolMode
import com.selenium.lightmeter.ui.tools.ToolsScreen
import kotlinx.coroutines.launch

enum class SeleniumTab(val label: String, val icon: ImageVector) {
    METER("METER", Icons.Default.Camera),
    FILM_LOG("FILM LOG", Icons.Default.Book),
    TOOLS("TOOLS", Icons.Default.Build)
}

@Composable
fun SeleniumRoot(
    viewModel: MeterViewModel,
    onActiveTabChanged: (SeleniumTab) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rolls by viewModel.rolls.collectAsStateWithLifecycle()
    val selectedRollId by viewModel.selectedRollId.collectAsStateWithLifecycle()
    val frames by viewModel.framesForSelectedRoll.collectAsStateWithLifecycle()
    val flashes by viewModel.flashes.collectAsStateWithLifecycle()
    val selectedFlashId by viewModel.selectedFlashId.collectAsStateWithLifecycle()

    val palette = remember(state.settings.theme) { SeleniumPalettes.forTheme(state.settings.theme) }
    var activeTab by remember { mutableStateOf(SeleniumTab.METER) }
    var activeTool by remember { mutableStateOf(ToolMode.RECIPROCITY) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showLogFrameSheet by remember { mutableStateOf(false) }

    var snapshotProvider by remember { mutableStateOf<(() -> Bitmap?)?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val colorScheme = darkColorScheme(
        primary = palette.accentOrange,
        secondary = palette.accentBrass,
        background = palette.bodySurface,
        surface = palette.cardSurface,
        onPrimary = Color(0xFF141210),
        onBackground = palette.primaryText,
        onSurface = palette.primaryText
    )

    fun switchTab(tab: SeleniumTab) {
        activeTab = tab
        onActiveTabChanged(tab)
    }

    MaterialTheme(colorScheme = colorScheme) {
        Scaffold(
            containerColor = palette.bodySurface,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                SubtleVintageBottomBar(
                    activeTab = activeTab,
                    settingsActive = showSettingsSheet,
                    palette = palette,
                    onSelectTab = { switchTab(it) },
                    onOpenSettings = { showSettingsSheet = true }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Crossfade(targetState = activeTab, label = "selenium_tab") { tab ->
                    when (tab) {
                        SeleniumTab.METER -> {
                            MeterHomeContent(
                                state = state,
                                palette = palette,
                                viewModel = viewModel,
                                onOpenReciprocityTimer = {
                                    viewModel.loadCurrentExposureIntoTimer()
                                    activeTool = ToolMode.RECIPROCITY
                                    switchTab(SeleniumTab.TOOLS)
                                },
                                onRegisterSnapshotProvider = { provider ->
                                    snapshotProvider = provider
                                }
                            )
                        }

                        SeleniumTab.FILM_LOG -> {
                            FilmLogScreen(
                                rolls = rolls,
                                selectedRollId = selectedRollId,
                                frames = frames,
                                palette = palette,
                                onSelectRoll = viewModel::selectRoll,
                                onCreateRoll = viewModel::createRoll,
                                onDeleteRoll = viewModel::deleteRoll,
                                onDeleteFrame = viewModel::deleteFrame,
                                onGetFramesAsc = viewModel::getFramesForExport,
                                onQuickLogCurrent = { showLogFrameSheet = true },
                                onSyncRollIsoToMeter = { ratedIso ->
                                    viewModel.syncIsoFromRoll(ratedIso)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Meter ISO set to $ratedIso")
                                    }
                                }
                            )
                        }

                        SeleniumTab.TOOLS -> {
                            ToolsScreen(
                                activeTool = activeTool,
                                onSelectTool = { activeTool = it },
                                state = state,
                                flashes = flashes,
                                selectedFlashId = selectedFlashId,
                                palette = palette,
                                onLoadCurrentShutter = viewModel::loadCurrentExposureIntoTimer,
                                onSetMeteredSeconds = viewModel::setTimerMeteredSeconds,
                                onSelectStock = viewModel::setReciprocityStock,
                                onSetCustomP = viewModel::setCustomReciprocityP,
                                onToggleStartPause = viewModel::toggleTimerStartPause,
                                onReset = viewModel::resetTimer,
                                onSelectFlash = viewModel::selectFlash,
                                onCreateFlash = viewModel::createFlash,
                                onUpdateFlash = viewModel::updateFlash,
                                onDeleteFlash = viewModel::deleteFlash,
                                onSelectPower = viewModel::setFlashPower,
                                onSetDistanceMeters = viewModel::setFlashDistanceMeters
                            )
                        }
                    }
                }
            }
        }

        if (showSettingsSheet) {
            SettingsSheet(
                settings = state.settings,
                palette = palette,
                onSelectTheme = viewModel::setTheme,
                onOpenLogFrame = { showLogFrameSheet = true },
                onSelectStopIncrement = viewModel::setStopIncrement,
                onSetReflectedCal = viewModel::setReflectedCalibration,
                onSetIncidentCal = viewModel::setIncidentCalibration,
                onSetHaptics = viewModel::setHapticsEnabled,
                onSetSoundClicks = viewModel::setSoundClicksEnabled,
                onSetGpsDefault = viewModel::setGpsTaggingEnabled,
                onDismiss = { showSettingsSheet = false }
            )
        }

        if (showLogFrameSheet) {
            LogFrameSheet(
                state = state,
                rolls = rolls,
                selectedRollId = selectedRollId,
                hasLocationPermission = viewModel.locationHelper.hasLocationPermission(),
                canCaptureSnapshot = snapshotProvider != null,
                palette = palette,
                captureViewfinderBitmap = { snapshotProvider?.invoke() },
                onSelectRoll = viewModel::selectRoll,
                onConfirmLog = { rollId, notes, photoPath, includeGps ->
                    showLogFrameSheet = false
                    viewModel.logCurrentFrame(
                        rollId = rollId,
                        notes = notes,
                        referencePhotoPath = photoPath,
                        includeGps = includeGps
                    ) { frameNum ->
                        scope.launch {
                            snackbarHostState.showSnackbar("Logged Frame #%02d".format(frameNum))
                        }
                    }
                },
                onDismiss = { showLogFrameSheet = false }
            )
        }
    }
}

@Composable
private fun MeterHomeContent(
    state: MeterUiState,
    palette: VintagePalette,
    viewModel: MeterViewModel,
    onOpenReciprocityTimer: () -> Unit,
    onRegisterSnapshotProvider: ((() -> Bitmap?)?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bodySurface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Upper Bay (~30% height): Optical Viewfinder / Incident Lumisphere
        ViewfinderBay(
            meteringMode = state.settings.meteringMode,
            meteringPattern = state.settings.meteringPattern,
            frameline = state.settings.frameline,
            cameraFocal35mmEq = state.cameraFocalLength35mmEq,
            spotNormX = state.spotNormX,
            spotNormY = state.spotNormY,
            activeEv100 = state.activeEv100,
            incidentLux = state.incidentLux,
            isIncidentAvailable = state.isIncidentSensorAvailable,
            isHeld = state.isHeld,
            palette = palette,
            onReflectedEv = viewModel::onReflectedEvSample,
            onCameraFocalDetected = viewModel::onCameraFocalLengthDetected,
            onSpotTap = viewModel::onSpotTap,
            onResetSpotCenter = viewModel::onResetSpotCenter,
            onToggleMeteringMode = viewModel::setMeteringMode,
            onTogglePattern = viewModel::setMeteringPattern,
            onCycleFrameline = {
                val all = FramelineOption.entries
                val next = all[(all.indexOf(state.settings.frameline) + 1) % all.size]
                viewModel.setFrameline(next)
            },
            onRegisterSnapshotProvider = onRegisterSnapshotProvider,
            modifier = Modifier.weight(0.30f)
        )

        // Lower Instrument Bay (~70% height): Active 1970s Faceplate
        Crossfade(
            targetState = state.settings.theme,
            modifier = Modifier.weight(0.70f),
            label = "faceplate_theme"
        ) { theme ->
            when (theme) {
                MeterTheme.CHROME_SLR -> ChromeSlrFaceplate(
                    state = state,
                    palette = palette,
                    onSelectIsoIndex = viewModel::onSelectIsoIndex,
                    onSelectApertureIndex = viewModel::onSelectApertureIndex,
                    onSelectShutterIndex = viewModel::onSelectShutterIndex,
                    onSelectExposureComp = viewModel::onSelectExposureComp,
                    onSelectSlrLockMode = viewModel::onSelectSlrLockMode,
                    onToggleHold = viewModel::onToggleHold,
                    onOpenReciprocityTimer = onOpenReciprocityTimer
                )

                MeterTheme.HANDHELD_METER -> HandheldMeterFaceplate(
                    state = state,
                    palette = palette,
                    onSelectIsoIndex = viewModel::onSelectIsoIndex,
                    onSelectApertureIndex = viewModel::onSelectApertureIndex,
                    onSelectShutterIndex = viewModel::onSelectShutterIndex,
                    onSelectExposureComp = viewModel::onSelectExposureComp,
                    onSelectSlrLockMode = viewModel::onSelectSlrLockMode,
                    onToggleHold = viewModel::onToggleHold,
                    onOpenReciprocityTimer = onOpenReciprocityTimer
                )

                MeterTheme.BLACK_BRASS_SLR -> BlackBrassSlrFaceplate(
                    state = state,
                    palette = palette,
                    onSelectIsoIndex = viewModel::onSelectIsoIndex,
                    onSelectApertureIndex = viewModel::onSelectApertureIndex,
                    onSelectShutterIndex = viewModel::onSelectShutterIndex,
                    onSelectExposureComp = viewModel::onSelectExposureComp,
                    onSelectPriorityMode = viewModel::onSelectPriorityMode,
                    onToggleHold = viewModel::onToggleHold,
                    onOpenReciprocityTimer = onOpenReciprocityTimer
                )
            }
        }
    }
}

@Composable
private fun SubtleVintageBottomBar(
    activeTab: SeleniumTab,
    settingsActive: Boolean,
    palette: VintagePalette,
    onSelectTab: (SeleniumTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141312))
            .border(width = 1.dp, color = palette.borderSubtle.copy(alpha = 0.6f))
            .navigationBarsPadding()
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SeleniumTab.entries.forEach { tab ->
            val selected = tab == activeTab && !settingsActive
            val tint = if (selected) palette.accentOrange else palette.secondaryText
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) palette.accentOrange.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp)
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = tint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = tab.label,
                    color = tint,
                    fontSize = 9.5.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
            }
        }

        val settingsTint = if (settingsActive) palette.accentOrange else palette.secondaryText
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(7.dp))
                .background(if (settingsActive) palette.accentOrange.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(onClick = onOpenSettings)
                .padding(vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "Settings",
                tint = settingsTint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "SETTINGS",
                color = settingsTint,
                fontSize = 9.5.sp,
                fontWeight = if (settingsActive) FontWeight.ExtraBold else FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
        }
    }
}
