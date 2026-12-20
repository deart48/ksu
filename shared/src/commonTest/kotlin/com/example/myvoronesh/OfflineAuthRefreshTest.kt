package com.example.myvoronesh

import com.example.myvoronesh.core.platform.AppEnvironment
import com.example.myvoronesh.core.platform.TokenStore
import com.example.myvoronesh.data.remote.ApiClient
import com.example.myvoronesh.data.remote.SessionEventBus
import com.example.myvoronesh.data.remote.TokenManager
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfflineAuthRefreshTest {

    private class InMemoryTokenStore : TokenStore {
        private val strings = mutableMapOf<String, String>()
        private val longs = mutableMapOf<String, Long>()
        override fun getString(key: String, defaultValue: String?) = strings[key] ?: defaultValue
        override fun putString(key: String, value: String?) {
            if (value == null) strings.remove(key) else strings[key] = value
        }
        override fun getLong(key: String, defaultValue: Long) = longs[key] ?: defaultValue
        override fun putLong(key: String, value: Long) { longs[key] = value }
        override fun clear() {
            strings.clear()
            longs.clear()
        }
    }

    private fun createSeededTokenManager(): TokenManager {
        val tm = TokenManager(InMemoryTokenStore())
        tm.saveAuthData(
            accessToken = "expired-access",
            refreshToken = "valid-refresh",
            expiresInSeconds = 3600,
            userId = "u1",
            userName = "Ksenia",
            userLogin = "ksenia"
        )
        return tm
    }

    private val env = AppEnvironment(apiBaseUrl = "https://api.test.local", mapkitApiKey = "", isDebug = false)

    @Test
    fun ioExceptionDuringTokenRefresh_preservesTokensAndDoesNotEmitSessionExpired() = runTest {
        val tokenManager = createSeededTokenManager()
        val sessionEventBus = SessionEventBus()

        val mainEngine = MockEngine {
            respond(
                content = """{"success":false,"error":"unauthorized"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val refreshEngine = MockEngine {
            throw IOException("Network unreachable")
        }

        val client = ApiClient(
            tokenManager = tokenManager,
            sessionEventBus = sessionEventBus,
            environment = env,
            httpClientEngine = mainEngine,
            refreshClientEngine = refreshEngine
        )

        val result = runCatching { client.apiService.getProfile() }
        assertTrue(result.isFailure)
        assertTrue(tokenManager.isLoggedIn)
        assertEquals("expired-access", tokenManager.accessToken)
        assertEquals("valid-refresh", tokenManager.refreshToken)
        assertEquals(0, sessionEventBus.sessionExpired.replayCache.size)
    }

    @Test
    fun server503DuringTokenRefresh_preservesTokens() = runTest {
        val tokenManager = createSeededTokenManager()
        val sessionEventBus = SessionEventBus()

        val mainEngine = MockEngine {
            respond(
                content = """{"success":false,"error":"unauthorized"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val refreshEngine = MockEngine {
            respond(
                content = """{"success":false,"error":"bad gateway"}""",
                status = HttpStatusCode.ServiceUnavailable,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val client = ApiClient(
            tokenManager = tokenManager,
            sessionEventBus = sessionEventBus,
            environment = env,
            httpClientEngine = mainEngine,
            refreshClientEngine = refreshEngine
        )

        runCatching { client.apiService.getProfile() }
        assertTrue(tokenManager.isLoggedIn)
        assertEquals("valid-refresh", tokenManager.refreshToken)
    }

    @Test
    fun real401DuringTokenRefresh_clearsTokensAndEmitsSessionExpired() = runTest {
        val tokenManager = createSeededTokenManager()
        val sessionEventBus = SessionEventBus()
        val expiredDeferred = async { sessionEventBus.sessionExpired.first() }

        val mainEngine = MockEngine {
            respond(
                content = """{"success":false,"error":"unauthorized"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val refreshEngine = MockEngine {
            respond(
                content = """{"success":false,"error":"refresh token revoked"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val client = ApiClient(
            tokenManager = tokenManager,
            sessionEventBus = sessionEventBus,
            environment = env,
            httpClientEngine = mainEngine,
            refreshClientEngine = refreshEngine
        )

        runCatching { client.apiService.getProfile() }
        expiredDeferred.await()

        assertFalse(tokenManager.isLoggedIn)
        assertEquals(null, tokenManager.accessToken)
        assertEquals(null, tokenManager.refreshToken)
    }

    @Test
    fun validRefresh_updatesTokensAndRetriesOriginalRequest() = runTest {
        val tokenManager = createSeededTokenManager()
        val sessionEventBus = SessionEventBus()
        var mainAttempts = 0

        val mainEngine = MockEngine { request ->
            mainAttempts++
            val auth = request.headers[HttpHeaders.Authorization]
            if (auth == "Bearer fresh-access") {
                respond(
                    content = """{"id":"u1","login":"ksenia","name":"Ксения"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            } else {
                respond(
                    content = """{"success":false,"error":"expired"}""",
                    status = HttpStatusCode.Unauthorized,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        }
        val refreshEngine = MockEngine {
            respond(
                content = """{"success":true,"accessToken":"fresh-access","refreshToken":"fresh-refresh","expiresIn":3600}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val client = ApiClient(
            tokenManager = tokenManager,
            sessionEventBus = sessionEventBus,
            environment = env,
            httpClientEngine = mainEngine,
            refreshClientEngine = refreshEngine
        )

        val user = client.apiService.getProfile()
        assertEquals("Ксения", user.name)
        assertEquals(2, mainAttempts)
        assertEquals("fresh-access", tokenManager.accessToken)
        assertEquals("fresh-refresh", tokenManager.refreshToken)
    }

    @Test
    fun accountSwitch_clearsKtorCachedBearerTokenImmediately() = runTest {
        val tokenManager = TokenManager(InMemoryTokenStore())
        val sessionEventBus = SessionEventBus()
        val seenAuthHeaders = mutableListOf<String?>()

        val mainEngine = MockEngine { request ->
            seenAuthHeaders.add(request.headers[HttpHeaders.Authorization])
            respond(
                content = """{"id":"u1","login":"demo","name":"Demo"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val client = ApiClient(
            tokenManager = tokenManager,
            sessionEventBus = sessionEventBus,
            environment = env,
            httpClientEngine = mainEngine
        )

        tokenManager.saveAuthData(
            accessToken = "user-a-token",
            refreshToken = "user-a-refresh",
            expiresInSeconds = 3600,
            userId = "uA",
            userName = "User A",
            userLogin = "user_a"
        )
        client.apiService.getProfile()

        tokenManager.clear()
        tokenManager.saveAuthData(
            accessToken = "user-b-token",
            refreshToken = "user-b-refresh",
            expiresInSeconds = 3600,
            userId = "uB",
            userName = "User B",
            userLogin = "user_b"
        )
        client.apiService.getProfile()

        assertEquals(listOf<String?>("Bearer user-a-token", "Bearer user-b-token"), seenAuthHeaders)
    }
}
