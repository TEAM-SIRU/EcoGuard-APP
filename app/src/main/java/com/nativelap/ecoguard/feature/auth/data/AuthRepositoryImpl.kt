package com.nativelap.ecoguard.feature.auth.data

import android.net.Uri
import android.util.Base64
import com.nativelap.ecoguard.core.network.NetworkResult
import com.nativelap.ecoguard.feature.auth.domain.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl
    @Inject
    constructor(
        private val remote: AuthRemoteDataSource,
        private val sessionManager: SessionManager,
    ) : AuthRepository {
        private val exchangeMutex = Mutex()

        override suspend fun startLogin(): NetworkResult<String> =
            withContext(Dispatchers.IO) {
                val state = randomState()
                if (!sessionManager.savePendingState(state)) {
                    return@withContext NetworkResult.Failure(com.nativelap.ecoguard.core.network.NetworkError.Unknown)
                }
                val authorizationUri =
                    Uri
                        .parse(AUTHORIZATION_ENDPOINT)
                        .buildUpon()
                        .appendQueryParameter(CLIENT_ID_PARAMETER, DATA_GSM_CLIENT_ID)
                        .appendQueryParameter(REDIRECT_URI_PARAMETER, SERVER_REDIRECT_URI)
                        .appendQueryParameter(RESPONSE_TYPE_PARAMETER, AUTHORIZATION_CODE_RESPONSE_TYPE)
                        .appendQueryParameter(STATE_PARAMETER, state)
                        .build()
                NetworkResult.Success(authorizationUri.toString())
            }

        override suspend fun completeLogin(
            authCode: String,
            state: String,
        ): NetworkResult<Unit> =
            withContext(Dispatchers.IO) {
                if (state.isBlank()) {
                    return@withContext NetworkResult.Failure(
                        com.nativelap.ecoguard.core.network.NetworkError.InvalidResponse,
                    )
                }
                exchangeMutex.withLock {
                    val claimedState = sessionManager.claimPendingExchange(state)
                    if (claimedState == null) {
                        return@withLock NetworkResult.Failure(
                            com.nativelap.ecoguard.core.network.NetworkError.InvalidResponse,
                        )
                    }
                    if (authCode.isBlank() || authCode.length > MAX_AUTH_CODE_LENGTH) {
                        return@withLock NetworkResult.Failure(
                            com.nativelap.ecoguard.core.network.NetworkError.InvalidResponse,
                        )
                    }
                    when (val result = remote.login(authCode)) {
                        is NetworkResult.Failure -> {
                            result
                        }

                        is NetworkResult.Success -> {
                            val response = result.value
                            if (response.accessToken.isBlank() || response.refreshToken.isBlank()) {
                                NetworkResult.Failure(com.nativelap.ecoguard.core.network.NetworkError.InvalidResponse)
                            } else {
                                val session = response.toDomain(UUID.randomUUID().toString())
                                if (sessionManager.saveSessionForPendingExchange(claimedState, session)) {
                                    NetworkResult.Success(Unit)
                                } else {
                                    NetworkResult.Failure(com.nativelap.ecoguard.core.network.NetworkError.Unknown)
                                }
                            }
                        }
                    }
                }
            }

        override fun cancelLogin() {
            sessionManager.cancelPendingLogin()
        }

        override suspend fun rejectLogin(state: String): Boolean = sessionManager.rejectPendingLogin(state)

        private fun randomState(): String {
            val randomBytes = ByteArray(32).also(SecureRandom()::nextBytes)
            return Base64.encodeToString(
                randomBytes,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
        }

        private companion object {
            const val MAX_AUTH_CODE_LENGTH = 2048
            const val AUTHORIZATION_ENDPOINT = "https://oauth.authorization.datagsm.kr/v1/oauth/authorize"
            const val DATA_GSM_CLIENT_ID = "ee25e2c7-d27f-4a9d-8378-b135fc679b84"
            const val SERVER_REDIRECT_URI = "https://ecoguard.https.gsmsv.site/api/v1/auth/callback"
            const val CLIENT_ID_PARAMETER = "client_id"
            const val REDIRECT_URI_PARAMETER = "redirect_uri"
            const val RESPONSE_TYPE_PARAMETER = "response_type"
            const val AUTHORIZATION_CODE_RESPONSE_TYPE = "code"
            const val STATE_PARAMETER = "state"
        }
    }
