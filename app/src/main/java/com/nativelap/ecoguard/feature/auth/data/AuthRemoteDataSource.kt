package com.nativelap.ecoguard.feature.auth.data

import com.nativelap.ecoguard.core.network.ApiExecutor
import com.nativelap.ecoguard.core.network.NetworkResult
import javax.inject.Inject
import javax.inject.Singleton

interface AuthRemoteDataSource {
    suspend fun login(authCode: String): NetworkResult<AuthSessionResponseDto>
}

@Singleton
class AuthRemoteDataSourceImpl
    @Inject
    constructor(
        private val api: AuthApiService,
        private val executor: ApiExecutor,
    ) : AuthRemoteDataSource {
        override suspend fun login(authCode: String): NetworkResult<AuthSessionResponseDto> =
            executor.execute { api.login(LoginRequestDto(authCode)) }
    }
