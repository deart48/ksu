package repository

import config.AppConfig
import config.ResourceNotFoundException
import config.Validation
import dto.PointDto
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

object Pois : Table("poi") {
    val id = varchar("id", 36)
    val title = varchar("title", 150)
    val description = text("description")
    val shortDescription = varchar("short_description", 255).nullable()
    val latitude = decimal("latitude", 10, 8)
    val longitude = decimal("longitude", 11, 8)
    val address = varchar("address", 255).nullable()
    val imageUrl = varchar("image_url", 255).nullable()
    val audioUrl = varchar("audio_url", 255).nullable()
    val visitDurationMin = integer("visit_duration_min").default(30)
    val pointsReward = integer("points_reward").default(10)
    val isActive = bool("is_active").default(true)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)
    val updatedAt = datetime("updated_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object CollectionPois : Table("collection_poi") {
    val collectionId = varchar("collection_id", 50)
    val poiId = varchar("poi_id", 36)
    val orderIndex = integer("order_index").default(0)

    override val primaryKey = PrimaryKey(collectionId, poiId)
}

object UserPointProgress : Table("user_point_progress") {
    val userId = varchar("user_id", 36)
    val pointId = varchar("point_id", 36)
    val visited = bool("visited").default(false)
    val visitedAt = datetime("visited_at").nullable()
    val rating = short("rating").nullable()
    val notes = text("notes").nullable()

    override val primaryKey = PrimaryKey(userId, pointId)
}

object PointRepository {

    fun getPoints(questId: String?, userId: String?): List<PointDto> {
        if (questId != null) {
            Validation.requireCollectionId(questId, "questId")
        }
        if (userId != null) {
            Validation.requireUuid(userId, "userId")
        }

        return transaction {
            val visitedPoints = if (userId != null) {
                UserPointProgress
                    .select(UserPointProgress.pointId, UserPointProgress.visited)
                    .where { UserPointProgress.userId eq userId }
                    .associate { it[UserPointProgress.pointId] to it[UserPointProgress.visited] }
            } else {
                emptyMap()
            }

            val joined = CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })

            val query = if (questId != null) {
                joined.selectAll().where {
                    (CollectionPois.collectionId eq questId) and
                        (Pois.isActive eq true) and
                        (Collections.isActive eq true)
                }
            } else {
                joined.selectAll().where {
                    (Pois.isActive eq true) and (Collections.isActive eq true)
                }
            }

