package com.nativelap.ecoguard

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nativelap.ecoguard.feature.auth.presentation.AuthViewModel
import com.nativelap.ecoguard.feature.notification.service.EcoGuardFirebaseMessagingService
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationTarget
import com.nativelap.ecoguard.feature.notification.viewmodel.notificationIdFromExtra
import com.nativelap.ecoguard.feature.notification.viewmodel.notificationTargetFromExtras
import com.nativelap.ecoguard.feature.notification.viewmodel.readIntentExtraSafely
import com.nativelap.ecoguard.navigation.EcoGuardNavHost
import com.nativelap.ecoguard.ui.theme.EcoGuardTheme
import com.nativelap.ecoguard.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val authViewModel: AuthViewModel by viewModels()
    private var pendingNotificationTarget by mutableStateOf<NotificationTarget?>(null)
    private var pendingNotificationReadId by mutableStateOf<Long?>(null)
    private var notificationIntentHandled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationIntentHandled = savedInstanceState?.getBoolean(STATE_NOTIFICATION_INTENT_HANDLED, false) ?: false
        if (!notificationIntentHandled) {
            setPendingNotificationIntent(intent)
        }
        lockPhoneToPortrait()
        enableEdgeToEdge(
            statusBarStyle =
                SystemBarStyle.light(
                    scrim = Color.TRANSPARENT,
                    darkScrim = Color.TRANSPARENT,
                ),
            navigationBarStyle =
                SystemBarStyle.light(
                    scrim = Color.TRANSPARENT,
                    darkScrim = Color.TRANSPARENT,
                ),
        )
        setContent {
            val authUiState by authViewModel.uiState.collectAsState()
            LaunchedEffect(authUiState.authorizationUrl) {
                val authorizationUrl = authUiState.authorizationUrl ?: return@LaunchedEffect
                val opened =
                    runCatching {
                        CustomTabsIntent
                            .Builder()
                            .build()
                            .launchUrl(this@MainActivity, android.net.Uri.parse(authorizationUrl))
                    }.isSuccess
                authViewModel.onAuthorizationUrlHandled(opened)
            }
            EcoGuardTheme(themeMode = ThemeMode.LIGHT) {
                EcoGuardNavHost(
                    authUiState = authUiState,
                    onLoginClick = authViewModel::startLogin,
                    onSignOut = authViewModel::signOut,
                    onWithdrawalSuccess = authViewModel::onWithdrawalSucceeded,
                    pendingNotificationTarget = pendingNotificationTarget,
                    pendingNotificationReadId = pendingNotificationReadId,
                    onNotificationIntentConsumed = {
                        notificationIntentHandled = true
                        pendingNotificationTarget = null
                        pendingNotificationReadId = null
                    },
                )
            }
        }
        handleAuthCallbackIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationIntentHandled = false
        setPendingNotificationIntent(intent)
        handleAuthCallbackIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_NOTIFICATION_INTENT_HANDLED, notificationIntentHandled)
    }

    override fun onResume() {
        super.onResume()
        authViewModel.onExternalAuthReturned()
    }

    private fun handleAuthCallbackIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (authViewModel.handleAuthCallback(uri)) intent.data = null
    }

    private fun setPendingNotificationIntent(launchIntent: Intent?) {
        val extras = launchIntent?.extras
        pendingNotificationTarget =
            notificationTargetFromExtras(
                typeValue =
                    readIntentExtraSafely(extras, EcoGuardFirebaseMessagingService.EXTRA_NOTIFICATION_TYPE)
                        ?: readIntentExtraSafely(extras, FCM_DATA_TYPE),
                refIdValue =
                    readIntentExtraSafely(extras, EcoGuardFirebaseMessagingService.EXTRA_NOTIFICATION_REF_ID)
                        ?: readIntentExtraSafely(extras, FCM_DATA_REF_ID),
            )
        pendingNotificationReadId =
            notificationIdFromExtra(
                readIntentExtraSafely(extras, EcoGuardFirebaseMessagingService.EXTRA_NOTIFICATION_ID)
                    ?: readIntentExtraSafely(extras, FCM_DATA_NOTIFICATION_ID),
            )
        if (pendingNotificationTarget == null && pendingNotificationReadId == null) {
            notificationIntentHandled = true
        }
    }

    // 휴대폰(최소 폭 600dp 미만)은 세로로 고정하고, 태블릿·폴더블은 회전을 허용한다.
    private fun lockPhoneToPortrait() {
        if (resources.configuration.smallestScreenWidthDp < LARGE_SCREEN_MIN_WIDTH_DP) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    private companion object {
        const val LARGE_SCREEN_MIN_WIDTH_DP = 600
        const val FCM_DATA_TYPE = "type"
        const val FCM_DATA_REF_ID = "refId"
        const val FCM_DATA_NOTIFICATION_ID = "notificationId"
        const val STATE_NOTIFICATION_INTENT_HANDLED = "notification_intent_handled"
    }
}
