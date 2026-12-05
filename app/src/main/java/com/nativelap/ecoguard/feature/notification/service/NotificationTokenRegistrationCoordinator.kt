package com.nativelap.ecoguard.feature.notification.service

import com.nativelap.ecoguard.core.domain.result.AppResult
import com.nativelap.ecoguard.feature.auth.domain.ObserveSessionUseCase
import com.nativelap.ecoguard.feature.notification.module.data.remote.FcmRegistrationTokenProvider
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.RegisterNotificationTokenUseCase
import com.nativelap.ecoguard.feature.notification.module.domain.usecase.UnregisterNotificationTokenUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationTokenRegistrationCoordinator
    @Inject
    constructor(
        private val observeSession: ObserveSessionUseCase,
        private val tokenProvider: FcmRegistrationTokenProvider,
        private val registerToken: RegisterNotificationTokenUseCase,
        private val unregisterToken: UnregisterNotificationTokenUseCase,
    ) {
        private val retryDelaysMs = longArrayOf(1_000L, 2_000L)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val registrationMutex = Mutex()
        private var observerJob: Job? = null
        private var lastRegistration: Registration? = null
        private var signingOutSessionId: String? = null

        fun start() {
            if (observerJob?.isActive == true) return
            observerJob =
                scope.launch {
                    observeSession().collectLatest { session ->
                        if (session == null) {
                            registrationMutex.withLock { lastRegistration = null }
                        } else {
                            registrationMutex.withLock {
                                if (signingOutSessionId != null && signingOutSessionId != session.sessionId) {
                                    signingOutSessionId = null
                                    lastRegistration = null
                                }
                            }
                            refreshTokenForActiveSession()
                        }
                    }
                }
        }

        fun onTokenChanged(token: String) {
            scope.launch { registerForActiveSession(token) }
        }

        internal suspend fun refreshTokenForActiveSession() {
            if (observeSession().value == null) return
            tokenProvider.getCurrentToken()?.let { token -> registerForActiveSession(token) }
        }

        internal suspend fun registerForActiveSession(token: String) {
            if (token.isBlank()) return
            val sessionId = observeSession().value?.sessionId ?: return
            registrationMutex.withLock {
                if (observeSession().value?.sessionId != sessionId) return@withLock
                if (signingOutSessionId == sessionId) return@withLock
                if (lastRegistration == Registration(sessionId, token)) return@withLock

                for (attempt in 0..retryDelaysMs.size) {
                    if (observeSession().value?.sessionId != sessionId) return@withLock
                    if (registerToken(token) is AppResult.Success) {
                        if (observeSession().value?.sessionId == sessionId) {
                            lastRegistration = Registration(sessionId, token)
                        }
                        return@withLock
                    }
                    if (attempt < retryDelaysMs.size) delay(retryDelaysMs[attempt])
                }
            }
        }

        suspend fun unregisterCurrentTokenBeforeSignOut() {
            val sessionId = observeSession().value?.sessionId ?: return
            registrationMutex.withLock {
                if (observeSession().value?.sessionId != sessionId) return@withLock
                signingOutSessionId = sessionId
                val token =
                    try {
                        tokenProvider.getCurrentToken()
                    } catch (exception: kotlinx.coroutines.CancellationException) {
                        signingOutSessionId = null
                        throw exception
                    } catch (_: Exception) {
                        null
                    }
                if (token.isNullOrBlank()) return@withLock

                when (unregisterToken(token)) {
                    is AppResult.Success -> lastRegistration = null
                    is AppResult.Failure -> Unit
                }
            }
        }

        suspend fun allowRegistrationAfterFailedLocalSignOut() {
            val sessionId = observeSession().value?.sessionId ?: return
            registrationMutex.withLock {
                if (signingOutSessionId == sessionId) {
                    signingOutSessionId = null
                    lastRegistration = null
                }
            }
        }

        private data class Registration(
            val sessionId: String,
            val token: String,
        )
    }
