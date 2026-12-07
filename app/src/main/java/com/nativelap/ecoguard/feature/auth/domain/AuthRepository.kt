package com.nativelap.ecoguard.feature.auth.domain

import com.nativelap.ecoguard.core.network.NetworkResult

interface AuthRepository {
    suspend fun startLogin(): NetworkResult<String>

    suspend fun completeLogin(
        authCode: String,
        state: String,
    ): NetworkResult<Unit>

    suspend fun rejectLogin(state: String): Boolean

    fun cancelLogin()
}
