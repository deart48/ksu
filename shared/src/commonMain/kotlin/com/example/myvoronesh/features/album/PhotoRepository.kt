package com.example.myvoronesh.features.album

import com.example.myvoronesh.core.platform.PickedImage
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LocationPhotosDto
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.data.remote.PhotoUploadResponse
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.album_error_delete
import myvoronesh.shared.generated.resources.album_error_load
import myvoronesh.shared.generated.resources.album_error_upload

class PhotoRepository(
    private val apiService: ApiService,
    private val stringProvider: StringProvider
) {

    suspend fun uploadPhoto(
        image: PickedImage,
        pointId: String,
        description: String = ""
    ): Result<PhotoUploadResponse> {
        return try {
            val response = apiService.uploadPhoto(
                pointId = pointId,
                description = description,
                image = image
            )
            if (response.success && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.album_error_upload))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMyPhotos(): Result<List<LocationPhotosDto>> {
        return try {
            val response = apiService.getMyPhotos()
            if (response.success && response.data != null) {
                Result.success(response.data.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.album_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePhoto(photoId: String): Result<Boolean> {
        return try {
            val response = apiService.deletePhoto(photoId)
            if (response.success) {
                Result.success(true)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.album_error_delete))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPhotosForPoint(pointId: String): Result<List<PhotoDto>> {
        return try {
            val response = apiService.getPointPhotos(pointId)
            if (response.success && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(Res.string.album_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
