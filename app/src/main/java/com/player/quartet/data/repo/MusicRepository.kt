package com.player.quartet.data.repo

import com.player.quartet.data.media.AudioMediaSource
import com.player.quartet.data.model.Song
import kotlinx.coroutines.flow.Flow

interface MusicRepository {
    fun observeSongs(): Flow<List<Song>>
    suspend fun getSongs(): List<Song>
}

class DefaultMusicRepository(
    private val mediaSource: AudioMediaSource,
) : MusicRepository {
    override fun observeSongs(): Flow<List<Song>> = mediaSource.observeSongs()
    override suspend fun getSongs(): List<Song> = mediaSource.querySongs()
}
