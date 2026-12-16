package repository

import algorithm.*
import config.ResourceNotFoundException
import config.Validation
import config.ValidationException
import dto.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import repository.PointRepository.toPointDto
import java.time.LocalDateTime
import java.util.UUID
import kotlin.math.roundToInt

object Tags : Table("tags") {
    val id = varchar("id", 50)
    val name = varchar("name", 100)
    val slug = varchar("slug", 50)
    val category = varchar("category", 50).nullable()
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object PoiTags : Table("poi_tags") {
    val poiId = varchar("poi_id", 36)
    val tagId = varchar("tag_id", 50)

    override val primaryKey = PrimaryKey(poiId, tagId)
}

object UserInterests : Table("user_interests") {
    val userId = varchar("user_id", 36)
    val tagId = varchar("tag_id", 50)
    val weight = double("weight").default(1.0)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(userId, tagId)
}

object PoiViews : Table("poi_views") {
    val id = varchar("id", 36)
    val poiId = varchar("poi_id", 36)
    val userId = varchar("user_id", 36).nullable()
    val viewedAt = datetime("viewed_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object Favorites : Table("favorites") {
    val userId = varchar("user_id", 36)
    val poiId = varchar("poi_id", 36)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(userId, poiId)
}

object RecommenderRepository {

    fun getTags(): List<TagDto> = transaction {
        val countExpr = PoiTags.poiId.count()
        val countsByTag = PoiTags
            .innerJoin(Pois, { PoiTags.poiId }, { Pois.id })
            .select(PoiTags.tagId, countExpr)
            .where { Pois.isActive eq true }
            .groupBy(PoiTags.tagId)
            .associate { it[PoiTags.tagId] to it[countExpr].toInt() }

        Tags
            .selectAll()
            .orderBy(Tags.name to SortOrder.ASC)
            .map { row ->
                val id = row[Tags.id]
                TagDto(
                    id = id,
                    name = row[Tags.name],
                    slug = row[Tags.slug],
                    category = row[Tags.category],
                    poiCount = countsByTag[id] ?: 0
                )
            }
    }

    fun getUserInterests(userId: String): UserInterestsDto {
        Validation.requireUuid(userId, "userId")
        return transaction {
            val rows = UserInterests
                .selectAll()
                .where { UserInterests.userId eq userId }
                .toList()
            val weights = rows.associate { it[UserInterests.tagId] to it[UserInterests.weight] }
            UserInterestsDto(
                tagIds = rows.map { it[UserInterests.tagId] },
                weights = weights,
                hasCompletedOnboarding = rows.isNotEmpty()
            )
        }
    }

    fun updateUserInterests(userId: String, tagIds: List<String>): UserInterestsDto {
        Validation.requireUuid(userId, "userId")
        val cleanTags = tagIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        transaction {
            if (cleanTags.isNotEmpty()) {
                val existing = Tags
                    .select(Tags.id)
                    .where { Tags.id inList cleanTags }
                    .map { it[Tags.id] }
                    .toSet()
                val unknown = cleanTags.firstOrNull { it !in existing }
                if (unknown != null) {
                    throw ValidationException("Unknown tagId '$unknown'")
                }
            }

            UserInterests.deleteWhere { UserInterests.userId eq userId }
            val now = LocalDateTime.now()
            for (tagId in cleanTags) {
                UserInterests.insert {
                    it[UserInterests.userId] = userId
                    it[UserInterests.tagId] = tagId
                    it[weight] = 1.0
                    it[createdAt] = now
                }
            }
        }
        return getUserInterests(userId)
    }

    fun recordPoiView(poiId: String, userId: String?): Pair<String, Int> {
        Validation.requirePointId(poiId, "pointId")
        if (userId != null) {
            Validation.requireUuid(userId, "userId")
        }

        return transaction {
            val exists = Pois
                .select(Pois.id)
                .where { (Pois.id eq poiId) and (Pois.isActive eq true) }
                .any()
            if (!exists) {
                throw ResourceNotFoundException("Point '$poiId' not found")
            }

            val viewId = UUID.randomUUID().toString()
            PoiViews.insert {
                it[id] = viewId
                it[PoiViews.poiId] = poiId
                it[PoiViews.userId] = userId
                it[viewedAt] = LocalDateTime.now()
            }

            val totalViews = PoiViews
                .select(PoiViews.id)
                .where { PoiViews.poiId eq poiId }
                .count()
                .toInt()

            viewId to totalViews
        }
    }

