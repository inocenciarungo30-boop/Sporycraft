package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioQualityOption
import com.example.model.EqPreset
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.audioPrefsDataStore by preferencesDataStore(name = "sonora_audio_prefs")

data class AudioSettingsSnapshot(
    val preset: EqPreset = EqPreset.FLAT,
    val bandLevelsMillibels: List<Int> = EqPreset.FLAT.bandLevelsMillibels,
    val bassBoostStrength: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val crossfadeSeconds: Int = 0
)

class AudioPreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val PRESET = stringPreferencesKey("eq_preset")
        val BANDS = stringPreferencesKey("eq_bands")
        val BASS = intPreferencesKey("bass_boost")
        val SPEED = floatPreferencesKey("playback_speed")
        val CROSSFADE = intPreferencesKey("crossfade_seconds")
        val DISPLAY_NAME = stringPreferencesKey("profile_display_name")
        val PREFERRED_GENRE = stringPreferencesKey("profile_preferred_genre")
        val TOTAL_SECONDS = longPreferencesKey("stats_total_seconds")
        val TRACKS_PLAYED = longPreferencesKey("stats_tracks_played")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_delim")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode_enabled")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality_option")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val NORMALIZE_VOLUME = booleanPreferencesKey("normalize_volume")
    }

    val settingsFlow: Flow<AudioSettingsSnapshot> = appContext.audioPrefsDataStore.data.map { prefs ->
        val preset = EqPreset.fromRaw(prefs[Keys.PRESET])
        val bands = prefs[Keys.BANDS]
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: preset.bandLevelsMillibels
        val bass = prefs[Keys.BASS] ?: preset.bassBoostStrength
        val speed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
        val crossfade = (prefs[Keys.CROSSFADE] ?: 0).coerceIn(0, 12)
        AudioSettingsSnapshot(
            preset = preset,
            bandLevelsMillibels = bands,
            bassBoostStrength = bass.coerceIn(0, 1000),
            playbackSpeed = speed,
            crossfadeSeconds = crossfade
        )
    }

    val userProfileFlow: Flow<UserProfile> = appContext.audioPrefsDataStore.data.map { prefs ->
        val preset = EqPreset.fromRaw(prefs[Keys.PRESET])
        val bands = prefs[Keys.BANDS]
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?.takeIf { it.size == 5 }
            ?: preset.bandLevelsMillibels.map { it.toLong() }
        val bass = (prefs[Keys.BASS] ?: preset.bassBoostStrength).coerceIn(0, 1000).toLong()
        val speed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f).toDouble()
        val crossfade = (prefs[Keys.CROSSFADE] ?: 0).coerceIn(0, 12)
        UserProfile(
            displayName = prefs[Keys.DISPLAY_NAME]?.ifBlank { null } ?: "Ouvinte Spotycraft",
            photoUrl = null,
            preferredGenre = prefs[Keys.PREFERRED_GENRE]?.ifBlank { null } ?: "Tudo",
            eqPreset = preset.name,
            eqBands = bands,
            bassBoostStrength = bass,
            playbackSpeed = speed,
            crossfadeSeconds = crossfade,
            isOfflineMode = prefs[Keys.OFFLINE_MODE] ?: false,
            audioQuality = AudioQualityOption.fromRaw(prefs[Keys.AUDIO_QUALITY]).name,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
            normalizeVolume = prefs[Keys.NORMALIZE_VOLUME] ?: false,
            totalListeningSeconds = prefs[Keys.TOTAL_SECONDS] ?: 0L,
            tracksPlayedCount = prefs[Keys.TRACKS_PLAYED] ?: 0L
        )
    }

    val recentSearchesFlow: Flow<List<String>> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.RECENT_SEARCHES]
            ?.split("\u001F")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    }

    suspend fun saveEqualizer(
        preset: EqPreset,
        bandLevelsMillibels: List<Int>,
        bassBoostStrength: Int
    ) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.PRESET] = preset.name
            prefs[Keys.BANDS] = bandLevelsMillibels.joinToString(",")
            prefs[Keys.BASS] = bassBoostStrength.coerceIn(0, 1000)
        }
    }

    suspend fun saveSpeed(speed: Float) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.SPEED] = speed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun saveCrossfade(seconds: Int) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.CROSSFADE] = seconds.coerceIn(0, 12)
        }
    }

    suspend fun saveOfflineMode(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.OFFLINE_MODE] = enabled
        }
    }

    suspend fun saveAudioQuality(quality: AudioQualityOption) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.AUDIO_QUALITY] = quality.name
        }
    }

    suspend fun saveWifiOnlyDownloads(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.WIFI_ONLY_DOWNLOADS] = enabled
        }
    }

    suspend fun saveNormalizeVolume(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.NORMALIZE_VOLUME] = enabled
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace("\u001F", "").take(80)
        if (clean.length < 2) return
        appContext.audioPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("\u001F")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
                .orEmpty()
            val updated = (listOf(clean) + current).take(10)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("\u001F")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        appContext.audioPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("\u001F")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != query }
                .orEmpty()
            prefs[Keys.RECENT_SEARCHES] = current.joinToString("\u001F")
        }
    }

    suspend fun clearRecentSearches() {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }

    suspend fun saveProfilePreferences(displayName: String, preferredGenre: String) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim().take(80).ifBlank { "Ouvinte Spotycraft" }
            prefs[Keys.PREFERRED_GENRE] = preferredGenre.trim().take(40).ifBlank { "Tudo" }
        }
    }

    suspend fun recordPlaybackStat(secondsDelta: Long) {
        val safeDelta = secondsDelta.coerceIn(0L, 36000L)
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.TOTAL_SECONDS] = (prefs[Keys.TOTAL_SECONDS] ?: 0L) + safeDelta
            prefs[Keys.TRACKS_PLAYED] = (prefs[Keys.TRACKS_PLAYED] ?: 0L) + 1L
        }
    }
}

