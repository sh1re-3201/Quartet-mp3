package com.player.quartet.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.player.quartet.AppContainer
import com.player.quartet.ui.library.LibraryScreen
import com.player.quartet.ui.library.LibraryViewModel
import com.player.quartet.ui.nowplaying.NowPlayingScreen
import com.player.quartet.ui.nowplaying.NowPlayingViewModel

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
        composable(Routes.LIBRARY) {
            val viewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(
                    musicRepository = container.musicRepository,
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
                onMiniPlayerClick = {
                    navController.navigate(Routes.NOW_PLAYING) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.NOW_PLAYING) {
            val viewModel: NowPlayingViewModel = viewModel(
                factory = NowPlayingViewModel.factory(
                    playerController = container.playerController,
                ),
            )
            val playerState by viewModel.playerState.collectAsStateWithLifecycle()
            val scrubPositionMs by viewModel.scrubPositionMs.collectAsStateWithLifecycle()
            NowPlayingScreen(
                playerState = playerState,
                scrubPositionMs = scrubPositionMs,
                onNavigateBack = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    }
                },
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
