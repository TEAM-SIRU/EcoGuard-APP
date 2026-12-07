package com.nativelap.ecoguard.feature.auth.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.nativelap.ecoguard.core.network.NetworkError
import com.nativelap.ecoguard.core.network.NetworkResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyStore

class AuthRepositoryImplTest {
    @Test
    fun startLoginBuildsTheServerOAuthRequestWithFreshState() =
        runBlocking {
            val remote = FakeAuthRemoteDataSource()
            val harness = createHarness(remote)

            try {
                val result = harness.repository.startLogin()

                assertTrue(result is NetworkResult.Success)
                val authorizationUri = Uri.parse((result as NetworkResult.Success).value)
                assertEquals("https", authorizationUri.scheme)
                assertEquals("oauth.authorization.datagsm.kr", authorizationUri.host)
                assertEquals("/v1/oauth/authorize", authorizationUri.path)
                assertEquals("ee25e2c7-d27f-4a9d-8378-b135fc679b84", authorizationUri.getQueryParameter("client_id"))
                assertEquals(
                    "https://ecoguard.https.gsmsv.site/api/v1/auth/callback",
                    authorizationUri.getQueryParameter("redirect_uri"),
                )
                assertEquals("code", authorizationUri.getQueryParameter("response_type"))
                val state = checkNotNull(authorizationUri.getQueryParameter("state"))
                assertEquals(43, state.length)
                assertTrue(authorizationUri.queryParameterNames.none { it.startsWith("code_") })
                assertEquals(state, harness.sessionManager.claimPendingExchange(state))
            } finally {
                harness.clear()
            }
        }

    @Test
    fun startLoginCreatesANewStateForEachAttempt() =
        runBlocking {
            val harness = createHarness(FakeAuthRemoteDataSource())

            try {
                val firstUri = Uri.parse((harness.repository.startLogin() as NetworkResult.Success).value)
                val secondUri = Uri.parse((harness.repository.startLogin() as NetworkResult.Success).value)

                assertTrue(firstUri.getQueryParameter("state") != secondUri.getQueryParameter("state"))
                assertEquals(
                    null,
                    harness.sessionManager.claimPendingExchange(checkNotNull(firstUri.getQueryParameter("state"))),
                )
                assertEquals(
                    secondUri.getQueryParameter("state"),
                    harness.sessionManager.claimPendingExchange(checkNotNull(secondUri.getQueryParameter("state"))),
                )
            } finally {
                harness.clear()
            }
        }

    @Test
    fun completeLoginPersistsTheSessionAndRejectsASecondLogin() =
        runBlocking {
            val remote =
                FakeAuthRemoteDataSource().apply {
                    loginResult =
                        NetworkResult.Success(
                            AuthSessionResponseDto(
                                accessToken = "access-token",
                                refreshToken = "refresh-token",
                                user = AuthUserDto(userId = 17L, name = "Siru"),
                            ),
                        )
                }
            val harness = createHarness(remote)

            try {
                val state = startAndGetState(harness)

                assertEquals(NetworkResult.Success(Unit), harness.repository.completeLogin("one-time-code", state))
                assertEquals("access-token", harness.sessionManager.getAccessToken())
                assertEquals("refresh-token", harness.sessionManager.getRefreshToken())
                val restoredSessionManager = SessionManager(harness.store, Json { ignoreUnknownKeys = true })
                assertEquals("access-token", restoredSessionManager.getAccessToken())
                assertEquals("refresh-token", restoredSessionManager.getRefreshToken())
                assertEquals(
                    17L,
                    restoredSessionManager.session.value
                        ?.user
                        ?.userId,
                )
                assertEquals(
                    "Siru",
                    restoredSessionManager.session.value
                        ?.user
                        ?.name,
                )
                assertEquals(1, remote.loginCalls.size)
                assertEquals("one-time-code", remote.loginCalls.single())
                assertEquals(
                    NetworkResult.Failure(NetworkError.InvalidResponse),
                    harness.repository.completeLogin("one-time-code", state),
                )
                assertEquals(1, remote.loginCalls.size)
            } finally {
                harness.clear()
            }
        }