    fun getFavorites(userId: String): FavoritesResponse {
        Validation.requireUuid(userId, "userId")
        return transaction {
            val favoriteIds = Favorites
                .select(Favorites.poiId)
                .where { Favorites.userId eq userId }
                .orderBy(Favorites.createdAt to SortOrder.DESC)
                .map { it[Favorites.poiId] }

            if (favoriteIds.isEmpty()) {
                return@transaction FavoritesResponse(pointIds = emptyList(), points = emptyList())
            }

            val visitedIds = UserPointProgress
                .select(UserPointProgress.pointId)
                .where {
                    (UserPointProgress.userId eq userId) and
                        (UserPointProgress.visited eq true) and
                        (UserPointProgress.pointId inList favoriteIds)
                }
                .map { it[UserPointProgress.pointId] }
                .toSet()

            val rows = CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where { (Pois.id inList favoriteIds) and (Pois.isActive eq true) }
                .orderBy(Collections.orderIndex to SortOrder.ASC, CollectionPois.orderIndex to SortOrder.ASC)
                .toList()

            val byId = linkedMapOf<String, PointDto>()
            for (row in rows) {
                val pid = row[Pois.id]
                if (!byId.containsKey(pid)) {
                    byId[pid] = row.toPointDto(
                        isVisited = pid in visitedIds,
                        includeQuestMeta = true
                    )
                }
            }

            val orderedPoints = favoriteIds.mapNotNull { byId[it] }
            FavoritesResponse(
                pointIds = orderedPoints.map { it.id },
                points = orderedPoints
            )
        }
    }

    fun addFavorite(userId: String, pointId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            val exists = Pois
                .select(Pois.id)
                .where { (Pois.id eq pointId) and (Pois.isActive eq true) }
                .any()
            if (!exists) {
                throw ResourceNotFoundException("Point '$pointId' not found")
            }

            Favorites.insertIgnore {
                it[Favorites.userId] = userId
                it[Favorites.poiId] = pointId
                it[createdAt] = LocalDateTime.now()
            }
            true
        }
    }

    fun removeFavorite(userId: String, pointId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            Favorites.deleteWhere {
                (Favorites.userId eq userId) and (Favorites.poiId eq pointId)
            } > 0
        }
    }

