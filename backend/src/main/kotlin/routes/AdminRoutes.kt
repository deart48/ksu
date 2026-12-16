package routes

import config.AppConfig
import config.UserRoles
import config.Validation
import config.ValidationException
import config.requireRole
import dto.*
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.jvm.javaio.*
import repository.AdminRepository
import java.io.File
import java.io.FileOutputStream

fun Route.adminRoutes() {
    requireRole(UserRoles.ADMIN) {
        route("/admin") {
            get("/health") {
                call.respond(
                    ApiResponse(
                        success = true,
                        data = mapOf("status" to "ok", "scope" to "admin")
                    )
                )
            }

            // ---- POI CRUD & Image Upload ----
            route("/poi") {
                get {
                    val search = call.request.queryParameters["search"]
                    val collectionId = call.request.queryParameters["collectionId"]?.takeIf { it.isNotBlank() }
                    val tagId = call.request.queryParameters["tagId"]?.takeIf { it.isNotBlank() }
                    val includeInactive = call.request.queryParameters["includeInactive"]?.toBooleanStrictOrNull() ?: true
                    val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 100
                    val offset = call.request.queryParameters["offset"]?.toIntOrNull() ?: 0

                    val result = AdminRepository.listPois(
                        search = search,
                        collectionId = collectionId,
                        tagId = tagId,
                        includeInactive = includeInactive,
                        limit = limit,
                        offset = offset
                    )
                    call.respond(ApiResponse(success = true, data = result))
                }

                get("/{id}") {
                    val poiId = Validation.requirePointId(call.parameters["id"], "id")
                    val poi = AdminRepository.getPoi(poiId)
                    call.respond(ApiResponse(success = true, data = poi))
                }

                post {
                    val body = call.receive<AdminUpsertPoiRequest>()
                    val created = AdminRepository.createPoi(body)
                    call.respond(HttpStatusCode.Created, ApiResponse(success = true, data = created))
                }

                put("/{id}") {
                    val poiId = Validation.requirePointId(call.parameters["id"], "id")
                    val body = call.receive<AdminUpsertPoiRequest>()
                    val updated = AdminRepository.updatePoi(poiId, body)
                    call.respond(ApiResponse(success = true, data = updated))
                }

                delete("/{id}") {
                    val poiId = Validation.requirePointId(call.parameters["id"], "id")
                    val soft = call.request.queryParameters["soft"]?.toBooleanStrictOrNull() ?: false
                    AdminRepository.deletePoi(poiId, soft = soft)
                    call.respond(
                        ApiResponse(
                            success = true,
                            data = mapOf("id" to poiId, "deleted" to true, "soft" to soft)
                        )
                    )
                }

                post("/{id}/image") {
                    val poiId = Validation.requirePointId(call.parameters["id"], "id")
                    val staged = receiveSingleImagePart(call)
                    try {
                        val uploaded = staged.tempFile.inputStream().use { stream ->
                            AdminRepository.uploadPoiImage(
                                poiId = poiId,
                                fileName = staged.fileName,
                                contentType = staged.contentType,
                                inputStream = stream
                            )
                        }
                        call.respond(ApiResponse(success = true, data = uploaded))
                    } finally {
                        staged.tempFile.delete()
                    }
                }
            }

            // ---- Collections CRUD, collection_poi ordering & Image Upload ----
            route("/collections") {
                get {
                    val includeInactive = call.request.queryParameters["includeInactive"]?.toBooleanStrictOrNull() ?: true
                    val collections = AdminRepository.listCollections(includeInactive = includeInactive)
                    call.respond(ApiResponse(success = true, data = collections))
                }

                get("/{id}") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val detail = AdminRepository.getCollectionDetail(colId)
                    call.respond(ApiResponse(success = true, data = detail))
                }

                post {
                    val body = call.receive<AdminCreateCollectionRequest>()
                    val created = AdminRepository.createCollection(body)
                    call.respond(HttpStatusCode.Created, ApiResponse(success = true, data = created))
                }

                put("/{id}") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val body = call.receive<AdminUpdateCollectionRequest>()
                    val updated = AdminRepository.updateCollection(colId, body)
                    call.respond(ApiResponse(success = true, data = updated))
                }

                delete("/{id}") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val soft = call.request.queryParameters["soft"]?.toBooleanStrictOrNull() ?: false
                    AdminRepository.deleteCollection(colId, soft = soft)
                    call.respond(
                        ApiResponse(
                            success = true,
                            data = mapOf("id" to colId, "deleted" to true, "soft" to soft)
                        )
                    )
                }

                put("/{id}/pois") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val body = call.receive<UpdateCollectionPoisRequest>()
                    val updated = AdminRepository.replaceCollectionPois(colId, body)
                    call.respond(ApiResponse(success = true, data = updated))
                }

                post("/{id}/pois") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val body = call.receive<AddCollectionPoiRequest>()
                    val updated = AdminRepository.upsertCollectionPoi(colId, body)
                    call.respond(ApiResponse(success = true, data = updated))
                }

                delete("/{id}/pois/{poiId}") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val poiId = Validation.requirePointId(call.parameters["poiId"], "poiId")
                    val updated = AdminRepository.removeCollectionPoi(colId, poiId)
                    call.respond(ApiResponse(success = true, data = updated))
                }

                post("/{id}/image") {
                    val colId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val queryKind = call.request.queryParameters["kind"]?.takeIf { it.isNotBlank() }
                    val staged = receiveSingleImagePart(call)
                    try {
                        val effectiveKind = queryKind ?: staged.formFields["kind"] ?: "image"
                        val uploaded = staged.tempFile.inputStream().use { stream ->
                            AdminRepository.uploadCollectionImage(
                                collectionId = colId,
                                kind = effectiveKind,
                                fileName = staged.fileName,
                                contentType = staged.contentType,
                                inputStream = stream
                            )
                        }
                        call.respond(ApiResponse(success = true, data = uploaded))
                    } finally {
                        staged.tempFile.delete()
                    }
                }
            }

            // ---- Tags CRUD ----
            route("/tags") {
                get {
                    val tags = AdminRepository.listTags()
                    call.respond(ApiResponse(success = true, data = tags))
                }

                post {
                    val body = call.receive<AdminTagUpsertRequest>()
                    val created = AdminRepository.createTag(body)
                    call.respond(HttpStatusCode.Created, ApiResponse(success = true, data = created))
                }

                put("/{id}") {
                    val tagId = Validation.requireTagId(call.parameters["id"], "id")
                    val body = call.receive<AdminTagUpsertRequest>()
                    val updated = AdminRepository.updateTag(tagId, body)
                    call.respond(ApiResponse(success = true, data = updated))
                }

                delete("/{id}") {
                    val tagId = Validation.requireTagId(call.parameters["id"], "id")
                    AdminRepository.deleteTag(tagId)
                    call.respond(ApiResponse(success = true, data = mapOf("id" to tagId, "deleted" to true)))
                }
            }

            // ---- Achievements & Generic Media Upload ----
            route("/achievements") {
                get {
                    val items = AdminRepository.listAchievements()
                    call.respond(ApiResponse(success = true, data = items))
                }

                post("/{id}/image") {
                    val achievementId = Validation.requireCollectionId(call.parameters["id"], "id")
                    val staged = receiveSingleImagePart(call)
                    try {
                        val uploaded = staged.tempFile.inputStream().use { stream ->
                            AdminRepository.uploadAchievementImage(
                                achievementId = achievementId,
                                fileName = staged.fileName,
                                contentType = staged.contentType,
                                inputStream = stream
                            )
                        }
                        call.respond(ApiResponse(success = true, data = uploaded))
                    } finally {
                        staged.tempFile.delete()
                    }
                }
            }

            post("/media/upload") {
                val queryCategory = call.request.queryParameters["category"]?.takeIf { it.isNotBlank() }
                val staged = receiveSingleImagePart(call)
                try {
                    val category = queryCategory ?: staged.formFields["category"] ?: "points"
                    val uploaded = staged.tempFile.inputStream().use { stream ->
                        AdminRepository.uploadGenericMedia(
                            category = category,
                            fileName = staged.fileName,
                            contentType = staged.contentType,
                            inputStream = stream
                        )
                    }
                    call.respond(HttpStatusCode.Created, ApiResponse(success = true, data = uploaded))
                } finally {
                    staged.tempFile.delete()
                }
            }

            // ---- Analytics (poi_views & geo_anomalies) ----
            route("/analytics") {
                get("/overview") {
                    val days = call.request.queryParameters["days"]?.toIntOrNull() ?: 30
                    val topLimit = call.request.queryParameters["topLimit"]?.toIntOrNull() ?: 10
                    val overview = AdminRepository.getAnalyticsOverview(days = days, topLimit = topLimit)
                    call.respond(ApiResponse(success = true, data = overview))
                }

                get("/poi-views") {
                    val days = call.request.queryParameters["days"]?.toIntOrNull() ?: 30
                    val topLimit = call.request.queryParameters["topLimit"]?.toIntOrNull() ?: 20
                    val overview = AdminRepository.getAnalyticsOverview(days = days, topLimit = topLimit)
                    call.respond(ApiResponse(success = true, data = overview))
                }
            }

            get("/anomalies") {
                val anomalyType = call.request.queryParameters["anomalyType"]
                val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 50
                val offset = call.request.queryParameters["offset"]?.toIntOrNull() ?: 0
                val result = AdminRepository.getGeoAnomalies(
                    anomalyType = anomalyType,
                    limit = limit,
                    offset = offset
                )
                call.respond(ApiResponse(success = true, data = result))
            }
        }
    }
}

