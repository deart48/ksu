package com.example.myvoronesh.data.remote

import com.example.myvoronesh.core.platform.AppEnvironment
import com.example.myvoronesh.core.platform.PickedImage
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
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
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

class ApiHttpException(
    val statusCode: Int,
    val serverMessage: String? = null,
    override val message: String = serverMessage ?: "HTTP $statusCode"
) : Exception(message)

fun isNetworkOrTransientError(error: Throwable): Boolean {
    if (error is CancellationException) throw error
    if (error is ApiHttpException) {
        return error.statusCode >= 500 || error.statusCode == 408 || error.statusCode == 429
    }
    return true
}

internal sealed interface RefreshAttemptResult {
    data class Success(val auth: AuthResponse) : RefreshAttemptResult
    data class InvalidSession(val statusCode: Int, val message: String? = null) : RefreshAttemptResult
    data class TransientFailure(val cause: Throwable? = null, val statusCode: Int? = null) : RefreshAttemptResult
}

interface ApiService {
    suspend fun login(request: LoginRequest): AuthResponse
    suspend fun register(request: RegisterRequest): AuthResponse
    suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse
    suspend fun logout(request: LogoutRequest = LogoutRequest()): ApiResponse<JsonElement?>
    suspend fun forgotPassword(request: ForgotPasswordRequest): ApiResponse<ForgotPasswordResponse>
    suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<JsonElement?>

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
    suspend fun togglePointVisitedWithGeo(
        pointId: String,
        request: VisitToggleRequest? = null
    ): ApiResponse<VisitToggleResponse>
    suspend fun checkInPoint(
        pointId: String,
        request: VisitToggleRequest
    ): ApiResponse<VisitToggleResponse>
    suspend fun getGeoAnomalies(limit: Int = 50): ApiResponse<List<GeoAnomalyDto>>

    suspend fun getPointReviews(pointId: String): ApiResponse<PointReviewsResponse>
    suspend fun ratePoint(pointId: String, request: PointRatingRequest): ApiResponse<PointReviewsResponse>
    suspend fun recordPoiView(pointId: String): ApiResponse<PoiViewResponse>

    suspend fun getTags(): ApiResponse<List<TagDto>>
    suspend fun getUserInterests(): ApiResponse<UserInterestsDto>
    suspend fun updateUserInterests(request: UpdateInterestsRequest): ApiResponse<UserInterestsDto>
    suspend fun getFeed(
        latitude: Double? = null,
        longitude: Double? = null,
        radiusMeters: Double? = null,
        tag: String? = null,
        excludeVisited: Boolean = false,
        limit: Int = 30
    ): ApiResponse<FeedResponse>

    suspend fun getFavorites(): ApiResponse<FavoritesResponse>
    suspend fun addFavorite(pointId: String): ApiResponse<JsonElement?>
    suspend fun removeFavorite(pointId: String): ApiResponse<JsonElement?>

    suspend fun optimizeRoute(request: OptimizeRouteRequest): ApiResponse<OptimizeRouteResponse>
    suspend fun getSavedRoutes(): ApiResponse<List<SavedRouteDto>>
    suspend fun createSavedRoute(request: CreateSavedRouteRequest): ApiResponse<SavedRouteDto>
    suspend fun deleteSavedRoute(routeId: String): ApiResponse<JsonElement?>

    suspend fun uploadPhoto(
        pointId: String,
        description: String,
        image: PickedImage,
        isPublic: Boolean = false
    ): ApiResponse<PhotoUploadResponse>

    suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>>
    suspend fun getMyPhotos(): ApiResponse<MyPhotosData>
    suspend fun getPublicPhotos(
        pointId: String? = null,
        limit: Int = 30,
        offset: Int = 0
    ): ApiResponse<PublicPhotoFeedResponse>
    suspend fun togglePhotoLike(photoId: String): ApiResponse<PhotoLikeResponse>
    suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?>

    suspend fun getStats(): ApiResponse<StatsDto>
    suspend fun getAchievements(): ApiResponse<List<AchievementDto>>
    suspend fun getLeaderboard(limit: Int = 20): ApiResponse<LeaderboardResponse>
}

