package com.nativelap.ecoguard.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.core.presentation.LocalFeatureSessionId
import com.nativelap.ecoguard.core.presentation.clearFeatureViewModelsForSession
import com.nativelap.ecoguard.core.presentation.findActivity
import com.nativelap.ecoguard.core.presentation.rememberActivityViewModel
import com.nativelap.ecoguard.feature.activity.view.ActivityRoute
import com.nativelap.ecoguard.feature.activity.viewmodel.ActivityScreenEvent
import com.nativelap.ecoguard.feature.appeal.view.AppealFormRoute
import com.nativelap.ecoguard.feature.appeal.view.AppealHistoryRoute
import com.nativelap.ecoguard.feature.appeal.view.AppealResultRoute
import com.nativelap.ecoguard.feature.appeal.viewmodel.AppealFormUiState
import com.nativelap.ecoguard.feature.appeal.viewmodel.AppealScreenEvent
import com.nativelap.ecoguard.feature.area.view.AreaRoute
import com.nativelap.ecoguard.feature.area.viewmodel.AreaScreenEvent
import com.nativelap.ecoguard.feature.auth.presentation.AuthUiState
import com.nativelap.ecoguard.feature.home.view.HomeRoute
import com.nativelap.ecoguard.feature.home.viewmodel.HomeScreenEvent
import com.nativelap.ecoguard.feature.home.viewmodel.HomeSectionUiModel
import com.nativelap.ecoguard.feature.home.viewmodel.HomeUiState
import com.nativelap.ecoguard.feature.home.viewmodel.HomeViewModel
import com.nativelap.ecoguard.feature.home.viewmodel.TodayCleaningStatus
import com.nativelap.ecoguard.feature.login.view.LoginRoute
import com.nativelap.ecoguard.feature.login.view.TeacherAccountGuideRoute
import com.nativelap.ecoguard.feature.login.viewmodel.LoginUiState
import com.nativelap.ecoguard.feature.menu.view.MenuRoute
import com.nativelap.ecoguard.feature.menu.viewmodel.MenuScreenEvent
import com.nativelap.ecoguard.feature.menu.viewmodel.MenuUiState
import com.nativelap.ecoguard.feature.menu.viewmodel.MenuViewModel
import com.nativelap.ecoguard.feature.notice.view.NoticeDetailRoute
import com.nativelap.ecoguard.feature.notice.view.NoticeListRoute
import com.nativelap.ecoguard.feature.notice.viewmodel.NoticeScreenEvent
import com.nativelap.ecoguard.feature.notification.view.NotificationRoute
import com.nativelap.ecoguard.feature.notification.view.NotificationSettingsRoute
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationTarget
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationViewModel
import com.nativelap.ecoguard.feature.recruitment.view.ApplicationResultScreen
import com.nativelap.ecoguard.feature.recruitment.view.ApplicationRoute
import com.nativelap.ecoguard.feature.recruitment.view.RecruitmentRoute
import com.nativelap.ecoguard.feature.recruitment.viewmodel.ApplicationResultUiState
import com.nativelap.ecoguard.feature.recruitment.viewmodel.ApplicationUiState
import com.nativelap.ecoguard.feature.recruitment.viewmodel.ApplicationViewModel
import com.nativelap.ecoguard.feature.recruitment.viewmodel.RecruitmentScreenEvent
import com.nativelap.ecoguard.feature.verification.module.domain.model.VerificationUnavailableReason
import com.nativelap.ecoguard.feature.verification.view.CameraCaptureRoute
import com.nativelap.ecoguard.feature.verification.view.CameraGuideScreen
import com.nativelap.ecoguard.feature.verification.view.PhotoConfirmScreen
import com.nativelap.ecoguard.feature.verification.view.SubmissionCompletedScreen
import com.nativelap.ecoguard.feature.verification.view.UploadFailedScreen
import com.nativelap.ecoguard.feature.verification.view.VerificationDetailRoute
import com.nativelap.ecoguard.feature.verification.viewmodel.VerificationResultScreenEvent
import com.nativelap.ecoguard.feature.verification.viewmodel.VerificationScreenEvent
import com.nativelap.ecoguard.feature.verification.viewmodel.VerificationSubmissionUiState
import com.nativelap.ecoguard.feature.verification.viewmodel.VerificationSubmissionViewModel
import com.nativelap.ecoguard.ui.component.EcoBottomTab
import kotlinx.coroutines.flow.collect
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun EcoGuardNavHost(
    authUiState: AuthUiState,
    onLoginClick: () -> Unit,
    onSignOut: () -> Unit,
    onWithdrawalSuccess: () -> Unit = {},
    pendingNotificationTarget: NotificationTarget? = null,
    pendingNotificationReadId: Long? = null,
    onNotificationIntentConsumed: () -> Unit = {},
) {
    val sessionOwner = LocalContext.current.findActivity()
    var previousSessionId by remember { mutableStateOf(authUiState.sessionId) }
    LaunchedEffect(authUiState.sessionId) {
        val endedSessionId = previousSessionId
        if (endedSessionId != null && endedSessionId != authUiState.sessionId) {
            clearFeatureViewModelsForSession(sessionOwner, endedSessionId)
        }
        previousSessionId = authUiState.sessionId
    }
    key(authUiState.sessionId ?: "signed-out") {
        if (authUiState.sessionId != null) {
            CompositionLocalProvider(LocalFeatureSessionId provides authUiState.sessionId) {
                EcoGuardMainNavDisplay(
                    onSignOut,
                    onWithdrawalSuccess = onWithdrawalSuccess,
                    pendingNotificationTarget = pendingNotificationTarget,
                    pendingNotificationReadId = pendingNotificationReadId,
                    onNotificationIntentConsumed = onNotificationIntentConsumed,
                )
            }
        } else {
            val backStack = rememberNavBackStack(EcoGuardDestination.Login)
            NavDisplay(
                backStack = backStack,
                onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                predictivePopTransitionSpec = { _ ->
                    EnterTransition.None togetherWith ExitTransition.None
                },
                entryProvider =
                    androidx.navigation3.runtime.entryProvider {
                        entry<EcoGuardDestination.Login> {
                            LoginRoute(
                                LoginUiState(
                                    authUiState.isLoggingIn,
                                    authUiState.hasLoginFailed,
                                    authUiState.hasSessionClearFailed,
                                    authUiState.hasServerLogoutFailed,
                                    authUiState.hasRetryableLogoutPending,
                                ),
                                onLoginClick,
                                onTeacherAccountGuideClick = {
                                    backStack.add(EcoGuardDestination.TeacherAccountGuide)
                                },
                            )
                        }
                        entry<EcoGuardDestination.TeacherAccountGuide> {
                            TeacherAccountGuideRoute(onLogoutClick = {
                                if (backStack.size > 1) backStack.removeLastOrNull()
                            })
                        }
                    },
            )
        }
    }
}

