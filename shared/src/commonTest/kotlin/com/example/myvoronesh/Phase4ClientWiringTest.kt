package com.example.myvoronesh

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.KeyValueStore
import com.example.myvoronesh.data.local.LocalFavoritesRepository
import com.example.myvoronesh.data.local.LocalInterestsRepository
import com.example.myvoronesh.data.local.LocalRouteRepository
import com.example.myvoronesh.data.remote.AchievementDto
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
import com.example.myvoronesh.data.remote.LocationPhotosDto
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
import com.example.myvoronesh.data.remote.PublicPhotoDto
import com.example.myvoronesh.data.remote.PublicPhotoFeedResponse
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.RecommendedPoiDto
import com.example.myvoronesh.data.remote.RefreshTokenRequest
import com.example.myvoronesh.data.remote.RegisterRequest
import com.example.myvoronesh.data.remote.ResetPasswordRequest
import com.example.myvoronesh.data.remote.SavedRouteDto
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.data.remote.TagDto
import com.example.myvoronesh.data.remote.ToggleVisitedResponse
import com.example.myvoronesh.data.remote.TspAlgorithmComparisonDto
import com.example.myvoronesh.data.remote.UpdateInterestsRequest
import com.example.myvoronesh.data.remote.UpdateProfileRequest
import com.example.myvoronesh.data.remote.UserDto
import com.example.myvoronesh.data.remote.UserInterestsDto
import com.example.myvoronesh.data.remote.VisitToggleRequest
import com.example.myvoronesh.data.remote.VisitToggleResponse
import com.example.myvoronesh.features.album.PhotoAlbumViewModel
import com.example.myvoronesh.features.album.PhotoRepository
import com.example.myvoronesh.features.auth.ForgotPasswordViewModel
import com.example.myvoronesh.features.discovery.DiscoveryViewModel
import com.example.myvoronesh.features.map.MapRepository
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.map.models.QuestPoint
import com.example.myvoronesh.features.quests.QuestsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.jetbrains.compose.resources.StringResource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class Phase4ClientWiringTest {

    private val testDispatcher = StandardTestDispatcher()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val fakeStrings = object : StringProvider {
        override suspend fun getString(res: StringResource, vararg args: Any): String =
            "str_${res.key}"
    }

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

    private class FakeLocationProvider(initial: GeoPoint?) : LocationProvider {
        override val currentLocation: StateFlow<GeoPoint?> = MutableStateFlow(initial)
        override val hasPermission: StateFlow<Boolean> = MutableStateFlow(true)
        override fun requestLocationUpdate() {}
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
    fun phase4Dtos_deserializeServerPayloads() {
        val feedJson = """
            {
              "success": true,
              "data": {
                "strategy": "HYBRID_CF",
                "userInteractionCount": 8,
                "totalCollaborativeUsers": 12,
                "switchingThresholdMet": true,
                "items": [
                  {
                    "poi": {"id":"p1","questId":"architecture","title":"Успенский храм","description":"Храм","latitude":51.67,"longitude":39.21},
                    "score": 0.91,
                    "contentScore": 0.85,
                    "cfScore": 0.95,
                    "distanceMeters": 310.0,
                    "averageRating": 4.8,
                    "ratingsCount": 14,
                    "tags": ["architecture"],
                    "reason": "Совпадает с интересами"
                  }
                ]
              }
            }
        """.trimIndent()
        val parsedFeed = json.decodeFromString<ApiResponse<FeedResponse>>(feedJson)
        assertTrue(parsedFeed.success)
        assertEquals("HYBRID_CF", parsedFeed.data?.strategy)
        assertEquals(1, parsedFeed.data?.items?.size)
        assertEquals(4.8, parsedFeed.data?.items?.first()?.averageRating)

        val visitJson = """
            {
              "success": false,
              "message": "Вы слишком далеко от точки",
              "data": {
                "visited": false,
                "geoVerified": false,
                "distanceToPointMeters": 1420.5,
                "effectiveRadiusMeters": 250.0,
                "plausibilityStatus": "OUT_OF_RADIUS",
                "anomalyDetected": true,
                "anomalyReason": "Вы слишком далеко от точки"
              }
            }
        """.trimIndent()
        val parsedVisit = json.decodeFromString<ApiResponse<VisitToggleResponse>>(visitJson)
        assertFalse(parsedVisit.success)
        assertTrue(parsedVisit.data?.anomalyDetected == true)
        assertEquals("OUT_OF_RADIUS", parsedVisit.data.plausibilityStatus)
    }

    @Test
    fun mapViewModel_geoCheckInRejection_preservesUnvisitedStateAndSetsFeedback() = runTest {
        val api = Phase4FakeApiService(rejectVisitWithAnomaly = true)
        val mapRepo = MapRepository(api)
        val questsRepo = QuestsRepository(api)
        val loc = FakeLocationProvider(GeoPoint(51.6000, 39.1000, accuracyMeters = 12.0))
        val mapVm = MapViewModel(mapRepo, questsRepo, loc)
        advanceUntilIdle()

        assertEquals(2, mapVm.uiState.value.questPoints.size)
        assertFalse(mapVm.uiState.value.questPoints.first().visited)

        mapVm.toggleVisited("p1", true)
        advanceUntilIdle()

        assertFalse(mapVm.uiState.value.questPoints.first().visited)
        val feedback = mapVm.uiState.value.geoFeedback
        assertNotNull(feedback)
        assertFalse(feedback.accepted)
        assertEquals("OUT_OF_RADIUS", feedback.plausibilityStatus)
        assertEquals(12.0, feedback.accuracyMeters)
    }

    @Test
    fun discoveryViewModel_wiresTagsFeedOptimizeSavedRoutesAndReviews() = runTest {
        val api = Phase4FakeApiService()
        val kv = InMemoryKv()
        val interests = LocalInterestsRepository(kv, api)
        val favorites = LocalFavoritesRepository(kv, api)
        val routes = LocalRouteRepository(kv, api)
        val discovery = DiscoveryRepository(api)
        val mapRepo = MapRepository(api)
        val loc = FakeLocationProvider(GeoPoint(51.673, 39.210, 8.0))

        val vm = DiscoveryViewModel(interests, favorites, routes, discovery, loc, mapRepo)
        vm.loadTagsAndInterests()
        vm.loadFeed()
        advanceUntilIdle()

        assertEquals(1, vm.availableThemes.value.size)
        assertTrue(vm.hasCompletedInterests.value)
        assertEquals("HYBRID_CF", vm.feedResponse.value?.strategy)

        vm.addToRoute("p1")
        vm.addToRoute("p2")
        vm.setTspAlgorithm("exact")
        vm.optimizeRouteWithServer(
            listOf(
                QuestPoint("p1", "architecture", "Успенский храм", "Храм", 51.67, 39.21),
                QuestPoint("p2", "parks", "Кольцовский сквер", "Сквер", 51.66, 39.20)
            )
        )
        advanceUntilIdle()

        assertEquals(listOf("p2", "p1"), vm.basketPointIds.value)
        assertEquals("exact", vm.optimizationResult.value?.algorithmUsed)

        vm.saveCurrentRoute(
            "Центр",
            listOf(
                QuestPoint("p2", "parks", "Кольцовский сквер", "Сквер", 51.66, 39.20),
                QuestPoint("p1", "architecture", "Успенский храм", "Храм", 51.67, 39.21)
            )
        )
        advanceUntilIdle()
        assertEquals(1, vm.savedRoutes.value.size)

        vm.submitPointRating("p1", 5, "Красиво!")
        advanceUntilIdle()
        assertEquals(1, vm.pointReviews.value["p1"]?.ratingsCount)
    }

    @Test
    fun photoAlbumAndForgotPassword_wirePublicLikesAndResetFlow() = runTest {
        val api = Phase4FakeApiService()
        val albumVm = PhotoAlbumViewModel(PhotoRepository(api, fakeStrings), fakeStrings)
        advanceUntilIdle()

        assertEquals(1, albumVm.uiState.value.publicPhotos.size)
        assertFalse(albumVm.uiState.value.publicPhotos.first().likedByMe)

        albumVm.togglePublicPhotoLike("pub-1")
        advanceUntilIdle()
        assertTrue(albumVm.uiState.value.publicPhotos.first().likedByMe)
        assertEquals(4, albumVm.uiState.value.publicPhotos.first().likesCount)

        val forgotVm = ForgotPasswordViewModel(api, fakeStrings)
        forgotVm.updateIdentifier("ksenia@example.com")
        forgotVm.requestReset()
        advanceUntilIdle()
        assertTrue(forgotVm.uiState.value.stepReset)
        assertEquals("ksenia@example.com", forgotVm.uiState.value.submittedIdentifier)

        forgotVm.updateToken("reset-token-123")
        forgotVm.updateNewPassword("newpass123")
        forgotVm.submitNewPassword()
        advanceUntilIdle()
        assertTrue(forgotVm.uiState.value.resetCompleted)
    }

    private class Phase4FakeApiService(
        private val rejectVisitWithAnomaly: Boolean = false
    ) : ApiService {
        private val p1 = PointDto("p1", "architecture", "Успенский храм", "Храм", null, 51.6738, 39.2117)
        private val p2 = PointDto("p2", "parks", "Кольцовский сквер", "Сквер", null, 51.6659, 39.2020)

        override suspend fun getQuests(): List<QuestDto> = emptyList()
        override suspend fun getSelectedQuests(): List<QuestDto> = emptyList()
        override suspend fun getPoints(questId: String?): List<PointDto> = listOf(p1, p2)
        override suspend fun getVisiblePoints(): List<PointDto> = listOf(p1)

        override suspend fun togglePointVisitedWithGeo(
            pointId: String,
            request: VisitToggleRequest?
        ): ApiResponse<VisitToggleResponse> {
            return if (rejectVisitWithAnomaly) {
                ApiResponse(
                    success = false,
                    message = "Слишком далеко от точки",
                    data = VisitToggleResponse(
                        visited = false,
                        geoVerified = false,
                        distanceToPointMeters = 2500.0,
                        effectiveRadiusMeters = 250.0,
                        plausibilityStatus = "OUT_OF_RADIUS",
                        anomalyDetected = true,
                        anomalyReason = "Слишком далеко от точки"
                    )
                )
            } else {
                ApiResponse(
                    success = true,
                    data = VisitToggleResponse(visited = true, geoVerified = true, plausibilityStatus = "WALKING")
                )
            }
        }

        override suspend fun getTags(): ApiResponse<List<TagDto>> =
            ApiResponse(true, data = listOf(TagDto("t1", "Архитектура", "architecture", "theme", 12)))

        override suspend fun getUserInterests(): ApiResponse<UserInterestsDto> =
            ApiResponse(true, data = UserInterestsDto(listOf("architecture"), emptyMap(), hasCompletedOnboarding = true))

        override suspend fun getFeed(
            latitude: Double?,
            longitude: Double?,
            radiusMeters: Double?,
            tag: String?,
            excludeVisited: Boolean,
            limit: Int
        ): ApiResponse<FeedResponse> = ApiResponse(
            success = true,
            data = FeedResponse(
                strategy = "HYBRID_CF",
                userInteractionCount = 10,
                totalCollaborativeUsers = 8,
                switchingThresholdMet = true,
                items = listOf(
                    RecommendedPoiDto(
                        poi = p1,
                        score = 0.9,
                        contentScore = 0.8,
                        cfScore = 0.95,
                        distanceMeters = 120.0,
                        averageRating = 4.9,
                        ratingsCount = 3,
                        tags = listOf("architecture"),
                        reason = "Популярно среди путешественников"
                    )
                )
            )
        )

        override suspend fun optimizeRoute(request: OptimizeRouteRequest): ApiResponse<OptimizeRouteResponse> =
            ApiResponse(
                success = true,
                data = OptimizeRouteResponse(
                    algorithmUsed = request.algorithm,
                    orderedPoiIds = listOf("p2", "p1"),
                    points = listOf(p2, p1),
                    totalDistanceMeters = 950.0,
                    originalDistanceMeters = 1200.0,
                    improvementPercent = 20.8,
                    computationTimeMs = 1.2,
                    comparisons = listOf(
                        TspAlgorithmComparisonDto("nn", 1050.0, 12.5, 0.2, listOf("p2", "p1")),
                        TspAlgorithmComparisonDto("2-opt", 950.0, 20.8, 0.4, listOf("p2", "p1")),
                        TspAlgorithmComparisonDto("exact", 950.0, 20.8, 1.2, listOf("p2", "p1"))
                    )
                )
            )

        override suspend fun getSavedRoutes(): ApiResponse<List<SavedRouteDto>> =
            ApiResponse(true, data = emptyList())

        override suspend fun createSavedRoute(request: CreateSavedRouteRequest): ApiResponse<SavedRouteDto> =
            ApiResponse(
                true,
                data = SavedRouteDto(
                    id = "sr-1",
                    title = request.title,
                    poiIds = request.poiIds,
                    totalDistanceMeters = request.totalDistanceMeters ?: 950.0,
                    algorithm = request.algorithm,
                    createdAt = "2026-12-16T12:00:00Z"
                )
            )

        override suspend fun ratePoint(
            pointId: String,
            request: PointRatingRequest
        ): ApiResponse<PointReviewsResponse> = ApiResponse(
            true,
            data = PointReviewsResponse(
                pointId = pointId,
                averageRating = request.rating.toDouble(),
                ratingsCount = 1,
                reviews = listOf(PointReviewDto("u1", "Ksenia", null, request.rating, request.notes, "2026-12-16"))
            )
        )

        override suspend fun getPointReviews(pointId: String): ApiResponse<PointReviewsResponse> =
            ApiResponse(true, data = PointReviewsResponse(pointId, null, 0, emptyList()))

        override suspend fun getMyPhotos(): ApiResponse<MyPhotosData> =
            ApiResponse(true, data = MyPhotosData(emptyList(), 0))

        override suspend fun getPublicPhotos(
            pointId: String?,
            limit: Int,
            offset: Int
        ): ApiResponse<PublicPhotoFeedResponse> = ApiResponse(
            true,
            data = PublicPhotoFeedResponse(
                items = listOf(
                    PublicPhotoDto(
                        id = "pub-1",
                        pointId = "p1",
                        pointTitle = "Успенский храм",
                        userId = "u2",
                        userName = "Alex",
                        photoUrl = "photos/u2/1.jpg",
                        fullUrl = "https://myvoronez.deartdevops.tech/uploads/photos/u2/1.jpg",
                        thumbnailUrl = "photos/thumbs/1.jpg",
                        thumbnailFullUrl = "https://myvoronez.deartdevops.tech/uploads/photos/thumbs/1.jpg",
                        likesCount = 3,
                        likedByMe = false
                    )
                ),
                total = 1
            )
        )

        override suspend fun togglePhotoLike(photoId: String): ApiResponse<PhotoLikeResponse> =
            ApiResponse(true, data = PhotoLikeResponse(photoId, liked = true, likesCount = 4))

        override suspend fun forgotPassword(request: ForgotPasswordRequest): ApiResponse<ForgotPasswordResponse> =
            ApiResponse(true, data = ForgotPasswordResponse(accepted = true, expiresInMinutes = 30))

        override suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<JsonElement?> =
            ApiResponse(true, data = null)

        override suspend fun getFavorites(): ApiResponse<FavoritesResponse> =
            ApiResponse(true, data = FavoritesResponse(emptyList(), emptyList()))

        override suspend fun recordPoiView(pointId: String): ApiResponse<PoiViewResponse> =
            ApiResponse(true, data = PoiViewResponse("v1", 1))

        override suspend fun updateUserInterests(request: UpdateInterestsRequest): ApiResponse<UserInterestsDto> =
            ApiResponse(true, data = UserInterestsDto(request.tagIds, emptyMap(), true))

        override suspend fun login(request: LoginRequest): AuthResponse = error("unused")
        override suspend fun register(request: RegisterRequest): AuthResponse = error("unused")
        override suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse = error("unused")
        override suspend fun logout(request: LogoutRequest): ApiResponse<JsonElement?> = error("unused")
        override suspend fun getProfile(): UserDto = error("unused")
        override suspend fun updateProfile(request: UpdateProfileRequest): UserDto = error("unused")
        override suspend fun uploadAvatar(image: PickedImage): ApiResponse<AvatarUploadResponse> = error("unused")
        override suspend fun deleteAvatar(): ApiResponse<JsonElement?> = error("unused")
        override suspend fun toggleQuest(questId: String): ApiResponse<JsonElement?> = error("unused")
        override suspend fun setQuestEnabled(questId: String, request: SetQuestEnabledRequest): ApiResponse<JsonElement?> = error("unused")
        override suspend fun togglePointVisited(pointId: String): ApiResponse<ToggleVisitedResponse> = error("unused")
        override suspend fun checkInPoint(pointId: String, request: VisitToggleRequest): ApiResponse<VisitToggleResponse> = error("unused")
        override suspend fun getGeoAnomalies(limit: Int): ApiResponse<List<GeoAnomalyDto>> = error("unused")
        override suspend fun addFavorite(pointId: String): ApiResponse<JsonElement?> = ApiResponse(true, data = null)
        override suspend fun removeFavorite(pointId: String): ApiResponse<JsonElement?> = ApiResponse(true, data = null)
        override suspend fun deleteSavedRoute(routeId: String): ApiResponse<JsonElement?> = ApiResponse(true, data = null)
        override suspend fun uploadPhoto(pointId: String, description: String, image: PickedImage, isPublic: Boolean): ApiResponse<PhotoUploadResponse> = error("unused")
        override suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>> = error("unused")
        override suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?> = error("unused")
        override suspend fun getStats(): ApiResponse<StatsDto> = error("unused")
        override suspend fun getAchievements(): ApiResponse<List<AchievementDto>> = error("unused")
        override suspend fun getLeaderboard(limit: Int): ApiResponse<LeaderboardResponse> = error("unused")
    }
}
