package com.example.myvoronesh.features.goals.data

import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.AchievementDto
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LeaderboardResponse
import com.example.myvoronesh.data.remote.StatsDto
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.goals_error_load

class GoalsRepository(
    private val apiService: ApiService,
    private val stringProvider: StringProvider
) {

    suspend fun getStats(): Result<StatsDto> {
        return try {
            val response = apiService.getStats()
            if (response.success && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.goals_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAchievements(): Result<List<AchievementDto>> {
        return try {
            val response = apiService.getAchievements()
            if (response.success && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.goals_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLeaderboard(limit: Int = 20): Result<LeaderboardResponse> {
        return try {
            val response = apiService.getLeaderboard(limit)
            if (response.success && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.goals_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
