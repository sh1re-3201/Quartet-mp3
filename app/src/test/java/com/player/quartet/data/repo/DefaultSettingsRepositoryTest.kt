package com.player.quartet.data.repo

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.player.quartet.playback.RepeatMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun defaultSnapshot_returnsEmptyQueueZeroPositionAndDefaultModes() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("default_playback.preferences_pb") },
        )
        val repository = DefaultSettingsRepository(dataStore)

        val snapshot = repository.getSnapshot()

        assertTrue(snapshot.queueSongIds.isEmpty())
        assertEquals(0, snapshot.currentIndex)
        assertEquals(0L, snapshot.positionMs)
        assertFalse(snapshot.shuffle)
        assertEquals(RepeatMode.OFF, snapshot.repeatMode)
    }

    @Test
    fun saveSnapshot_persistsExactQueueOrderIndexPositionShuffleAndRepeatMode() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("snapshot_playback.preferences_pb") },
        )
        val repository = DefaultSettingsRepository(dataStore)
        val expected = PlaybackSnapshot(
            queueSongIds = listOf(30L, 10L, 20L),
            currentIndex = 2,
            positionMs = 84_500L,
            shuffle = true,
            repeatMode = RepeatMode.ONE,
        )

        repository.saveSnapshot(expected)

        assertEquals(expected, repository.getSnapshot())
    }

    @Test
    fun savePlaybackModes_updatesModesWithoutOverwritingSavedQueue() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("modes_playback.preferences_pb") },
        )
        val repository = DefaultSettingsRepository(dataStore)
        val initial = PlaybackSnapshot(
            queueSongIds = listOf(5L, 8L, 13L),
            currentIndex = 1,
            positionMs = 42_000L,
            shuffle = false,
            repeatMode = RepeatMode.OFF,
        )
        repository.saveSnapshot(initial)

        repository.savePlaybackModes(shuffle = true, repeatMode = RepeatMode.ALL)

        assertEquals(
            initial.copy(shuffle = true, repeatMode = RepeatMode.ALL),
            repository.getSnapshot(),
        )
    }

    @Test
    fun saveSnapshot_clampsNegativeIndexAndPositionToZero() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("clamped_playback.preferences_pb") },
        )
        val repository = DefaultSettingsRepository(dataStore)

        repository.saveSnapshot(
            PlaybackSnapshot(
                queueSongIds = listOf(1L, 2L),
                currentIndex = -4,
                positionMs = -250L,
            ),
        )

        val saved = repository.getSnapshot()
        assertEquals(0, saved.currentIndex)
        assertEquals(0L, saved.positionMs)
    }

    @Test
    fun malformedQueueIds_normalizesIndexAndPositionToZero() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("malformed_playback.preferences_pb") },
        )
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("queue_song_ids")] = "abc, ,xyz"
            prefs[intPreferencesKey("current_index")] = 3
            prefs[longPreferencesKey("position_ms")] = 19_000L
        }
        val repository = DefaultSettingsRepository(dataStore)

        val snapshot = repository.getSnapshot()
        assertTrue(snapshot.queueSongIds.isEmpty())
        assertEquals(0, snapshot.currentIndex)
        assertEquals(0L, snapshot.positionMs)
    }
}
