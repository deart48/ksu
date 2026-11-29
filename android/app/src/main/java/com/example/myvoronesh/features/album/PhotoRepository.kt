package com.example.myvoronesh.features.album

import android.content.Context
import android.net.Uri
import com.example.myvoronesh.R
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.LocationPhotosDto
import com.example.myvoronesh.data.remote.PhotoDto
import com.example.myvoronesh.data.remote.PhotoUploadResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream

class PhotoRepository(
    context: Context,
    private val apiService: ApiService,
    private val stringProvider: StringProvider
) {

    private val appContext = context.applicationContext

    suspend fun uploadPhoto(
        imageUri: Uri,
        pointId: String,
        description: String = ""
    ): Result<PhotoUploadResponse> {
        var tempFile: File? = null
        return try {
            tempFile = createTempFileFromUri(imageUri)
                ?: return Result.failure(Exception(stringProvider.getString(R.string.profile_error_read_file)))

            val requestFile = tempFile.asRequestBody("image/*".toMediaTypeOrNull())
            val photoPart = MultipartBody.Part.createFormData("photo", tempFile.name, requestFile)

            val response = apiService.uploadPhoto(
                pointId = pointId.toRequestBody("text/plain".toMediaTypeOrNull()),
                description = description.toRequestBody("text/plain".toMediaTypeOrNull()),
                photo = photoPart
            )

            if (response.success && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(R.string.album_error_upload))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile?.delete()
        }
    }

    suspend fun getMyPhotos(): Result<List<LocationPhotosDto>> {
        return try {
            val response = apiService.getMyPhotos()
            if (response.success && response.data != null) {
                Result.success(response.data.data)
            } else {
                Result.failure(
                    Exception(response.message ?: stringProvider.getString(R.string.album_error_load))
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
                    Exception(response.message ?: stringProvider.getString(R.string.album_error_delete))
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
                    Exception(response.message ?: stringProvider.getString(R.string.album_error_load))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun createTempFileFromUri(uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val mimeType = appContext.contentResolver.getType(uri)
            val extension = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                else -> "jpg"
            }

            val tempFile = File.createTempFile("upload_", ".$extension", appContext.cacheDir)
            val copied = appContext.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(tempFile).use { output ->
                    inputStream.copyTo(output)
                }
                true
            } ?: false

            if (copied) {
                tempFile
            } else {
                tempFile.delete()
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