@Composable
internal fun EcoGuardMainNavDisplay(
    onSignOut: () -> Unit,
    navigationState: EcoGuardMainNavigationState = rememberEcoGuardMainNavigationState(),
    onWithdrawalSuccess: () -> Unit = {},
    pendingNotificationTarget: NotificationTarget? = null,
    pendingNotificationReadId: Long? = null,
    onNotificationIntentConsumed: () -> Unit = {},
) {
    val navigator = remember(navigationState) { EcoGuardMainNavigator(navigationState) }
    val notificationViewModel = rememberActivityViewModel<NotificationViewModel>()
    LaunchedEffect(pendingNotificationTarget, pendingNotificationReadId) {
        if (pendingNotificationTarget != null) {
            pendingNotificationReadId?.let(notificationViewModel::markReadFromPush)
        }
        pendingNotificationTarget?.let { target ->
            openNotificationTarget(target, navigator)
        }
        onNotificationIntentConsumed()
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val homeViewModel = rememberActivityViewModel<HomeViewModel>()
    val home by homeViewModel.uiState.collectAsState()
    val menu by rememberActivityViewModel<MenuViewModel>().uiState.collectAsState()
    val applicationViewModel = rememberActivityViewModel<ApplicationViewModel>()
    val homeRefreshTracker = rememberActivityViewModel<HomeRefreshTracker>()
    val lifecycleOwner = context.findActivity()
    val successfulApplicationCount by
        produceState(
            initialValue = 0L,
            key1 = applicationViewModel,
            key2 = lifecycleOwner,
        ) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                applicationViewModel.successfulSubmissionCount.collect { count -> value = count }
            }
        }
    val submitViewModel = rememberActivityViewModel<VerificationSubmissionViewModel>()
    val upload by submitViewModel.uiState.collectAsState()

    RefreshHomeAfterVerification(upload, homeRefreshTracker::claimVerificationRefresh, homeViewModel::loadHome)
    RefreshHomeAfterApplication(
        successfulApplicationCount,
        homeRefreshTracker::claimApplicationRefresh,
        homeViewModel::loadHome,
    )

    fun camera() {
        val today = ((home as? HomeUiState.Content)?.section as? HomeSectionUiModel.Cleaning)?.todayCleaning
        val status = today?.status as? TodayCleaningStatus.NotSubmitted
        if (today == null || status == null) {
            android.widget.Toast
                .makeText(
                    context,
                    cameraUnavailableMessage(home),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            return
        }
        navigator.push(
            EcoGuardDestination.CameraGuide(
                today.areaId,
                today.assignedAreaName,
                today.cleaningStartTime,
                today.cleaningEndTime,
                status.timeUntilDeadline,
            ),
        )
    }
    val provider: (NavKey) -> NavEntry<NavKey> = { key ->
        val destination = key as EcoGuardDestination
        val metadata =
            when (destination) {
                EcoGuardDestination.MonthPicker,
                EcoGuardDestination.LogoutConfirm,
                EcoGuardDestination.WithdrawConfirm,
                -> {
                    DialogSceneStrategy
                        .dialog(
                            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                        )
                }

                is EcoGuardDestination.VerificationBlocked -> {
                    EcoGuardBottomSheetSceneStrategy.bottomSheet()
                }

                else -> {
                    emptyMap()
                }
            }
        NavEntry(key, metadata = metadata) {
            when (destination) {
                EcoGuardDestination.Home -> {
                    HomeRoute(onEvent = { e ->
                        when (e) {
                            HomeScreenEvent.NotificationClick -> {
                                navigator.push(EcoGuardDestination.Notifications)
                            }

                            HomeScreenEvent.NoticeListClick -> {
                                navigator.push(EcoGuardDestination.Notices)
                            }

                            is HomeScreenEvent.NoticeDetailClick -> {
                                navigator.push(EcoGuardDestination.NoticeDetail(e.noticeId))
                            }

                            is HomeScreenEvent.SubmittedPhotoClick -> {
                                navigator.push(EcoGuardDestination.VerificationDetail(e.verificationId))
                            }

                            HomeScreenEvent.CleaningVerificationClick -> {
                                camera()
                            }

                            HomeScreenEvent.ActivityRecordClick, HomeScreenEvent.AllRecordsClick -> {
                                navigator.navigateToTab(EcoBottomTab.ACTIVITY)
                            }

                            is HomeScreenEvent.AppealClick -> {
                                e.verificationId?.let { verificationId ->
                                    navigator.push(
                                        EcoGuardDestination.AppealForm(
                                            verificationId,
                                            e.rejectionReason,
                                            e.verificationDeadlineTime,
                                        ),
                                    )
                                } ?: navigator.push(EcoGuardDestination.AppealHistory)
                            }

                            HomeScreenEvent.RecruitmentClick, HomeScreenEvent.ApplicationResultClick -> {
                                navigator.push(EcoGuardDestination.Recruitment)
                            }

                            is HomeScreenEvent.TabSelect -> {
                                navigator.navigateToTab(e.tab)
                            }

                            is HomeScreenEvent.RecordClick -> {
                                navigator.push(EcoGuardDestination.VerificationDetail(e.recordId))
                            }

                            HomeScreenEvent.BackClick -> {
                                navigator.goBack()
                            }

                            HomeScreenEvent.HomeClick -> {
                                navigator.returnToHome()
                            }

                            else -> {
                                Unit
                            }
                        }
                    })
                }

                EcoGuardDestination.Area -> {
                    AreaRoute(onEvent = { e ->
                        when (e) {
                            is AreaScreenEvent.TabSelect -> navigator.navigateToTab(e.tab)
                            AreaScreenEvent.CameraClick -> camera()
                            else -> Unit
                        }
                    })
                }

                EcoGuardDestination.Activity -> {
                    ActivityRoute(onEvent = { e ->
                        when (e) {
                            is ActivityScreenEvent.TabSelect -> {
                                navigator.navigateToTab(e.tab)
                            }

                            ActivityScreenEvent.CameraClick, ActivityScreenEvent.StartVerificationClick -> {
                                camera()
                            }

                            is ActivityScreenEvent.RecordClick -> {
                                navigator.push(
                                    EcoGuardDestination.VerificationDetail(e.recordId),
                                )
                            }

                            ActivityScreenEvent.MonthSelectorClick -> {
                                navigator.push(EcoGuardDestination.MonthPicker)
                            }

                            else -> {
                                Unit
                            }
                        }
                    })
                }

                EcoGuardDestination.Menu -> {
                    MenuRoute(onEvent = { e ->
                        when (e) {
                            is MenuScreenEvent.TabSelect -> {
                                navigator.navigateToTab(e.tab)
                            }

                            MenuScreenEvent.AreaClick -> {
                                navigator.navigateToTab(EcoBottomTab.AREA)
                            }

                            MenuScreenEvent.ApplicationResultClick -> {
                                navigator.push(EcoGuardDestination.Recruitment)
                            }

                            MenuScreenEvent.AppealHistoryClick -> {
                                navigator.push(EcoGuardDestination.AppealHistory)
                            }

                            MenuScreenEvent.NoticeClick -> {
                                navigator.push(EcoGuardDestination.Notices)
                            }

                            MenuScreenEvent.CleaningNotificationSettingsClick -> {
                                navigator.push(EcoGuardDestination.NotificationSettings)
                            }

                            MenuScreenEvent.LogoutConfirm -> {
                                onSignOut()
                            }

                            MenuScreenEvent.WithdrawalSucceeded -> {
                                onWithdrawalSuccess()
                            }

                            MenuScreenEvent.CameraClick -> {
                                camera()
                            }

                            else -> {
                                Unit
                            }
                        }
                    })
                }

                EcoGuardDestination.Notifications -> {
                    NotificationRoute(
                        navigationState.selectedTab,
                        navigator::goBack,
                        navigator::navigateToTab,
                        ::camera,
                        onOpenNotification = { target -> openNotificationTarget(target, navigator) },
                        onOpenApplicationResult = { applicationOrder, appliedDateTime ->
                            navigator.push(EcoGuardDestination.ApplicationResult(applicationOrder, appliedDateTime))
                        },
                    )
                }

                EcoGuardDestination.NotificationSettings -> {
                    NotificationSettingsRoute(onBack = navigator::goBack)
                }

                EcoGuardDestination.Notices -> {
                    NoticeListRoute(onEvent = { e ->
                        when (e) {
                            NoticeScreenEvent.BackClick -> {
                                navigator.goBack()
                            }

                            is NoticeScreenEvent.NoticeClick -> {
                                navigator.push(
                                    EcoGuardDestination.NoticeDetail(e.noticeId),
                                )
                            }

                            else -> {
                                Unit
                            }
                        }
                    })
                }

                is EcoGuardDestination.NoticeDetail -> {
                    NoticeDetailRoute(destination.noticeId, onEvent = { e ->
                        if (e == NoticeScreenEvent.BackClick || e == NoticeScreenEvent.ReturnToListClick) {
                            navigator.goBack()
                        } else if (e is NoticeScreenEvent.NoticeClick) {
                            navigator.push(EcoGuardDestination.NoticeDetail(e.noticeId))
                        }
                    })
                }

                EcoGuardDestination.Recruitment -> {
                    RecruitmentRoute(onEvent = { e ->
                        if (e ==
                            RecruitmentScreenEvent.BackClick
                        ) {
                            navigator.goBack()
                        } else if (e ==
                            RecruitmentScreenEvent.HomeClick
                        ) {
                            navigator.returnToHome()
                        }
                    }, onOpenApplication = {
                        id,
                        grade,
                        cls,
                        ->
                        navigator.push(EcoGuardDestination.Application(id, grade, cls))
                    })
                }

                is EcoGuardDestination.Application -> {
                    ApplicationRoute(
                        destination.recruitmentId,
                        ApplicationUiState(
                            destination.grade,
                            destination.classNo,
                            (menu as? MenuUiState.Content)?.studentNumber.orEmpty(),
                            (menu as? MenuUiState.Content)?.userName.orEmpty(),
                        ),
                        onEvent = { e ->
                            if (e ==
                                RecruitmentScreenEvent.BackClick
                            ) {
                                navigator.goBack()
                            } else if (e ==
                                RecruitmentScreenEvent.HomeClick
                            ) {
                                navigator.returnToHome()
                            }
                        },
                        onSubmitted = { r ->
                            navigator.push(EcoGuardDestination.ApplicationResult(r.applicationOrder, r.appliedDateTime))
                        },
                    )
                }

                is EcoGuardDestination.ApplicationResult -> {
                    ApplicationResultScreen(
                        ApplicationResultUiState.Completed(
                            destination.applicationOrder,
                            destination.appliedDateTime,
                        ),
                        onEvent = {
                            navigator.returnToHome()
                        },
                    )
                }

                is EcoGuardDestination.CameraGuide -> {
                    CameraGuideScreen(destination.areaName, onEvent = { e ->
                        if (e ==
                            VerificationScreenEvent.TakePhotoClick
                        ) {
                            navigator.push(
                                EcoGuardDestination.CameraCapture(
                                    destination.areaId,
                                    destination.areaName,
                                    destination.cleaningStartTime,
                                    destination.cleaningEndTime,
                                    destination.timeRemaining,
                                    destination.cleaningEndTime,
                                ),
                            )
                        } else if (e ==
                            VerificationScreenEvent.BackClick
                        ) {
                            navigator.goBack()
                        }
                    })
                }

                is EcoGuardDestination.CameraCapture -> {
                    CameraCaptureRoute(
                        destination.areaName,
                        destination.timeRemaining,
                        destination.deadlineTime,
                        onEvent = {
                            if (it == VerificationScreenEvent.BackClick ||
                                it == VerificationScreenEvent.CloseClick
                            ) {
                                navigator.goBack()
                            }
                        },
                        onPhotoCaptured = { p ->
                            navigator.push(
                                EcoGuardDestination.PhotoConfirm(
                                    destination.areaId,
                                    destination.areaName,
                                    destination.cleaningStartTime,
                                    destination.cleaningEndTime,
                                    java.time.LocalTime
                                        .now()
                                        .format(DateTimeFormatter.ofPattern("HH:mm")),
                                    destination.deadlineTime,
                                    p,
                                ),
                            )
                        },
                    )
                }

                is EcoGuardDestination.PhotoConfirm -> {
                    PhotoConfirmScreen(
                        destination.cleaningStartTime,
                        destination.cleaningEndTime,
                        destination.areaName,
                        destination.capturedTime,
                        onEvent = { e ->
                            when (e) {
                                VerificationScreenEvent.SendClick -> {
                                    submitViewModel.submit(destination.photoPath, destination.areaId)
                                }

                                VerificationScreenEvent.RetakeClick -> {
                                    File(destination.photoPath).delete()
                                    submitViewModel.reset()
                                    navigator.goBack()
                                }

                                VerificationScreenEvent.BackClick -> {
                                    File(destination.photoPath).delete()
                                    submitViewModel.reset()
                                    navigator.goBack()
                                }

                                else -> {
                                    Unit
                                }
                            }
                        },
                        photoPath = destination.photoPath,
                        isSending = upload is VerificationSubmissionUiState.Submitting,
                    )
                    when (val result = upload) {
                        is VerificationSubmissionUiState.Completed -> {
                            androidx.compose.runtime.LaunchedEffect(result) {
                                navigator.push(
                                    EcoGuardDestination.SubmissionCompleted(
                                        destination.areaName,
                                        result.submittedAt,
                                        result.verificationId,
                                        destination.photoPath,
                                    ),
                                )
                            }
                        }

                        VerificationSubmissionUiState.Failed -> {
                            androidx.compose.runtime.LaunchedEffect(
                                destination.photoPath,
                            ) {
                                navigator.push(
                                    EcoGuardDestination.UploadFailed(
                                        destination.areaId,
                                        destination.areaName,
                                        destination.photoPath,
                                        destination.deadlineTime,
                                    ),
                                )
                            }
                        }

                        else -> {
                            Unit
                        }
                    }
                }

                is EcoGuardDestination.UploadFailed -> {
                    UploadFailedScreen(destination.deadlineTime, onEvent = { e ->
                        when (e) {
                            VerificationScreenEvent.ResendSamePhotoClick -> {
                                submitViewModel.submit(destination.photoPath, destination.areaId)
                            }

                            VerificationScreenEvent.HomeClick -> {
                                File(destination.photoPath).delete()
                                submitViewModel.reset()
                                navigator.returnToHome()
                            }

                            VerificationScreenEvent.BackClick -> {
                                File(destination.photoPath).delete()
                                submitViewModel.reset()
                                navigator.returnToHome()
                            }

                            else -> {
                                Unit
                            }
                        }
                    })
                    if (upload is VerificationSubmissionUiState.Completed) {
                        androidx.compose.runtime.LaunchedEffect(upload) {
                            val result = upload as VerificationSubmissionUiState.Completed
                            navigator.push(
                                EcoGuardDestination.SubmissionCompleted(
                                    destination.areaName,
                                    result.submittedAt,
                                    result.verificationId,
                                    destination.photoPath,
                                ),
                            )
                        }
                    }
                }

                is EcoGuardDestination.SubmissionCompleted -> {
                    SubmissionCompletedScreen(destination.areaName, destination.submittedAt.toDisplayTime(), onEvent = {
                        File(destination.photoPath).delete()
                        submitViewModel.reset()
                        navigator.returnToHome()
                    })
                }

                EcoGuardDestination.AppealHistory -> {
                    AppealHistoryRoute(onEvent = { e ->
                        when (e) {
                            AppealScreenEvent.BackClick -> {
                                navigator.goBack()
                            }

                            AppealScreenEvent.HomeClick -> {
                                navigator.returnToHome()
                            }

                            AppealScreenEvent.ActivityRecordClick -> {
                                navigator.navigateToTab(EcoBottomTab.ACTIVITY)
                            }

                            is AppealScreenEvent.HistoryItemClick -> {
                                navigator.push(
                                    EcoGuardDestination.AppealResult(e.appealId),
                                )
                            }

                            else -> {
                                Unit
                            }
                        }
                    })
                }

                is EcoGuardDestination.AppealForm -> {
                    AppealFormRoute(
                        destination.recordId,
                        AppealFormUiState(
                            destination.rejectionReason,
                            "",
                            0,
                            3,
                            500,
                            destination.verificationDeadlineTime,
                        ),
                        onEvent = { if (it == AppealScreenEvent.BackClick) navigator.goBack() },
                        onSubmitted = {
                            navigator.goBack()
                            navigator.push(EcoGuardDestination.AppealHistory)
                        },
                    )
                }

                is EcoGuardDestination.AppealResult -> {
                    AppealResultRoute(
                        appealId = destination.appealId,
                        onBack = navigator::goBack,
                    )
                }

                is EcoGuardDestination.AppealSubmitted -> {
                    navigator.goBack()
                }

                is EcoGuardDestination.VerificationDetail -> {
                    VerificationDetailRoute(
                        verificationId = destination.recordId,
                        onEvent = { event ->
                            when (event) {
                                VerificationResultScreenEvent.BackClick -> {
                                    navigator
                                        .goBack()
                                }

                                VerificationResultScreenEvent.HomeClick -> {
                                    navigator
                                        .returnToHome()
                                }

                                else -> {
                                    Unit
                                }
                            }
                        },
                    )
                }

                EcoGuardDestination.Login,
                EcoGuardDestination.TeacherAccountGuide,
                EcoGuardDestination.VerificationTimeEnded,
                is EcoGuardDestination.VerificationResult,
                is EcoGuardDestination.VerificationDayOff,
                is EcoGuardDestination.VerificationBlocked,
                is EcoGuardDestination.AppealSendFailed,
                EcoGuardDestination.MonthPicker,
                EcoGuardDestination.LogoutConfirm,
                EcoGuardDestination.WithdrawConfirm,
                -> {
                    navigator.goBack()
                }
            }
        }
    }
    BackHandler(navigationState.currentBackStack.size == 1 && navigationState.canGoBack) { navigator.goBack() }
    NavDisplay(
        entries = navigationState.toEntries(provider),
        onBack = navigator::goBack,
        sceneStrategies = listOf(DialogSceneStrategy(), EcoGuardBottomSheetSceneStrategy()),
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        predictivePopTransitionSpec = { _ ->
            EnterTransition.None togetherWith ExitTransition.None
        },
    )
}

