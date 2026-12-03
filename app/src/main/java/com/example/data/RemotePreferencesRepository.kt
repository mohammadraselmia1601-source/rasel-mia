package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.FanSpeed
import com.example.model.RemoteProfile
import com.example.model.TempUnit
import com.example.model.VerificationStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.remoteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "midea_ac_remote_prefs"
)

class RemotePreferencesRepository(private val context: Context) {

    private object Keys {
        val PROFILE_ID = stringPreferencesKey("selected_profile_id")
        val CUSTOM_CARRIER_HZ = intPreferencesKey("custom_carrier_hz")
        val AUTO_CARRIER = booleanPreferencesKey("auto_carrier_freq")
        val REPEAT_COUNT = intPreferencesKey("repeat_count")
        val DEFAULT_TEMP_C = intPreferencesKey("default_temp_c")
        val DEFAULT_MODE = stringPreferencesKey("default_mode")
        val DEFAULT_FAN = stringPreferencesKey("default_fan")
        val MIN_TEMP_C = intPreferencesKey("min_temp_c")
        val MAX_TEMP_C = intPreferencesKey("max_temp_c")
        val HEAT_SUPPORTED = booleanPreferencesKey("heat_supported")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val CONFIRM_ADVANCED = booleanPreferencesKey("confirm_advanced")
        val THEME_MODE = stringPreferencesKey("theme_mode")

        // Estimated AC state
        val AC_POWER = booleanPreferencesKey("ac_power_on")
        val AC_TEMP_C = intPreferencesKey("ac_temp_c")
        val AC_MODE = stringPreferencesKey("ac_mode")
        val AC_FAN = stringPreferencesKey("ac_fan")
        val AC_SWING_V = booleanPreferencesKey("ac_swing_v")
        val AC_SWING_H = booleanPreferencesKey("ac_swing_h")
        val AC_TURBO = booleanPreferencesKey("ac_turbo")
        val AC_ECO = booleanPreferencesKey("ac_eco")
        val AC_SLEEP = booleanPreferencesKey("ac_sleep")
        val AC_LED_DISPLAY = booleanPreferencesKey("ac_led_display")
        val AC_I_FEEL = booleanPreferencesKey("ac_i_feel")
        val AC_SELF_CLEAN = booleanPreferencesKey("ac_self_clean")

        // Serialized verification statuses: "id1:VERIFIED_WORKING|id2:UNTESTED"
        val VERIFICATION_MAP = stringPreferencesKey("verification_status_map")
    }

    val settingsFlow: Flow<AppSettings> = context.remoteDataStore.data.map { prefs ->
        val profile = RemoteProfile.fromId(prefs[Keys.PROFILE_ID])
        AppSettings(
            selectedProfile = profile,
            customCarrierHz = prefs[Keys.CUSTOM_CARRIER_HZ] ?: profile.defaultCarrierHz,
            useAutoCarrierFrequency = prefs[Keys.AUTO_CARRIER] ?: true,
            repeatCount = prefs[Keys.REPEAT_COUNT] ?: 0,
            defaultTempC = prefs[Keys.DEFAULT_TEMP_C] ?: 24,
            defaultMode = enumOrDefault(prefs[Keys.DEFAULT_MODE], AcMode.COOL),
            defaultFanSpeed = enumOrDefault(prefs[Keys.DEFAULT_FAN], FanSpeed.AUTO),
            minTempC = prefs[Keys.MIN_TEMP_C] ?: profile.defaultMinTempC,
            maxTempC = prefs[Keys.MAX_TEMP_C] ?: profile.defaultMaxTempC,
            heatSupported = prefs[Keys.HEAT_SUPPORTED] ?: profile.supportsHeatDefault,
            tempUnit = enumOrDefault(prefs[Keys.TEMP_UNIT], TempUnit.CELSIUS),
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            buttonSoundEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
            confirmAdvancedActions = prefs[Keys.CONFIRM_ADVANCED] ?: true,
            themeMode = enumOrDefault(prefs[Keys.THEME_MODE], AppThemeMode.DARK),
        )
    }

