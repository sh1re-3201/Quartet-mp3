package com.player.quartet.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.player.quartet.AppContainer
import com.player.quartet.ui.folder.FolderScreen
import com.player.quartet.ui.folder.FolderViewModel
import com.player.quartet.ui.library.LibraryScreen
import com.player.quartet.ui.library.LibraryViewModel
import com.player.quartet.ui.nowplaying.NowPlayingScreen
import com.player.quartet.ui.nowplaying.NowPlayingViewModel
import com.player.quartet.ui.playlist.PlaylistScreen
import com.player.quartet.ui.playlist.PlaylistViewModel

@Composable
fun AppNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        modifier = modifier,
    ) {
        composable(Routes.LIBRARY) { backStackEntry ->
            val viewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(
                    musicRepository = container.musicRepository,
                    playlistRepository = container.playlistRepository,
                    playerController = container.playerController,
                ),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val playerState by viewModel.playerState.collectAsStateWithLifecycle()
            LibraryScreen(
                uiState = uiState,
                playerState = playerState,
                onRetry = viewModel::retry,
                onSongClick = viewModel::onSongClick,
                onTogglePlayPause = viewModel::onTogglePlayPause,
                onSkipNext = viewModel::onSkipNext,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onClearSearch = viewModel::onClearSearch,
                onFolderSearchQueryChange = viewModel::onFolderSearchQueryChange,
                onClearFolderSearch = viewModel::onClearFolderSearch,
                onOpenFolder = { key ->
                    navigateIfResumed(navController, backStackEntry, Routes.folderDetail(key))
                },
                onSelectTab = viewModel::onSelectTab,
                onOpenPlaylist = { id ->
                    navigateIfResumed(navController, backStackEntry, Routes.playlistDetail(id))
                },
                onCreatePlaylist = viewModel::onCreatePlaylist,
                onRenamePlaylist = viewModel::onRenamePlaylist,
                onDeletePlaylist = viewModel::onDeletePlaylist,
                onMiniPlayerClick = {
                    navigateIfResumed(navController, backStackEntry, Routes.NOW_PLAYING)
                },
            )
        }

        composable(
            route = Routes.FOLDER_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_FOLDER_KEY) { type = NavType.StringType }),
        ) { backStackEntry ->
            val folderKey = backStackEntry.arguments?.getString(Routes.ARG_FOLDER_KEY).orEmpty()
            val viewModel: FolderViewModel = viewModel(
                factory = FolderViewModel.factory(
                    folderKey = folderKey,
                    musicRepository = container.musicRepository,
                    playerController = container.playerController,
                ),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val playerState by viewModel.playerState.collectAsStateWithLifecycle()
            FolderScreen(
                uiState = uiState,
                playerState = playerState,
                onNavigateBack = { popIfResumed(navController, backStackEntry) },
                onRetry = viewModel::retry,
                onPlayFolder = viewModel::onPlayFolder,
                onShufflePlay = viewModel::onShufflePlay,
                onSongClick = viewModel::onSongClick,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onClearSearch = viewModel::onClearSearch,
                onTogglePlayPause = viewModel::onTogglePlayPause,
                onSkipNext = viewModel::onSkipNext,
                onMiniPlayerClick = {
                    navigateIfResumed(navController, backStackEntry, Routes.NOW_PLAYING)
                },
            )
        }

        composable(
            route = Routes.PLAYLIST_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_PLAYLIST_ID) { type = NavType.LongType }),
        ) { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getLong(Routes.ARG_PLAYLIST_ID) ?: -1L
            val viewModel: PlaylistViewModel = viewModel(
                factory = PlaylistViewModel.factory(
                    playlistId = playlistId,
                    playlistRepository = container.playlistRepository,
                    musicRepository = container.musicRepository,
                    playerController = container.playerController,
                ),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val playerState by viewModel.playerState.collectAsStateWithLifecycle()
            LaunchedEffect(uiState.isDeleted) {
                if (uiState.isDeleted && navController.previousBackStackEntry != null) {
                    navController.popBackStack()
                }
            }
            PlaylistScreen(
                uiState = uiState,
                playerState = playerState,
                onNavigateBack = { popIfResumed(navController, backStackEntry) },
                onPlayPlaylist = viewModel::onPlayPlaylist,
                onShufflePlay = viewModel::onShufflePlay,
                onSongClick = viewModel::onSongClick,
                onAddSongs = viewModel::onAddSongs,
                onRemoveSong = viewModel::onRemoveSong,
                onReorderSongs = viewModel::onReorderSongs,
                onRenamePlaylist = viewModel::onRenamePlaylist,
                onDeletePlaylist = viewModel::onDeletePlaylist,
                onTogglePlayPause = viewModel::onTogglePlayPause,
                onSkipNext = viewModel::onSkipNext,
                onMiniPlayerClick = {
                    navigateIfResumed(navController, backStackEntry, Routes.NOW_PLAYING)
                },
                onRetry = viewModel::retry,
            )
        }

        composable(Routes.NOW_PLAYING) { backStackEntry ->
            val viewModel: NowPlayingViewModel = viewModel(
                factory = NowPlayingViewModel.factory(playerController = container.playerController),
            )
            val playerState by viewModel.playerState.collectAsStateWithLifecycle()
            val scrubPositionMs by viewModel.scrubPositionMs.collectAsStateWithLifecycle()
            NowPlayingScreen(
                playerState = playerState,
                scrubPositionMs = scrubPositionMs,
                onNavigateBack = { popIfResumed(navController, backStackEntry) },
                onTogglePlayPause = viewModel::onTogglePlayPause,
                onSkipPrevious = viewModel::onSkipPrevious,
                onSkipNext = viewModel::onSkipNext,
                onSeekChange = viewModel::onSeekChange,
                onSeekFinished = viewModel::onSeekFinished,
                onToggleShuffle = viewModel::onToggleShuffle,
                onCycleRepeatMode = viewModel::onCycleRepeatMode,
            )
        }
    }
}

private fun navigateIfResumed(
    navController: NavHostController,
    entry: NavBackStackEntry,
    route: String,
) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
        navController.navigate(route) { launchSingleTop = true }
    }
}

private fun popIfResumed(navController: NavHostController, entry: NavBackStackEntry) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED && navController.previousBackStackEntry != null) {
        navController.popBackStack()
    }
}
