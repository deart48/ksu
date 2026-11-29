package com.example.myvoronesh.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.*

interface ApiService {

    // ===== Авторизация =====

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("api/v1/auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): AuthResponse

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body request: LogoutRequest = LogoutRequest()): ApiResponse<Any?>

    // ===== Профиль =====

    @GET("api/v1/profile")
    suspend fun getProfile(): UserDto

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): UserDto

    // ===== Аватарка =====

    @Multipart
    @POST("api/v1/profile/avatar")
    suspend fun uploadAvatar(
        @Part avatar: MultipartBody.Part
    ): ApiResponse<AvatarUploadResponse>

    @DELETE("api/v1/profile/avatar")
    suspend fun deleteAvatar(): ApiResponse<Any?>

    // ===== Квесты =====

    @GET("api/v1/quests")
    suspend fun getQuests(): List<QuestDto>

    @GET("api/v1/quests/selected")
    suspend fun getSelectedQuests(): List<QuestDto>

    @POST("api/v1/quests/{questId}/toggle")
    suspend fun toggleQuest(@Path("questId") questId: String): ApiResponse<Any?>

    @PATCH("api/v1/quests/{questId}/enabled")
    suspend fun setQuestEnabled(
        @Path("questId") questId: String,
        @Body request: SetQuestEnabledRequest
    ): ApiResponse<Any?>

    // ===== Точки =====

    @GET("api/v1/points")
    suspend fun getPoints(@Query("questId") questId: String? = null): List<PointDto>

    @GET("api/v1/points/visible")
    suspend fun getVisiblePoints(): List<PointDto>

    @POST("api/v1/points/{pointId}/visited/toggle")
    suspend fun togglePointVisited(
        @Path("pointId") pointId: String
    ): ApiResponse<ToggleVisitedResponse>

    // ===== Фотографии =====

    @Multipart
    @POST("api/v1/photos")
    suspend fun uploadPhoto(
        @Part("point_id") pointId: RequestBody,
        @Part("description") description: RequestBody,
        @Part photo: MultipartBody.Part
    ): ApiResponse<PhotoUploadResponse>

    @GET("api/v1/photos/point/{pointId}")
    suspend fun getPointPhotos(@Path("pointId") pointId: String): ApiResponse<List<PhotoDto>>

    @GET("api/v1/photos/my")
    suspend fun getMyPhotos(): ApiResponse<MyPhotosData>

    @DELETE("api/v1/photos/{photoId}")
    suspend fun deletePhoto(@Path("photoId") photoId: String): ApiResponse<Any?>

    // ===== Статистика =====

    @GET("api/v1/stats")
    suspend fun getStats(): ApiResponse<StatsDto>
}
