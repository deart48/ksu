package com.example.myvoronesh.features.goals.data

import com.example.myvoronesh.R
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.StatsDto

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
                    Exception(response.message ?: stringProvider.getString(R.string.goals_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