            query
                .orderBy(
                    Collections.orderIndex to SortOrder.ASC,
                    CollectionPois.collectionId to SortOrder.ASC,
                    CollectionPois.orderIndex to SortOrder.ASC
                )
                .map { row ->
                    row.toPointDto(
                        isVisited = visitedPoints[row[Pois.id]] == true,
                        includeQuestMeta = false
                    )
                }
        }
    }

    fun getVisiblePoints(userId: String): List<PointDto> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            val enabledCollectionIds = UserQuestProgress
                .select(UserQuestProgress.questId)
                .where {
                    (UserQuestProgress.userId eq userId) and
                        (UserQuestProgress.isEnabled eq true)
                }
                .map { it[UserQuestProgress.questId] }

            if (enabledCollectionIds.isEmpty()) {
                return@transaction emptyList()
            }

            val visitedPoints = UserPointProgress
                .select(UserPointProgress.pointId, UserPointProgress.visited)
                .where { UserPointProgress.userId eq userId }
                .associate { it[UserPointProgress.pointId] to it[UserPointProgress.visited] }

            CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where {
                    (CollectionPois.collectionId inList enabledCollectionIds) and
                        (Pois.isActive eq true) and
                        (Collections.isActive eq true)
                }
                .orderBy(
                    Collections.orderIndex to SortOrder.ASC,
                    CollectionPois.orderIndex to SortOrder.ASC
                )
                .map { row ->
                    row.toPointDto(
                        isVisited = visitedPoints[row[Pois.id]] == true,
                        includeQuestMeta = true
                    )
                }
        }
    }

    /**
     * Toggles a user's visit state for [pointId] using upsert semantics on `user_point_progress`
     * and upserts `user_quest_progress` for every collection containing the POI.
     */
    fun togglePointVisited(userId: String, pointId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            ensurePoiExists(pointId)

            val currentlyVisited = UserPointProgress
                .select(UserPointProgress.visited)
                .where {
                    (UserPointProgress.userId eq userId) and
                        (UserPointProgress.pointId eq pointId)
                }
                .singleOrNull()
                ?.get(UserPointProgress.visited) ?: false

            val newVisited = !currentlyVisited
            upsertPointProgressInTx(userId, pointId, newVisited)
            syncCollectionProgressInTx(userId, pointId)
            newVisited
        }
    }

    /**
     * Idempotently sets a user's visit state for [pointId] via SQL UPSERT (`ON CONFLICT DO UPDATE`).
     */
    fun setPointVisited(userId: String, pointId: String, visited: Boolean): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            ensurePoiExists(pointId)
            upsertPointProgressInTx(userId, pointId, visited)
            syncCollectionProgressInTx(userId, pointId)
            visited
        }
    }

    private fun ensurePoiExists(pointId: String) {
        val exists = Pois
            .select(Pois.id)
            .where { (Pois.id eq pointId) and (Pois.isActive eq true) }
            .any()
        if (!exists) {
            throw ResourceNotFoundException("Point '$pointId' not found")
        }
    }

    private fun upsertPointProgressInTx(userId: String, pointId: String, visited: Boolean) {
        val now = if (visited) LocalDateTime.now() else null
        UserPointProgress.upsert(
            keys = arrayOf(UserPointProgress.userId, UserPointProgress.pointId),
            onUpdateExclude = listOf(UserPointProgress.rating, UserPointProgress.notes)
        ) {
            it[UserPointProgress.userId] = userId
            it[UserPointProgress.pointId] = pointId
            it[UserPointProgress.visited] = visited
            it[UserPointProgress.visitedAt] = now
        }
    }

    private fun syncCollectionProgressInTx(userId: String, pointId: String) {
        val collectionIds = CollectionPois
            .select(CollectionPois.collectionId)
            .where { CollectionPois.poiId eq pointId }
            .map { it[CollectionPois.collectionId] }

        if (collectionIds.isEmpty()) return

        val totalByCollection = QuestRepository.countActivePoisByCollection(collectionIds)
        val visitedCountExpr = Pois.id.count()
        val pointsSumExpr = Pois.pointsReward.sum()

        val visitedStatsByCollection = UserPointProgress
            .innerJoin(CollectionPois, { UserPointProgress.pointId }, { CollectionPois.poiId })
            .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
            .select(CollectionPois.collectionId, visitedCountExpr, pointsSumExpr)
            .where {
                (UserPointProgress.userId eq userId) and
                    (UserPointProgress.visited eq true) and
                    (Pois.isActive eq true) and
                    (CollectionPois.collectionId inList collectionIds)
            }
            .groupBy(CollectionPois.collectionId)
            .associate {
                it[CollectionPois.collectionId] to Pair(
                    it[visitedCountExpr].toInt(),
                    it[pointsSumExpr] ?: 0
                )
            }

        val now = LocalDateTime.now()
        for (collectionId in collectionIds) {
            val total = totalByCollection[collectionId] ?: 0
            val (completed, earned) = visitedStatsByCollection[collectionId] ?: (0 to 0)
            val completedAtVal = if (total > 0 && completed >= total) now else null

            UserQuestProgress.upsert(
                keys = arrayOf(UserQuestProgress.userId, UserQuestProgress.questId),
                onUpdateExclude = listOf(
                    UserQuestProgress.isSelected,
                    UserQuestProgress.isEnabled,
                    UserQuestProgress.startedAt
                )
            ) {
                it[UserQuestProgress.userId] = userId
                it[UserQuestProgress.questId] = collectionId
                it[UserQuestProgress.isSelected] = false
                it[UserQuestProgress.isEnabled] = false
                it[UserQuestProgress.completedPoints] = completed
                it[UserQuestProgress.totalPointsEarned] = earned
                it[UserQuestProgress.startedAt] = now
                it[UserQuestProgress.completedAt] = completedAtVal
                it[UserQuestProgress.lastActivityAt] = now
            }
        }
    }

    private fun ResultRow.toPointDto(isVisited: Boolean, includeQuestMeta: Boolean): PointDto {
        val rawImageUrl = this[Pois.imageUrl]
        val normalizedImageUrl = rawImageUrl?.let { AppConfig.normalizeUploadRelativePath(it) }
        return PointDto(
            id = this[Pois.id],
            questId = this[CollectionPois.collectionId],
            title = this[Pois.title],
            description = this[Pois.description],
            shortDescription = this[Pois.shortDescription],
            latitude = this[Pois.latitude].toDouble(),
            longitude = this[Pois.longitude].toDouble(),
            address = this[Pois.address],
            imageUrl = normalizedImageUrl,
            imageFullUrl = AppConfig.buildUploadUrl(rawImageUrl),
            audioUrl = this[Pois.audioUrl],
            visitDurationMin = this[Pois.visitDurationMin],
            orderIndex = this[CollectionPois.orderIndex],
            pointsReward = this[Pois.pointsReward],
            visited = if (isVisited) 1 else 0,
            questTitle = if (includeQuestMeta) this[Collections.title] else null,
            questColor = if (includeQuestMeta) this[Collections.color] else null
        )
    }
}
