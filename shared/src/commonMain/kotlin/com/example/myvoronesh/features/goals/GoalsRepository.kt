package com.example.myvoronesh.features.goals.data

import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.remote.AchievementDto
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LeaderboardResponse
import com.example.myvoronesh.data.remote.StatsDto
import kotlinx.coroutines.CancellationException
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.goals_error_load

class GoalsRepository(
    private val apiService: ApiService,
    private val stringProvider: StringProvider,
    private val cacheStore: OfflineCacheStore? = null
) {

    suspend fun getStats(): Result<StatsDto> {
        return try {
            val response = apiService.getStats()
            if (response.success && response.data != null) {
                cacheStore?.upsertStats(response.data)
                Result.success(response.data)
            } else {
                val cached = cacheStore?.getCachedStats()
                if (cached != null) Result.success(cached)
                else Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.goals_error_load))
                )
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val cached = cacheStore?.getCachedStats()
            if (cached != null) Result.success(cached) else Result.failure(e)
        }
    }

    suspend fun getAchievements(): Result<List<AchievementDto>> {
        return try {
            val response = apiService.getAchievements()
            if (response.success && response.data != null) {
                cacheStore?.upsertAchievements(response.data)
                Result.success(response.data)
            } else {
                val cached = cacheStore?.getCachedAchievements().orEmpty()
                if (cached.isNotEmpty()) Result.success(cached)
                else Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.goals_error_load))
                )
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val cached = cacheStore?.getCachedAchievements().orEmpty()
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }

    suspend fun getLeaderboard(limit: Int = 20): Result<LeaderboardResponse> {
        return try {
            val response = apiService.getLeaderboard(limit)
            if (response.success && response.data != null) {
                cacheStore?.upsertLeaderboard(response.data)
                Result.success(response.data)
            } else {
                val cached = cacheStore?.getCachedLeaderboard()
                if (cached != null) Result.success(cached)
                else Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.goals_error_load))
                )
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val cached = cacheStore?.getCachedLeaderboard()
            if (cached != null) Result.success(cached) else Result.failure(e)
        }
    }
}
