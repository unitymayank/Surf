package com.surf.music.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.EqualizerState
import com.surf.music.core.model.LyricsStyle
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.SkinType
import com.surf.music.core.model.ThemeMode
import com.surf.music.core.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.surfDataStore: DataStore<Preferences> by preferencesDataStore(name = "surf_settings")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    private val settingsKey = stringPreferencesKey("app_settings_json")

    val settings: Flow<AppSettings> = context.surfDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            val raw = prefs[settingsKey] ?: return@map AppSettings()
            runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
        }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.surfDataStore.edit { prefs ->
            val existing = prefs[settingsKey]
                ?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }
                ?: AppSettings()
            val updated = transform(existing)
            prefs[settingsKey] = json.encodeToString(updated)
        }
    }

    suspend fun setSelectedExperience(experience: PlayerExperience) = update { it.copy(selectedExperience = experience) }
    suspend fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }
    suspend fun setSkinType(skin: SkinType) = update { it.copy(skinType = skin) }
    suspend fun setLyricsStyle(style: LyricsStyle) = update { it.copy(lyricsStyle = style) }
    suspend fun setVisualizerStyle(style: VisualizerStyle) = update { it.copy(visualizerStyle = style) }
    suspend fun setEqualizer(eq: EqualizerState) = update { it.copy(equalizer = eq) }
    suspend fun setCrossfadeSeconds(seconds: Float) = update { it.copy(crossfadeSeconds = seconds.coerceIn(0f, 12f)) }
    suspend fun setSponsorBlockEnabled(enabled: Boolean) = update { it.copy(sponsorBlockEnabled = enabled) }

    suspend fun exportBackupJson(): String {
        val current = current()
        return prettyJson.encodeToString(current)
    }

    suspend fun importBackupJson(rawJson: String): Result<AppSettings> = runCatching {
        require(rawJson.length <= MAX_BACKUP_JSON_CHARS) { "Backup JSON exceeds maximum allowed size" }
        val decoded = json.decodeFromString<AppSettings>(rawJson)
        val sanitizedEq = decoded.equalizer.copy(
            preampDb = safeFloat(decoded.equalizer.preampDb, -12f, 12f, 0f),
            bassBoostStrength = safeFloat(decoded.equalizer.bassBoostStrength, 0f, 1f, 0f),
            virtualizerStrength = safeFloat(decoded.equalizer.virtualizerStrength, 0f, 1f, 0f),
            balance = safeFloat(decoded.equalizer.balance, -1f, 1f, 0f),
            bands = decoded.equalizer.bands.map { band ->
                band.copy(gainDb = safeFloat(band.gainDb, -12f, 12f, 0f))
            }
        )
        val sanitized = decoded.copy(
            crossfadeSeconds = safeFloat(decoded.crossfadeSeconds, 0f, 12f, 0f),
            replayGainPreampDb = safeFloat(decoded.replayGainPreampDb, -12f, 12f, 0f),
            cacheSizeMb = decoded.cacheSizeMb.coerceIn(64, 4096),
            equalizer = sanitizedEq
        )
        context.surfDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(sanitized)
        }
        sanitized
    }

    private fun safeFloat(value: Float, min: Float, max: Float, fallback: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else fallback

    companion object {
        private const val MAX_BACKUP_JSON_CHARS = 256_000
    }
}
