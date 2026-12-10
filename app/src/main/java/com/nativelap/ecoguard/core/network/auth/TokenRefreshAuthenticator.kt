package com.nativelap.ecoguard.core.network.auth

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.io.IOException
import javax.inject.Inject

class TokenRefreshAuthenticator
    @Inject
    constructor(
        private val sessionTokenAccess: SessionTokenAccess,
        private val tokenRefreshApi: TokenRefreshApi,
    ) : Authenticator {
        override fun authenticate(
            route: Route?,
            response: Response,
        ): Request? {
            if (response.responseCount() >= MAX_AUTH_ATTEMPTS) return null

            val rejectedAccessToken = response.request.header(AUTHORIZATION_HEADER)?.removePrefix(BEARER_PREFIX)
            val latestAccessToken = sessionTokenAccess.getAccessToken()
            if (latestAccessToken != null && latestAccessToken != rejectedAccessToken) {
                return response.request.withAccessToken(latestAccessToken)
            }

            synchronized(this) {
                val currentAccessToken = sessionTokenAccess.getAccessToken()
                if (currentAccessToken != null && currentAccessToken != rejectedAccessToken) {
                    return response.request.withAccessToken(currentAccessToken)
                }

                val refreshToken = sessionTokenAccess.getRefreshToken() ?: return null
                when (val refreshResult = refreshTokens(refreshToken)) {
                    is RefreshResult.Success -> {
                        if (!sessionTokenAccess.updateTokens(
                                expectedRefreshToken = refreshToken,
                                accessToken = refreshResult.tokens.accessToken,
                                refreshToken = refreshResult.tokens.refreshToken,
                            )
                        ) {
                            return sessionTokenAccess.getAccessToken()?.let { token ->
                                response.request.withAccessToken(token)
                            }
                        }

                        return response.request.withAccessToken(refreshResult.tokens.accessToken)
                    }

                    RefreshResult.Unauthorized -> {
                        sessionTokenAccess.expireSession(refreshToken)
                        return null
                    }

                    RefreshResult.TransientFailure -> {
                        return null
                    }
                }
            }
        }

        private fun refreshTokens(refreshToken: String): RefreshResult {
            return try {
                val refreshResponse = tokenRefreshApi.refresh(TokenRefreshRequestDto(refreshToken))
                if (refreshResponse.code() == UNAUTHORIZED_STATUS) {
                    closeResponse(refreshResponse.raw())
                    return RefreshResult.Unauthorized
                }
                if (!refreshResponse.isSuccessful) {
                    closeResponse(refreshResponse.raw())
                    return RefreshResult.TransientFailure
                }

                val responseBody = refreshResponse.body()
                closeResponse(refreshResponse.raw())
                val accessToken =
                    responseBody?.accessToken?.takeIf(String::isNotBlank)
                        ?: return RefreshResult.TransientFailure
                val updatedRefreshToken =
                    responseBody.refreshToken?.takeIf(String::isNotBlank)
                        ?: return RefreshResult.TransientFailure
                RefreshResult.Success(RefreshedTokens(accessToken, updatedRefreshToken))
            } catch (exception: IOException) {
                RefreshResult.TransientFailure
            } catch (exception: Exception) {
                RefreshResult.TransientFailure
            }
        }

        private fun closeResponse(response: Response) {
            try {
                response.close()
            } catch (exception: Exception) {
                // Closing a response must not change the refresh result classification.
            }
        }

        private fun Request.withAccessToken(accessToken: String): Request =
            newBuilder()
                .header(AUTHORIZATION_HEADER, "$BEARER_PREFIX$accessToken")
                .build()

        private fun Response.responseCount(): Int {
            var count = 1
            var previousResponse = priorResponse
            while (previousResponse != null) {
                count += 1
                previousResponse = previousResponse.priorResponse
            }
            return count
        }

        private sealed interface RefreshResult {
            data class Success(
                val tokens: RefreshedTokens,
            ) : RefreshResult

            data object Unauthorized : RefreshResult

            data object TransientFailure : RefreshResult
        }

        private data class RefreshedTokens(
            val accessToken: String,
            val refreshToken: String,
        )

        private companion object {
            const val AUTHORIZATION_HEADER = "Authorization"
            const val BEARER_PREFIX = "Bearer "
            const val MAX_AUTH_ATTEMPTS = 2
            const val UNAUTHORIZED_STATUS = 401
        }
    }
