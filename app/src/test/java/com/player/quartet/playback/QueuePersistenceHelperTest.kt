@file:kotlin.OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.player.quartet.playback

import android.net.TestUri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.data.repo.PlaybackSnapshot
import com.player.quartet.data.repo.SettingsRepository
import com.player.quartet.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(UnstableApi::class)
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
            PlaybackSnapshot(listOf(3L, 1L, 2L), 1, 45_000L, shuffle = true, repeatMode = RepeatMode.ALL),
        )
        val fakePlayer = FakePlayerStateHolder()
        val helper = QueuePersistenceHelper(settings, InMemoryMusicRepo(songs), mapper, backgroundScope, { true })

        helper.attachToPlayer(fakePlayer.proxy)
        runCurrent()

        assertTrue(fakePlayer.listenerCount > 0)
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
        val settings = FakeSettingsRepository(PlaybackSnapshot(listOf(2L, 1L), 0, 10_000L))
        val fakePlayer = FakePlayerStateHolder(items = mutableListOf(mapper.toMediaItem(songs[0])))
        val helper = QueuePersistenceHelper(settings, InMemoryMusicRepo(songs), mapper, backgroundScope, { true })

        helper.attachToPlayer(fakePlayer.proxy)
        runCurrent()

        assertFalse(fakePlayer.prepareCalled)
        assertEquals(listOf("1"), fakePlayer.items.map { it.mediaId })
    }

    @Test
    fun earlyPlaybackDuringAsyncRestore_savesNewQueueCheckpointsAndIsNotOverwritten() = runTest {
        val s1 = sampleSong(1L, "Old")
        val s2 = sampleSong(2L, "New")
        val songsGate = CompletableDeferred<List<Song>>()
        val settings = FakeSettingsRepository(PlaybackSnapshot(listOf(1L), 0, 15_000L))
        val fakePlayer = FakePlayerStateHolder()
        val helper = QueuePersistenceHelper(settings, SuspendingMusicRepo(songsGate), mapper, backgroundScope, { true })

        helper.attachToPlayer(fakePlayer.proxy)
        runCurrent()
        assertTrue(fakePlayer.listenerCount > 0)

        fakePlayer.items = mutableListOf(mapper.toMediaItem(s2))
        fakePlayer.isPlaying = true
        fakePlayer.currentPosition = 3_000L
        helper.handlePlayerEvents(fakePlayer.proxy, modesChanged = false, playbackChanged = true)
        runCurrent()

        assertEquals(listOf(2L), settings.getSnapshot().queueSongIds)
        assertEquals(3_000L, settings.getSnapshot().positionMs)

        // Verify periodic 5s checkpoint runs while playing
        fakePlayer.currentPosition = 8_000L
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(8_000L, settings.getSnapshot().positionMs)

        songsGate.complete(listOf(s1, s2))
        runCurrent()

        assertEquals(listOf("2"), fakePlayer.items.map { it.mediaId })
        assertEquals(listOf(2L), settings.getSnapshot().queueSongIds)
    }

    @Test
    fun loadResumptionItems_whenNotForPlayback_doesNotMutatePlayerModes() = runTest {
        val songs = listOf(sampleSong(10L, "Ten"), sampleSong(20L, "Twenty"))
        val settings = FakeSettingsRepository(
            PlaybackSnapshot(listOf(20L, 10L), 1, 12_345L, shuffle = true, repeatMode = RepeatMode.ONE),
        )
        val fakePlayer = FakePlayerStateHolder()
        val helper = QueuePersistenceHelper(settings, InMemoryMusicRepo(songs), mapper, backgroundScope, { true })

        val preview = helper.loadResumptionItems(fakePlayer.proxy, isForPlayback = false)
        assertNotNull(preview)
        assertFalse(fakePlayer.shuffleModeEnabled)
        assertEquals(Player.REPEAT_MODE_OFF, fakePlayer.repeatMode)

        val deniedHelper = QueuePersistenceHelper(settings, InMemoryMusicRepo(songs), mapper, backgroundScope, { false })
        assertNull(deniedHelper.loadResumptionItems(fakePlayer.proxy, isForPlayback = true))
    }

    @Test
    fun flushSnapshot_consecutiveCallsOnlySaveOnce() = runTest {
        val s1 = sampleSong(1L, "A")
        val settings = FakeSettingsRepository(PlaybackSnapshot())
        val fakePlayer = FakePlayerStateHolder(items = mutableListOf(mapper.toMediaItem(s1)))
        val helper = QueuePersistenceHelper(
            settings, InMemoryMusicRepo(listOf(s1)), mapper, backgroundScope, { true }, ioScope = backgroundScope,
        )

        helper.attachToPlayer(fakePlayer.proxy)
        runCurrent()
        val before = settings.saveCalls
        helper.flushSnapshot(fakePlayer.proxy)
        helper.flushSnapshot(fakePlayer.proxy)
        runCurrent()

        assertEquals(before + 1, settings.saveCalls)
    }

    private class InMemoryMusicRepo(songs: List<Song>) : MusicRepository {
        private val flow = MutableStateFlow(songs)
        override fun observeSongs(): Flow<List<Song>> = flow
        override suspend fun getSongs(): List<Song> = flow.value
    }

    private class SuspendingMusicRepo(private val gate: CompletableDeferred<List<Song>>) : MusicRepository {
        override fun observeSongs(): Flow<List<Song>> = MutableStateFlow(emptyList())
        override suspend fun getSongs(): List<Song> = gate.await()
    }

    private class FakeSettingsRepository(initial: PlaybackSnapshot) : SettingsRepository {
        private val snapshot = MutableStateFlow(initial)
        var saveCalls = 0
        override fun observeSnapshot(): Flow<PlaybackSnapshot> = snapshot
        override suspend fun getSnapshot(): PlaybackSnapshot = snapshot.value
        override suspend fun saveSnapshot(snapshot: PlaybackSnapshot) {
            saveCalls++
            this.snapshot.value = snapshot
        }
        override suspend fun savePlaybackModes(shuffle: Boolean, repeatMode: RepeatMode) {
            snapshot.value = snapshot.value.copy(shuffle = shuffle, repeatMode = repeatMode)
        }
    }

    private class FakePlayerStateHolder(var items: MutableList<MediaItem> = mutableListOf()) {
        private val listeners = mutableListOf<Player.Listener>()
        val listenerCount: Int get() = listeners.size
        var playWhenReady = true
        var isPlaying = false
        var currentPosition = 0L
        var currentMediaItemIndex = 0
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
                "addListener" -> { listeners.add(args!![0] as Player.Listener); null }
                "removeListener" -> { listeners.remove(args!![0] as Player.Listener); null }
                "getMediaItemCount" -> items.size
                "getMediaItemAt" -> items[args!![0] as Int]
                "isPlaying" -> isPlaying
                "getCurrentPosition" -> currentPosition
                "getCurrentMediaItemIndex" -> currentMediaItemIndex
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
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    else -> null
                }
            }
        } as Player
    }

    private fun sampleSong(id: Long, title: String) = Song(
        id, title, "Artist $id", "Album $id", id, 180_000L, TestUri("content://media/external/audio/media/$id"),
    )
}
