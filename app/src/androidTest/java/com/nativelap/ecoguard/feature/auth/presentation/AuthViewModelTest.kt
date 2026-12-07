package com.nativelap.ecoguard.feature.auth.presentation

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nativelap.ecoguard.core.domain.result.AppError
import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.core.network.NetworkError
import com.nativelap.ecoguard.core.network.NetworkResult
import com.nativelap.ecoguard.feature.auth.domain.AuthRepository
import com.nativelap.ecoguard.feature.auth.domain.AuthSession
import com.nativelap.ecoguard.feature.auth.domain.CancelAuthUseCase
import com.nativelap.ecoguard.feature.auth.domain.ClearSessionAfterWithdrawalUseCase
import com.nativelap.ecoguard.feature.auth.domain.CompleteAuthUseCase
import com.nativelap.ecoguard.feature.auth.domain.ObserveSessionUseCase
import com.nativelap.ecoguard.feature.auth.domain.RejectAuthUseCase
import com.nativelap.ecoguard.feature.auth.domain.SessionRepository
import com.nativelap.ecoguard.feature.auth.domain.SignOutUseCase
import com.nativelap.ecoguard.feature.auth.domain.StartAuthUseCase
import com.nativelap.ecoguard.feature.notification.module.data.remote.FcmRegistrationTokenProvider
import com.nativelap.ecoguard.feature.notification.module.domain.model.NotificationInbox
import com.nativelap.ecoguard.feature.notification.module.domain.model.NotificationSetting
import com.nativelap.ecoguard.feature.notification.module.domain.repository.NotificationRepository
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.RegisterNotificationTokenUseCase
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.UnregisterNotificationTokenUseCase
import com.nativelap.ecoguard.feature.notification.service.NotificationTokenRegistrationCoordinator
import com.nativelap.ecoguard.feature.user.module.domain.model.UserProfile
import com.nativelap.ecoguard.feature.user.module.domain.repository.UserRepository
import com.nativelap.ecoguard.feature.user.module.domain.usecase.LogoutUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthViewModelTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var repository: FakeAuthRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var viewModel: AuthViewModel
    private val viewModelStore = ViewModelStore()

    @Before
    fun setUp() {
        composeRule.setContent {}
        repository = FakeAuthRepository()
        userRepository = FakeUserRepository()
        viewModel =
            AuthViewModel(
                ObserveSessionUseCase(repository),
                StartAuthUseCase(repository),
                CompleteAuthUseCase(repository),
                RejectAuthUseCase(repository),
                CancelAuthUseCase(repository),
                SignOutUseCase(repository, LogoutUseCase(userRepository)),
                ClearSessionAfterWithdrawalUseCase(repository),
                notificationTokenRegistrationCoordinator(),
            ).also { viewModelStore.put("auth-view-model", it) }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun startLoginFailureEndsLoadingAndShowsTheFailureState() {
        repository.startResult = NetworkResult.Failure(NetworkError.Connectivity)

        composeRule.runOnIdle { viewModel.startLogin() }
        waitUntil { viewModel.uiState.value.hasLoginFailed }

        assertFalse(viewModel.uiState.value.isLoggingIn)
        assertEquals(null, viewModel.uiState.value.authorizationUrl)
    }

    @Test
    fun accountWithdrawalClearsLocalSessionAndPendingLogoutTokensWithoutCallingLogout() {
        repository.session.value = AuthSession("session", "access", "refresh", null)
        repository.rememberPendingLogout("stale-access")

        viewModel.onWithdrawalSucceeded()

        assertEquals(null, repository.session.value)
        assertTrue(repository.pendingLogoutAccessTokens().isEmpty())
        assertTrue(userRepository.logoutTokens.isEmpty())
        assertFalse(viewModel.uiState.value.hasSessionClearFailed)
    }

    @Test
    fun repeatedStartLoginWhileAuthorizationIsPendingIsIgnored() {
        composeRule.runOnIdle {
            viewModel.startLogin()
            viewModel.startLogin()
        }
        waitUntil { viewModel.uiState.value.authorizationUrl != null }

        assertEquals(1, repository.startCalls)
    }

    @Test
    fun failedToOpenAuthorizationUrlCancelsThePendingLogin() {
        startAuthorization()

        composeRule.runOnIdle { viewModel.onAuthorizationUrlHandled(false) }

        assertTrue(repository.cancelCount == 1)
        assertTrue(viewModel.uiState.value.hasLoginFailed)
        assertFalse(viewModel.uiState.value.isLoggingIn)
    }

    @Test
    fun externalAuthReturnWithoutSessionShowsFailure() {
        startAuthorization()

        composeRule.runOnIdle {
            viewModel.onAuthorizationUrlHandled(true)
            viewModel.onExternalAuthReturned()
        }

        assertTrue(viewModel.uiState.value.hasLoginFailed)
        assertFalse(viewModel.uiState.value.isLoggingIn)
    }

    @Test
    fun validAuthCallbackExchangesCodeAndPublishesTheSession() {
        startAuthorization()
        var wasHandled = false

        composeRule.runOnIdle {
                wasHandled = viewModel.handleAuthCallback(validAuthCallback())
        }
        waitUntil { !viewModel.uiState.value.isLoggingIn && viewModel.uiState.value.sessionId != null }

        assertTrue(wasHandled)
        assertFalse(viewModel.uiState.value.hasLoginFailed)
        assertEquals("test-session", viewModel.uiState.value.sessionId)
        assertEquals(1, repository.exchangeCount)
        assertEquals("one-time-code", repository.lastAuthCode)
    }

    @Test
    fun authCallbackRejectsUntrustedUrlsAndDuplicateOrUnknownParameters() {
        val invalidLinks =
            listOf(
                "https://ecoguard/auth/callback?code=code&state=test-state",
                "ecoguard://evil/callback?code=code&state=test-state",
                "ecoguard://auth:444/callback?code=code&state=test-state",
                "ecoguard://user@auth/callback?code=code&state=test-state",
                "ecoguard://auth/other?code=code&state=test-state",
                "ecoguard://auth/callback?code=code&state=test-state#fragment",
            )

        invalidLinks.forEach { callbackUrl ->
            var wasHandled = true
            composeRule.runOnIdle {
                wasHandled = viewModel.handleAuthCallback(Uri.parse(callbackUrl))
            }
            assertFalse(callbackUrl, wasHandled)
        }
        assertEquals(0, repository.exchangeCount)
    }

    @Test
    fun authCallbackRejectsUnknownOrDuplicatedParameters() {
        val invalidLinks =
            listOf(
                "$AUTH_CALLBACK?code=code&state=test-state&extra=value",
                "$AUTH_CALLBACK?code=first&code=second&state=test-state",
                "$AUTH_CALLBACK?code=code&state=first&state=second",
                "$AUTH_CALLBACK?error=access_denied&state=test-state&error_description=one&error_description=two",
                "$AUTH_CALLBACK?code=code&state=test-state&error_description=unexpected",
            )
        invalidLinks.forEach { callbackUrl ->
            var wasHandled = false
            composeRule.runOnIdle {
                wasHandled = viewModel.handleAuthCallback(Uri.parse(callbackUrl))
            }
            assertTrue(callbackUrl, wasHandled)
        }
        waitUntil { viewModel.uiState.value.hasLoginFailed }
        assertEquals(0, repository.exchangeCount)
    }

    @Test
    fun callbackRejectsMismatchedStateAndProviderErrorsWithoutExchanging() {
        startAuthorization()
        var wasHandled = false

        composeRule.runOnIdle {
            wasHandled =
                viewModel.handleAuthCallback(
                    Uri.parse("$AUTH_CALLBACK?code=one-time-code&state=different-state"),
                )
        }
        waitUntil { viewModel.uiState.value.hasLoginFailed }

        assertTrue(wasHandled)
        assertEquals(0, repository.exchangeCount)

        startAuthorization()
        composeRule.runOnIdle {
            wasHandled =
                viewModel.handleAuthCallback(Uri.parse("$AUTH_CALLBACK?error=access_denied&state=test-state"))
        }
        waitUntil { viewModel.uiState.value.hasLoginFailed }

        assertTrue(wasHandled)
        assertEquals(0, repository.exchangeCount)
    }

    @Test
    fun callbackWithoutCodeConsumesTheStateWithoutExchanging() {
        startAuthorization()
        var wasHandled = false

        composeRule.runOnIdle {
            wasHandled = viewModel.handleAuthCallback(Uri.parse("$AUTH_CALLBACK?state=test-state"))
        }
        waitUntil { viewModel.uiState.value.hasLoginFailed }

        assertTrue(wasHandled)
        assertEquals(0, repository.exchangeCount)
    }

    @Test
    fun signOutClearsLocalSessionAndKeepsRetryableServerFailure() {
        repository.session.value = AuthSession("test-session", "access-token", "refresh-token", null)
        userRepository.logoutResult = AppResult.Failure(AppError.Connectivity)

        composeRule.runOnIdle { viewModel.signOut() }
        waitUntil { !viewModel.uiState.value.isLoggingIn && viewModel.uiState.value.hasServerLogoutFailed }

        assertEquals(null, viewModel.uiState.value.sessionId)
        assertTrue(viewModel.uiState.value.hasRetryableLogoutPending)
        assertEquals(listOf("access-token"), userRepository.logoutTokens)
    }

    @Test
    fun nextLoginRetriesPendingServerLogoutBeforeStartingAuthorization() {
        repository.session.value = AuthSession("test-session", "access-token", "refresh-token", null)
        userRepository.logoutResult = AppResult.Failure(AppError.Connectivity)

        composeRule.runOnIdle { viewModel.signOut() }
        waitUntil { !viewModel.uiState.value.isLoggingIn && viewModel.uiState.value.hasRetryableLogoutPending }
        userRepository.logoutResult = AppResult.Success(Unit)

        composeRule.runOnIdle { viewModel.startLogin() }
        waitUntil { viewModel.uiState.value.authorizationUrl != null }

        assertEquals(listOf("access-token", "access-token"), userRepository.logoutTokens)
        assertFalse(viewModel.uiState.value.hasRetryableLogoutPending)
        assertEquals(1, repository.startCalls)
    }

    @Test
    fun repeatedSignOutWhileLogoutIsPendingIsIgnored() {
        repository.session.value = AuthSession("test-session", "access-token", "refresh-token", null)
        val logoutCompletion = CompletableDeferred<AppResult<Unit>>()
        userRepository.logoutCompletion = logoutCompletion

        composeRule.runOnIdle {
            viewModel.signOut()
            viewModel.signOut()
        }
        waitUntil { viewModel.uiState.value.isLoggingIn }
        assertEquals(1, userRepository.logoutTokens.size)

        logoutCompletion.complete(AppResult.Success(Unit))
        waitUntil { !viewModel.uiState.value.isLoggingIn && viewModel.uiState.value.sessionId == null }

        assertEquals(listOf("access-token"), userRepository.logoutTokens)
    }

    private fun startAuthorization() {
        composeRule.runOnIdle { viewModel.startLogin() }
        waitUntil { viewModel.uiState.value.authorizationUrl != null }
        composeRule.runOnIdle { viewModel.onAuthorizationUrlHandled(true) }
    }

    private fun validAuthCallback(): Uri = Uri.parse("$AUTH_CALLBACK?code=one-time-code&state=test-state")

    private fun notificationTokenRegistrationCoordinator(): NotificationTokenRegistrationCoordinator {
        val notificationRepository = FakeNotificationRepository()
        return NotificationTokenRegistrationCoordinator(
            ObserveSessionUseCase(repository),
            object : FcmRegistrationTokenProvider {
                override suspend fun getCurrentToken(): String? = null
            },
            RegisterNotificationTokenUseCase(notificationRepository),
            UnregisterNotificationTokenUseCase(notificationRepository),
        )
    }

    private fun waitUntil(condition: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = 5_000, condition = condition)
    }

    private class FakeAuthRepository :
        AuthRepository,
        SessionRepository {
        override val session = MutableStateFlow<AuthSession?>(null)
        var startResult: NetworkResult<String> =
            NetworkResult.Success("https://oauth.authorization.datagsm.kr/authorize")
        var completeResult: NetworkResult<Unit> = NetworkResult.Success(Unit)
        var cancelCount = 0
        var startCalls = 0
        var exchangeCount = 0
        var lastAuthCode: String? = null
        private var pendingState: String? = null
        private val retryableLogoutTokens = linkedSetOf<String>()

        override suspend fun startLogin(): NetworkResult<String> {
            startCalls += 1
            if (startResult is NetworkResult.Success) pendingState = "test-state"
            return startResult
        }

        override suspend fun completeLogin(
            authCode: String,
            state: String,
        ): NetworkResult<Unit> {
            if (state != pendingState) return NetworkResult.Failure(NetworkError.InvalidResponse)
            pendingState = null
            if (authCode.isBlank()) return NetworkResult.Failure(NetworkError.InvalidResponse)
            exchangeCount += 1
            lastAuthCode = authCode
            if (completeResult is NetworkResult.Success) {
                session.value = AuthSession("test-session", "access", "refresh", null)
            }
            return completeResult
        }

        override suspend fun rejectLogin(state: String): Boolean {
            if (state != pendingState) return false
            pendingState = null
            return true
        }

        override fun cancelLogin() {
            cancelCount += 1
            pendingState = null
        }

        override fun accessToken(): String? = session.value?.accessToken

        override fun clearLocalSession(): Boolean {
            session.value = null
            return true
        }

        override fun pendingLogoutAccessTokens(): List<String> = retryableLogoutTokens.toList()

        override fun rememberPendingLogout(accessToken: String) {
            retryableLogoutTokens.add(accessToken)
        }

        override fun clearPendingLogout(accessToken: String) {
            retryableLogoutTokens.remove(accessToken)
        }
    }

    private class FakeUserRepository : UserRepository {
        var logoutResult: AppResult<Unit> = AppResult.Success(Unit)
        var logoutCompletion: CompletableDeferred<AppResult<Unit>>? = null
        val logoutTokens = mutableListOf<String>()

        override suspend fun getMyProfile(): AppResult<UserProfile> = error("Unused")

        override suspend fun withdraw(): AppResult<Unit> = error("Unused")

        override suspend fun logout(accessToken: String): AppResult<Unit> {
            logoutTokens += accessToken
            return logoutCompletion?.await() ?: logoutResult
        }
    }

    private class FakeNotificationRepository : NotificationRepository {
        override suspend fun getNotifications(limit: Int): AppResult<NotificationInbox> = error("Unused")

        override suspend fun markRead(notificationId: Long): AppResult<Unit> = error("Unused")

        override suspend fun markAllRead(): AppResult<Unit> = error("Unused")

        override suspend fun getSettings(): AppResult<List<NotificationSetting>> = error("Unused")

        override suspend fun updateSetting(
            category: String,
            isEnabled: Boolean,
        ): AppResult<Unit> = error("Unused")

        override suspend fun registerToken(token: String): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun unregisterToken(token: String): AppResult<Unit> = AppResult.Success(Unit)
    }

    private companion object {
        const val AUTH_CALLBACK = "ecoguard://auth/callback"
    }
}
