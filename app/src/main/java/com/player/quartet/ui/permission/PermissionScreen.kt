package com.player.quartet.ui.permission

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

@Composable
fun AudioPermissionGate(
    onOpenSettings: () -> Unit,
    grantedContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val permission = remember { requiredAudioPermission() }

    var isGranted by remember { mutableStateOf(context.hasPermission(permission)) }
    var hasRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var sawRationaleBeforeRequest by rememberSaveable { mutableStateOf(false) }
    var nonRationaleDenials by rememberSaveable { mutableIntStateOf(0) }
    var showRationale by remember {
        mutableStateOf(
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission),
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        isGranted = granted
        hasRequestedOnce = true
        val rationaleNow = !granted && activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        showRationale = rationaleNow
        if (!granted && !rationaleNow) nonRationaleDenials++
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val granted = context.hasPermission(permission)
        isGranted = granted
        if (!granted && activity != null) {
            showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                permission,
            )
        }
    }

    if (isGranted) {
        grantedContent()
    } else {
        val isPermanentlyDenied = !showRationale &&
            ((hasRequestedOnce && sawRationaleBeforeRequest) || nonRationaleDenials >= 2)
        PermissionScreen(
            showSettingsSecondary = !isPermanentlyDenied && (showRationale || hasRequestedOnce),
            isPermanentlyDenied = isPermanentlyDenied,
            onRequestPermission = {
                sawRationaleBeforeRequest = showRationale
                launcher.launch(permission)
            },
            onOpenSettings = onOpenSettings,
        )
    }
}

@Composable
fun PermissionScreen(
    showSettingsSecondary: Boolean,
    isPermanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text("Access your music library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (isPermanentlyDenied) {
                "Audio permission is disabled. Open App Settings to allow Quartet to read and play your offline music files."
            } else {
                "Quartet plays audio directly from your device with zero internet access. Grant audio permission to list and play your local songs."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = if (isPermanentlyDenied) onOpenSettings else onRequestPermission,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) {
            Text(if (isPermanentlyDenied) "Open App Settings" else "Allow Audio Access", fontWeight = FontWeight.SemiBold)
        }

        if (showSettingsSecondary) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text(text = "Open App Settings", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