private data class StagedAdminImage(
    val tempFile: File,
    val fileName: String,
    val contentType: ContentType?,
    val formFields: Map<String, String>
)

private suspend fun receiveSingleImagePart(call: io.ktor.server.application.ApplicationCall): StagedAdminImage {
    val multipart = call.receiveMultipart()
    val fields = mutableMapOf<String, String>()
    var stagedTempFile: File? = null
    var fileName: String? = null
    var fileContentType: ContentType? = null

    try {
        multipart.forEachPart { part ->
            try {
                when (part) {
                    is PartData.FormItem -> {
                        part.name?.let { name -> fields[name] = part.value.trim() }
                    }
                    is PartData.FileItem -> {
                        if ((part.name == "image" || part.name == "file" || stagedTempFile == null)) {
                            if (stagedTempFile == null) {
                                fileName = part.originalFileName ?: "image.jpg"
                                fileContentType = part.contentType
                                Validation.validateImageExtension(fileName)
                                Validation.validateImageContentType(fileContentType)
                                val tmp = File.createTempFile("admin-media-stage-", ".tmp")
                                stagedTempFile = tmp
                                part.provider().toInputStream().use { input ->
                                    FileOutputStream(tmp).use { output ->
                                        val buffer = ByteArray(8192)
                                        var total = 0L
                                        while (true) {
                                            val read = input.read(buffer)
                                            if (read == -1) break
                                            total += read
                                            if (total > AppConfig.maxPhotoSizeBytes) {
                                                throw config.PayloadTooLargeException(
                                                    "File exceeds maximum allowed size of ${AppConfig.maxPhotoSizeBytes} bytes"
                                                )
                                            }
                                            output.write(buffer, 0, read)
                                        }
                                        if (total == 0L) {
                                            throw ValidationException("Uploaded file is empty")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {}
                }
            } finally {
                part.dispose()
            }
        }

        val staged = stagedTempFile ?: throw ValidationException("Image file part ('image' or 'file') is required")
        return StagedAdminImage(
            tempFile = staged,
            fileName = fileName ?: "image.jpg",
            contentType = fileContentType,
            formFields = fields
        )
    } catch (ex: Throwable) {
        stagedTempFile?.delete()
        throw ex
    }
}
