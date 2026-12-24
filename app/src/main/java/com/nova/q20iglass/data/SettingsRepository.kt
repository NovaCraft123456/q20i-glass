package com.nova.q20iglass.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nova.q20iglass.audio.ReverbPreset
import com.nova.q20iglass.audio.StereoMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.q20iDataStore by preferencesDataStore(name = "q20i_glass_settings")

data class AppSettings(
    // Appearance
    val themeIndex: Int = 0,
    val accentIndex: Int = 0,
    val glassOpacity: Float = 0.85f,
    val glowIntensity: Float = 0.70f,
    val animationSpeed: Int = 1, // 0 = Slow, 1 = Normal, 2 = Fast
    val autoRotate: Boolean = true,
    val fingerRotation: Boolean = true,

    // Audio DSP (local preview rack)
    val stereoMode: StereoMode = StereoMode.STEREO,
    val reverbEnabled: Boolean = false,
    val reverbPreset: ReverbPreset = ReverbPreset.STUDIO,
    val roomSize: Float = ReverbPreset.STUDIO.roomSize,
    val wetMix: Float = ReverbPreset.STUDIO.mix,
    val dryMix: Float = 1f,
    val decay: Float = ReverbPreset.STUDIO.decay,
    val damping: Float = ReverbPreset.STUDIO.damping,
    val soundBoosterDb: Float = 0f,
    val limiterEnabled: Boolean = true,
    val eqPresetName: String = PresetRepository.DEFAULT_PRESET_NAME,
    val customEqBands: List<Float> = List(8) { 0f },

    // Advanced
    val connectionPopup: Boolean = true,
    val hapticFeedback: Boolean = true,
    val lowIdleActivity: Boolean = false,
    val batteryDisplay: Boolean = true
)

