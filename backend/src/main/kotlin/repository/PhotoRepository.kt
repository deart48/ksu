package repository

import config.AppConfig
import config.ResourceNotFoundException
import config.Validation
import dto.LocationPhotosDto
import dto.MyPhotosResponse
import dto.PhotoDto
import dto.PhotoUploadResponse
import io.ktor.http.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

object UserPhotos : Table("user_photos") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36)
    val pointId = varchar("point_id", 36)
    val photoUrl = varchar("photo_url", 255)
    val thumbnailUrl = varchar("thumbnail_url", 255).nullable()
    val description = text("description").nullable()
    val isPublic = bool("is_public").default(false)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

data class PhotoAccessRecord(
    val id: String,
    val ownerUserId: String,
    val isPublic: Boolean
)

object PhotoRepository {

    private const val RELATIVE_PHOTO_DIR = "photos"
    private val uploadRoot get() = File(AppConfig.uploadDir)

    fun uploadPhoto(
        userId: String,
        pointId: String,
        description: String?,
        fileName: String,
        contentType: ContentType? = null,
        inputStream: InputStream,
        isPublic: Boolean = false
    ): PhotoUploadResponse {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")
        val extension = Validation.validateImageExtension(fileName)
        Validation.validateImageContentType(contentType)

        val poiExists = transaction {
            Pois.select(Pois.id).where { Pois.id eq pointId }.any()
        }
        if (!poiExists) {
            throw ResourceNotFoundException("Point '$pointId' not found")
        }

        val photoId = UUID.randomUUID().toString()
        val relativePath = "$RELATIVE_PHOTO_DIR/$userId/$photoId.$extension"
        val savedFile = Validation.streamImageToFile(
            inputStream = inputStream,
            baseDir = uploadRoot,
            relativeTargetPath = relativePath,
            maxBytes = AppConfig.maxPhotoSizeBytes
        )

        try {
            transaction {
                UserPhotos.insert {
                    it[id] = photoId
                    it[UserPhotos.userId] = userId
                    it[UserPhotos.pointId] = pointId
                    it[photoUrl] = relativePath
                    it[UserPhotos.description] = description
                    it[UserPhotos.isPublic] = isPublic
                    it[createdAt] = LocalDateTime.now()
                }
            }
        } catch (ex: Throwable) {
            savedFile.delete()
            throw ex
        }

        return PhotoUploadResponse(
            id = photoId,
            photoUrl = relativePath,
            fullUrl = AppConfig.buildUploadUrl(relativePath) ?: relativePath,
            description = description,
            pointId = pointId,
            isPublic = isPublic
        )
    }

    fun getPointPhotos(userId: String, pointId: String): List<PhotoDto> {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            UserPhotos
                .selectAll()
                .where {
                    (UserPhotos.pointId eq pointId) and (UserPhotos.userId eq userId)
                }
                .orderBy(UserPhotos.createdAt to SortOrder.DESC)
                .map { row ->
                    val photoUrl = row[UserPhotos.photoUrl]
                    PhotoDto(
                        id = row[UserPhotos.id],
                        photoUrl = photoUrl,
                        fullUrl = AppConfig.buildUploadUrl(photoUrl) ?: photoUrl,
                        description = row[UserPhotos.description],
                        createdAt = row[UserPhotos.createdAt].format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                        isPublic = row[UserPhotos.isPublic]
                    )
                }
        }
    }

    fun getMyPhotos(userId: String): MyPhotosResponse {
        Validation.requireUuid(userId, "userId")

        return transaction {
            val rawRows = UserPhotos
                .innerJoin(Pois, { UserPhotos.pointId }, { Pois.id })
                .leftJoin(CollectionPois, { Pois.id }, { CollectionPois.poiId })
                .leftJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where { UserPhotos.userId eq userId }
                .orderBy(UserPhotos.createdAt to SortOrder.DESC)
                .toList()

            // Deduplicate if a POI belongs to multiple collections (keep first collection title)
            val uniquePhotos = linkedMapOf<String, PhotoWithLocation>()
            for (row in rawRows) {
                val id = row[UserPhotos.id]
                if (!uniquePhotos.containsKey(id)) {
                    uniquePhotos[id] = PhotoWithLocation(
                        id = id,
                        photoUrl = row[UserPhotos.photoUrl],
                        description = row[UserPhotos.description],
                        createdAt = row[UserPhotos.createdAt],
                        isPublic = row[UserPhotos.isPublic],
                        pointId = row[Pois.id],
                        locationName = row[Pois.title],
                        questName = row.getOrNull(Collections.title) ?: ""
                    )
                }
            }

            val photos = uniquePhotos.values.toList()
            val grouped = photos.groupBy { it.pointId }
            val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

            val locationPhotos = grouped.map { (pointId, pointPhotos) ->
                val first = pointPhotos.first()
                LocationPhotosDto(
                    pointId = pointId,
                    locationName = first.locationName,
                    questName = first.questName,
                    date = first.createdAt.format(dateFormatter),
                    photos = pointPhotos.map { photo ->
                        PhotoDto(
                            id = photo.id,
                            photoUrl = photo.photoUrl,
                            fullUrl = AppConfig.buildUploadUrl(photo.photoUrl) ?: photo.photoUrl,
                            description = photo.description,
                            createdAt = photo.createdAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                            isPublic = photo.isPublic
                        )
                    }
                )
            }

            MyPhotosResponse(
                data = locationPhotos,
                total = photos.size
            )
        }
    }

    fun deletePhoto(userId: String, photoId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requireUuid(photoId, "photoId")

        val relativePath = transaction {
            val photo = UserPhotos
                .selectAll()
                .where { (UserPhotos.id eq photoId) and (UserPhotos.userId eq userId) }
                .singleOrNull() ?: return@transaction null

            val path = photo[UserPhotos.photoUrl]
            UserPhotos.deleteWhere { (UserPhotos.id eq photoId) and (UserPhotos.userId eq userId) }
            path
        } ?: return false

        runCatching {
            val file = Validation.resolveSafePath(uploadRoot, relativePath)
            if (file.exists() && file.isFile) {
                file.delete()
            }
        }
        return true
    }

    fun findPhotoAccessByUrl(relativePath: String): PhotoAccessRecord? {
        val normalized = AppConfig.normalizeUploadRelativePath(relativePath)
        return transaction {
            UserPhotos
                .select(UserPhotos.id, UserPhotos.userId, UserPhotos.isPublic)
                .where {
                    (UserPhotos.photoUrl eq normalized) or (UserPhotos.thumbnailUrl eq normalized)
                }
                .limit(1)
                .map {
                    PhotoAccessRecord(
                        id = it[UserPhotos.id],
                        ownerUserId = it[UserPhotos.userId],
                        isPublic = it[UserPhotos.isPublic]
                    )
                }
                .singleOrNull()
        }
    }

    private data class PhotoWithLocation(
        val id: String,
        val photoUrl: String,
        val description: String?,
        val createdAt: LocalDateTime,
        val isPublic: Boolean,
        val pointId: String,
        val locationName: String,
        val questName: String
    )
}
