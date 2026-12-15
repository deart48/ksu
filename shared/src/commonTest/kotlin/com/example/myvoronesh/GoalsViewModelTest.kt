package com.example.myvoronesh

import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.ApiResponse
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.AuthResponse
import com.example.myvoronesh.data.remote.AvatarUploadResponse
import com.example.myvoronesh.data.remote.LocationPhotosDto
import com.example.myvoronesh.data.remote.LoginRequest
import com.example.myvoronesh.data.remote.LogoutRequest
import com.example.myvoronesh.data.remote.MyPhotosData
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.data.remote.PhotoUploadResponse
import com.example.myvoronesh.data.remote.PointDto
import com.example.myvoronesh.data.remote.QuestDto
import com.example.myvoronesh.data.remote.QuestProgressDto
import com.example.myvoronesh.data.remote.RefreshTokenRequest
import com.example.myvoronesh.data.remote.RegisterRequest
import com.example.myvoronesh.data.remote.SetQuestEnabledRequest
import com.example.myvoronesh.data.remote.StatsDto
import com.example.myvoronesh.data.remote.ToggleVisitedResponse
import com.example.myvoronesh.data.remote.UpdateProfileRequest
import com.example.myvoronesh.data.remote.UserDto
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
    fun loadGoals_onSuccess_populatesStatsAndHandlesZeroTotals() = runTest {
        val stats = StatsDto(
            completedQuests = 1,
            totalQuests = 2,
            visitedPoints = 3,
            totalPoints = 6,
            photosCount = 4,
            questsProgress = listOf(
                QuestProgressDto("architecture", "Architecture", "#FF9898", total = 3, completed = 3),
                QuestProgressDto("parks", "Parks", null, total = 0, completed = 0)
            )
        )
        val repo = GoalsRepository(FakeApiService(statsResponse = stats), fakeStrings)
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
        assertEquals(50, state.overallProgress)
        assertEquals(2, state.questsProgress.size)
        assertEquals(3, state.statistics.size)
    }

    private class FakeApiService(
        private val shouldFail: Boolean = false,
        private val statsResponse: StatsDto? = null
    ) : ApiService {
        override suspend fun getStats(): ApiResponse<StatsDto> {
            if (shouldFail) throw RuntimeException("Network down")
            return ApiResponse(success = true, data = statsResponse)
        }

        override suspend fun login(request: LoginRequest): AuthResponse = error("unused")
        override suspend fun register(request: RegisterRequest): AuthResponse = error("unused")
        override suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse = error("unused")
        override suspend fun logout(request: LogoutRequest): ApiResponse<JsonElement?> = error("unused")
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
        override suspend fun uploadPhoto(pointId: String, description: String, image: PickedImage): ApiResponse<PhotoUploadResponse> = error("unused")
        override suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>> = error("unused")
        override suspend fun getMyPhotos(): ApiResponse<MyPhotosData> = error("unused")
        override suspend fun deletePhoto(photoId: String): ApiResponse<JsonElement?> = error("unused")
    }
}
