package com.example.myvoronesh

import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.*
import com.example.myvoronesh.features.goals.GoalsViewModel
import com.example.myvoronesh.features.goals.data.GoalsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MultipartBody
import okhttp3.RequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class GoalsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val fakeStrings = object : StringProvider {
        override fun getString(resId: Int, vararg args: Any): String {
            return when (resId) {
                R.string.goals_stat_quests -> "Quests"
                R.string.goals_stat_points -> "Points"
                R.string.goals_stat_photos -> "Photos"
                R.string.goals_error_load -> "Failed to load statistics"
                R.string.goals_error_with_reason -> "Failed: ${args.firstOrNull()}"
                else -> "str_$resId"
            }
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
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
                QuestProgressDto("q1", "Lit", "#FFD54F", total = 3, completed = 3),
                QuestProgressDto("q2", "Empty", null, total = 0, completed = 0)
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
            if (shouldFail) throw IOException("Network down")
            return ApiResponse(success = true, data = statsResponse)
        }

        override suspend fun login(request: LoginRequest): AuthResponse = error("unused")
        override suspend fun register(request: RegisterRequest): AuthResponse = error("unused")
        override suspend fun refreshToken(request: RefreshTokenRequest): AuthResponse = error("unused")
        override suspend fun logout(request: LogoutRequest): ApiResponse<Any?> = error("unused")
        override suspend fun getProfile(): UserDto = error("unused")
        override suspend fun updateProfile(request: UpdateProfileRequest): UserDto = error("unused")
        override suspend fun uploadAvatar(avatar: MultipartBody.Part): ApiResponse<AvatarUploadResponse> = error("unused")
        override suspend fun deleteAvatar(): ApiResponse<Any?> = error("unused")
        override suspend fun getQuests(): List<QuestDto> = error("unused")
        override suspend fun getSelectedQuests(): List<QuestDto> = error("unused")
        override suspend fun toggleQuest(questId: String): ApiResponse<Any?> = error("unused")
        override suspend fun setQuestEnabled(questId: String, request: SetQuestEnabledRequest): ApiResponse<Any?> = error("unused")
        override suspend fun getPoints(questId: String?): List<PointDto> = error("unused")
        override suspend fun getVisiblePoints(): List<PointDto> = error("unused")
        override suspend fun togglePointVisited(pointId: String): ApiResponse<ToggleVisitedResponse> = error("unused")
        override suspend fun uploadPhoto(pointId: RequestBody, description: RequestBody, photo: MultipartBody.Part): ApiResponse<PhotoUploadResponse> = error("unused")
        override suspend fun getPointPhotos(pointId: String): ApiResponse<List<PhotoDto>> = error("unused")
        override suspend fun getMyPhotos(): ApiResponse<MyPhotosData> = error("unused")
        override suspend fun deletePhoto(photoId: String): ApiResponse<Any?> = error("unused")
    }
}