    @Test
    fun completeLoginRejectsBlankTokensWithoutPersistingASession() =
        runBlocking {
            listOf(
                " " to "refresh-token",
                "access-token" to " ",
            ).forEach { (accessToken, refreshToken) ->
                val remote =
                    FakeAuthRemoteDataSource().apply {
                        loginResult =
                            NetworkResult.Success(
                                AuthSessionResponseDto(
                                    accessToken = accessToken,
                                    refreshToken = refreshToken,
                                    user = AuthUserDto(userId = 17L, name = "Siru"),
                                ),
                            )
                    }
                val harness = createHarness(remote)

                try {
                    val state = startAndGetState(harness)

                    assertEquals(
                        NetworkResult.Failure(NetworkError.InvalidResponse),
                        harness.repository.completeLogin("one-time-code", state),
                    )
                    assertEquals(null, harness.sessionManager.getAccessToken())
                    assertEquals(null, harness.sessionManager.getRefreshToken())
                    assertEquals(1, remote.loginCalls.size)
                } finally {
                    harness.clear()
                }
            }
        }

    @Test
    fun sessionPersistenceFailureDoesNotPublishOrPersistTheSession() =
        runBlocking {
            val remote =
                FakeAuthRemoteDataSource().apply {
                    loginResult =
                        NetworkResult.Success(
                            AuthSessionResponseDto(
                                accessToken = "access-token",
                                refreshToken = "refresh-token",
                                user = AuthUserDto(userId = 17L, name = "Siru"),
                            ),
                        )
                }
            val harness = createHarness(remote, failSessionWrites = true)

            try {
                val state = startAndGetState(harness)

                assertEquals(
                    NetworkResult.Failure(NetworkError.Unknown),
                    harness.repository.completeLogin("one-time-code", state),
                )
                assertEquals(null, harness.sessionManager.getAccessToken())
                assertEquals(null, harness.sessionManager.getRefreshToken())
                assertEquals(1, remote.loginCalls.size)
            } finally {
                harness.clear()
            }
        }

    @Test
    fun completeLoginRejectsInvalidCodesAndAStateMismatchBeforeCallingTheServer() =
        runBlocking {
            val remote = FakeAuthRemoteDataSource()
            val harness = createHarness(remote)

            try {
                val state = startAndGetState(harness)

                assertEquals(
                    NetworkResult.Failure(NetworkError.InvalidResponse),
                    harness.repository.completeLogin(" ", state),
                )
                assertEquals(
                    NetworkResult.Failure(NetworkError.InvalidResponse),
                    harness.repository.completeLogin("x".repeat(MAX_AUTH_CODE_LENGTH + 1), state),
                )
                assertEquals(
                    NetworkResult.Failure(NetworkError.InvalidResponse),
                    harness.repository.completeLogin("one-time-code", "different-state"),
                )
                assertTrue(remote.loginCalls.isEmpty())
            } finally {
                harness.clear()
            }
        }

    @Test
    fun failedExchangeDoesNotPersistTokensAndCannotBeReplayed() =
        runBlocking {
            val remote =
                FakeAuthRemoteDataSource().apply {
                    loginResult = NetworkResult.Failure(NetworkError.Http(503))
                }
            val harness = createHarness(remote)

            try {
                val state = startAndGetState(harness)

                assertEquals(
                    NetworkResult.Failure(NetworkError.Http(503)),
                    harness.repository.completeLogin("one-time-code", state),
                )
                assertEquals(null, harness.sessionManager.getAccessToken())
                assertEquals(
                    NetworkResult.Failure(NetworkError.InvalidResponse),
                    harness.repository.completeLogin("one-time-code", state),
                )
                assertEquals(1, remote.loginCalls.size)
            } finally {
                harness.clear()
            }
        }