class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext

    val settings: Flow<AppSettings> = appContext.q20iDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toAppSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        appContext.q20iDataStore.edit { prefs ->
            val current = prefs.toAppSettings()
            val next = transform(current).sanitized()
            prefs.write(next)
        }
    }

    suspend fun resetToDefaults() {
        appContext.q20iDataStore.edit { prefs -> prefs.clear() }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val presetName = this[Keys.REVERB_PRESET] ?: ReverbPreset.STUDIO.name
        val preset = ReverbPreset.entries.firstOrNull { it.name == presetName } ?: ReverbPreset.STUDIO
        val eqName = this[Keys.EQ_PRESET]?.takeIf { PresetRepository.isKnown(it) }
            ?: PresetRepository.DEFAULT_PRESET_NAME
        val custom = this[Keys.CUSTOM_EQ]
            ?.split(',')
            ?.mapNotNull { it.trim().toFloatOrNull() }
            ?.takeIf { it.size == 8 }
            ?: List(8) { 0f }
        return AppSettings(
            themeIndex = this[Keys.THEME_INDEX] ?: 0,
            accentIndex = this[Keys.ACCENT_INDEX] ?: 0,
            glassOpacity = this[Keys.GLASS_OPACITY] ?: 0.85f,
            glowIntensity = this[Keys.GLOW_INTENSITY] ?: 0.70f,
            animationSpeed = this[Keys.ANIMATION_SPEED] ?: 1,
            autoRotate = this[Keys.AUTO_ROTATE] ?: true,
            fingerRotation = this[Keys.FINGER_ROTATION] ?: true,
            stereoMode = this[Keys.STEREO_MODE]?.let { name ->
                StereoMode.entries.firstOrNull { it.name == name }
            } ?: StereoMode.STEREO,
            reverbEnabled = this[Keys.REVERB_ENABLED] ?: false,
            reverbPreset = preset,
            roomSize = this[Keys.ROOM_SIZE] ?: preset.roomSize,
            wetMix = this[Keys.WET_MIX] ?: preset.mix,
            dryMix = this[Keys.DRY_MIX] ?: 1f,
            decay = this[Keys.DECAY] ?: preset.decay,
            damping = this[Keys.DAMPING] ?: preset.damping,
            soundBoosterDb = this[Keys.SOUND_BOOSTER_DB] ?: 0f,
            limiterEnabled = this[Keys.LIMITER_ENABLED] ?: true,
            eqPresetName = eqName,
            customEqBands = custom,
            connectionPopup = this[Keys.CONNECTION_POPUP] ?: true,
            hapticFeedback = this[Keys.HAPTIC_FEEDBACK] ?: true,
            lowIdleActivity = this[Keys.LOW_IDLE_ACTIVITY] ?: false,
            batteryDisplay = this[Keys.BATTERY_DISPLAY] ?: true
        ).sanitized()
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[Keys.THEME_INDEX] = s.themeIndex
        this[Keys.ACCENT_INDEX] = s.accentIndex
        this[Keys.GLASS_OPACITY] = s.glassOpacity
        this[Keys.GLOW_INTENSITY] = s.glowIntensity
        this[Keys.ANIMATION_SPEED] = s.animationSpeed
        this[Keys.AUTO_ROTATE] = s.autoRotate
        this[Keys.FINGER_ROTATION] = s.fingerRotation
        this[Keys.STEREO_MODE] = s.stereoMode.name
        this[Keys.REVERB_ENABLED] = s.reverbEnabled
        this[Keys.REVERB_PRESET] = s.reverbPreset.name
        this[Keys.ROOM_SIZE] = s.roomSize
        this[Keys.WET_MIX] = s.wetMix
        this[Keys.DRY_MIX] = s.dryMix
        this[Keys.DECAY] = s.decay
        this[Keys.DAMPING] = s.damping
        this[Keys.SOUND_BOOSTER_DB] = s.soundBoosterDb
        this[Keys.LIMITER_ENABLED] = s.limiterEnabled
        this[Keys.EQ_PRESET] = s.eqPresetName
        this[Keys.CUSTOM_EQ] = s.customEqBands.joinToString(",")
        this[Keys.CONNECTION_POPUP] = s.connectionPopup
        this[Keys.HAPTIC_FEEDBACK] = s.hapticFeedback
        this[Keys.LOW_IDLE_ACTIVITY] = s.lowIdleActivity
        this[Keys.BATTERY_DISPLAY] = s.batteryDisplay
    }

    private fun AppSettings.sanitized(): AppSettings {
        val safeEqName = eqPresetName.takeIf { PresetRepository.isKnown(it) }
            ?: PresetRepository.DEFAULT_PRESET_NAME
        val safeCustom = List(8) { i ->
            val v = customEqBands.getOrNull(i) ?: 0f
            (if (v.isFinite()) v else 0f).coerceIn(-12f, 12f)
        }
        return copy(
            themeIndex = themeIndex.coerceIn(0, 3),
            accentIndex = accentIndex.coerceIn(0, 5),
            glassOpacity = glassOpacity.takeIf { it.isFinite() }?.coerceIn(0.45f, 1f) ?: 0.85f,
            glowIntensity = glowIntensity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.70f,
            animationSpeed = animationSpeed.coerceIn(0, 2),
            roomSize = roomSize.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: reverbPreset.roomSize,
            wetMix = wetMix.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: reverbPreset.mix,
            dryMix = dryMix.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f,
            decay = decay.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.98f) ?: reverbPreset.decay,
            damping = damping.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: reverbPreset.damping,
            soundBoosterDb = soundBoosterDb.takeIf { it.isFinite() }?.coerceIn(-6f, 6f) ?: 0f,
            eqPresetName = safeEqName,
            customEqBands = safeCustom
        )
    }

    private object Keys {
        val THEME_INDEX = intPreferencesKey("theme_index")
        val ACCENT_INDEX = intPreferencesKey("accent_index")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val ANIMATION_SPEED = intPreferencesKey("animation_speed")
        val AUTO_ROTATE = booleanPreferencesKey("auto_rotate")
        val FINGER_ROTATION = booleanPreferencesKey("finger_rotation")
        val STEREO_MODE = stringPreferencesKey("stereo_mode")
        val REVERB_ENABLED = booleanPreferencesKey("reverb_enabled")
        val REVERB_PRESET = stringPreferencesKey("reverb_preset")
        val ROOM_SIZE = floatPreferencesKey("room_size")
        val WET_MIX = floatPreferencesKey("wet_mix")
        val DRY_MIX = floatPreferencesKey("dry_mix")
        val DECAY = floatPreferencesKey("decay")
        val DAMPING = floatPreferencesKey("damping")
        val SOUND_BOOSTER_DB = floatPreferencesKey("sound_booster_db")
        val LIMITER_ENABLED = booleanPreferencesKey("limiter_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val CUSTOM_EQ = stringPreferencesKey("custom_eq")
        val CONNECTION_POPUP = booleanPreferencesKey("connection_popup")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val LOW_IDLE_ACTIVITY = booleanPreferencesKey("low_idle_activity")
        val BATTERY_DISPLAY = booleanPreferencesKey("battery_display")
    }
}
