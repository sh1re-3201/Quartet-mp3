package com.player.quartet.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val QuartetDarkColorScheme = darkColorScheme(
    primary = PastelPurple,
    onPrimary = OnPastelPurple,
    primaryContainer = PastelPurpleContainer,
    onPrimaryContainer = PastelPurpleBright,
    secondary = PastelPurpleDeep,
    onSecondary = OnPastelPurple,
    secondaryContainer = SpotifySurfaceElevated,
    onSecondaryContainer = SpotifyWhite,
    tertiary = PastelPurpleBright,
    onTertiary = OnPastelPurple,
    background = SpotifyBlack,
    onBackground = SpotifyWhite,
    surface = SpotifySurface,
    onSurface = SpotifyWhite,
    surfaceVariant = SpotifySurfaceElevated,
    onSurfaceVariant = SpotifyLightGray,
    surfaceContainerLowest = SpotifyBlack,
    surfaceContainerLow = SpotifySurface,
    surfaceContainer = SpotifySurface,
    surfaceContainerHigh = SpotifySurfaceElevated,
    surfaceContainerHighest = SpotifySurfaceHighlight,
    outline = SpotifyMidGray,
    outlineVariant = SpotifySurfaceHighlight,
    error = ErrorCoral,
    onError = OnErrorCoral,
)

@Composable
fun QuartetTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(activity.window, view)
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = QuartetDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
