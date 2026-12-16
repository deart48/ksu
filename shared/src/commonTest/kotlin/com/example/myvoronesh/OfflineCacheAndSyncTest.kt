package com.example.myvoronesh

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.MediaPrefetcher
import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.platform.StaticConnectivityObserver
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.KeyValueStore
import com.example.myvoronesh.data.local.LocalFavoritesRepository
import com.example.myvoronesh.data.local.LocalInterestsRepository
import com.example.myvoronesh.data.local.LocalRouteRepository
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.local.OfflineSyncManager
import com.example.myvoronesh.data.remote.AchievementDto
import com.example.myvoronesh.data.remote.ApiHttpException
import com.example.myvoronesh.data.remote.ApiResponse
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.AuthResponse
import com.example.myvoronesh.data.remote.AvatarUploadResponse
import com.example.myvoronesh.data.remote.CreateSavedRouteRequest
import com.example.myvoronesh.data.remote.FavoritesResponse
import com.example.myvoronesh.data.remote.FeedResponse
import com.example.myvoronesh.data.remote.ForgotPasswordRequest
import com.example.myvoronesh.data.remote.ForgotPasswordResponse
import com.example.myvoronesh.data.remote.GeoAnomalyDto
import com.example.myvoronesh.data.remote.LeaderboardResponse
import com.example.myvoronesh.data.remote.LoginRequest
import com.example.myvoronesh.data.remote.LogoutRequest
import com.example.myvoronesh.data.remote.MyPhotosData
import com.example.myvoronesh.data.remote.OptimizeRouteRequest
import com.example.myvoronesh.data.remote.OptimizeRouteResponse
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.data.remote.PhotoLikeResponse
import com.example.myvoronesh.data.remote.PhotoUploadResponse
import com.example.myvoronesh.data.remote.PoiViewResponse
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.PointRatingRequest
import com.example.myvoronesh.data.remote.PointReviewDto
import com.example.myvoronesh.data.remote.PointReviewsResponse
import com.example.myvoronesh.data.remote.PublicPhotoFeedResponse
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.RefreshTokenRequest
import com.example.myvoronesh.data.remote.RegisterRequest
import com.example.myvoronesh.data.remote.ResetPasswordRequest
import com.example.myvoronesh.data.remote.SavedRouteDto
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.data.remote.TagDto
import com.example.myvoronesh.data.remote.ToggleVisitedResponse
import com.example.myvoronesh.data.remote.UpdateInterestsRequest
import com.example.myvoronesh.data.remote.UpdateProfileRequest
import com.example.myvoronesh.data.remote.UserDto
import com.example.myvoronesh.data.remote.UserInterestsDto
import com.example.myvoronesh.data.remote.VisitToggleRequest
import com.example.myvoronesh.data.remote.VisitToggleResponse
import com.example.myvoronesh.features.goals.data.GoalsRepository
import com.example.myvoronesh.features.map.MapRepository
import com.example.myvoronesh.features.quests.QuestsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonElement
import org.jetbrains.compose.resources.StringResource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineCacheAndSyncTest {

    private val testDispatcher = StandardTestDispatcher()

    private class InMemoryKv : KeyValueStore {
        private val strings = mutableMapOf<String, String>()
        private val booleans = mutableMapOf<String, Boolean>()
        override fun getBoolean(key: String, defaultValue: Boolean) = booleans[key] ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) { booleans[key] = value }
        override fun getString(key: String, defaultValue: String?) = strings[key] ?: defaultValue
        override fun putString(key: String, value: String?) {
            if (value == null) strings.remove(key) else strings[key] = value
        }
    }

    private class FakeOfflineApiService : ApiService {
        var failNetwork = false
        var rejectCheckInWithAnomaly = false
        val checkInRequests = mutableListOf<Pair<String, VisitToggleRequest?>>()
        val favoriteToggles = mutableListOf<Pair<String, Boolean>>()
        val ratingRequests = mutableListOf<Pair<String, PointRatingRequest>>()
        val interestUpdates = mutableListOf<List<String>>()
        val savedRoutesCreated = mutableListOf<CreateSavedRouteRequest>()
        val poiViewsRecorded = mutableListOf<String>()

        private fun checkNetwork() {
            if (failNetwork) throw RuntimeException("Simulated network offline error")
        }

        override suspend fun login(request: LoginRequest): AuthResponse = error("unused")
        override suspend fun register(request: RegisterRequest): AuthResponse = error("unused")
        override suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse = error("unused")
        override suspend fun logout(request: LogoutRequest) = ApiResponse<JsonElement?>(success = true, data = null)
        override suspend fun forgotPassword(request: ForgotPasswordRequest): ApiResponse<ForgotPasswordResponse> = error("unused")
        override suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<JsonElement?> = error("unused")

        override suspend fun getProfile(): UserDto {
            checkNetwork()
            return UserDto(
                id = "u1",
                login = "ksenia",
                name = "Ksenia",
                email = "ksenia@example.com",
                streakDays = 4,
                longestStreakDays = 7
            )
        }

        override suspend fun updateProfile(request: UpdateProfileRequest): UserDto = error("unused")
        override suspend fun uploadAvatar(image: PickedImage): ApiResponse<AvatarUploadResponse> = error("unused")
        override suspend fun deleteAvatar(): ApiResponse<JsonElement?> = error("unused")

        override suspend fun getQuests(): List<QuestDto> {
            checkNetwork()
            return listOf(
                QuestDto(
                    id = "architecture",
                    title = "Архитектура",
                    description = "Здания Воронежа",
                    imageUrl = "https://example.com/q1.jpg",
                    estimatedTimeMinutes = 45,
                    isSelected = 1,
                    isEnabled = 1,
                    totalPoints = 2,
                    completedPoints = 0
                )
            )
        }

        override suspend fun getSelectedQuests(): List<QuestDto> {
            checkNetwork()
            return getQuests()
        }

        override suspend fun toggleQuest(questId: String) = ApiResponse<JsonElement?>(success = true, data = null)
        override suspend fun setQuestEnabled(questId: String, request: SetQuestEnabledRequest) =
            ApiResponse<JsonElement?>(success = true, data = null)

        override suspend fun getPoints(questId: String?): List<PointDto> {
            checkNetwork()
            return listOf(
                PointDto(
                    id = "p1",
                    questId = "architecture",
                    title = "Дом Гарденина",
                    description = "Исторический дом",
                    latitude = 51.671,
                    longitude = 39.211,
                    imageFullUrl = "https://example.com/p1.jpg",
                    visitDurationMin = 20,
                    orderIndex = 1,
                    visited = 0
                )
            )
        }

        override suspend fun getVisiblePoints(): List<PointDto> = getPoints(null)

        override suspend fun togglePointVisited(pointId: String): ApiResponse<ToggleVisitedResponse> {
            checkNetwork()
            return ApiResponse(success = true, data = ToggleVisitedResponse(visited = true))
        }

        override suspend fun togglePointVisitedWithGeo(
            pointId: String,
            request: VisitToggleRequest?
        ): ApiResponse<VisitToggleResponse> {
            checkNetwork()
            checkInRequests += pointId to request
            if (rejectCheckInWithAnomaly) {
                throw ApiHttpException(422, "OUT_OF_RADIUS")
            }
            return ApiResponse(
                success = true,
                data = VisitToggleResponse(
                    visited = request?.visited ?: true,
                    geoVerified = true,
                    plausibilityStatus = "PLAUSIBLE",
                    recordedAt = request?.clientRecordedAt
                )
            )
        }

        override suspend fun checkInPoint(pointId: String, request: VisitToggleRequest) =
            togglePointVisitedWithGeo(pointId, request)

        override suspend fun getGeoAnomalies(limit: Int): ApiResponse<List<GeoAnomalyDto>> =
            ApiResponse(success = true, data = emptyList())

        override suspend fun getPointPhotos(pointId: String) =
            ApiResponse<List<PhotoDto>>(success = true, data = emptyList())

        override suspend fun uploadPhoto(
            pointId: String,
            description: String,
            image: PickedImage,
            isPublic: Boolean
        ): ApiResponse<PhotoUploadResponse> = error("unused")

        override suspend fun getMyPhotos(): ApiResponse<MyPhotosData> =
            ApiResponse(success = true, data = MyPhotosData(emptyList(), 0))

        override suspend fun deletePhoto(photoId: String) = ApiResponse<JsonElement?>(success = true, data = null)

        override suspend fun getPublicPhotos(
            pointId: String?,
            limit: Int,
            offset: Int
        ): ApiResponse<PublicPhotoFeedResponse> =
            ApiResponse(success = true, data = PublicPhotoFeedResponse(emptyList(), 0))

        override suspend fun togglePhotoLike(photoId: String): ApiResponse<PhotoLikeResponse> =
            ApiResponse(success = true, data = PhotoLikeResponse(photoId, liked = true, likesCount = 1))

        override suspend fun getStats(): ApiResponse<StatsDto> {
            checkNetwork()
            return ApiResponse(success = true, data = StatsDto(1, 3, 4, 10, 2, emptyList(), 4, 7))
        }

        override suspend fun getAchievements(): ApiResponse<List<AchievementDto>> {
            checkNetwork()
            return ApiResponse(
                success = true,
                data = listOf(AchievementDto("a1", "Первый шаг", "Посетить 1 место", unlocked = true))
            )
        }

        override suspend fun getLeaderboard(limit: Int): ApiResponse<LeaderboardResponse> =
            ApiResponse(success = true, data = LeaderboardResponse(emptyList()))

        override suspend fun getTags(): ApiResponse<List<TagDto>> {
            checkNetwork()
            return ApiResponse(success = true, data = listOf(TagDto("architecture", "Архитектура", "architecture")))
        }

        override suspend fun getUserInterests(): ApiResponse<UserInterestsDto> {
            checkNetwork()
            return ApiResponse(
                success = true,
                data = UserInterestsDto(tagIds = listOf("architecture"), hasCompletedOnboarding = true)
            )
        }

        override suspend fun updateUserInterests(request: UpdateInterestsRequest): ApiResponse<UserInterestsDto> {
            checkNetwork()
            interestUpdates += request.tagIds
            return ApiResponse(
                success = true,
                data = UserInterestsDto(tagIds = request.tagIds, hasCompletedOnboarding = true)
            )
        }

        override suspend fun getFeed(
            latitude: Double?,
            longitude: Double?,
            radiusMeters: Double?,
            tag: String?,
            excludeVisited: Boolean,
            limit: Int
        ): ApiResponse<FeedResponse> {
            checkNetwork()
            return ApiResponse(success = true, data = FeedResponse(strategy = "content", items = emptyList()))
        }

        override suspend fun recordPoiView(pointId: String): ApiResponse<PoiViewResponse> {
            checkNetwork()
            poiViewsRecorded += pointId
            return ApiResponse(success = true, data = PoiViewResponse(viewId = "v1", viewsCount = 1))
        }

        override suspend fun ratePoint(pointId: String, request: PointRatingRequest): ApiResponse<PointReviewsResponse> {
            checkNetwork()
            ratingRequests += pointId to request
            return ApiResponse(
                success = true,
                data = PointReviewsResponse(pointId, request.rating.toDouble(), 1, emptyList())
            )
        }

        override suspend fun getPointReviews(pointId: String): ApiResponse<PointReviewsResponse> {
            checkNetwork()
            return ApiResponse(
                success = true,
                data = PointReviewsResponse(
                    pointId = pointId,
                    averageRating = 4.9,
                    ratingsCount = 1,
                    reviews = listOf(
                        PointReviewDto(
                            userId = "u2",
                            userName = "Анна",
                            rating = 5,
                            notes = "Красиво",
                            visitedAt = "2026-12-16T12:00:00Z"
                        )
                    )
                )
            )
        }

        override suspend fun getFavorites(): ApiResponse<FavoritesResponse> {
            checkNetwork()
            return ApiResponse(success = true, data = FavoritesResponse(emptyList()))
        }

        override suspend fun addFavorite(pointId: String): ApiResponse<JsonElement?> {
            checkNetwork()
            favoriteToggles += pointId to true
            return ApiResponse(success = true, data = null)
        }

        override suspend fun removeFavorite(pointId: String): ApiResponse<JsonElement?> {
            checkNetwork()
            favoriteToggles += pointId to false
            return ApiResponse(success = true, data = null)
        }

        override suspend fun getSavedRoutes(): ApiResponse<List<SavedRouteDto>> {
            checkNetwork()
            return ApiResponse(success = true, data = emptyList())
        }

        override suspend fun createSavedRoute(request: CreateSavedRouteRequest): ApiResponse<SavedRouteDto> {
            checkNetwork()
            savedRoutesCreated += request
            return ApiResponse(
                success = true,
                data = SavedRouteDto(
                    id = "srv-route-1",
                    title = request.title,
                    poiIds = request.poiIds,
                    totalDistanceMeters = request.totalDistanceMeters ?: 0.0,
                    algorithm = request.algorithm,
                    createdAt = "2026-12-16T15:00:00Z"
                )
            )
        }

        override suspend fun deleteSavedRoute(routeId: String) = ApiResponse<JsonElement?>(success = true, data = null)
        override suspend fun optimizeRoute(request: OptimizeRouteRequest): ApiResponse<OptimizeRouteResponse> =
            error("unused")
    }

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun cacheStore_persistsCatalogAndUserState_andClearsUserDataOnLogout() {
        val driver = createInMemoryDatabaseDriver()
        val store = OfflineCacheStore(driver)

        store.upsertPois(
            listOf(
                PointDto(
                    id = "p1",
                    questId = "q1",
                    title = "Адмиралтейская площадь",
                    description = "Набережная",
                    latitude = 51.652,
                    longitude = 39.217,
                    visitDurationMin = 30,
                    orderIndex = 1,
                    visited = 1
                )
            )
        )
        val cachedPoints = store.getCachedPoints()
        assertEquals(1, cachedPoints.size)
        assertEquals("Адмиралтейская площадь", cachedPoints.first().title)
        assertEquals(30, cachedPoints.first().visitDurationMin)
        assertTrue(cachedPoints.first().visited)

        store.upsertTags(listOf(TagDto("history", "История", "history")))
        assertEquals(listOf(TagDto("history", "История", "history")), store.getCachedTags())

        store.upsertUserProfile(UserDto(id = "u1", login = "ksenia", name = "Ксения", email = "k@v.ru"))
        assertEquals("Ксения", store.getCachedUserProfile()?.name)

        store.replaceFavorites(setOf("p1"))
        assertEquals(setOf("p1"), store.getCachedFavoriteIds())

        store.upsertUserInterests(setOf("history"), onboardingCompleted = true)
        val (interests, completed) = store.getCachedUserInterests()
        assertEquals(setOf("history"), interests)
        assertTrue(completed)

        store.clearUserData()
        assertNull(store.getCachedUserProfile())
        assertTrue(store.getCachedFavoriteIds().isEmpty())
        assertTrue(store.getCachedUserInterests().first.isEmpty())
        // Catalog stays cached for offline use even after logout
        assertEquals(1, store.getCachedPoints().size)
    }

    @Test
    fun offlineSyncManager_enqueuesCheckInWithClientRecordedAt_andFlushesOnReconnect() = runTest(testDispatcher) {
        val driver = createInMemoryDatabaseDriver()
        val store = OfflineCacheStore(driver)
        val connectivity = StaticConnectivityObserver(initialOnline = true)
        val api = FakeOfflineApiService()
        val syncScope = CoroutineScope(SupervisorJob() + testDispatcher)
        val syncManager = OfflineSyncManager(api, store, connectivity, scope = syncScope)

        val mapRepo = MapRepository(api, store, syncManager)
        val favRepo = LocalFavoritesRepository(InMemoryKv(), api, store, syncManager)
        val interestsRepo = LocalInterestsRepository(InMemoryKv(), api, store, syncManager)
        val routeRepo = LocalRouteRepository(InMemoryKv(), api, store, syncManager)
        val discoveryRepo = DiscoveryRepository(api, store, syncManager)

        // Warm catalog online and let connectivity collector start
        val warmed = mapRepo.getQuestPoints().first()
        assertEquals(1, warmed.size)
        runCurrent()

        // Go offline (and let collector observe offline state) and perform user mutations
        connectivity.setOnline(false)
        runCurrent()
        api.failNetwork = true

        val offlineVisitResult = mapRepo.togglePointVisitedWithGeo(
            pointId = "p1",
            visited = true,
            location = GeoPoint(51.671, 39.211, accuracyMeters = 12.5)
        )
        assertTrue(offlineVisitResult.isSuccess)
        assertEquals("OFFLINE_QUEUED", offlineVisitResult.getOrThrow().plausibilityStatus)
        assertTrue(offlineVisitResult.getOrThrow().visited)

        favRepo.toggleFavoriteRemote("p1")
        interestsRepo.saveInterestsToServer(setOf("architecture", "parks"))
        routeRepo.saveRouteToServer("Офлайн прогулка", warmed)
        mapRepo.ratePoint("p1", 5, "Отлично офлайн")
        discoveryRepo.recordPoiView("p1")

        // Cached points reflect optimistic offline visited state
        assertTrue(store.getCachedPoints().first().visited)
        assertTrue(store.getPendingActionsCount() >= 6)

        // Reconnect: auto-flush replays all queued actions in FIFO order
        api.failNetwork = false
        connectivity.setOnline(true)
        advanceUntilIdle()

        assertEquals(0, store.getPendingActionsCount())
        assertEquals(1, api.checkInRequests.size)
        val (checkedPointId, checkInPayload) = api.checkInRequests.first()
        assertEquals("p1", checkedPointId)
        assertNotNull(checkInPayload)
        assertEquals(51.671, checkInPayload.latitude)
        assertEquals(39.211, checkInPayload.longitude)
        assertEquals(12.5, checkInPayload.accuracyMeters)
        assertNotNull(checkInPayload.clientRecordedAt)
        assertTrue(checkInPayload.clientRecordedAt.endsWith("Z"))

        assertEquals(listOf("p1" to true), api.favoriteToggles)
        assertEquals(1, api.interestUpdates.size)
        assertEquals(1, api.savedRoutesCreated.size)
        assertEquals(1, api.ratingRequests.size)
        assertEquals(listOf("p1"), api.poiViewsRecorded)
        syncScope.cancel()
    }

    @Test
    fun offlineSyncManager_revertsOptimisticVisitOn422Anomaly_andKeepsQueueOnNetworkFailure() = runTest {
        val driver = createInMemoryDatabaseDriver()
        val store = OfflineCacheStore(driver)
        val connectivity = StaticConnectivityObserver(initialOnline = false)
        val api = FakeOfflineApiService().apply { failNetwork = true }
        val syncManager = OfflineSyncManager(api, store, connectivity, scope = backgroundScope)
        val mapRepo = MapRepository(api, store, syncManager)

        store.upsertPois(
            listOf(PointDto("p1", "architecture", "Точка", "Описание", latitude = 51.67, longitude = 39.21, visited = 0))
        )

        mapRepo.togglePointVisitedWithGeo("p1", true, GeoPoint(51.67, 39.21, 10.0))
        assertEquals(1, store.getPendingActionsCount())
        assertTrue(store.getCachedPoints().first().visited)

        // Attempt flush while network still failing -> action remains queued
        connectivity.setOnline(true)
        advanceUntilIdle()
        assertEquals(1, store.getPendingActionsCount())

        // Server rejects with 422 anomaly -> drop invalid action and revert local visited state
        api.failNetwork = false
        api.rejectCheckInWithAnomaly = true
        val summary = syncManager.flushPendingActions()
        assertEquals(1, summary.droppedClientErrors)
        assertEquals(0, store.getPendingActionsCount())
        assertFalse(store.getCachedPoints().first().visited)
    }

    @Test
    fun questOfflineDownload_cachesPointsReviewsAndPrefetchesImages() = runTest {
        val driver = createInMemoryDatabaseDriver()
        val store = OfflineCacheStore(driver)
        val connectivity = StaticConnectivityObserver(initialOnline = true)
        val api = FakeOfflineApiService()
        val prefetchedUrls = mutableListOf<String>()
        val prefetcher = object : MediaPrefetcher {
            override suspend fun prefetchImages(urls: List<String>): Int {
                prefetchedUrls += urls
                return urls.size
            }
        }

        val questsRepo = QuestsRepository(
            api,
            store,
            OfflineSyncManager(api, store, connectivity, scope = backgroundScope),
            prefetcher
        )
        questsRepo.loadQuests()
        val result = questsRepo.downloadQuestOffline("architecture")

        assertTrue(result.success)
        assertEquals(1, result.pointsCached)
        assertEquals(1, result.reviewsCached)
        assertEquals(2, result.imagesPrefetched)
        assertTrue(prefetchedUrls.contains("https://example.com/q1.jpg"))
        assertTrue(prefetchedUrls.contains("https://example.com/p1.jpg"))
        assertTrue("architecture" in questsRepo.offlineDownloadedQuestIds.value)
        assertEquals(1, store.getCachedPointReviews("p1")?.reviews?.size)
    }

    @Test
    fun goalsRepository_servesCachedStatsAndAchievementsWhenOffline() = runTest {
        val driver = createInMemoryDatabaseDriver()
        val store = OfflineCacheStore(driver)
        val api = FakeOfflineApiService()
        val strings = object : StringProvider {
            override suspend fun getString(res: StringResource, vararg args: Any) = "str"
        }
        val repo = GoalsRepository(api, strings, store)

        val statsOnline = repo.getStats()
        val achOnline = repo.getAchievements()
        assertTrue(statsOnline.isSuccess)
        assertTrue(achOnline.isSuccess)
        assertEquals(1, achOnline.getOrThrow().size)

        api.failNetwork = true
        val statsOffline = repo.getStats()
        val achOffline = repo.getAchievements()
        assertTrue(statsOffline.isSuccess)
        assertTrue(achOffline.isSuccess)
        assertEquals(4, statsOffline.getOrThrow().visitedPoints)
        assertEquals(1, achOffline.getOrThrow().size)
    }
}
