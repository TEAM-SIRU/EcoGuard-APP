package com.nativelap.ecoguard.feature.notification.view

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.core.presentation.findActivity
import com.nativelap.ecoguard.core.presentation.rememberActivityViewModel
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationSettingsEffect
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationSettingsViewModel

@Composable
fun NotificationSettingsRoute(onBack: () -> Unit) {
    val viewModel = rememberActivityViewModel<NotificationSettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarState = remember { SnackbarHostState() }
    val updateFailedMessage = stringResource(R.string.notification_update_failed)
    val context = LocalContext.current
    val activity = context.findActivity()
    val preferences = remember(context) { context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE) }
    var permissionRequestedBefore by remember {
        mutableStateOf(preferences.getBoolean(PERMISSION_REQUESTED_KEY, false))
    }
    var permissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
        }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionGranted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                NotificationSettingsEffect.UpdateFailed -> snackbarState.showSnackbar(updateFailedMessage)
            }
        }
    }

    NotificationSettingsScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::retry,
        onSettingChanged = viewModel::updateSetting,
        notificationPermissionGranted = permissionGranted,
        onRequestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (permissionRequestedBefore &&
                    !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                ) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                } else {
                    permissionRequestedBefore = true
                    preferences.edit().putBoolean(PERMISSION_REQUESTED_KEY, true).apply()
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarState) },
    )
}

private const val PREFERENCES_NAME = "notification_permission_preferences"
private const val PERMISSION_REQUESTED_KEY = "post_notifications_requested"
