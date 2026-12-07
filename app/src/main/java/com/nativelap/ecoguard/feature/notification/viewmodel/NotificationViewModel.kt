package com.nativelap.ecoguard.feature.notification.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nativelap.ecoguard.core.domain.result.AppError
import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.feature.notification.module.domain.model.NotificationInbox
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.GetNotificationsUseCase
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.MarkAllNotificationsReadUseCase
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.MarkNotificationReadUseCase
import com.nativelap.ecoguard.feature.recruitment.module.domain.model.MyApplicationStatus
import com.nativelap.ecoguard.feature.recruitment.module.domain.usecase.GetMyApplicationStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel
    @Inject
    constructor(
        private val getNotifications: GetNotificationsUseCase,
        private val markNotificationRead: MarkNotificationReadUseCase,
        private val markAllNotificationsRead: MarkAllNotificationsReadUseCase,
        private val getMyApplicationStatus: GetMyApplicationStatusUseCase,
    ) : ViewModel() {
        private val mutableUiState = MutableStateFlow<NotificationUiState>(NotificationUiState.Loading)
        val uiState = mutableUiState.asStateFlow()
        private val mutableEffects = MutableSharedFlow<NotificationEffect>()
        val effects = mutableEffects.asSharedFlow()
        private val mutationQueue =
            NotificationMutationQueue { isPending ->
                mutableUiState.update { currentState ->
                    if (currentState is NotificationUiState.Content) {
                        currentState.copy(isUpdatingReadState = isPending)
                    } else {
                        currentState
                    }
                }
            }
        private var isLoadingApplicationResult = false
        private var notificationLoadJob: Job? = null
        private var notificationLoadGeneration = 0L

        init {
            loadNotifications()
        }

        fun retry() {
            loadNotifications()
        }

        fun markRead(notificationId: Long) {
            val notification =
                (mutableUiState.value as? NotificationUiState.Content)
                    ?.notifications
                    ?.firstOrNull { it.notificationId == notificationId }
            if (notification == null || notification.isRead) return

            viewModelScope.launch {
                mutationQueue.enqueue {
                    when (markNotificationRead(notificationId)) {
                        is AppResult.Success -> refreshNotifications()
                        is AppResult.Failure -> mutableEffects.emit(NotificationEffect.UpdateFailed)
                    }
                }
            }
        }

        fun markReadFromPush(notificationId: Long) {
            if (notificationId <= 0L) return
            viewModelScope.launch {
                mutationQueue.enqueue {
                    when (markNotificationRead(notificationId)) {
                        is AppResult.Success -> refreshNotifications()
                        is AppResult.Failure -> mutableEffects.emit(NotificationEffect.UpdateFailed)
                    }
                }
            }
        }

        fun markAllRead() {
            viewModelScope.launch {
                mutationQueue.enqueue {
                    when (markAllNotificationsRead()) {
                        is AppResult.Success -> refreshNotifications()
                        is AppResult.Failure -> mutableEffects.emit(NotificationEffect.UpdateFailed)
                    }
                }
            }
        }

        fun targetFor(notificationId: Long): NotificationTarget? =
            (mutableUiState.value as? NotificationUiState.Content)
                ?.notifications
                ?.firstOrNull { it.notificationId == notificationId }
                ?.target

        fun loadApplicationResult() {
            if (isLoadingApplicationResult) return
            isLoadingApplicationResult = true

            viewModelScope.launch {
                try {
                    when (val result = getMyApplicationStatus()) {
                        is AppResult.Success -> {
                            val applicationResult = result.value.toNotificationApplicationResult()
                            if (applicationResult == null) {
                                mutableEffects.emit(NotificationEffect.ApplicationResultUnavailable)
                            } else {
                                mutableEffects.emit(
                                    NotificationEffect.ApplicationResultReady(
                                        applicationOrder = applicationResult.first,
                                        appliedDateTime = applicationResult.second,
                                    ),
                                )
                            }
                        }

                        is AppResult.Failure -> {
                            if (result.error is AppError.Http &&
                                result.error.statusCode == APPLICATION_NOT_FOUND_STATUS_CODE
                            ) {
                                mutableEffects.emit(NotificationEffect.ApplicationNotFound)
                            } else {
                                mutableEffects.emit(NotificationEffect.ApplicationLoadFailed)
                            }
                        }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    mutableEffects.emit(NotificationEffect.ApplicationLoadFailed)
                } finally {
                    isLoadingApplicationResult = false
                }
            }
        }

        private fun loadNotifications(isUpdatingReadState: Boolean = false) {
            val generation = ++notificationLoadGeneration
            notificationLoadJob?.cancel()
            mutableUiState.value = NotificationUiState.Loading
            notificationLoadJob =
                viewModelScope.launch {
                    val result = getNotifications().toUiState(isUpdatingReadState)
                    if (generation != notificationLoadGeneration) return@launch
                    mutableUiState.value = result
                }
        }

        private suspend fun refreshNotifications() {
            val generation = ++notificationLoadGeneration
            notificationLoadJob?.cancel()
            val result = getNotifications().toUiState(isUpdatingReadState = true)
            if (generation != notificationLoadGeneration) return
            mutableUiState.value = result
        }
    }

sealed interface NotificationEffect {
    data object UpdateFailed : NotificationEffect

    data object ApplicationNotFound : NotificationEffect

    data object ApplicationLoadFailed : NotificationEffect

    data object ApplicationResultUnavailable : NotificationEffect

    data class ApplicationResultReady(
        val applicationOrder: Int,
        val appliedDateTime: String,
    ) : NotificationEffect
}

private fun MyApplicationStatus.toNotificationApplicationResult(): Pair<Int, String>? {
    val order = order?.takeIf { it in 1L..Int.MAX_VALUE.toLong() }?.toInt() ?: return null
    val dateTime = appliedAt?.takeIf { it.isNotBlank() } ?: return null
    val localDateTimeFormatter = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREAN)
    val appliedDateTime =
        try {
            LocalDateTime.parse(dateTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME).format(localDateTimeFormatter)
        } catch (_: DateTimeParseException) {
            try {
                val offsetDateTime = OffsetDateTime.parse(dateTime, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                val offsetLabel = DateTimeFormatter.ofPattern("xxx", Locale.KOREAN).format(offsetDateTime)
                "${offsetDateTime.format(localDateTimeFormatter)} ($offsetLabel)"
            } catch (_: DateTimeParseException) {
                return null
            }
        }
    return order to appliedDateTime
}

private const val APPLICATION_NOT_FOUND_STATUS_CODE = 404

private fun AppResult<NotificationInbox>.toUiState(isUpdatingReadState: Boolean = false): NotificationUiState =
    when (this) {
        is AppResult.Success -> {
            if (value.notifications.isEmpty()) {
                NotificationUiState.Empty
            } else {
                NotificationUiState.Content(
                    unreadCount = value.unreadCount,
                    isUpdatingReadState = isUpdatingReadState,
                    notifications =
                        value.notifications.map { notification ->
                            NotificationUiModel(
                                notificationId = notification.id,
                                type = notification.type,
                                title = notification.title,
                                body = notification.body,
                                sentDate = notification.createdAt.toNotificationDate(),
                                target = toNotificationTarget(notification.type, notification.refId),
                                isRead = notification.isRead,
                            )
                        },
                )
            }
        }

        is AppResult.Failure -> {
            NotificationUiState.Failed
        }
    }

private fun String.toNotificationDate(): String =
    runCatching {
        OffsetDateTime.parse(this).format(NOTIFICATION_DATE_FORMATTER)
    }.recoverCatching {
        LocalDateTime.parse(this).format(NOTIFICATION_DATE_FORMATTER)
    }.getOrDefault(this)

private val NOTIFICATION_DATE_FORMATTER = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREAN)
