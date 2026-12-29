package com.player.quartet

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.player.quartet.ui.library.LibraryScreen
import com.player.quartet.ui.library.LibraryViewModel
import com.player.quartet.ui.permission.AudioPermissionGate
import com.player.quartet.ui.theme.QuartetTheme

class MainActivity : ComponentActivity() {

    private val container: AppContainer by lazy { (application as App).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            QuartetTheme {
                AudioPermissionGate(onOpenSettings = ::openAppSettings) {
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
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.playerController.connect()
        container.playerController.setUiVisible(true)
    }

    override fun onStop() {
        container.playerController.setUiVisible(false)
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing) {
            container.playerController.release()
        }
        super.onDestroy()
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        startActivity(intent)
    }
}
