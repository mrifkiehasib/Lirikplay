package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lirikPlayPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirikplay_settings",
)

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    DARK("Mode Gelap"),
    LIGHT("Mode Terang"),
    ;

    fun next(): ThemeMode = when (this) {
        SYSTEM -> DARK
        DARK -> LIGHT
        LIGHT -> SYSTEM
    }
}

enum class EqualizerPreset(
    val label: String,
    val bandOffsetsMb: List<Int>,
) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0)),
    POP("Pop", listOf(-150, 250, 450, 200, -150)),
    ROCK("Rock", listOf(450, 250, -150, 300, 500)),
    JAZZ("Jazz", listOf(300, 150, -150, 250, 400)),
    CLASSICAL("Klasik", listOf(400, 250, -100, 350, 450)),
    BASS_HEAVY("Bass Boost", listOf(650, 400, 0, -100, 150)),
    VOCAL("Vokal", listOf(-200, 100, 450, 350, 100)),
    ELECTRONIC("Elektronik", listOf(500, 300, 50, 250, 500)),
    CUSTOM("Kustom", listOf(0, 0, 0, 0, 0)),
}

data class EqualizerSettings(
    val enabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands_mb")
        val EQ_BASS = intPreferencesKey("eq_bass_strength")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer_strength")
    }

    val themeMode: Flow<ThemeMode> = context.lirikPlayPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        runCatching { ThemeMode.valueOf(raw ?: "") }.getOrDefault(ThemeMode.SYSTEM)
    }

    val equalizerSettings: Flow<EqualizerSettings> = context.lirikPlayPrefsDataStore.data.map { prefs ->
        val presetName = prefs[Keys.EQ_PRESET]
        val preset = runCatching { EqualizerPreset.valueOf(presetName ?: "") }
            .getOrDefault(EqualizerPreset.FLAT)
        val bandsRaw = prefs[Keys.EQ_BANDS]
        val parsedBands = bandsRaw?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: preset.bandOffsetsMb

        EqualizerSettings(
            enabled = prefs[Keys.EQ_ENABLED] ?: false,
            preset = preset,
            bandLevelsMb = parsedBands,
            bassBoostStrength = (prefs[Keys.EQ_BASS] ?: 0).coerceIn(0, 1000),
            virtualizerStrength = (prefs[Keys.EQ_VIRTUALIZER] ?: 0).coerceIn(0, 1000),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.lirikPlayPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveEqualizerSettings(settings: EqualizerSettings) {
        context.lirikPlayPrefsDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = settings.enabled
            prefs[Keys.EQ_PRESET] = settings.preset.name
            prefs[Keys.EQ_BANDS] = settings.bandLevelsMb.joinToString(",")
            prefs[Keys.EQ_BASS] = settings.bassBoostStrength.coerceIn(0, 1000)
            prefs[Keys.EQ_VIRTUALIZER] = settings.virtualizerStrength.coerceIn(0, 1000)
        }
    }
}
