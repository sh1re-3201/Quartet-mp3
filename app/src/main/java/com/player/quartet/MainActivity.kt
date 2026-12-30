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
import androidx.lifecycle.compose.LifecycleStartEffect
import com.player.quartet.ui.nav.AppNavHost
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
                    LifecycleStartEffect(Unit) {
                        container.playerController.connect()
                        container.playerController.setUiVisible(true)
                        onStopOrDispose {
                            container.playerController.setUiVisible(false)
                            if (!isChangingConfigurations) {
                                container.playerController.release()
                            }
                        }
                    }
                    AppNavHost(container = container)
                }
            }
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        startActivity(intent)
    }
}
