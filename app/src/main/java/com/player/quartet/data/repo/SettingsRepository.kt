package com.player.quartet.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.player.quartet.playback.RepeatMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

data class PlaybackSnapshot(
    val queueSongIds: List<Long> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
)

interface SettingsRepository {
    fun observeSnapshot(): Flow<PlaybackSnapshot>
    suspend fun getSnapshot(): PlaybackSnapshot
    suspend fun saveSnapshot(snapshot: PlaybackSnapshot)
    suspend fun savePlaybackModes(shuffle: Boolean, repeatMode: RepeatMode)
}

class DefaultSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override fun observeSnapshot(): Flow<PlaybackSnapshot> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val rawIds = prefs[KEY_QUEUE_SONG_IDS].orEmpty()
            val queueIds = if (rawIds.isBlank()) {
                emptyList()
            } else {
                rawIds.split(',').mapNotNull { it.trim().toLongOrNull() }
            }
            val rawRepeat = prefs[KEY_REPEAT_MODE]
            val repeatMode = RepeatMode.entries.firstOrNull { it.name == rawRepeat }
                ?: RepeatMode.OFF
            PlaybackSnapshot(
                queueSongIds = queueIds,
                currentIndex = (prefs[KEY_CURRENT_INDEX] ?: 0).coerceAtLeast(0),
                positionMs = (prefs[KEY_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                shuffle = prefs[KEY_SHUFFLE] ?: false,
                repeatMode = repeatMode,
            )
        }

    override suspend fun getSnapshot(): PlaybackSnapshot = observeSnapshot().first()

    override suspend fun saveSnapshot(snapshot: PlaybackSnapshot) {
        dataStore.edit { prefs ->
            prefs[KEY_QUEUE_SONG_IDS] = snapshot.queueSongIds.joinToString(",")
            prefs[KEY_CURRENT_INDEX] = snapshot.currentIndex.coerceAtLeast(0)
            prefs[KEY_POSITION_MS] = snapshot.positionMs.coerceAtLeast(0L)
            prefs[KEY_SHUFFLE] = snapshot.shuffle
            prefs[KEY_REPEAT_MODE] = snapshot.repeatMode.name
        }
    }

    override suspend fun savePlaybackModes(shuffle: Boolean, repeatMode: RepeatMode) {
        dataStore.edit { prefs ->
            prefs[KEY_SHUFFLE] = shuffle
            prefs[KEY_REPEAT_MODE] = repeatMode.name
        }
    }

    companion object {
        private const val DATASTORE_FILE_NAME = "quartet_playback_settings"

        private val KEY_QUEUE_SONG_IDS = stringPreferencesKey("queue_song_ids")
        private val KEY_CURRENT_INDEX = intPreferencesKey("current_index")
        private val KEY_POSITION_MS = longPreferencesKey("position_ms")
        private val KEY_SHUFFLE = booleanPreferencesKey("shuffle")
        private val KEY_REPEAT_MODE = stringPreferencesKey("repeat_mode")

        fun create(context: Context): DefaultSettingsRepository {
            val appContext = context.applicationContext
            val store = PreferenceDataStoreFactory.create(
                produceFile = { appContext.preferencesDataStoreFile(DATASTORE_FILE_NAME) },
            )
            return DefaultSettingsRepository(store)
        }
    }
}
