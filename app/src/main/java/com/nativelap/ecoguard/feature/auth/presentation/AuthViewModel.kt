package com.nativelap.ecoguard.feature.auth.presentation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nativelap.ecoguard.core.network.NetworkResult
import com.nativelap.ecoguard.feature.auth.domain.CancelAuthUseCase
import com.nativelap.ecoguard.feature.auth.domain.ClearSessionAfterWithdrawalUseCase
import com.nativelap.ecoguard.feature.auth.domain.CompleteAuthUseCase
import com.nativelap.ecoguard.feature.auth.domain.ObserveSessionUseCase
import com.nativelap.ecoguard.feature.auth.domain.RejectAuthUseCase
import com.nativelap.ecoguard.feature.auth.domain.SignOutResult
import com.nativelap.ecoguard.feature.auth.domain.SignOutUseCase
import com.nativelap.ecoguard.feature.auth.domain.StartAuthUseCase
import com.nativelap.ecoguard.feature.notification.service.NotificationTokenRegistrationCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AuthViewModel
    @Inject
    constructor(
        private val observeSessionUseCase: ObserveSessionUseCase,
        private val startAuthUseCase: StartAuthUseCase,
        private val completeAuthUseCase: CompleteAuthUseCase,
        private val rejectAuthUseCase: RejectAuthUseCase,
        private val cancelAuthUseCase: CancelAuthUseCase,
        private val signOutUseCase: SignOutUseCase,
        private val clearSessionAfterWithdrawal: ClearSessionAfterWithdrawalUseCase,
        private val notificationTokenRegistrationCoordinator: NotificationTokenRegistrationCoordinator,
    ) : ViewModel() {
        private val mutableUiState = MutableStateFlow(AuthUiState())
        val uiState = mutableUiState.asStateFlow()
        private var awaitingExternalAuth = false
        private var callbackHandled = false

        init {
            viewModelScope.launch {
                observeSessionUseCase().collect { session ->
                    mutableUiState.update { state -> state.copy(sessionId = session?.sessionId) }
                }
            }
        }

        fun startLogin() {
            if (mutableUiState.value.isLoggingIn) return
            callbackHandled = false
            val previousState = mutableUiState.value
            val retryLogoutBeforeLogin = previousState.hasSessionClearFailed || previousState.hasRetryableLogoutPending
            if (retryLogoutBeforeLogin) {
                mutableUiState.update { state -> state.copy(isLoggingIn = true) }
            }
            viewModelScope.launch {
                if (retryLogoutBeforeLogin) {
                    val retryResult = performSignOut()
                    if (!retryResult.localSessionCleared) {
                        mutableUiState.update { state ->
                            state.copy(
                                isLoggingIn = false,
                                hasSessionClearFailed = true,
                            )
                        }
                        return@launch
                    }
                    mutableUiState.update { state ->
                        state.copy(
                            hasServerLogoutFailed = retryResult.serverLogoutFailed,
                            hasRetryableLogoutPending = retryResult.hasRetryableLogoutPending,
                        )
                    }
                }
                mutableUiState.update { state ->
                    state.copy(
                        isLoggingIn = true,
                        hasLoginFailed = false,
                        hasSessionClearFailed = false,
                        hasServerLogoutFailed = state.hasServerLogoutFailed && state.hasRetryableLogoutPending,
                    )
                }
                when (val result = startAuthUseCase()) {
                    is NetworkResult.Success -> {
                        mutableUiState.update { state ->
                            state.copy(authorizationUrl = result.value)
                        }
                    }

                    is NetworkResult.Failure -> {
                        showLoginFailure()
                    }
                }
            }
        }

        fun onAuthorizationUrlHandled(opened: Boolean) {
            mutableUiState.update { state -> state.copy(authorizationUrl = null) }
            if (opened) {
                awaitingExternalAuth = true
            } else {
                cancelAuthUseCase()
                awaitingExternalAuth = false
                showLoginFailure()
            }
        }

        fun onExternalAuthReturned() {
            if (!awaitingExternalAuth) return
            awaitingExternalAuth = false
            if (mutableUiState.value.sessionId == null) {
                cancelAuthUseCase()
                showLoginFailure()
            }
        }

        fun handleAuthCallback(uri: Uri): Boolean {
            if (!uri.isAuthCallbackUri()) return false
            if (callbackHandled) return true
            callbackHandled = true
            awaitingExternalAuth = false
            val state = uri.getQueryParameter(STATE_PARAMETER)
            val authCode = uri.getQueryParameter(CODE_PARAMETER)
            val error = uri.getQueryParameter(ERROR_PARAMETER)
            mutableUiState.update { state -> state.copy(isLoggingIn = true, hasLoginFailed = false) }
            viewModelScope.launch {
                if (!uri.hasValidAuthCallbackParameters() || state.isNullOrBlank() || state.length > MAX_STATE_LENGTH) {
                    cancelAuthUseCase()
                    showLoginFailure()
                } else if (error != null) {
                    rejectAuthUseCase(state)
                    showLoginFailure()
                } else {
                    when (completeAuthUseCase(authCode.orEmpty(), state)) {
                        is NetworkResult.Success -> mutableUiState.update { state -> state.copy(isLoggingIn = false) }
                        is NetworkResult.Failure -> showLoginFailure()
                    }
                }
            }
            return true
        }

        fun signOut() {
            if (mutableUiState.value.isLoggingIn) return
            mutableUiState.update { state -> state.copy(isLoggingIn = true) }
            viewModelScope.launch {
                val result = performSignOut()
                mutableUiState.update { state ->
                    state.copy(
                        isLoggingIn = false,
                        hasSessionClearFailed = !result.localSessionCleared,
                        hasServerLogoutFailed = result.serverLogoutFailed,
                        hasRetryableLogoutPending = result.hasRetryableLogoutPending,
                    )
                }
            }
        }

        private suspend fun performSignOut(): SignOutResult =
            try {
                try {
                    notificationTokenRegistrationCoordinator.unregisterCurrentTokenBeforeSignOut()
                } catch (exception: kotlinx.coroutines.CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    // Token unregister is best effort; sign-out still clears the local session.
                }
                signOutUseCase()
            } finally {
                withContext(NonCancellable) {
                    notificationTokenRegistrationCoordinator.allowRegistrationAfterFailedLocalSignOut()
                }
            }

        fun onWithdrawalSucceeded() {
            val cleared = clearSessionAfterWithdrawal()
            mutableUiState.update { state ->
                state.copy(
                    isLoggingIn = false,
                    hasSessionClearFailed = !cleared,
                    hasLoginFailed = false,
                )
            }
        }

        private fun showLoginFailure() {
            mutableUiState.update { state ->
                state.copy(isLoggingIn = false, hasLoginFailed = true, authorizationUrl = null)
            }
        }

        private fun Uri.isAuthCallbackUri(): Boolean =
            scheme == AUTH_CALLBACK_SCHEME &&
                host == AUTH_CALLBACK_HOST &&
                port == -1 &&
                path == AUTH_CALLBACK_PATH &&
                userInfo == null &&
                fragment == null

        private fun Uri.hasValidAuthCallbackParameters(): Boolean =
            queryParameterNames.all { name -> name in ALLOWED_CALLBACK_PARAMETERS } &&
                ALLOWED_CALLBACK_PARAMETERS.all { name -> getQueryParameters(name).size <= 1 } &&
                (getQueryParameter(ERROR_DESCRIPTION_PARAMETER) == null || getQueryParameter(ERROR_PARAMETER) != null)

        private companion object {
            const val AUTH_CALLBACK_SCHEME = "ecoguard"
            const val AUTH_CALLBACK_HOST = "auth"
            const val AUTH_CALLBACK_PATH = "/callback"
            const val CODE_PARAMETER = "code"
            const val STATE_PARAMETER = "state"
            const val ERROR_PARAMETER = "error"
            const val ERROR_DESCRIPTION_PARAMETER = "error_description"
            const val MAX_STATE_LENGTH = 128
            val ALLOWED_CALLBACK_PARAMETERS =
                setOf(CODE_PARAMETER, STATE_PARAMETER, ERROR_PARAMETER, ERROR_DESCRIPTION_PARAMETER)
        }
    }
