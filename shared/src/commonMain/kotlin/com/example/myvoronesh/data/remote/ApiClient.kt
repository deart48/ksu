package com.example.myvoronesh.data.remote

import com.example.myvoronesh.core.platform.AppEnvironment
import com.example.myvoronesh.core.platform.PickedImage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

class ApiHttpException(
    val statusCode: Int,
    val serverMessage: String? = null,
    override val message: String = serverMessage ?: "HTTP $statusCode"
) : Exception(message)

interface ApiService {
    suspend fun login(request: LoginRequest): AuthResponse
    suspend fun register(request: RegisterRequest): AuthResponse
    suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse
    suspend fun logout(request: LogoutRequest = LogoutRequest()): ApiResponse<JsonElement?>

    suspend fun getProfile(): UserDto
    suspend fun updateProfile(request: UpdateProfileRequest): UserDto
    suspend fun uploadAvatar(image: PickedImage): ApiResponse<AvatarUploadResponse>
    suspend fun deleteAvatar(): ApiResponse<JsonElement?>

    suspend fun getQuests(): List<QuestDto>
    suspend fun getSelectedQuests(): List<QuestDto>
    suspend fun toggleQuest(questId: String): ApiResponse<JsonElement?>
    suspend fun setQuestEnabled(questId: String, request: SetQuestEnabledRequest): ApiResponse<JsonElement?>

    suspend fun getPoints(questId: String? = null): List<PointDto>
    suspend fun getVisiblePoints(): List<PointDto>
    suspend fun togglePointVisited(pointId: String): ApiResponse<ToggleVisitedResponse>

    suspend fun uploadPhoto(
        pointId: String,
        description: String,
        image: PickedImage
    ): ApiResponse<PhotoUploadResponse>

    suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>>
    suspend fun getMyPhotos(): ApiResponse<MyPhotosData>
    suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?>

    suspend fun getStats(): ApiResponse<StatsDto>
}

class ApiClient(
    private val tokenManager: TokenManager,
    private val sessionEventBus: SessionEventBus,
    private val environment: AppEnvironment
) {
    private val normalizedBaseUrl: String = environment.normalizedBaseUrl
    private val baseHost: String? = runCatching { Url(normalizedBaseUrl).host }.getOrNull()
    private val refreshMutex = Mutex()

    init {
        MediaUrlResolver.defaultBaseUrl = normalizedBaseUrl
    }

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        explicitNulls = false
    }

    private fun isBackendHost(url: Url): Boolean =
        baseHost == null || url.host.equals(baseHost, ignoreCase = true)

    private fun isPublicAuthPath(encodedPath: String): Boolean =
        encodedPath.endsWith("/auth/login") ||
            encodedPath.endsWith("/auth/register") ||
            encodedPath.endsWith("/auth/refresh")

    private fun isExcludedFromRefresh(encodedPath: String): Boolean =
        isPublicAuthPath(encodedPath) || encodedPath.endsWith("/auth/logout")

    private val refreshClient: HttpClient by lazy {
        HttpClient {
            install(ContentNegotiation) {
                json(this@ApiClient.json)
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 30_000
                socketTimeoutMillis = 30_000
            }
            if (environment.isDebug) {
                install(Logging) {
                    logger = object : Logger {
                        override fun log(message: String) {
                            println("ApiClient[refresh]: $message")
                        }
                    }
                    level = LogLevel.HEADERS
                }
            }
        }
    }

    val httpClient: HttpClient by lazy {
        HttpClient {
            install(ContentNegotiation) {
                json(this@ApiClient.json)
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 30_000
                socketTimeoutMillis = 30_000
            }
            if (environment.isDebug) {
                install(Logging) {
                    logger = object : Logger {
                        override fun log(message: String) {
                            println("ApiClient: $message")
                        }
                    }
                    level = LogLevel.BODY
                }
            }
            defaultRequest {
                url(normalizedBaseUrl)
                header(HttpHeaders.Accept, ContentType.Application.Json.toString())
            }
            install(Auth) {
                bearer {
                    loadTokens {
                        val access = tokenManager.accessToken
                        if (!access.isNullOrBlank()) {
                            BearerTokens(access, tokenManager.refreshToken.orEmpty())
                        } else {
                            null
                        }
                    }
                    sendWithoutRequest { request ->
                        val url = request.url.build()
                        isBackendHost(url) && !isPublicAuthPath(url.encodedPath)
                    }
                    refreshTokens {
                        val url = response.call.request.url
                        if (!isBackendHost(url) || isExcludedFromRefresh(url.encodedPath)) {
                            return@refreshTokens null
                        }

                        refreshMutex.withLock {
                            val latestAccess = tokenManager.accessToken
                            val failedAccess = oldTokens?.accessToken
                            if (!latestAccess.isNullOrBlank() && latestAccess != failedAccess) {
                                return@withLock BearerTokens(
                                    latestAccess,
                                    tokenManager.refreshToken.orEmpty()
                                )
                            }

                            val currentRefresh = tokenManager.refreshToken
                            if (currentRefresh.isNullOrBlank()) {
                                tokenManager.clear()
                                sessionEventBus.notifySessionExpired()
                                return@withLock null
                            }

                            val refreshed = executeRefresh(currentRefresh)
                            if (refreshed == null) {
                                tokenManager.clear()
                                sessionEventBus.notifySessionExpired()
                                return@withLock null
                            }

                            val newAccess = refreshed.resolvedAccessToken() ?: return@withLock null
                            val nextRefresh = refreshed.refreshToken ?: currentRefresh
                            tokenManager.updateTokens(
                                accessToken = newAccess,
                                refreshToken = nextRefresh,
                                expiresInSeconds = refreshed.expiresIn,
                                user = refreshed.user
                            )
                            BearerTokens(newAccess, nextRefresh)
                        }
                    }
                }
            }
        }
    }

    private suspend fun executeRefresh(refreshToken: String): AuthResponse? {
        return try {
            val response = refreshClient.post("${normalizedBaseUrl}api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Accept, ContentType.Application.Json.toString())
                setBody(RefreshTokenRequest(refreshToken))
            }
            if (!response.status.isSuccess()) return null
            val parsed: AuthResponse = response.body()
            if (parsed.success && parsed.resolvedAccessToken() != null) parsed else null
        } catch (_: Exception) {
            null
        }
    }

    val apiService: ApiService by lazy { KtorApiService(httpClient, json) }
}

