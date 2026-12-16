package com.example.myvoronesh

import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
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
import com.example.myvoronesh.data.remote.LeaderboardEntryDto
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
import com.example.myvoronesh.data.remote.PointReviewsResponse
import com.example.myvoronesh.data.remote.PublicPhotoFeedResponse
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.QuestProgressDto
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
import com.example.myvoronesh.features.goals.GoalsViewModel
import com.example.myvoronesh.features.goals.data.GoalsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonElement
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.goals_error_load
import myvoronesh.shared.generated.resources.goals_error_with_reason
import myvoronesh.shared.generated.resources.goals_stat_photos
import myvoronesh.shared.generated.resources.goals_stat_points
import myvoronesh.shared.generated.resources.goals_stat_quests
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
class GoalsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val fakeStrings = object : StringProvider {
        override suspend fun getString(res: StringResource, vararg args: Any): String {
            return when (res) {
                Res.string.goals_stat_quests -> "Quests"
                Res.string.goals_stat_points -> "Points"
                Res.string.goals_stat_photos -> "Photos"
                Res.string.goals_error_load -> "Failed to load statistics"
                Res.string.goals_error_with_reason -> "Failed: ${args.firstOrNull()}"
                else -> "str_${res.key}"
            }
        }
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
    fun loadGoals_onFailure_setsExplicitErrorAndZeroDefaults() = runTest {
        val repo = GoalsRepository(FakeApiService(shouldFail = true), fakeStrings)
        val viewModel = GoalsViewModel(repo, fakeStrings)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.error)
        assertEquals(0, state.completedQuests)
        assertEquals(0, state.totalQuests)
        assertEquals(0, state.completedPoints)
        assertEquals(0, state.totalPoints)
        assertEquals(0, state.photosTaken)
    }

    @Test
    fun loadGoals_onSuccess_populatesStatsAchievementsAndLeaderboard() = runTest {
        val stats = StatsDto(
            completedQuests = 1,
            totalQuests = 2,
            visitedPoints = 3,
            totalPoints = 6,
            photosCount = 4,
            streakDays = 5,
            longestStreakDays = 7,
            questsProgress = listOf(
                QuestProgressDto("architecture", "Architecture", "#FF9898", total = 3, completed = 3),
                QuestProgressDto("parks", "Parks", null, total = 0, completed = 0)
            )
        )
        val achievements = listOf(
            AchievementDto(
                id = "first_step",
                title = "First Step",
                description = "Visit 1 POI",
                pointsReward = 25,
                unlocked = true,
                earnedAt = "2026-12-16T10:00:00Z",
                current = 1,
                target = 1
            )
        )
        val leaderboard = LeaderboardResponse(
            entries = listOf(
                LeaderboardEntryDto(
                    rank = 1,
                    userId = "u1",
                    name = "Ksenia",
                    totalScore = 150,
                    visitedPoints = 6,
                    achievementsCount = 3,
                    streakDays = 5
                )
            ),
            currentUserEntry = LeaderboardEntryDto(
                rank = 1,
                userId = "u1",
                name = "Ksenia",
                totalScore = 150,
                visitedPoints = 6,
                achievementsCount = 3,
                streakDays = 5
            )
        )
        val repo = GoalsRepository(
            FakeApiService(
                statsResponse = stats,
                achievementsResponse = achievements,
                leaderboardResponse = leaderboard
            ),
            fakeStrings
        )
        val viewModel = GoalsViewModel(repo, fakeStrings)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(1, state.completedQuests)
        assertEquals(2, state.totalQuests)
        assertEquals(3, state.completedPoints)
        assertEquals(6, state.totalPoints)
        assertEquals(4, state.photosTaken)
        assertEquals(5, state.streakDays)
        assertEquals(7, state.longestStreakDays)
        assertEquals(50, state.overallProgress)
        assertEquals(2, state.questsProgress.size)
        assertEquals(3, state.statistics.size)
        assertEquals(1, state.achievements.size)
        assertTrue(state.achievements.first().unlocked)
        assertEquals(25, state.achievements.first().pointsReward)
        assertEquals(1, state.leaderboard.size)
        assertEquals("Ksenia", state.currentUserRank?.name)
    }

    private class FakeApiService(
        private val shouldFail: Boolean = false,
        private val statsResponse: StatsDto? = null,
        private val achievementsResponse: List<AchievementDto>? = null,
        private val leaderboardResponse: LeaderboardResponse? = null
    ) : ApiService {
        override suspend fun getStats(): ApiResponse<StatsDto> {
            if (shouldFail) throw RuntimeException("Network down")
            return ApiResponse(success = true, data = statsResponse)
        }

        override suspend fun getAchievements(): ApiResponse<List<AchievementDto>> {
            if (shouldFail) throw RuntimeException("Network down")
            return ApiResponse(success = achievementsResponse != null, data = achievementsResponse)
        }

        override suspend fun getLeaderboard(limit: Int): ApiResponse<LeaderboardResponse> {
            if (shouldFail) throw RuntimeException("Network down")
            return ApiResponse(success = leaderboardResponse != null, data = leaderboardResponse)
        }

        override suspend fun login(request: LoginRequest): AuthResponse = error("unused")
        override suspend fun register(request: RegisterRequest): AuthResponse = error("unused")
        override suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse = error("unused")
        override suspend fun logout(request: LogoutRequest): ApiResponse<JsonElement?> = error("unused")
        override suspend fun forgotPassword(request: ForgotPasswordRequest): ApiResponse<ForgotPasswordResponse> = error("unused")
        override suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<JsonElement?> = error("unused")
        override suspend fun getProfile(): UserDto = error("unused")
        override suspend fun updateProfile(request: UpdateProfileRequest): UserDto = error("unused")
        override suspend fun uploadAvatar(image: PickedImage): ApiResponse<AvatarUploadResponse> = error("unused")
        override suspend fun deleteAvatar(): ApiResponse<JsonElement?> = error("unused")
        override suspend fun getQuests(): List<QuestDto> = error("unused")
        override suspend fun getSelectedQuests(): List<QuestDto> = error("unused")
        override suspend fun toggleQuest(questId: String): ApiResponse<JsonElement?> = error("unused")
        override suspend fun setQuestEnabled(questId: String, request: SetQuestEnabledRequest): ApiResponse<JsonElement?> = error("unused")
        override suspend fun getPoints(questId: String?): List<PointDto> = error("unused")
        override suspend fun getVisiblePoints(): List<PointDto> = error("unused")
        override suspend fun togglePointVisited(pointId: String): ApiResponse<ToggleVisitedResponse> = error("unused")
        override suspend fun togglePointVisitedWithGeo(pointId: String, request: VisitToggleRequest?): ApiResponse<VisitToggleResponse> = error("unused")
        override suspend fun checkInPoint(pointId: String, request: VisitToggleRequest): ApiResponse<VisitToggleResponse> = error("unused")
        override suspend fun getGeoAnomalies(limit: Int): ApiResponse<List<GeoAnomalyDto>> = error("unused")
        override suspend fun getPointReviews(pointId: String): ApiResponse<PointReviewsResponse> = error("unused")
        override suspend fun ratePoint(pointId: String, request: PointRatingRequest): ApiResponse<PointReviewsResponse> = error("unused")
        override suspend fun recordPoiView(pointId: String): ApiResponse<PoiViewResponse> = error("unused")
        override suspend fun getTags(): ApiResponse<List<TagDto>> = error("unused")
        override suspend fun getUserInterests(): ApiResponse<UserInterestsDto> = error("unused")
        override suspend fun updateUserInterests(request: UpdateInterestsRequest): ApiResponse<UserInterestsDto> = error("unused")
        override suspend fun getFeed(latitude: Double?, longitude: Double?, radiusMeters: Double?, tag: String?, excludeVisited: Boolean, limit: Int): ApiResponse<FeedResponse> = error("unused")
        override suspend fun getFavorites(): ApiResponse<FavoritesResponse> = error("unused")
        override suspend fun addFavorite(pointId: String): ApiResponse<JsonElement?> = error("unused")
        override suspend fun removeFavorite(pointId: String): ApiResponse<JsonElement?> = error("unused")
        override suspend fun optimizeRoute(request: OptimizeRouteRequest): ApiResponse<OptimizeRouteResponse> = error("unused")
        override suspend fun getSavedRoutes(): ApiResponse<List<SavedRouteDto>> = error("unused")
        override suspend fun createSavedRoute(request: CreateSavedRouteRequest): ApiResponse<SavedRouteDto> = error("unused")
        override suspend fun deleteSavedRoute(routeId: String): ApiResponse<JsonElement?> = error("unused")
        override suspend fun uploadPhoto(pointId: String, description: String, image: PickedImage, isPublic: Boolean): ApiResponse<PhotoUploadResponse> = error("unused")
        override suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>> = error("unused")
        override suspend fun getMyPhotos(): ApiResponse<MyPhotosData> = error("unused")
        override suspend fun getPublicPhotos(pointId: String?, limit: Int, offset: Int): ApiResponse<PublicPhotoFeedResponse> = error("unused")
        override suspend fun togglePhotoLike(photoId: String): ApiResponse<PhotoLikeResponse> = error("unused")
        override suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?> = error("unused")
    }
}
