package com.selenium.lightmeter.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.selenium.lightmeter.domain.FramelineOption
import com.selenium.lightmeter.domain.MeterTheme
import com.selenium.lightmeter.domain.MeteringMode
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.ViewfinderMeteringPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.seleniumDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "selenium_settings"
)

data class AppSettings(
    val theme: MeterTheme = MeterTheme.CHROME_SLR,
    val meteringMode: MeteringMode = MeteringMode.REFLECTED,
    val meteringPattern: ViewfinderMeteringPattern = ViewfinderMeteringPattern.CENTER_WEIGHTED,
    val stopIncrement: StopIncrement = StopIncrement.FULL,
    val frameline: FramelineOption = FramelineOption.MM_50,
    val reflectedCalibrationEv: Double = 0.0,
    val incidentCalibrationEv: Double = 0.0,
    val hapticsEnabled: Boolean = true,
    val soundClicksEnabled: Boolean = true,
    val showBottomNavBar: Boolean = true,
    val gpsTaggingEnabled: Boolean = false,
    val selectedReciprocityStockId: String = "ilford_hp5",
    val customReciprocityP: Double = 1.30,
    val activeRollId: Long? = null,
    val activeFlashId: Long? = null,
    val lastIso: Int = 400,
    val lastApertureAv: Double = 5.0, // f/5.6
    val lastShutterTv: Double = 7.0   // 1/125
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val METERING_MODE = stringPreferencesKey("metering_mode")
        val METERING_PATTERN = stringPreferencesKey("metering_pattern")
        val STOP_INCREMENT = stringPreferencesKey("stop_increment")
        val FRAMELINE = stringPreferencesKey("frameline")
        val REFLECTED_CAL = doublePreferencesKey("reflected_cal_ev")
        val INCIDENT_CAL = doublePreferencesKey("incident_cal_ev")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SOUND_CLICKS = booleanPreferencesKey("sound_clicks_enabled")
        val SHOW_BOTTOM_NAV = booleanPreferencesKey("show_bottom_nav_bar")
        val GPS_TAGGING = booleanPreferencesKey("gps_tagging_enabled")
        val RECIP_STOCK = stringPreferencesKey("recip_stock_id")
        val CUSTOM_RECIP_P = doublePreferencesKey("custom_recip_p")
        val ACTIVE_ROLL_ID = longPreferencesKey("active_roll_id")
        val ACTIVE_FLASH_ID = longPreferencesKey("active_flash_id")
        val LAST_ISO = intPreferencesKey("last_iso")
        val LAST_APERTURE_AV = doublePreferencesKey("last_aperture_av")
        val LAST_SHUTTER_TV = doublePreferencesKey("last_shutter_tv")
    }

    val settingsFlow: Flow<AppSettings> = context.seleniumDataStore.data.map { prefs ->
        AppSettings(
            theme = prefs[Keys.THEME]?.let { runCatching { MeterTheme.valueOf(it) }.getOrNull() }
                ?: MeterTheme.CHROME_SLR,
            meteringMode = prefs[Keys.METERING_MODE]?.let { runCatching { MeteringMode.valueOf(it) }.getOrNull() }
                ?: MeteringMode.REFLECTED,
            meteringPattern = prefs[Keys.METERING_PATTERN]?.let {
                runCatching { ViewfinderMeteringPattern.valueOf(it) }.getOrNull()
            } ?: ViewfinderMeteringPattern.CENTER_WEIGHTED,
            stopIncrement = prefs[Keys.STOP_INCREMENT]?.let {
                runCatching { StopIncrement.valueOf(it) }.getOrNull()
            } ?: StopIncrement.FULL,
            frameline = prefs[Keys.FRAMELINE]?.let { raw ->
                when (raw) {
                    "MM_28" -> FramelineOption.MM_35
                    "MM_85" -> FramelineOption.MM_135
                    else -> runCatching { FramelineOption.valueOf(raw) }.getOrNull()
                }
            } ?: FramelineOption.MM_50,
            reflectedCalibrationEv = prefs[Keys.REFLECTED_CAL] ?: 0.0,
            incidentCalibrationEv = prefs[Keys.INCIDENT_CAL] ?: 0.0,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            soundClicksEnabled = prefs[Keys.SOUND_CLICKS] ?: true,
            showBottomNavBar = prefs[Keys.SHOW_BOTTOM_NAV] ?: true,
            gpsTaggingEnabled = prefs[Keys.GPS_TAGGING] ?: false,
            selectedReciprocityStockId = prefs[Keys.RECIP_STOCK] ?: "ilford_hp5",
            customReciprocityP = prefs[Keys.CUSTOM_RECIP_P] ?: 1.30,
            activeRollId = prefs[Keys.ACTIVE_ROLL_ID],
            activeFlashId = prefs[Keys.ACTIVE_FLASH_ID],
            lastIso = prefs[Keys.LAST_ISO] ?: 400,
            lastApertureAv = prefs[Keys.LAST_APERTURE_AV] ?: 5.0,
            lastShutterTv = prefs[Keys.LAST_SHUTTER_TV] ?: 7.0
        )
    }

    suspend fun setTheme(theme: MeterTheme) = update { it[Keys.THEME] = theme.name }
    suspend fun setMeteringMode(mode: MeteringMode) = update { it[Keys.METERING_MODE] = mode.name }
    suspend fun setMeteringPattern(pattern: ViewfinderMeteringPattern) = update { it[Keys.METERING_PATTERN] = pattern.name }
    suspend fun setStopIncrement(increment: StopIncrement) = update { it[Keys.STOP_INCREMENT] = increment.name }
    suspend fun setFrameline(option: FramelineOption) = update { it[Keys.FRAMELINE] = option.name }
    suspend fun setReflectedCalibration(ev: Double) = update { it[Keys.REFLECTED_CAL] = ev.coerceIn(-3.0, 3.0) }
    suspend fun setIncidentCalibration(ev: Double) = update { it[Keys.INCIDENT_CAL] = ev.coerceIn(-3.0, 3.0) }
    suspend fun setHapticsEnabled(enabled: Boolean) = update { it[Keys.HAPTICS] = enabled }
    suspend fun setSoundClicksEnabled(enabled: Boolean) = update { it[Keys.SOUND_CLICKS] = enabled }
    suspend fun setShowBottomNavBar(show: Boolean) = update { it[Keys.SHOW_BOTTOM_NAV] = show }
    suspend fun setGpsTaggingEnabled(enabled: Boolean) = update { it[Keys.GPS_TAGGING] = enabled }
    suspend fun setReciprocityStock(stockId: String) = update { it[Keys.RECIP_STOCK] = stockId }
    suspend fun setCustomReciprocityP(p: Double) = update { it[Keys.CUSTOM_RECIP_P] = p.coerceIn(1.0, 2.2) }
    suspend fun setActiveRollId(rollId: Long?) = update {
        if (rollId == null) it.remove(Keys.ACTIVE_ROLL_ID) else it[Keys.ACTIVE_ROLL_ID] = rollId
    }
    suspend fun setActiveFlashId(flashId: Long?) = update {
        if (flashId == null) it.remove(Keys.ACTIVE_FLASH_ID) else it[Keys.ACTIVE_FLASH_ID] = flashId
    }
    suspend fun saveDialState(iso: Int, apertureAv: Double, shutterTv: Double) = update {
        it[Keys.LAST_ISO] = iso
        it[Keys.LAST_APERTURE_AV] = apertureAv
        it[Keys.LAST_SHUTTER_TV] = shutterTv
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.seleniumDataStore.edit(block)
    }
}