    fun getFeed(
        userId: String?,
        latitude: Double? = null,
        longitude: Double? = null,
        radiusMeters: Double? = null,
        tagFilter: String? = null,
        excludeVisited: Boolean = false,
        limit: Int = 20
    ): FeedResponse {
        if (userId != null) {
            Validation.requireUuid(userId, "userId")
        }
        if ((latitude == null) != (longitude == null)) {
            throw ValidationException("lat and lon must be provided together")
        }
        val userLocation = if (latitude != null && longitude != null) {
            if (!GeoUtils.isValidCoordinate(latitude, longitude)) {
                throw ValidationException("Invalid lat/lon coordinates")
            }
            GeoCoordinate(latitude, longitude)
        } else {
            null
        }
        if (radiusMeters != null && (!radiusMeters.isFinite() || radiusMeters <= 0.0)) {
            throw ValidationException("radiusMeters must be positive")
        }

        val cleanTag = tagFilter?.trim()?.takeIf { it.isNotEmpty() }

        return transaction {
            val isPostgres = TransactionManager.current().db.vendor.equals("PostgreSQL", ignoreCase = true)

            // PostGIS spatial distance & ST_DWithin when running on PostgreSQL
            val postgisDistances: Map<String, Double>? = if (isPostgres && userLocation != null) {
                fetchPostgisDistancesInTx(userLocation, radiusMeters)
            } else {
                null
            }

            val visitedByCurrentUser = if (userId != null) {
                UserPointProgress
                    .select(UserPointProgress.pointId)
                    .where { (UserPointProgress.userId eq userId) and (UserPointProgress.visited eq true) }
                    .map { it[UserPointProgress.pointId] }
                    .toSet()
            } else {
                emptySet()
            }

            val joinedRows = CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where { (Pois.isActive eq true) and (Collections.isActive eq true) }
                .orderBy(Collections.orderIndex to SortOrder.ASC, CollectionPois.orderIndex to SortOrder.ASC)
                .toList()

            val pointDtosById = linkedMapOf<String, PointDto>()
            for (row in joinedRows) {
                val pid = row[Pois.id]
                if (!pointDtosById.containsKey(pid)) {
                    pointDtosById[pid] = row.toPointDto(
                        isVisited = pid in visitedByCurrentUser,
                        includeQuestMeta = true
                    )
                }
            }

            val tagsByPoi = mutableMapOf<String, MutableSet<String>>()
            PoiTags.selectAll().forEach { row ->
                tagsByPoi.getOrPut(row[PoiTags.poiId]) { mutableSetOf() }.add(row[PoiTags.tagId])
            }
            // Fall back to collection_id tag if poi_tags is sparse
            for (dto in pointDtosById.values) {
                val tagSet = tagsByPoi.getOrPut(dto.id) { mutableSetOf() }
                if (tagSet.isEmpty()) {
                    tagSet.add(dto.questId)
                }
            }

            val ratingsByPoi = mutableMapOf<String, Pair<Double, Int>>()
            val avgExpr = UserPointProgress.rating.avg()
            val cntExpr = UserPointProgress.rating.count()
            UserPointProgress
                .select(UserPointProgress.pointId, avgExpr, cntExpr)
                .where { UserPointProgress.rating.isNotNull() }
                .groupBy(UserPointProgress.pointId)
                .forEach { row ->
                    val cnt = row[cntExpr].toInt()
                    val avg = row[avgExpr]?.toDouble()
                    if (avg != null && cnt > 0) {
                        ratingsByPoi[row[UserPointProgress.pointId]] = avg to cnt
                    }
                }

            val candidates = pointDtosById.values.mapNotNull { dto ->
                val dist = if (postgisDistances != null) {
                    // Filtered out by PostGIS ST_DWithin when radiusMeters != null
                    postgisDistances[dto.id] ?: return@mapNotNull null
                } else if (userLocation != null) {
                    val d = GeoUtils.haversineDistanceMeters(
                        userLocation.latitude,
                        userLocation.longitude,
                        dto.latitude,
                        dto.longitude
                    )
                    if (radiusMeters != null && d > radiusMeters) return@mapNotNull null
                    d
                } else {
                    null
                }

                val tags = tagsByPoi[dto.id].orEmpty()
                if (cleanTag != null && cleanTag !in tags && dto.questId != cleanTag) {
                    return@mapNotNull null
                }

                val ratingStats = ratingsByPoi[dto.id]
                PoiFeature(
                    id = dto.id,
                    title = dto.title,
                    questId = dto.questId,
                    latitude = dto.latitude,
                    longitude = dto.longitude,
                    pointsReward = dto.pointsReward,
                    tags = tags,
                    averageRating = ratingStats?.first,
                    ratingsCount = ratingStats?.second ?: 0,
                    distanceMeters = dist
                )
            }

            val explicitInterests = if (userId != null) {
                UserInterests
                    .selectAll()
                    .where { UserInterests.userId eq userId }
                    .associate { it[UserInterests.tagId] to it[UserInterests.weight] }
            } else {
                emptyMap()
            }

            val interactions = loadCollaborativeInteractionsInTx()

            val result = HybridRecommender.recommend(
                targetUserId = userId,
                candidates = candidates,
                explicitInterestWeights = explicitInterests,
                allInteractions = interactions,
                userLocation = userLocation,
                excludeVisited = excludeVisited,
                limit = limit.coerceIn(1, 50),
                mode = HybridRecommender.Mode.SWITCHING_HYBRID
            )

            val candidateMap = candidates.associateBy { it.id }
            val recommendedItems = result.items.map { scored ->
                val dto = pointDtosById.getValue(scored.poiId)
                val feat = candidateMap.getValue(scored.poiId)
                RecommendedPoiDto(
                    poi = dto,
                    score = scored.score,
                    contentScore = scored.contentScore,
                    cfScore = scored.cfScore,
                    distanceMeters = scored.distanceMeters?.let { (it * 100.0).roundToInt() / 100.0 },
                    averageRating = feat.averageRating?.let { (it * 100.0).roundToInt() / 100.0 },
                    ratingsCount = feat.ratingsCount,
                    tags = feat.tags.sorted(),
                    reason = scored.reason
                )
            }

            FeedResponse(
                strategy = result.strategy,
                userInteractionCount = result.userInteractionCount,
                totalCollaborativeUsers = result.totalCollaborativeUsers,
                switchingThresholdMet = result.switchingThresholdMet,
                items = recommendedItems
            )
        }
    }