    val acStateFlow: Flow<AcState> = context.remoteDataStore.data.map { prefs ->
        val profile = RemoteProfile.fromId(prefs[Keys.PROFILE_ID])
        val minT = prefs[Keys.MIN_TEMP_C] ?: profile.defaultMinTempC
        val maxT = prefs[Keys.MAX_TEMP_C] ?: profile.defaultMaxTempC
        val rawTemp = prefs[Keys.AC_TEMP_C] ?: prefs[Keys.DEFAULT_TEMP_C] ?: 24
        AcState(
            isPowerOn = prefs[Keys.AC_POWER] ?: false,
            targetTempC = rawTemp.coerceIn(minT, maxT),
            mode = enumOrDefault(prefs[Keys.AC_MODE], AcMode.COOL),
            fanSpeed = enumOrDefault(prefs[Keys.AC_FAN], FanSpeed.AUTO),
            swingVertical = prefs[Keys.AC_SWING_V] ?: false,
            swingHorizontal = prefs[Keys.AC_SWING_H] ?: false,
            turboEnabled = prefs[Keys.AC_TURBO] ?: false,
            ecoEnabled = prefs[Keys.AC_ECO] ?: false,
            sleepEnabled = prefs[Keys.AC_SLEEP] ?: false,
            ledDisplayOn = prefs[Keys.AC_LED_DISPLAY] ?: true,
            iFeelEnabled = prefs[Keys.AC_I_FEEL] ?: false,
            selfCleanEnabled = prefs[Keys.AC_SELF_CLEAN] ?: false,
            minTempC = minT,
            maxTempC = maxT,
            heatSupported = prefs[Keys.HEAT_SUPPORTED] ?: profile.supportsHeatDefault,
        )
    }

    val verificationStatusFlow: Flow<Map<String, VerificationStatus>> =
        context.remoteDataStore.data.map { prefs ->
            val raw = prefs[Keys.VERIFICATION_MAP].orEmpty()
            if (raw.isBlank()) {
                emptyMap()
            } else {
                raw.split("|").mapNotNull { entry ->
                    val parts = entry.split(":")
                    if (parts.size == 2) {
                        parts[0] to enumOrDefault(parts[1], VerificationStatus.UNTESTED)
                    } else null
                }.toMap()
            }
        }

    suspend fun saveSettings(settings: AppSettings) {
        context.remoteDataStore.edit { prefs ->
            prefs[Keys.PROFILE_ID] = settings.selectedProfile.id
            prefs[Keys.CUSTOM_CARRIER_HZ] = settings.customCarrierHz
            prefs[Keys.AUTO_CARRIER] = settings.useAutoCarrierFrequency
            prefs[Keys.REPEAT_COUNT] = settings.repeatCount.coerceIn(0, 3)
            prefs[Keys.DEFAULT_TEMP_C] = settings.defaultTempC.coerceIn(settings.minTempC, settings.maxTempC)
            prefs[Keys.DEFAULT_MODE] = settings.defaultMode.name
            prefs[Keys.DEFAULT_FAN] = settings.defaultFanSpeed.name
            prefs[Keys.MIN_TEMP_C] = settings.minTempC
            prefs[Keys.MAX_TEMP_C] = settings.maxTempC
            prefs[Keys.HEAT_SUPPORTED] = settings.heatSupported
            prefs[Keys.TEMP_UNIT] = settings.tempUnit.name
            prefs[Keys.HAPTIC_ENABLED] = settings.hapticFeedbackEnabled
            prefs[Keys.SOUND_ENABLED] = settings.buttonSoundEnabled
            prefs[Keys.CONFIRM_ADVANCED] = settings.confirmAdvancedActions
            prefs[Keys.THEME_MODE] = settings.themeMode.name
        }
    }

    suspend fun saveAcState(state: AcState) {
        context.remoteDataStore.edit { prefs ->
            prefs[Keys.AC_POWER] = state.isPowerOn
            prefs[Keys.AC_TEMP_C] = state.targetTempC
            prefs[Keys.AC_MODE] = state.mode.name
            prefs[Keys.AC_FAN] = state.fanSpeed.name
            prefs[Keys.AC_SWING_V] = state.swingVertical
            prefs[Keys.AC_SWING_H] = state.swingHorizontal
            prefs[Keys.AC_TURBO] = state.turboEnabled
            prefs[Keys.AC_ECO] = state.ecoEnabled
            prefs[Keys.AC_SLEEP] = state.sleepEnabled
            prefs[Keys.AC_LED_DISPLAY] = state.ledDisplayOn
            prefs[Keys.AC_I_FEEL] = state.iFeelEnabled
            prefs[Keys.AC_SELF_CLEAN] = state.selfCleanEnabled
        }
    }

    suspend fun saveVerificationMap(map: Map<String, VerificationStatus>) {
        context.remoteDataStore.edit { prefs ->
            prefs[Keys.VERIFICATION_MAP] =
                map.entries.joinToString("|") { "${it.key}:${it.value.name}" }
        }
    }

    suspend fun clearAll() {
        context.remoteDataStore.edit { it.clear() }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(raw)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
