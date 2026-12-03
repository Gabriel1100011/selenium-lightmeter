package com.selenium.lightmeter.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.selenium.lightmeter.AppContainer
import com.selenium.lightmeter.data.AppSettings
import com.selenium.lightmeter.data.db.FilmRollEntity
import com.selenium.lightmeter.data.db.FilmRollWithCount
import com.selenium.lightmeter.data.db.LoggedFrameEntity
import com.selenium.lightmeter.data.db.ManualFlashEntity
import com.selenium.lightmeter.domain.ApertureStop
import com.selenium.lightmeter.domain.ExposureEvaluation
import com.selenium.lightmeter.domain.ExposureMath
import com.selenium.lightmeter.domain.FilmFormat
import com.selenium.lightmeter.domain.FlashPower
import com.selenium.lightmeter.domain.FramelineOption
import com.selenium.lightmeter.domain.IsoStop
import com.selenium.lightmeter.domain.MeterTheme
import com.selenium.lightmeter.domain.MeteringMode
import com.selenium.lightmeter.domain.PriorityMode
import com.selenium.lightmeter.domain.ReciprocityEngine
import com.selenium.lightmeter.domain.ShutterStop
import com.selenium.lightmeter.domain.SlrLockMode
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.domain.ViewfinderMeteringPattern
import com.selenium.lightmeter.sensors.ClickStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToLong

data class TimerUiState(
    val meteredSeconds: Double = 4.0,
    val stockId: String = "ilford_hp5",
    val customP: Double = 1.30,
    val correctedSeconds: Double = ReciprocityEngine.correctedSeconds(4.0, ReciprocityEngine.findById("ilford_hp5")),
    val isRunning: Boolean = false,
    val remainingMs: Long = (ReciprocityEngine.correctedSeconds(4.0, ReciprocityEngine.findById("ilford_hp5")) * 1000).roundToLong(),
    val totalMs: Long = (ReciprocityEngine.correctedSeconds(4.0, ReciprocityEngine.findById("ilford_hp5")) * 1000).roundToLong(),
    val isFinished: Boolean = false
)

data class FlashUiState(
    val power: FlashPower = FlashPower.FULL,
    val distanceMeters: Double = 2.5
)

data class MeterUiState(
    val settings: AppSettings = AppSettings(),
    val liveEv100: Double = 12.0,
    val heldEv100: Double? = null,
    val isHeld: Boolean = false,
    val hasLiveSignal: Boolean = false,
    val incidentLux: Float? = null,
    val isIncidentSensorAvailable: Boolean = true,
    val cameraFocalLength35mmEq: Float = 24f,
    val spotNormX: Float = 0.5f,
    val spotNormY: Float = 0.5f,
    val isoStop: IsoStop = StopScales.nearestIso(400, StopIncrement.FULL),
    val apertureStop: ApertureStop = StopScales.nearestAperture(5.0, StopIncrement.FULL),
    val shutterStop: ShutterStop = StopScales.nearestShutter(7.0, StopIncrement.FULL),
    val exposureCompEv: Double = 0.0,
    val slrLockMode: SlrLockMode = SlrLockMode.APERTURE_LOCK,
    val priorityMode: PriorityMode = PriorityMode.APERTURE_PRIORITY,
    val selectedCoupledIndex: Int = 4,
    val evaluation: ExposureEvaluation = ExposureMath.evaluateExposure(
        ev100 = 12.0,
        iso = 400,
        dialedAperture = StopScales.nearestAperture(5.0, StopIncrement.FULL),
        dialedShutter = StopScales.nearestShutter(7.0, StopIncrement.FULL),
        increment = StopIncrement.FULL
    ),
    val timer: TimerUiState = TimerUiState(),
    val flash: FlashUiState = FlashUiState()
) {
    val activeEv100: Double
        get() = if (isHeld && heldEv100 != null) heldEv100 else liveEv100

    val activeCalibrationEv: Double
        get() = when (settings.meteringMode) {
            MeteringMode.REFLECTED -> settings.reflectedCalibrationEv
            MeteringMode.INCIDENT -> settings.incidentCalibrationEv
        }

    /**
     * Effective Aperture & Shutter representing what the photographer currently sees
     * on the active theme faceplate (used for frame logging and reciprocity handoff).
     */
    val effectiveAperture: ApertureStop
        get() = when (settings.theme) {
            MeterTheme.CHROME_SLR, MeterTheme.HANDHELD_METER -> when (slrLockMode) {
                SlrLockMode.SHUTTER_LOCK -> evaluation.recommendedAperture
                else -> apertureStop
            }
            MeterTheme.BLACK_BRASS_SLR -> when (priorityMode) {
                PriorityMode.APERTURE_PRIORITY -> apertureStop
                PriorityMode.SHUTTER_PRIORITY -> evaluation.recommendedAperture
            }
        }

    val effectiveShutter: ShutterStop
        get() = when (settings.theme) {
            MeterTheme.CHROME_SLR, MeterTheme.HANDHELD_METER -> when (slrLockMode) {
                SlrLockMode.APERTURE_LOCK -> evaluation.recommendedShutter
                else -> shutterStop
            }
            MeterTheme.BLACK_BRASS_SLR -> when (priorityMode) {
                PriorityMode.APERTURE_PRIORITY -> evaluation.recommendedShutter
                PriorityMode.SHUTTER_PRIORITY -> shutterStop
            }
        }

    val needsReciprocityAlert: Boolean
        get() = effectiveShutter.seconds > 1.01
}

class MeterViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsRepo = container.settingsRepository
    private val dao = container.database.filmNotebookDao()
    private val incidentMeter = container.incidentLightMeter
    val tactile = container.tactileFeedback
    val locationHelper = container.locationHelper

    private val _uiState = MutableStateFlow(
        MeterUiState(isIncidentSensorAvailable = incidentMeter.isAvailable)
    )
    val uiState: StateFlow<MeterUiState> = _uiState.asStateFlow()

    val rolls: StateFlow<List<FilmRollWithCount>> = dao.observeRollsWithCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedRollId = MutableStateFlow<Long?>(null)
    val selectedRollId: StateFlow<Long?> = _selectedRollId.asStateFlow()

    @Suppress("OPT_IN_USAGE")
    val framesForSelectedRoll: StateFlow<List<LoggedFrameEntity>> = _selectedRollId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else dao.observeFramesForRoll(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val flashes: StateFlow<List<ManualFlashEntity>> = dao.observeFlashes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFlashId = MutableStateFlow<Long?>(null)
    val selectedFlashId: StateFlow<Long?> = _selectedFlashId.asStateFlow()

    private var incidentJob: Job? = null
    private var timerJob: Job? = null
    private var smoothedEv: Double? = null
    private var hasInitializedFromSettings = false

    init {
        observeSettings()
        observeRollDefaultSelection()
        observeFlashDefaultSelection()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                tactile.hapticsEnabled = settings.hapticsEnabled
                tactile.soundEnabled = settings.soundClicksEnabled

                val inc = settings.stopIncrement
                _uiState.update { prev ->
                    val iso = if (!hasInitializedFromSettings) {
                        StopScales.nearestIso(settings.lastIso, inc)
                    } else {
                        StopScales.nearestIso(prev.isoStop.iso, inc)
                    }
                    val ap = if (!hasInitializedFromSettings) {
                        StopScales.nearestAperture(settings.lastApertureAv, inc)
                    } else {
                        StopScales.nearestAperture(prev.apertureStop.stopValue, inc)
                    }
                    val sh = if (!hasInitializedFromSettings) {
                        StopScales.nearestShutter(settings.lastShutterTv, inc)
                    } else {
                        StopScales.nearestShutter(prev.shutterStop.stopValue, inc)
                    }
                    hasInitializedFromSettings = true

                    val stock = ReciprocityEngine.findById(settings.selectedReciprocityStockId)
                    val corrected = ReciprocityEngine.correctedSeconds(
                        prev.timer.meteredSeconds,
                        stock,
                        settings.customReciprocityP
                    )
                    val updatedTimer = if (!prev.timer.isRunning) {
                        val ms = (corrected * 1000.0).roundToLong().coerceAtLeast(1000L)
                        prev.timer.copy(
                            stockId = settings.selectedReciprocityStockId,
                            customP = settings.customReciprocityP,
                            correctedSeconds = corrected,
                            remainingMs = ms,
                            totalMs = ms,
                            isFinished = false
                        )
                    } else {
                        prev.timer.copy(
                            stockId = settings.selectedReciprocityStockId,
                            customP = settings.customReciprocityP
                        )
                    }

                    recalculate(
                        prev.copy(
                            settings = settings,
                            isoStop = iso,
                            apertureStop = ap,
                            shutterStop = sh,
                            timer = updatedTimer
                        )
                    )
                }

                if (settings.activeRollId != null && _selectedRollId.value == null) {
                    _selectedRollId.value = settings.activeRollId
                }
                if (settings.activeFlashId != null && _selectedFlashId.value == null) {
                    _selectedFlashId.value = settings.activeFlashId
                }

                if (settings.meteringMode == MeteringMode.INCIDENT) {
                    startIncidentSensor()
                } else {
                    stopIncidentSensor()
                }
            }
        }
    }

    private fun observeRollDefaultSelection() {
        viewModelScope.launch {
            rolls.collect { list ->
                if (list.isNotEmpty() && (_selectedRollId.value == null || list.none { it.roll.id == _selectedRollId.value })) {
                    _selectedRollId.value = list.first().roll.id
                }
            }
        }
    }

    private fun observeFlashDefaultSelection() {
        viewModelScope.launch {
            flashes.collect { list ->
                if (list.isEmpty()) {
                    _selectedFlashId.value = null
                } else if (_selectedFlashId.value == null || list.none { it.id == _selectedFlashId.value }) {
                    _selectedFlashId.value = list.first().id
                }
            }
        }
    }

    private fun startIncidentSensor() {
        if (incidentJob?.isActive == true) return
        if (!incidentMeter.isAvailable) return
        smoothedEv = null
        incidentJob = viewModelScope.launch {
            incidentMeter.observeReadings().collect { reading ->
                val rawEv = reading.ev100 ?: -2.5
                applyIncomingEv(rawEv = rawEv, lux = reading.lux)
            }
        }
    }

    private fun stopIncidentSensor() {
        incidentJob?.cancel()
        incidentJob = null
    }

    fun onReflectedEvSample(rawEv100: Double) {
        if (_uiState.value.settings.meteringMode != MeteringMode.REFLECTED) return
        applyIncomingEv(rawEv = rawEv100, lux = null)
    }

    private fun applyIncomingEv(rawEv: Double, lux: Float?) {
        val clamped = rawEv.coerceIn(-4.0, 22.0)
        // Classic CdS exponential moving average damping filter
        val prev = smoothedEv
        val damped = if (prev == null || abs(clamped - prev) > 3.5) {
            clamped
        } else {
            prev * 0.74 + clamped * 0.26
        }
        smoothedEv = damped

        _uiState.update { state ->
            val next = state.copy(
                liveEv100 = damped,
                hasLiveSignal = true,
                incidentLux = lux ?: state.incidentLux
            )
            if (state.isHeld) next else recalculate(next)
        }
    }

    fun onCameraFocalLengthDetected(focal35mmEq: Float) {
        _uiState.update { it.copy(cameraFocalLength35mmEq = focal35mmEq.coerceIn(12f, 50f)) }
    }

    fun onToggleHold() {
        tactile.trigger(ClickStyle.SHUTTER_HOLD)
        _uiState.update { state ->
            val nowHeld = !state.isHeld
            val next = state.copy(
                isHeld = nowHeld,
                heldEv100 = if (nowHeld) state.liveEv100 else null
            )
            recalculate(next)
        }
    }

    fun onSelectIsoIndex(index: Int) {
        val inc = _uiState.value.settings.stopIncrement
        val stops = StopScales.isoStops(inc)
        val clamped = index.coerceIn(0, stops.lastIndex)
        val newIso = stops[clamped]
        if (newIso.iso == _uiState.value.isoStop.iso) return

        tactile.trigger(ClickStyle.DIAL_DETENT)
        _uiState.update { state -> recalculate(state.copy(isoStop = newIso)) }
        persistDialState()
    }

    fun syncIsoFromRoll(ratedIso: Int) {
        val inc = _uiState.value.settings.stopIncrement
        val nearest = StopScales.nearestIso(ratedIso, inc)
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        _uiState.update { state -> recalculate(state.copy(isoStop = nearest)) }
        persistDialState()
    }

    fun onSelectApertureIndex(index: Int) {
        val inc = _uiState.value.settings.stopIncrement
        val stops = StopScales.apertureStops(inc)
        val clamped = index.coerceIn(0, stops.lastIndex)
        val newAp = stops[clamped]
        if (newAp.label == _uiState.value.apertureStop.label) return

        tactile.trigger(ClickStyle.APERTURE_RING)
        _uiState.update { state -> recalculate(state.copy(apertureStop = newAp)) }
        persistDialState()
    }

    fun onSelectShutterIndex(index: Int) {
        val inc = _uiState.value.settings.stopIncrement
        val stops = StopScales.shutterStops(inc)
        val clamped = index.coerceIn(0, stops.lastIndex)
        val newSh = stops[clamped]
        if (newSh.label == _uiState.value.shutterStop.label) return

        tactile.trigger(ClickStyle.DIAL_DETENT)
        _uiState.update { state -> recalculate(state.copy(shutterStop = newSh)) }
        persistDialState()
    }

    fun onSelectCoupledPairIndex(index: Int) {
        val pairs = _uiState.value.evaluation.equivalentPairs
        if (pairs.isEmpty()) return
        val clamped = index.coerceIn(0, pairs.lastIndex)
        if (clamped == _uiState.value.selectedCoupledIndex) return

        tactile.trigger(ClickStyle.DIAL_DETENT)
        val chosen = pairs[clamped]
        _uiState.update { state ->
            recalculate(
                state.copy(
                    selectedCoupledIndex = clamped,
                    apertureStop = chosen.aperture,
                    shutterStop = chosen.shutter
                )
            )
        }
        persistDialState()
    }

    fun onSelectExposureComp(ev: Double) {
        val clamped = ev.coerceIn(-3.0, 3.0)
        if (abs(clamped - _uiState.value.exposureCompEv) < 0.01) return
        tactile.trigger(ClickStyle.DIAL_DETENT)
        _uiState.update { state -> recalculate(state.copy(exposureCompEv = clamped)) }
    }

    fun onSelectSlrLockMode(mode: SlrLockMode) {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        _uiState.update { state ->
            val synced = when (mode) {
                SlrLockMode.APERTURE_LOCK -> state.copy(
                    slrLockMode = mode,
                    shutterStop = state.evaluation.recommendedShutter
                )
                SlrLockMode.SHUTTER_LOCK -> state.copy(
                    slrLockMode = mode,
                    apertureStop = state.evaluation.recommendedAperture
                )
                SlrLockMode.MANUAL_NEEDLE -> state.copy(slrLockMode = mode)
            }
            recalculate(synced)
        }
    }

    fun onSelectPriorityMode(mode: PriorityMode) {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        _uiState.update { state ->
            val synced = when (mode) {
                PriorityMode.APERTURE_PRIORITY -> state.copy(
                    priorityMode = mode,
                    shutterStop = state.evaluation.recommendedShutter
                )
                PriorityMode.SHUTTER_PRIORITY -> state.copy(
                    priorityMode = mode,
                    apertureStop = state.evaluation.recommendedAperture
                )
            }
            recalculate(synced)
        }
    }

    fun onSpotTap(normX: Float, normY: Float) {
        tactile.trigger(ClickStyle.DIAL_DETENT)
        _uiState.update {
            it.copy(
                spotNormX = normX.coerceIn(0.08f, 0.92f),
                spotNormY = normY.coerceIn(0.08f, 0.92f)
            )
        }
        if (_uiState.value.settings.meteringPattern != ViewfinderMeteringPattern.SPOT) {
            setMeteringPattern(ViewfinderMeteringPattern.SPOT)
        }
    }

    fun onResetSpotCenter() {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        _uiState.update { it.copy(spotNormX = 0.5f, spotNormY = 0.5f) }
    }

    private fun recalculate(state: MeterUiState): MeterUiState {
        val inc = state.settings.stopIncrement
        val eval = ExposureMath.evaluateExposure(
            ev100 = state.activeEv100,
            iso = state.isoStop.iso,
            dialedAperture = state.apertureStop,
            dialedShutter = state.shutterStop,
            increment = inc,
            calibrationOffsetEv = state.activeCalibrationEv,
            exposureCompEv = state.exposureCompEv
        )

        // Keep Theme 2 coupled index valid and centered around current aperture if possible
        val coupledIdx = if (eval.equivalentPairs.isEmpty()) {
            0
        } else {
            val closest = eval.equivalentPairs.indexOfFirst { it.aperture.label == state.apertureStop.label }
            if (closest >= 0) closest
            else state.selectedCoupledIndex.coerceIn(0, eval.equivalentPairs.lastIndex)
        }

        return state.copy(
            evaluation = eval,
            selectedCoupledIndex = coupledIdx
        )
    }

    private fun persistDialState() {
        val s = _uiState.value
        viewModelScope.launch {
            settingsRepo.saveDialState(s.isoStop.iso, s.apertureStop.stopValue, s.shutterStop.stopValue)
        }
    }

    // --- Settings Actions ---
    fun setTheme(theme: MeterTheme) {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        viewModelScope.launch { settingsRepo.setTheme(theme) }
    }

    fun setMeteringMode(mode: MeteringMode) {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        smoothedEv = null
        viewModelScope.launch { settingsRepo.setMeteringMode(mode) }
    }

    fun setMeteringPattern(pattern: ViewfinderMeteringPattern) {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        viewModelScope.launch { settingsRepo.setMeteringPattern(pattern) }
    }

    fun setStopIncrement(increment: StopIncrement) {
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        viewModelScope.launch { settingsRepo.setStopIncrement(increment) }
    }

    fun setFrameline(option: FramelineOption) {
        tactile.trigger(ClickStyle.DIAL_DETENT)
        viewModelScope.launch { settingsRepo.setFrameline(option) }
    }

    fun setReflectedCalibration(ev: Double) {
        viewModelScope.launch { settingsRepo.setReflectedCalibration(ev) }
    }

    fun setIncidentCalibration(ev: Double) {
        viewModelScope.launch { settingsRepo.setIncidentCalibration(ev) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    }

    fun setSoundClicksEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSoundClicksEnabled(enabled) }
    }

    fun setShowBottomNavBar(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowBottomNavBar(show) }
    }

    fun setGpsTaggingEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGpsTaggingEnabled(enabled) }
    }

    // --- Reciprocity Timer ---
    fun loadCurrentExposureIntoTimer() {
        val sec = _uiState.value.effectiveShutter.seconds.coerceAtLeast(1.0)
        setTimerMeteredSeconds(sec)
    }

    fun setTimerMeteredSeconds(seconds: Double) {
        timerJob?.cancel()
        val safeSec = seconds.coerceIn(1.0, 3600.0)
        _uiState.update { state ->
            val stock = ReciprocityEngine.findById(state.timer.stockId)
            val corr = ReciprocityEngine.correctedSeconds(safeSec, stock, state.timer.customP)
            val ms = (corr * 1000.0).roundToLong().coerceAtLeast(1000L)
            state.copy(
                timer = state.timer.copy(
                    meteredSeconds = safeSec,
                    correctedSeconds = corr,
                    isRunning = false,
                    remainingMs = ms,
                    totalMs = ms,
                    isFinished = false
                )
            )
        }
    }

    fun setReciprocityStock(stockId: String) {
        tactile.trigger(ClickStyle.DIAL_DETENT)
        viewModelScope.launch { settingsRepo.setReciprocityStock(stockId) }
    }

    fun setCustomReciprocityP(p: Double) {
        viewModelScope.launch { settingsRepo.setCustomReciprocityP(p) }
    }

    fun toggleTimerStartPause() {
        val current = _uiState.value.timer
        if (current.isRunning) {
            timerJob?.cancel()
            tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
            _uiState.update { it.copy(timer = it.timer.copy(isRunning = false)) }
            return
        }

        tactile.trigger(ClickStyle.SHUTTER_HOLD)
        val startRem = if (current.isFinished || current.remainingMs <= 0L) current.totalMs else current.remainingMs
        val endTimeElapsed = SystemClock.elapsedRealtime() + startRem
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    isRunning = true,
                    isFinished = false,
                    remainingMs = startRem
                )
            )
        }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var lastWholeSecBeeped = -1
            while (isActive) {
                val rem = (endTimeElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val wholeSec = ((rem + 999L) / 1000L).toInt()
                if (wholeSec in 1..3 && wholeSec != lastWholeSecBeeped) {
                    lastWholeSecBeeped = wholeSec
                    tactile.trigger(ClickStyle.DIAL_DETENT)
                }
                if (rem <= 0L) {
                    tactile.trigger(ClickStyle.TIMER_BEEP)
                    _uiState.update {
                        it.copy(
                            timer = it.timer.copy(
                                isRunning = false,
                                remainingMs = 0L,
                                isFinished = true
                            )
                        )
                    }
                    break
                } else {
                    _uiState.update { it.copy(timer = it.timer.copy(remainingMs = rem)) }
                }
                delay(50L)
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        _uiState.update { state ->
            state.copy(
                timer = state.timer.copy(
                    isRunning = false,
                    remainingMs = state.timer.totalMs,
                    isFinished = false
                )
            )
        }
    }

    // --- Film Roll Notebook ---
    fun selectRoll(rollId: Long) {
        _selectedRollId.value = rollId
        viewModelScope.launch { settingsRepo.setActiveRollId(rollId) }
    }

    fun createRoll(
        name: String,
        filmStock: String,
        boxIso: Int,
        ratedIso: Int,
        format: FilmFormat,
        cameraBody: String
    ) {
        viewModelScope.launch {
            val id = dao.insertRoll(
                FilmRollEntity(
                    name = name.ifBlank { "$filmStock Roll" },
                    filmStock = filmStock.ifBlank { "Ilford HP5 Plus 400" },
                    boxIso = boxIso,
                    ratedIso = ratedIso,
                    formatKey = format.displayName,
                    maxFrames = format.defaultFrames,
                    cameraBody = cameraBody
                )
            )
            _selectedRollId.value = id
            settingsRepo.setActiveRollId(id)
        }
    }

    fun deleteRoll(roll: FilmRollEntity) {
        viewModelScope.launch {
            dao.deleteRoll(roll)
            if (_selectedRollId.value == roll.id) {
                _selectedRollId.value = null
                settingsRepo.setActiveRollId(null)
            }
        }
    }

    fun deleteFrame(frame: LoggedFrameEntity) {
        viewModelScope.launch { dao.deleteFrame(frame) }
    }

    suspend fun getFramesForExport(rollId: Long): List<LoggedFrameEntity> =
        dao.getFramesForRollAsc(rollId)

    fun logCurrentFrame(
        rollId: Long?,
        notes: String,
        referencePhotoPath: String?,
        includeGps: Boolean,
        onLogged: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            val targetRollId = rollId ?: ensureDefaultRoll()
            val nextFrame = dao.getMaxFrameNumber(targetRollId) + 1
            val s = _uiState.value
            val gps = if (includeGps) locationHelper.getQuickLocation() else null
            val recip = if (s.effectiveShutter.seconds > 1.01) {
                val stock = ReciprocityEngine.findById(s.settings.selectedReciprocityStockId)
                ReciprocityEngine.correctedSeconds(
                    s.effectiveShutter.seconds,
                    stock,
                    s.settings.customReciprocityP
                )
            } else null

            dao.insertFrame(
                LoggedFrameEntity(
                    rollId = targetRollId,
                    frameNumber = nextFrame,
                    ev100 = s.activeEv100,
                    meteringMode = s.settings.meteringMode.name,
                    iso = s.isoStop.iso,
                    apertureLabel = s.effectiveAperture.label,
                    shutterLabel = s.effectiveShutter.label,
                    exposureCompEv = s.exposureCompEv,
                    reciprocitySeconds = recip,
                    focalLengthMm = s.settings.frameline.focalLengthMm,
                    notes = notes.trim(),
                    referencePhotoPath = referencePhotoPath,
                    latitude = gps?.latitude,
                    longitude = gps?.longitude
                )
            )
            tactile.trigger(ClickStyle.SHUTTER_HOLD)
            onLogged(nextFrame)
        }
    }

    private suspend fun ensureDefaultRoll(): Long {
        val existing = rolls.value.firstOrNull()?.roll?.id
        if (existing != null) return existing
        val iso = _uiState.value.isoStop.iso
        val id = dao.insertRoll(
            FilmRollEntity(
                name = "Roll #01",
                filmStock = "Ilford HP5 Plus 400",
                boxIso = iso,
                ratedIso = iso,
                formatKey = FilmFormat.MM35_36.displayName,
                maxFrames = 36,
                cameraBody = "35mm SLR"
            )
        )
        _selectedRollId.value = id
        settingsRepo.setActiveRollId(id)
        return id
    }

    // --- Manual Flash Calculator ---
    fun selectFlash(flashId: Long) {
        tactile.trigger(ClickStyle.DIAL_DETENT)
        _selectedFlashId.value = flashId
        viewModelScope.launch { settingsRepo.setActiveFlashId(flashId) }
    }

    fun createFlash(name: String, guideNumberIso100Meters: Double) {
        val cleanName = name.trim().ifBlank { "Manual Flash" }
        val safeGn = guideNumberIso100Meters.coerceIn(1.0, 200.0)
        viewModelScope.launch {
            val id = dao.insertFlash(
                ManualFlashEntity(
                    name = cleanName,
                    guideNumberIso100Meters = safeGn
                )
            )
            _selectedFlashId.value = id
            settingsRepo.setActiveFlashId(id)
            tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        }
    }

    fun updateFlash(flash: ManualFlashEntity) {
        val cleanName = flash.name.trim().ifBlank { "Manual Flash" }
        val safeGn = flash.guideNumberIso100Meters.coerceIn(1.0, 200.0)
        viewModelScope.launch {
            dao.updateFlash(flash.copy(name = cleanName, guideNumberIso100Meters = safeGn))
            tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        }
    }

    fun deleteFlash(flash: ManualFlashEntity) {
        viewModelScope.launch {
            dao.deleteFlash(flash)
            if (_selectedFlashId.value == flash.id) {
                val nextId = flashes.value.firstOrNull { it.id != flash.id }?.id
                _selectedFlashId.value = nextId
                settingsRepo.setActiveFlashId(nextId)
            }
            tactile.trigger(ClickStyle.MECHANICAL_SWITCH)
        }
    }

    fun setFlashPower(power: FlashPower) {
        if (_uiState.value.flash.power == power) return
        tactile.trigger(ClickStyle.DIAL_DETENT)
        _uiState.update { it.copy(flash = it.flash.copy(power = power)) }
    }

    fun setFlashDistanceMeters(meters: Double) {
        val clamped = ((meters.coerceIn(0.5, 30.0) * 10.0).roundToLong() / 10.0)
        if (abs(clamped - _uiState.value.flash.distanceMeters) < 0.05) return
        _uiState.update { it.copy(flash = it.flash.copy(distanceMeters = clamped)) }
    }

    override fun onCleared() {
        stopIncidentSensor()
        timerJob?.cancel()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MeterViewModel(container) as T
    }
}
