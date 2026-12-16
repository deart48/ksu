package routes

import config.*
import dto.ApiResponse
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.jvm.javaio.*
import repository.PhotoRepository
import java.io.File
import java.io.FileOutputStream

fun Route.publicPhotoRoutes() {
    route("/photos") {
        authenticate(Security.JWT_AUTH_NAME, optional = true) {
            get("/public") {
                val viewerUserId = call.authenticatedUserId()
                val pointId = call.request.queryParameters["pointId"]?.takeIf { it.isNotBlank() }
                val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 30
                val offset = call.request.queryParameters["offset"]?.toIntOrNull() ?: 0
                val feed = PhotoRepository.getPublicPhotos(
                    viewerUserId = viewerUserId,
                    pointId = pointId,
                    limit = limit,
                    offset = offset
                )
                call.respond(ApiResponse(success = true, data = feed))
            }
        }
    }
}

fun Route.photoRoutes() {
    route("/photos") {
        post {
            val userId = call.requireUserId()
            val multipart = call.receiveMultipart()

            var pointId: String? = null
            var description: String? = null
            var isPublic = false
            var fileName: String? = null
            var fileContentType: ContentType? = null
            var stagedTempFile: File? = null

            try {
                multipart.forEachPart { part ->
                    try {
                        when (part) {
                            is PartData.FormItem -> {
                                when (part.name) {
                                    "point_id" -> pointId = part.value.trim()
                                    "description" -> description = part.value
                                    "is_public" -> isPublic = part.value.equals("true", ignoreCase = true) || part.value == "1"
                                }
                            }
                            is PartData.FileItem -> {
                                if (part.name == "photo" && stagedTempFile == null) {
                                    fileName = part.originalFileName ?: "photo.jpg"
                                    fileContentType = part.contentType
                                    Validation.validateImageExtension(fileName)
                                    Validation.validateImageContentType(fileContentType)

                                    val tmp = File.createTempFile("photo-stage-", ".tmp")
                                    stagedTempFile = tmp
                                    streamToStagingFile(
                                        inputStream = part.provider().toInputStream(),
                                        targetFile = tmp,
                                        maxBytes = AppConfig.maxPhotoSizeBytes
                                    )
                                }
                            }
                            else -> {}
                        }
                    } finally {
                        part.dispose()
                    }
                }

                val validPointId = Validation.requirePointId(pointId, "point_id")
                val staged = stagedTempFile
                    ?: throw ValidationException("point_id and photo are required")

                val result = staged.inputStream().use { stream ->
                    PhotoRepository.uploadPhoto(
                        userId = userId,
                        pointId = validPointId,
                        description = description,
                        fileName = fileName ?: "photo.jpg",
                        contentType = fileContentType,
                        inputStream = stream,
                        isPublic = isPublic
                    )
                }

                call.respond(
                    HttpStatusCode.Created,
                    ApiResponse(
                        success = true,
                        data = result,
                        message = "Фото загружено"
                    )
                )
            } finally {
                stagedTempFile?.delete()
            }
        }

        get("/point/{pointId}") {
            val userId = call.requireUserId()
            val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
            val photos = PhotoRepository.getPointPhotos(userId, pointId)
            call.respond(ApiResponse(success = true, data = photos))
        }

        get("/my") {
            val userId = call.requireUserId()
            val result = PhotoRepository.getMyPhotos(userId)
            call.respond(ApiResponse(success = true, data = result))
        }

        post("/{photoId}/like") {
            val userId = call.requireUserId()
            val photoId = Validation.requireUuid(call.parameters["photoId"], "photoId")
            val likeResult = PhotoRepository.togglePhotoLike(userId, photoId)
            call.respond(ApiResponse(success = true, data = likeResult))
        }

        delete("/{photoId}") {
            val userId = call.requireUserId()
            val photoId = Validation.requireUuid(call.parameters["photoId"], "photoId")
            val deleted = PhotoRepository.deletePhoto(userId, photoId)
            if (!deleted) {
                throw ResourceNotFoundException("Фото не найдено")
            }
            call.respond(ApiResponse<Unit>(success = true, message = "Фото удалено"))
        }
    }
}

private fun streamToStagingFile(
    inputStream: java.io.InputStream,
    targetFile: File,
    maxBytes: Long
) {
    var total = 0L
    inputStream.use { input ->
        FileOutputStream(targetFile).use { output ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw PayloadTooLargeException("File exceeds maximum allowed size of $maxBytes bytes")
                }
                output.write(buffer, 0, read)
            }
        }
    }
    if (total == 0L) {
        throw ValidationException("Uploaded file is empty")
    }
}
