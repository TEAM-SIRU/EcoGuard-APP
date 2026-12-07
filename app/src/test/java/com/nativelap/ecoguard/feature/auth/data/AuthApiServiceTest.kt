package com.nativelap.ecoguard.feature.auth.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.http.Body
import retrofit2.http.POST

class AuthApiServiceTest {
    @Test
    fun `login uses the server contract path and a request body`() {
        val login = method("login")

        assertEquals("api/v1/auth/login", checkNotNull(login.getAnnotation(POST::class.java)).value)
        assertEquals(
            1,
            login.parameterAnnotations
                .flatMap { it.toList() }
                .filterIsInstance<Body>()
                .size,
        )
    }

    @Test
    fun `login DTO sends only the authorization code`() {
        val json = Json { encodeDefaults = false }

        assertEquals(
            """{"authCode":"one-time-code"}""",
            json.encodeToString(LoginRequestDto("one-time-code")),
        )
    }

    @Test
    fun `session response maps into a uniquely identified domain session`() {
        val dto =
            Json.decodeFromString<AuthSessionResponseDto>(
                """{"accessToken":"access","refreshToken":"refresh","user":{"userId":17,"name":"Siru"}}""",
            )
        val session = dto.toDomain("session-unique-id")

        assertEquals("access", session.accessToken)
        assertEquals("refresh", session.refreshToken)
        assertEquals("session-unique-id", session.sessionId)
        assertEquals(17L, session.user?.userId)
        assertEquals("Siru", session.user?.name)
    }

    private fun method(name: String) = AuthApiService::class.java.methods.single { it.name == name }
}
