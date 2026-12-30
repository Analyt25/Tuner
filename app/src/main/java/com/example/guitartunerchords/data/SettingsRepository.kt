package com.example.guitartunerchords.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.guitartunerchords.audio.AudioInputProfile
import com.example.guitartunerchords.piano.PianoKeyboard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore("guitar_settings")
enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class GuitarHeadstockStyle { CLASSIC, SIX_INLINE }
data class AppSettings(
    val a4: Double = 440.0, val tolerance: Int = 5, val flats: Boolean = false, val leftHanded: Boolean = false,
    val vibration: Boolean = true, val keepScreenOn: Boolean = false, val dynamicColors: Boolean = false,
    /** Legacy absolute threshold, retained only for migration from older installations. */
    val microphoneThreshold: Double = 0.008, val theme: ThemeMode = ThemeMode.SYSTEM,
    val sensitivity: Int = 50, val calibratedNoiseFloorDbfs: Double? = null,
    val audioProfile: AudioInputProfile = AudioInputProfile.AUTO, val agcEnabled: Boolean? = null,
    val guitarHeadstockStyle: GuitarHeadstockStyle = GuitarHeadstockStyle.CLASSIC,
    val pianoWhiteKeys: Int? = null
)
class SettingsRepository(private val context: Context) {
    private object Keys {
        val A4 = doublePreferencesKey("a4"); val TOLERANCE = intPreferencesKey("tolerance"); val FLATS = booleanPreferencesKey("flats"); val LEFT = booleanPreferencesKey("left"); val VIBRATION = booleanPreferencesKey("vibration"); val KEEP = booleanPreferencesKey("keep"); val DYNAMIC = booleanPreferencesKey("dynamic"); val THRESHOLD = doublePreferencesKey("threshold"); val THEME = intPreferencesKey("theme"); val SENSITIVITY = intPreferencesKey("sensitivity"); val NOISE_FLOOR = doublePreferencesKey("noise_floor_dbfs"); val PROFILE = intPreferencesKey("audio_profile"); val AGC = intPreferencesKey("agc"); val HEADSTOCK = intPreferencesKey("guitar_headstock")
        val PIANO_WHITE_KEYS = intPreferencesKey("piano_white_keys")
    }
    private fun validWhiteKeyCount(count: Int?) = count?.takeIf { it in PianoKeyboard.WHITE_KEY_COUNTS }
    private fun from(p: androidx.datastore.preferences.core.Preferences) = AppSettings(
        p[Keys.A4] ?: 440.0, p[Keys.TOLERANCE] ?: 5, p[Keys.FLATS] ?: false, p[Keys.LEFT] ?: false, p[Keys.VIBRATION] ?: true, p[Keys.KEEP] ?: false, p[Keys.DYNAMIC] ?: false, p[Keys.THRESHOLD] ?: 0.008, ThemeMode.entries.getOrElse(p[Keys.THEME] ?: 0) { ThemeMode.SYSTEM }, p[Keys.SENSITIVITY] ?: 50, p[Keys.NOISE_FLOOR], AudioInputProfile.entries.getOrElse(p[Keys.PROFILE] ?: 0) { AudioInputProfile.AUTO }, when (p[Keys.AGC] ?: -1) { 0 -> false; 1 -> true; else -> null }, GuitarHeadstockStyle.entries.getOrElse(p[Keys.HEADSTOCK] ?: 0) { GuitarHeadstockStyle.CLASSIC },
        pianoWhiteKeys = validWhiteKeyCount(p[Keys.PIANO_WHITE_KEYS])
    )
    val settings: Flow<AppSettings> = context.settingsStore.data.map(::from)
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { p ->
            val next = transform(from(p))
            p[Keys.A4]=next.a4; p[Keys.TOLERANCE]=next.tolerance; p[Keys.FLATS]=next.flats; p[Keys.LEFT]=next.leftHanded; p[Keys.VIBRATION]=next.vibration; p[Keys.KEEP]=next.keepScreenOn; p[Keys.DYNAMIC]=next.dynamicColors; p[Keys.THRESHOLD]=next.microphoneThreshold; p[Keys.THEME]=next.theme.ordinal; p[Keys.SENSITIVITY]=next.sensitivity.coerceIn(0, 100); p[Keys.PROFILE]=next.audioProfile.ordinal; p[Keys.AGC]=when(next.agcEnabled) { false -> 0; true -> 1; null -> -1 }; p[Keys.HEADSTOCK]=next.guitarHeadstockStyle.ordinal; if (next.calibratedNoiseFloorDbfs == null) p.remove(Keys.NOISE_FLOOR) else p[Keys.NOISE_FLOOR]=next.calibratedNoiseFloorDbfs
            val count = validWhiteKeyCount(next.pianoWhiteKeys)
            if (count == null) p.remove(Keys.PIANO_WHITE_KEYS) else p[Keys.PIANO_WHITE_KEYS] = count
        }
    }
}