class ApiClient(
    private val tokenManager: TokenManager,
    private val sessionEventBus: SessionEventBus,
    private val environment: AppEnvironment,
    private val httpClientEngine: HttpClientEngine? = null,
    private val refreshClientEngine: HttpClientEngine? = null
) {
    private val normalizedBaseUrl: String = environment.normalizedBaseUrl
    private val baseHost: String? = runCatching { Url(normalizedBaseUrl).host }.getOrNull()
    private val refreshMutex = Mutex()
    private var httpClientInitialized = false

    init {
        MediaUrlResolver.defaultBaseUrl = normalizedBaseUrl
        tokenManager.setOnTokensInvalidatedListener {
            clearCachedAuthTokens()
        }
    }

    fun clearCachedAuthTokens() {
        if (httpClientInitialized) {
            runCatching {
                httpClient.authProvider<BearerAuthProvider>()?.clearToken()
            }
        }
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
            encodedPath.endsWith("/auth/refresh") ||
            encodedPath.endsWith("/auth/forgot-password") ||
            encodedPath.endsWith("/auth/reset-password")

    private fun isExcludedFromRefresh(encodedPath: String): Boolean =
        isPublicAuthPath(encodedPath) || encodedPath.endsWith("/auth/logout")

    private fun createClient(
        engine: HttpClientEngine?,
        configure: HttpClientConfig<*>.() -> Unit
    ): HttpClient = if (engine != null) {
        HttpClient(engine, configure)
    } else {
        HttpClient(configure)
    }

    private val refreshClient: HttpClient by lazy {
        createClient(refreshClientEngine ?: httpClientEngine) {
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
        httpClientInitialized = true
        createClient(httpClientEngine) {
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
                                // Only invalidate if the server explicitly rejected with 401/403
                                if (response.status == HttpStatusCode.Unauthorized ||
                                    response.status == HttpStatusCode.Forbidden
                                ) {
                                    tokenManager.clear()
                                    sessionEventBus.notifySessionExpired()
                                }
                                return@withLock null
                            }

                            when (val attempt = executeRefresh(currentRefresh)) {
                                is RefreshAttemptResult.Success -> {
                                    val refreshed = attempt.auth
                                    val newAccess = refreshed.resolvedAccessToken()
                                        ?: return@withLock null
                                    val nextRefresh = refreshed.refreshToken ?: currentRefresh
                                    tokenManager.updateTokens(
                                        accessToken = newAccess,
                                        refreshToken = nextRefresh,
                                        expiresInSeconds = refreshed.expiresIn,
                                        user = refreshed.user
                                    )
                                    BearerTokens(newAccess, nextRefresh)
                                }

                                is RefreshAttemptResult.InvalidSession -> {
                                    tokenManager.clear()
                                    sessionEventBus.notifySessionExpired()
                                    null
                                }

                                is RefreshAttemptResult.TransientFailure -> {
                                    // Preserve TokenManager during offline/IO/5xx errors so the user stays logged in
                                    null
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    internal suspend fun executeRefresh(refreshToken: String): RefreshAttemptResult {
        return try {
            val response = refreshClient.post("${normalizedBaseUrl}api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Accept, ContentType.Application.Json.toString())
                setBody(RefreshTokenRequest(refreshToken))
            }
            when {
                response.status == HttpStatusCode.Unauthorized ||
                    response.status == HttpStatusCode.Forbidden ||
                    response.status == HttpStatusCode.BadRequest -> {
                    RefreshAttemptResult.InvalidSession(response.status.value)
                }

                response.status.value >= 500 ||
                    response.status == HttpStatusCode.RequestTimeout ||
                    response.status == HttpStatusCode.TooManyRequests -> {
                    RefreshAttemptResult.TransientFailure(statusCode = response.status.value)
                }

                !response.status.isSuccess() -> {
                    RefreshAttemptResult.TransientFailure(statusCode = response.status.value)
                }

                else -> {
                    val parsed: AuthResponse = response.body()
                    if (parsed.success && parsed.resolvedAccessToken() != null) {
                        RefreshAttemptResult.Success(parsed)
                    } else {
                        RefreshAttemptResult.InvalidSession(response.status.value, parsed.message)
                    }
                }
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            RefreshAttemptResult.TransientFailure(cause = e)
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

    private suspend fun HttpResponse.unwrapVisitResponse(): ApiResponse<VisitToggleResponse> {
        if (status == HttpStatusCode.UnprocessableEntity) {
            val raw = runCatching { bodyAsText() }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val parsed = runCatching {
                    json.decodeFromString<ApiResponse<VisitToggleResponse>>(raw)
                }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        return unwrap()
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

    override suspend fun forgotPassword(
        request: ForgotPasswordRequest
    ): ApiResponse<ForgotPasswordResponse> =
        client.post("api/v1/auth/forgot-password") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<JsonElement?> =
        client.post("api/v1/auth/reset-password") {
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

    override suspend fun togglePointVisitedWithGeo(
        pointId: String,
        request: VisitToggleRequest?
    ): ApiResponse<VisitToggleResponse> =
        client.post("api/v1/points/$pointId/visited/toggle") {
            if (request != null) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }.unwrapVisitResponse()

    override suspend fun checkInPoint(
        pointId: String,
        request: VisitToggleRequest
    ): ApiResponse<VisitToggleResponse> =
        client.post("api/v1/points/$pointId/check-in") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrapVisitResponse()

    override suspend fun getGeoAnomalies(limit: Int): ApiResponse<List<GeoAnomalyDto>> =
        client.get("api/v1/points/anomalies") {
            parameter("limit", limit)
        }.unwrap()

    override suspend fun getPointReviews(pointId: String): ApiResponse<PointReviewsResponse> =
        client.get("api/v1/points/$pointId/reviews").unwrap()

    override suspend fun ratePoint(
        pointId: String,
        request: PointRatingRequest
    ): ApiResponse<PointReviewsResponse> =
        client.post("api/v1/points/$pointId/rating") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun recordPoiView(pointId: String): ApiResponse<PoiViewResponse> =
        client.post("api/v1/poi/$pointId/view").unwrap()

    override suspend fun getTags(): ApiResponse<List<TagDto>> =
        client.get("api/v1/tags").unwrap()

    override suspend fun getUserInterests(): ApiResponse<UserInterestsDto> =
        client.get("api/v1/profile/interests").unwrap()

    override suspend fun updateUserInterests(
        request: UpdateInterestsRequest
    ): ApiResponse<UserInterestsDto> =
        client.put("api/v1/profile/interests") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun getFeed(
        latitude: Double?,
        longitude: Double?,
        radiusMeters: Double?,
        tag: String?,
        excludeVisited: Boolean,
        limit: Int
    ): ApiResponse<FeedResponse> =
        client.get("api/v1/feed") {
            latitude?.let { parameter("lat", it) }
            longitude?.let { parameter("lon", it) }
            radiusMeters?.let { parameter("radiusMeters", it) }
            if (!tag.isNullOrBlank()) parameter("tag", tag)
            parameter("excludeVisited", excludeVisited)
            parameter("limit", limit)
        }.unwrap()

    override suspend fun getFavorites(): ApiResponse<FavoritesResponse> =
        client.get("api/v1/favorites").unwrap()

    override suspend fun addFavorite(pointId: String): ApiResponse<JsonElement?> =
        client.post("api/v1/favorites/$pointId").unwrap()

    override suspend fun removeFavorite(pointId: String): ApiResponse<JsonElement?> =
        client.delete("api/v1/favorites/$pointId").unwrap()

    override suspend fun optimizeRoute(
        request: OptimizeRouteRequest
    ): ApiResponse<OptimizeRouteResponse> =
        client.post("api/v1/routes/optimize") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun getSavedRoutes(): ApiResponse<List<SavedRouteDto>> =
        client.get("api/v1/routes").unwrap()

    override suspend fun createSavedRoute(
        request: CreateSavedRouteRequest
    ): ApiResponse<SavedRouteDto> =
        client.post("api/v1/routes") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.unwrap()

    override suspend fun deleteSavedRoute(routeId: String): ApiResponse<JsonElement?> =
        client.delete("api/v1/routes/$routeId").unwrap()

    override suspend fun uploadPhoto(
        pointId: String,
        description: String,
        image: PickedImage,
        isPublic: Boolean
    ): ApiResponse<PhotoUploadResponse> =
        client.post("api/v1/photos") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append("point_id", pointId)
                        append("description", description)
                        append("is_public", isPublic.toString())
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

    override suspend fun getPublicPhotos(
        pointId: String?,
        limit: Int,
        offset: Int
    ): ApiResponse<PublicPhotoFeedResponse> =
        client.get("api/v1/photos/public") {
            if (!pointId.isNullOrBlank()) parameter("pointId", pointId)
            parameter("limit", limit)
            parameter("offset", offset)
        }.unwrap()

    override suspend fun togglePhotoLike(photoId: String): ApiResponse<PhotoLikeResponse> =
        client.post("api/v1/photos/$photoId/like").unwrap()

    override suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?> =
        client.delete("api/v1/photos/$photoId").unwrap()

    override suspend fun getStats(): ApiResponse<StatsDto> =
        client.get("api/v1/stats").unwrap()

    override suspend fun getAchievements(): ApiResponse<List<AchievementDto>> =
        client.get("api/v1/achievements").unwrap()

    override suspend fun getLeaderboard(limit: Int): ApiResponse<LeaderboardResponse> =
        client.get("api/v1/leaderboard") {
            parameter("limit", limit)
        }.unwrap()
}
