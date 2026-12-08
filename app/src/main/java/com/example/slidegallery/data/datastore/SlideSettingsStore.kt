package com.example.slidegallery.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.slidegallery.data.model.SlideInterval
import com.example.slidegallery.data.model.SlideSettings
import com.example.slidegallery.data.model.SlideTransition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.slideDataStore: DataStore<Preferences> by preferencesDataStore(name = "slide_settings")

/**
 * 幻灯片设置的持久化。
 * 播放页每次改动都会写回，下次启动自动恢复上次设置。
 */
class SlideSettingsStore(private val context: Context) {

    private object Keys {
        val INTERVAL_SECONDS = intPreferencesKey("interval_seconds")
        val TRANSITION = stringPreferencesKey("transition")
        val LOOP = booleanPreferencesKey("loop")
        val MUSIC_URI = stringPreferencesKey("music_uri")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
    }

    val settings: Flow<SlideSettings> = context.slideDataStore.data.map { prefs ->
        SlideSettings(
            interval = SlideInterval.fromSeconds(prefs[Keys.INTERVAL_SECONDS] ?: 3),
            transition = runCatching {
                SlideTransition.valueOf(
                    prefs[Keys.TRANSITION] ?: SlideTransition.FADE.name
                )
            }.getOrDefault(SlideTransition.FADE),
            loop = prefs[Keys.LOOP] ?: true,
            musicUri = prefs[Keys.MUSIC_URI]?.takeIf { it.isNotBlank() },
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: false,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.8f
        )
    }

    val gridColumns: Flow<Int> = context.slideDataStore.data.map { prefs ->
        prefs[Keys.GRID_COLUMNS] ?: DEFAULT_COLUMNS
    }

    suspend fun saveSettings(settings: SlideSettings) {
        context.slideDataStore.edit { prefs ->
            prefs[Keys.INTERVAL_SECONDS] = settings.interval.seconds
            prefs[Keys.TRANSITION] = settings.transition.name
            prefs[Keys.LOOP] = settings.loop
            prefs[Keys.MUSIC_URI] = settings.musicUri.orEmpty()
            prefs[Keys.MUSIC_ENABLED] = settings.musicEnabled
            prefs[Keys.MUSIC_VOLUME] = settings.musicVolume
        }
    }

    suspend fun saveGridColumns(columns: Int) {
        context.slideDataStore.edit { prefs ->
            prefs[Keys.GRID_COLUMNS] = columns.coerceIn(3, 5)
        }
    }

    companion object {
        const val DEFAULT_COLUMNS = 4
    }
}