private class KtorApiService(
    private val client: HttpClient,
    private val json: Json
) : ApiService {

    private suspend inline fun <reified T> HttpResponse.unwrap(): T {
        if (!status.isSuccess()) {
            val raw = runCatching { bodyAsText() }.getOrNull()
            val parsedMessage = raw?.let { text ->
                runCatching {
                    json.decodeFromString<AuthResponse>(text).message
                }.getOrNull() ?: runCatching {
                    json.decodeFromString<ApiResponse<JsonElement?>>(text).message
                }.getOrNull()
            }
            throw ApiHttpException(
                statusCode = status.value,
                serverMessage = parsedMessage,
                message = parsedMessage ?: "HTTP ${status.value}"
            )
        }
        return body()
    }

    override suspend fun login(request: LoginRequest): AuthResponse =
        client.post("api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun register(request: RegisterRequest): AuthResponse =
        client.post("api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse =
        client.post("api/v1/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun logout(request: LogoutRequest): ApiResponse<JsonElement?> =
        client.post("api/v1/auth/logout") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun getProfile(): UserDto =
        client.get("api/v1/profile").unwrap()

    override suspend fun updateProfile(request: UpdateProfileRequest): UserDto =
        client.put("api/v1/profile") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun uploadAvatar(image: PickedImage): ApiResponse<AvatarUploadResponse> =
        client.post("api/v1/profile/avatar") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            key = "avatar",
                            value = image.bytes,
                            headers = Headers.build {
                                append(HttpHeaders.ContentType, image.mimeType)
                                append(
                                    HttpHeaders.ContentDisposition,
                                    "filename=\"${image.fileName}\""
                                )
                            }
                        )
                    }
                )
            )
        }.unwrap()

    override suspend fun deleteAvatar(): ApiResponse<JsonElement?> =
        client.delete("api/v1/profile/avatar").unwrap()

    override suspend fun getQuests(): List<QuestDto> =
        client.get("api/v1/quests").unwrap()

    override suspend fun getSelectedQuests(): List<QuestDto> =
        client.get("api/v1/quests/selected").unwrap()

    override suspend fun toggleQuest(questId: String): ApiResponse<JsonElement?> =
        client.post("api/v1/quests/$questId/toggle").unwrap()

    override suspend fun setQuestEnabled(
        questId: String,
        request: SetQuestEnabledRequest
    ): ApiResponse<JsonElement?> =
        client.patch("api/v1/quests/$questId/enabled") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun getPoints(questId: String?): List<PointDto> =
        client.get("api/v1/points") {
            if (!questId.isNullOrBlank()) {
                parameter("questId", questId)
            }
        }.unwrap()

    override suspend fun getVisiblePoints(): List<PointDto> =
        client.get("api/v1/points/visible").unwrap()

    override suspend fun togglePointVisited(pointId: String): ApiResponse<ToggleVisitedResponse> =
        client.post("api/v1/points/$pointId/visited/toggle").unwrap()

    override suspend fun uploadPhoto(
        pointId: String,
        description: String,
        image: PickedImage
    ): ApiResponse<PhotoUploadResponse> =
        client.post("api/v1/photos") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("point_id", pointId)
                        append("description", description)
                        append(
                            key = "photo",
                            value = image.bytes,
                            headers = Headers.build {
                                append(HttpHeaders.ContentType, image.mimeType)
                                append(
                                    HttpHeaders.ContentDisposition,
                                    "filename=\"${image.fileName}\""
                                )
                            }
                        )
                    }
                )
            )
        }.unwrap()

    override suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>> =
        client.get("api/v1/photos/point/$pointId").unwrap()

    override suspend fun getMyPhotos(): ApiResponse<MyPhotosData> =
        client.get("api/v1/photos/my").unwrap()

    override suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?> =
        client.delete("api/v1/photos/$photoId").unwrap()

    override suspend fun getStats(): ApiResponse<StatsDto> =
        client.get("api/v1/stats").unwrap()
}