    private fun fetchPostgisDistancesInTx(
        origin: GeoCoordinate,
        radiusMeters: Double?
    ): Map<String, Double> {
        val sql = if (radiusMeters != null) {
            """
                SELECT id, ST_Distance(location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS dist_m
                FROM poi
                WHERE is_active = TRUE
                  AND ST_DWithin(location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
                ORDER BY location <-> ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography
            """.trimIndent()
        } else {
            """
                SELECT id, ST_Distance(location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS dist_m
                FROM poi
                WHERE is_active = TRUE
                ORDER BY location <-> ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography
            """.trimIndent()
        }

        val params = if (radiusMeters != null) {
            listOf(
                DoubleColumnType() to origin.longitude,
                DoubleColumnType() to origin.latitude,
                DoubleColumnType() to origin.longitude,
                DoubleColumnType() to origin.latitude,
                DoubleColumnType() to radiusMeters,
                DoubleColumnType() to origin.longitude,
                DoubleColumnType() to origin.latitude
            )
        } else {
            listOf(
                DoubleColumnType() to origin.longitude,
                DoubleColumnType() to origin.latitude,
                DoubleColumnType() to origin.longitude,
                DoubleColumnType() to origin.latitude
            )
        }

        val result = linkedMapOf<String, Double>()
        val conn = TransactionManager.current().connection
        val stmt = conn.prepareStatement(sql, false)
        try {
            stmt.fillParameters(params)
            stmt.executeQuery().use { rs ->
                while (rs.next()) {
                    result[rs.getString("id")] = rs.getDouble("dist_m")
                }
            }
        } finally {
            stmt.closeIfPossible()
        }
        return result
    }

    private fun loadCollaborativeInteractionsInTx(): List<UserInteraction> {
        val map = mutableMapOf<Pair<String, String>, MutableInteraction>()

        UserPointProgress.selectAll().forEach { row ->
            val key = row[UserPointProgress.userId] to row[UserPointProgress.pointId]
            val acc = map.getOrPut(key) { MutableInteraction(key.first, key.second) }
            acc.visited = row[UserPointProgress.visited]
            acc.rating = row[UserPointProgress.rating]?.toInt()
        }

        Favorites.selectAll().forEach { row ->
            val key = row[Favorites.userId] to row[Favorites.poiId]
            val acc = map.getOrPut(key) { MutableInteraction(key.first, key.second) }
            acc.isFavorite = true
        }

        val viewCountExpr = PoiViews.id.count()
        PoiViews
            .select(PoiViews.userId, PoiViews.poiId, viewCountExpr)
            .where { PoiViews.userId.isNotNull() }
            .groupBy(PoiViews.userId, PoiViews.poiId)
            .forEach { row ->
                val uid = row[PoiViews.userId] ?: return@forEach
                val key = uid to row[PoiViews.poiId]
                val acc = map.getOrPut(key) { MutableInteraction(uid, row[PoiViews.poiId]) }
                acc.viewCount = row[viewCountExpr].toInt()
            }

        return map.values.map {
            UserInteraction(
                userId = it.userId,
                poiId = it.poiId,
                rating = it.rating,
                visited = it.visited,
                isFavorite = it.isFavorite,
                viewCount = it.viewCount
            )
        }
    }

    private data class MutableInteraction(
        val userId: String,
        val poiId: String,
        var rating: Int? = null,
        var visited: Boolean = false,
        var isFavorite: Boolean = false,
        var viewCount: Int = 0
    )
}