    private fun createHarness(
        remote: FakeAuthRemoteDataSource,
        failSessionWrites: Boolean = false,
    ): AuthHarness {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val isolatedContext = IsolatedPreferencesContext(context)
        check(
            isolatedContext
                .getSharedPreferences(SESSION_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit(),
        )
        val storeContext = if (failSessionWrites) FailingPreferencesContext(isolatedContext) else isolatedContext
        val store = EncryptedAuthStore(storeContext)
        val hadExistingAuthKey = hasAuthKey()
        val sessionManager = SessionManager(store, Json { ignoreUnknownKeys = true })

        return AuthHarness(
            AuthRepositoryImpl(remote, sessionManager),
            sessionManager,
            store,
            isolatedContext,
            hadExistingAuthKey,
        )
    }

    private suspend fun startAndGetState(harness: AuthHarness): String =
        checkNotNull(
            Uri
                .parse((harness.repository.startLogin() as NetworkResult.Success).value)
                .getQueryParameter("state"),
        )

    private data class AuthHarness(
        val repository: AuthRepositoryImpl,
        val sessionManager: SessionManager,
        val store: EncryptedAuthStore,
        private val isolatedContext: Context,
        private val hadExistingAuthKey: Boolean,
    ) {
        fun clear() {
            repository.cancelLogin()
            check(
                isolatedContext
                    .getSharedPreferences(SESSION_PREFERENCES_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .commit(),
            )
            if (!hadExistingAuthKey) {
                runCatching {
                    KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }.deleteEntry(AUTH_KEY_ALIAS)
                }
            }
        }
    }

    private fun hasAuthKey(): Boolean =
        KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }.containsAlias(AUTH_KEY_ALIAS)

    private class IsolatedPreferencesContext(
        context: Context,
    ) : ContextWrapper(context) {
        override fun getSharedPreferences(
            name: String,
            mode: Int,
        ): SharedPreferences = baseContext.getSharedPreferences("auth_repository_instrumentation_$name", mode)
    }

    private class FailingPreferencesContext(
        context: Context,
    ) : ContextWrapper(context) {
        override fun getSharedPreferences(
            name: String,
            mode: Int,
        ): SharedPreferences = FailingSharedPreferences
    }

    private object FailingSharedPreferences : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = mutableMapOf<String, Any?>()

        override fun getString(
            key: String?,
            defValue: String?,
        ): String? = defValue

        override fun getStringSet(
            key: String?,
            defValues: MutableSet<String>?,
        ): MutableSet<String>? = defValues

        override fun getInt(
            key: String?,
            defValue: Int,
        ): Int = defValue

        override fun getLong(
            key: String?,
            defValue: Long,
        ): Long = defValue

        override fun getFloat(
            key: String?,
            defValue: Float,
        ): Float = defValue

        override fun getBoolean(
            key: String?,
            defValue: Boolean,
        ): Boolean = defValue

        override fun contains(key: String?): Boolean = false

        override fun edit(): SharedPreferences.Editor = FailingEditor

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?,
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?,
        ) = Unit

        private object FailingEditor : SharedPreferences.Editor {
            override fun putString(
                key: String?,
                value: String?,
            ): SharedPreferences.Editor = this

            override fun putStringSet(
                key: String?,
                values: MutableSet<String>?,
            ): SharedPreferences.Editor = this

            override fun putInt(
                key: String?,
                value: Int,
            ): SharedPreferences.Editor = this

            override fun putLong(
                key: String?,
                value: Long,
            ): SharedPreferences.Editor = this

            override fun putFloat(
                key: String?,
                value: Float,
            ): SharedPreferences.Editor = this

            override fun putBoolean(
                key: String?,
                value: Boolean,
            ): SharedPreferences.Editor = this

            override fun remove(key: String?): SharedPreferences.Editor = this

            override fun clear(): SharedPreferences.Editor = this

            override fun commit(): Boolean = false

            override fun apply() = Unit
        }
    }

    private class FakeAuthRemoteDataSource : AuthRemoteDataSource {
        var loginResult: NetworkResult<AuthSessionResponseDto> =
            NetworkResult.Failure(NetworkError.Connectivity)
        val loginCalls = mutableListOf<String>()

        override suspend fun login(authCode: String): NetworkResult<AuthSessionResponseDto> {
            loginCalls += authCode
            return loginResult
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val AUTH_KEY_ALIAS = "ecoguard_auth_session_key"
        const val MAX_AUTH_CODE_LENGTH = 2048
        const val SESSION_PREFERENCES_NAME = "secure_auth_session"
    }
}
