package com.nativelap.ecoguard.feature.menu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.feature.activity.module.domain.usecase.GetMyActivityUseCase
import com.nativelap.ecoguard.feature.cleaningarea.module.domain.usecase.GetMyCleaningAssignmentUseCase
import com.nativelap.ecoguard.feature.notification.service.NotificationTokenRegistrationCoordinator
import com.nativelap.ecoguard.feature.recruitment.module.domain.usecase.GetMyApplicationStatusUseCase
import com.nativelap.ecoguard.feature.user.module.domain.usecase.GetMyProfileUseCase
import com.nativelap.ecoguard.feature.user.module.domain.usecase.WithdrawUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class MenuViewModel
    @Inject
    constructor(
        private val getMyProfile: GetMyProfileUseCase,
        private val withdrawUseCase: WithdrawUseCase,
        private val getMyActivity: GetMyActivityUseCase,
        private val getMyCleaningAssignment: GetMyCleaningAssignmentUseCase,
        private val getMyApplicationStatus: GetMyApplicationStatusUseCase,
        private val notificationTokenRegistrationCoordinator: NotificationTokenRegistrationCoordinator,
    ) : ViewModel() {
        private val mutableUiState = MutableStateFlow<MenuUiState>(MenuUiState.Loading)
        val uiState = mutableUiState.asStateFlow()
        private var profileLoadJob: Job? = null
        private var profileLoadGeneration = 0L

        init {
            loadProfile()
        }

        fun retry() {
            loadProfile()
        }

        fun withdraw() {
            val current = mutableUiState.value as? MenuUiState.Content ?: return
            if (current.isWithdrawing || current.isWithdrawn) return

            mutableUiState.update {
                current.copy(isWithdrawing = true, hasWithdrawalFailed = false)
            }
            viewModelScope.launch {
                var withdrawalSucceeded = false
                try {
                    try {
                        notificationTokenRegistrationCoordinator.unregisterCurrentTokenBeforeSignOut()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        // Token unregister is best effort; account withdrawal still proceeds.
                    }

                    when (withdrawUseCase()) {
                        is AppResult.Success -> {
                            withdrawalSucceeded = true
                            mutableUiState.update { state ->
                                (state as? MenuUiState.Content)?.copy(
                                    isWithdrawing = false,
                                    isWithdrawn = true,
                                ) ?: state
                            }
                        }

                        is AppResult.Failure -> {
                            mutableUiState.update { state ->
                                (state as? MenuUiState.Content)?.copy(
                                    isWithdrawing = false,
                                    hasWithdrawalFailed = true,
                                ) ?: state
                            }
                        }
                    }
                } finally {
                    if (!withdrawalSucceeded) {
                        withContext(NonCancellable) {
                            notificationTokenRegistrationCoordinator.allowRegistrationAfterFailedLocalSignOut()
                        }
                    }
                }
            }
        }

        private fun loadProfile() {
            val generation = ++profileLoadGeneration
            profileLoadJob?.cancel()
            val previousContent = mutableUiState.value as? MenuUiState.Content
            mutableUiState.value =
                previousContent?.copy(
                    isSupplementalDataLoading = true,
                    activityLoadFailed = false,
                    assignmentLoadFailed = false,
                    applicationLoadFailed = false,
                ) ?: MenuUiState.Loading
            profileLoadJob =
                viewModelScope.launch {
                    val profileResult = getMyProfile()
                    if (generation != profileLoadGeneration) return@launch
                    val profileState = profileResult.toMenuUiState() as? MenuUiState.Content ?: previousContent
                    if (profileState !is MenuUiState.Content) {
                        mutableUiState.value = MenuUiState.Failed
                        return@launch
                    }
                    val activity = async { getMyActivity() }
                    val assignment = async { getMyCleaningAssignment() }
                    val application = async { getMyApplicationStatus() }
                    val activityResult = activity.await()
                    val assignmentResult = assignment.await()
                    val applicationResult = application.await()
                    if (generation != profileLoadGeneration) return@launch
                    mutableUiState.value =
                        profileState.withSupplementalData(activityResult, assignmentResult, applicationResult)
                }
        }
    }