private fun String.toDisplayTime(): String =
    runCatching {
        DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(this))
    }.getOrElse { substringAfter('T').take(5).ifBlank { this } }

@Composable
internal fun RefreshHomeAfterVerification(
    upload: VerificationSubmissionUiState,
    claimRefresh: (Long) -> Boolean,
    refreshHome: () -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(upload) {
        if (upload is VerificationSubmissionUiState.Completed && claimRefresh(upload.verificationId)) {
            refreshHome()
        }
    }
}

@Composable
internal fun RefreshHomeAfterApplication(
    successfulSubmissionCount: Long,
    claimRefresh: (Long) -> Boolean,
    refreshHome: () -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(successfulSubmissionCount) {
        if (successfulSubmissionCount > 0 && claimRefresh(successfulSubmissionCount)) {
            refreshHome()
        }
    }
}

internal fun cameraUnavailableMessage(home: HomeUiState): Int {
    val status = ((home as? HomeUiState.Content)?.section as? HomeSectionUiModel.Cleaning)?.todayCleaning?.status
    return when (status) {
        is TodayCleaningStatus.OutsideVerificationTime -> {
            when (status.reason) {
                VerificationUnavailableReason.BEFORE_START -> R.string.home_outside_verification_time
                VerificationUnavailableReason.AFTER_END -> R.string.verification_time_ended
                VerificationUnavailableReason.WEEKEND -> R.string.verification_weekend_title
                VerificationUnavailableReason.VACATION -> R.string.verification_vacation_title
                VerificationUnavailableReason.ALREADY_SUBMITTED -> R.string.home_already_submitted
                VerificationUnavailableReason.UNKNOWN -> R.string.home_verification_unavailable
            }
        }

        is TodayCleaningStatus.AiReviewing, is TodayCleaningStatus.TeacherReviewing,
        is TodayCleaningStatus.Approved, is TodayCleaningStatus.Rejected,
        -> {
            R.string.home_already_submitted
        }

        else -> {
            R.string.home_verification_unavailable
        }
    }
}
