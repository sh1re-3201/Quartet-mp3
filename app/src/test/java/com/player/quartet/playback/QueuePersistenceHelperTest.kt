package com.player.quartet.playback

import android.net.TestUri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.data.repo.PlaybackSnapshot
import com.player.quartet.data.repo.SettingsRepository
import com.player.quartet.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class QueuePersistenceHelperTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mapper = MediaItemMapper(
        audioUriBuilder = { id -> TestUri("content://media/external/audio/media/$id") },
        artworkUriBuilder = { id -> if (id > 0L) TestUri("content://media/external/audio/albumart/$id") else null },
    )

    @Test
    fun attachToPlayer_restoresSavedQueueInPausedStateWithShuffleAndRepeat() = runTest {
        val songs = listOf(sampleSong(1L, "A"), sampleSong(2L, "B"), sampleSong(3L, "C"))
        val settings = FakeSettingsRepository(
            PlaybackSnapshot(
                queueSongIds = listOf(3L, 1L, 2L),
                currentIndex = 1,
                positionMs = 45_000L,
                shuffle = true,
                repeatMode = RepeatMode.ALL,
            ),
        )
        val fakePlayer = FakePlayerStateHolder()
        val helper = QueuePersistenceHelper(
            settingsRepository = settings,
            musicRepository = InMemoryMusicRepo(songs),
            mapper = mapper,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
            hasAudioPermission = { true },
        )

        helper.attachToPlayer(fakePlayer.proxy)

        assertFalse(fakePlayer.playWhenReady)
        assertTrue(fakePlayer.prepareCalled)
        assertTrue(fakePlayer.shuffleModeEnabled)
        assertEquals(Player.REPEAT_MODE_ALL, fakePlayer.repeatMode)
        assertEquals(listOf("3", "1", "2"), fakePlayer.items.map { it.mediaId })
        assertEquals(1, fakePlayer.startIndex)
        assertEquals(45_000L, fakePlayer.startPositionMs)
    }

    @Test
    fun attachToPlayer_skipsRestoreWhenPlayerAlreadyHasActiveQueue() = runTest {
        val songs = listOf(sampleSong(1L, "A"), sampleSong(2L, "B"))
        val settings = FakeSettingsRepository(
            PlaybackSnapshot(queueSongIds = listOf(2L, 1L), currentIndex = 0, positionMs = 10_000L),
        )
        val fakePlayer = FakePlayerStateHolder(items = mutableListOf(mapper.toMediaItem(songs[0])))
        val helper = QueuePersistenceHelper(
            settingsRepository = settings,
            musicRepository = InMemoryMusicRepo(songs),
            mapper = mapper,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
            hasAudioPermission = { true },
        )

        helper.attachToPlayer(fakePlayer.proxy)

        assertFalse(fakePlayer.prepareCalled)
        assertEquals(listOf("1"), fakePlayer.items.map { it.mediaId })
    }

    @Test
    fun loadResumptionItems_respectsAudioPermissionAndReturnsSavedQueue() = runTest {
        val songs = listOf(sampleSong(10L, "Ten"), sampleSong(20L, "Twenty"))
        val settings = FakeSettingsRepository(
            PlaybackSnapshot(
                queueSongIds = listOf(20L, 10L),
                currentIndex = 1,
                positionMs = 12_345L,
                shuffle = true,
                repeatMode = RepeatMode.ONE,
            ),
        )
        val fakePlayer = FakePlayerStateHolder()
        val deniedHelper = QueuePersistenceHelper(
            settingsRepository = settings,
            musicRepository = InMemoryMusicRepo(songs),
            mapper = mapper,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
            hasAudioPermission = { false },
        )
        assertNull(deniedHelper.loadResumptionItems(fakePlayer.proxy))

        val grantedHelper = QueuePersistenceHelper(
            settingsRepository = settings,
            musicRepository = InMemoryMusicRepo(songs),
            mapper = mapper,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
            hasAudioPermission = { true },
        )
        val resumed = grantedHelper.loadResumptionItems(fakePlayer.proxy)
        assertNotNull(resumed)
        assertEquals(listOf("20", "10"), resumed?.mediaItems?.map { it.mediaId })
        assertEquals(1, resumed?.startIndex)
        assertEquals(12_345L, resumed?.startPositionMs)
    }

    private class InMemoryMusicRepo(songs: List<Song>) : MusicRepository {
        private val flow = MutableStateFlow(songs)
        override fun observeSongs(): Flow<List<Song>> = flow
        override suspend fun getSongs(): List<Song> = flow.value
    }

    private class FakeSettingsRepository(initial: PlaybackSnapshot) : SettingsRepository {
        private val snapshot = MutableStateFlow(initial)
        override fun observeSnapshot(): Flow<PlaybackSnapshot> = snapshot
        override suspend fun getSnapshot(): PlaybackSnapshot = snapshot.value
        override suspend fun saveSnapshot(snapshot: PlaybackSnapshot) { this.snapshot.value = snapshot }
        override suspend fun savePlaybackModes(shuffle: Boolean, repeatMode: RepeatMode) {
            snapshot.value = snapshot.value.copy(shuffle = shuffle, repeatMode = repeatMode)
        }
    }

    private class FakePlayerStateHolder(
        var items: MutableList<MediaItem> = mutableListOf(),
    ) {
        var playWhenReady = true
        var prepareCalled = false
        var shuffleModeEnabled = false
        var repeatMode = Player.REPEAT_MODE_OFF
        var startIndex = -1
        var startPositionMs = -1L

        val proxy: Player = Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "addListener", "removeListener" -> null
                "getMediaItemCount" -> items.size
                "getMediaItemAt" -> items[args!![0] as Int]
                "setShuffleModeEnabled" -> { shuffleModeEnabled = args!![0] as Boolean; null }
                "getShuffleModeEnabled" -> shuffleModeEnabled
                "setRepeatMode" -> { repeatMode = args!![0] as Int; null }
                "getRepeatMode" -> repeatMode
                "setPlayWhenReady" -> { playWhenReady = args!![0] as Boolean; null }
                "getPlayWhenReady" -> playWhenReady
                "prepare" -> { prepareCalled = true; null }
                "setMediaItems" -> {
                    @Suppress("UNCHECKED_CAST")
                    items = (args!![0] as List<MediaItem>).toMutableList()
                    if (args.size >= 3) {
                        startIndex = args[1] as Int
                        startPositionMs = args[2] as Long
                    }
                    null
                }
                else -> defaultPrimitiveValue(method.returnType)
            }
        } as Player

        private fun defaultPrimitiveValue(type: Class<*>): Any? = when (type) {
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Float::class.javaPrimitiveType -> 0f
            else -> null
        }
    }

    private fun sampleSong(id: Long, title: String) = Song(
        id, title, "Artist $id", "Album $id", id, 180_000L, TestUri("content://media/external/audio/media/$id"),
    )
}
