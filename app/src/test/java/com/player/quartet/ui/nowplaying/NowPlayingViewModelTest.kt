package com.player.quartet.ui.nowplaying

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.playback.FakePlayerController
import com.player.quartet.playback.RepeatMode
import com.player.quartet.util.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NowPlayingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun transportActions_delegatePlayPauseSkipNextAndSkipPrevious() = runTest {
        val fakePlayer = FakePlayerController()
        val first = sampleSong(1L, "First")
        val second = sampleSong(2L, "Second")
        fakePlayer.playQueue(listOf(first, second), startIndex = 0)
        val viewModel = NowPlayingViewModel(fakePlayer)

        assertTrue(viewModel.playerState.value.isPlaying)
        viewModel.onTogglePlayPause()
        assertFalse(viewModel.playerState.value.isPlaying)

        viewModel.onSkipNext()
        assertEquals(second, viewModel.playerState.value.currentSong)

        viewModel.onSkipPrevious()
        assertEquals(first, viewModel.playerState.value.currentSong)
    }

    @Test
    fun modeActions_toggleShuffleAndCycleRepeatOffAllOneOff() = runTest {
        val fakePlayer = FakePlayerController()
        val viewModel = NowPlayingViewModel(fakePlayer)

        assertFalse(viewModel.playerState.value.shuffle)
        viewModel.onToggleShuffle()
        assertTrue(viewModel.playerState.value.shuffle)
        viewModel.onToggleShuffle()
        assertFalse(viewModel.playerState.value.shuffle)

        assertEquals(RepeatMode.OFF, viewModel.playerState.value.repeatMode)
        viewModel.onCycleRepeatMode()
        assertEquals(RepeatMode.ALL, viewModel.playerState.value.repeatMode)
        viewModel.onCycleRepeatMode()
        assertEquals(RepeatMode.ONE, viewModel.playerState.value.repeatMode)
        viewModel.onCycleRepeatMode()
        assertEquals(RepeatMode.OFF, viewModel.playerState.value.repeatMode)
    }

    @Test
    fun seekScrubbing_updatesPreviewDuringDrag_andSeeksPlayerOnlyWhenFinished() = runTest {
        val fakePlayer = FakePlayerController()
        fakePlayer.playQueue(listOf(sampleSong(1L, "Long Track", durationMs = 200_000L)))
        val viewModel = NowPlayingViewModel(fakePlayer)

        viewModel.onSeekChange(0.5f)
        assertEquals(100_000L, viewModel.scrubPositionMs.value)
        assertEquals(0L, viewModel.playerState.value.positionMs)

        viewModel.onSeekFinished()
        assertNull(viewModel.scrubPositionMs.value)
        assertEquals(100_000L, viewModel.playerState.value.positionMs)
    }

    @Test
    fun seekScrubbing_clampsOutOfBoundsFractions_andIgnoresUnstartedFinish() = runTest {
        val fakePlayer = FakePlayerController()
        fakePlayer.playQueue(listOf(sampleSong(1L, "Track", durationMs = 120_000L)))
        val viewModel = NowPlayingViewModel(fakePlayer)

        viewModel.onSeekFinished()
        assertEquals(0L, viewModel.playerState.value.positionMs)

        viewModel.onSeekChange(-0.25f)
        assertEquals(0L, viewModel.scrubPositionMs.value)

        viewModel.onSeekChange(1.5f)
        assertEquals(120_000L, viewModel.scrubPositionMs.value)
    }

    @Test
    fun seekScrubbing_resetsWhenSkippingOrTrackChangesExternally() = runTest {
        val fakePlayer = FakePlayerController()
        val s1 = sampleSong(1L, "One", durationMs = 180_000L)
        val s2 = sampleSong(2L, "Two", durationMs = 200_000L)
        fakePlayer.playQueue(listOf(s1, s2), startIndex = 0)
        val viewModel = NowPlayingViewModel(fakePlayer)

        viewModel.onSeekChange(0.5f)
        assertEquals(90_000L, viewModel.scrubPositionMs.value)
        viewModel.onSkipNext()
        assertNull(viewModel.scrubPositionMs.value)

        viewModel.onSeekChange(0.4f)
        assertEquals(80_000L, viewModel.scrubPositionMs.value)
        viewModel.onSkipPrevious()
        assertNull(viewModel.scrubPositionMs.value)

        viewModel.onSeekChange(0.6f)
        assertEquals(108_000L, viewModel.scrubPositionMs.value)
        fakePlayer.seekToNext()
        assertNull(viewModel.scrubPositionMs.value)
    }

    private fun sampleSong(
        id: Long,
        title: String,
        durationMs: Long = 200_000L,
    ) = Song(
        id = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        albumId = id,
        durationMs = durationMs,
        contentUri = TestUri("content://media/external/audio/media/$id"),
    )
}
