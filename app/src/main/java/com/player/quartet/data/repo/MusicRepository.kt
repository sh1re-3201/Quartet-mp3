package com.player.quartet.data.repo

import com.player.quartet.data.media.AudioMediaSource
import com.player.quartet.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update

interface MusicRepository {
    fun observeSongs(): Flow<List<Song>>
    suspend fun getSongs(): List<Song>
    fun refresh() {}
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultMusicRepository(
    private val mediaSource: AudioMediaSource,
    shareScope: CoroutineScope? = null,
) : MusicRepository {

    private val refreshTrigger = MutableStateFlow(0L)

    private val sharedFlow: Flow<Pair<Long, Result<List<Song>>>>? = shareScope?.let { scope ->
        refreshTrigger
            .flatMapLatest { gen ->
                mediaSource.observeSongs()
                    .map { gen to Result.success(it) }
                    .catch { emit(gen to Result.failure(it)) }
            }
            .shareIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(SHARE_TIMEOUT_MS),
                replay = 1,
            )
    }

    override fun observeSongs(): Flow<List<Song>> =
        sharedFlow
            ?.filter { (gen, _) -> gen == refreshTrigger.value }
            ?.map { (_, result) -> result.getOrThrow() }
            ?: refreshTrigger.flatMapLatest { mediaSource.observeSongs() }

    override suspend fun getSongs(): List<Song> = mediaSource.querySongs()

    override fun refresh() {
        refreshTrigger.update { it + 1L }
    }

    private companion object {
        const val SHARE_TIMEOUT_MS = 5_000L
    }
}
