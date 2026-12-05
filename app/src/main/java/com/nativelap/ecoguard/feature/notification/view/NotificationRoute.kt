package com.nativelap.ecoguard.feature.notification.view

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.core.presentation.rememberActivityViewModel
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationEffect
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationScreenEvent
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationTarget
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationUiState
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationViewModel
import com.nativelap.ecoguard.ui.component.EcoBottomTab
import kotlinx.coroutines.launch

@Composable
fun NotificationRoute(
    selectedTab: EcoBottomTab,
    onBack: () -> Unit,
    onTab: (EcoBottomTab) -> Unit,
    onCamera: () -> Unit,
    onOpenNotification: (NotificationTarget) -> Boolean,
    onOpenApplicationResult: (applicationOrder: Int, appliedDateTime: String) -> Unit,
) {
    val viewModel = rememberActivityViewModel<NotificationViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val updateFailedMessage = stringResource(R.string.notification_update_failed)
    val missingMessage = stringResource(R.string.notification_missing)
    val applicationNotFoundMessage = stringResource(R.string.notification_application_not_found)
    val applicationLoadFailedMessage = stringResource(R.string.notification_application_load_failed)
    val applicationResultUnavailableMessage = stringResource(R.string.notification_application_result_unavailable)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                NotificationEffect.UpdateFailed -> {
                    snackbarState.showSnackbar(updateFailedMessage)
                }

                NotificationEffect.ApplicationNotFound -> {
                    snackbarState.showSnackbar(applicationNotFoundMessage)
                }

                NotificationEffect.ApplicationLoadFailed -> {
                    snackbarState.showSnackbar(applicationLoadFailedMessage)
                }

                NotificationEffect.ApplicationResultUnavailable -> {
                    snackbarState.showSnackbar(applicationResultUnavailableMessage)
                }

                is NotificationEffect.ApplicationResultReady -> {
                    onOpenApplicationResult(effect.applicationOrder, effect.appliedDateTime)
                }
            }
        }
    }
    NotificationScreen(uiState, selectedTab, onEvent = { event ->
        when (event) {
            NotificationScreenEvent.BackClick -> {
                onBack()
            }

            is NotificationScreenEvent.TabSelect -> {
                onTab(event.tab)
            }

            NotificationScreenEvent.CameraClick -> {
                onCamera()
            }

            is NotificationScreenEvent.NotificationClick -> {
                val target = viewModel.targetFor(event.notificationId)
                viewModel.markRead(event.notificationId)
                when {
                    target == NotificationTarget.ApplicationResult -> {
                        viewModel.loadApplicationResult()
                    }

                    target == null || target == NotificationTarget.Unknown || !onOpenNotification(target) -> {
                        coroutineScope.launch { snackbarState.showSnackbar(missingMessage) }
                    }
                }
            }

            NotificationScreenEvent.RetryClick -> {
                viewModel.retry()
            }

            NotificationScreenEvent.MarkAllReadClick -> {
                viewModel.markAllRead()
            }
        }
    }, snackbarHost = { SnackbarHost(snackbarState) })
}
