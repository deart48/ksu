package routes

import config.ResourceNotFoundException
import config.ValidationException
import config.requireUserId
import dto.ApiResponse
import dto.UpdateInterestsRequest
import dto.UpdateProfileRequest
import io.ktor.http.content.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.jvm.javaio.*
import repository.AvatarRepository
import repository.RecommenderRepository
import repository.UserRepository

fun Route.profileRoutes() {
    route("/profile") {
        get {
            val userId = call.requireUserId()
            val user = UserRepository.findById(userId)
                ?: throw ResourceNotFoundException("User not found")
            call.respond(user)
        }

        put {
            val userId = call.requireUserId()
            val body = call.receive<UpdateProfileRequest>()
            if (body.name.isBlank()) {
                throw ValidationException("Name must not be blank")
            }

            val updated = UserRepository.updateProfile(
                userId = userId,
                name = body.name,
                email = body.email,
                birthDate = body.birthDate
            ) ?: throw ResourceNotFoundException("User not found")

            call.respond(updated)
        }

        get("/interests") {
            val userId = call.requireUserId()
            val interests = RecommenderRepository.getUserInterests(userId)
            call.respond(ApiResponse(success = true, data = interests))
        }

        put("/interests") {
            val userId = call.requireUserId()
            val body = call.receive<UpdateInterestsRequest>()
            val updated = RecommenderRepository.updateUserInterests(userId, body.tagIds)
            call.respond(ApiResponse(success = true, data = updated))
        }

        post("/avatar") {
            val userId = call.requireUserId()
            val multipart = call.receiveMultipart()
            var result: dto.AvatarUploadResponse? = null

            multipart.forEachPart { part ->
                try {
                    if (part is PartData.FileItem && part.name == "avatar" && result == null) {
                        val fileName = part.originalFileName ?: "avatar.jpg"
                        part.provider().toInputStream().use { stream ->
                            result = AvatarRepository.uploadAvatar(
                                userId = userId,
                                fileName = fileName,
                                contentType = part.contentType,
                                inputStream = stream
                            )
                        }
                    }
                } finally {
                    part.dispose()
                }
            }

            val uploaded = result
                ?: throw ValidationException("Avatar file is required")

            call.respond(
                ApiResponse(
                    success = true,
                    data = uploaded,
                    message = "Аватарка обновлена"
                )
            )
        }

        delete("/avatar") {
            val userId = call.requireUserId()
            AvatarRepository.deleteAvatar(userId)
            call.respond(ApiResponse<Unit>(success = true, message = "Аватарка удалена"))
        }
    }
}
