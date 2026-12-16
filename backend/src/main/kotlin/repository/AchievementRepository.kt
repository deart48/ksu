package repository

import config.AppConfig
import config.Validation
import dto.AchievementDto
import dto.LeaderboardEntryDto
import dto.LeaderboardResponse
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object Achievements : Table("achievements") {
    val id = varchar("id", 50)
    val title = varchar("title", 100)
    val description = text("description").nullable()
    val iconUrl = varchar("icon_url", 255).nullable()
    val pointsRequired = integer("points_required").default(0)
    val questsRequired = integer("quests_required").default(0)
    val pointsReward = integer("points_reward").default(0)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object UserAchievements : Table("user_achievements") {
    val userId = varchar("user_id", 36)
    val achievementId = varchar("achievement_id", 50)
    val earnedAt = datetime("earned_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(userId, achievementId)
}

object AchievementRepository {

    fun evaluateAndGetAchievements(
        userId: String,
        now: LocalDateTime = LocalDateTime.now()
    ): List<AchievementDto> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            evaluateAndGetInTx(userId, now)
        }
    }

    internal fun evaluateAndGetInTx(
        userId: String,
        now: LocalDateTime = LocalDateTime.now()
    ): List<AchievementDto> {
        val catalog = Achievements
            .selectAll()
            .orderBy(Achievements.id to SortOrder.ASC)
            .toList()

        if (catalog.isEmpty()) return emptyList()

        val visitedCount = UserPointProgress
            .innerJoin(Pois, { UserPointProgress.pointId }, { Pois.id })
            .select(UserPointProgress.pointId)
            .where {
                (UserPointProgress.userId eq userId) and
                    (UserPointProgress.visited eq true) and
                    (Pois.isActive eq true)
            }
            .count()
            .toInt()

        val photosCount = UserPhotos
            .select(UserPhotos.id)
            .where { UserPhotos.userId eq userId }
            .count()
            .toInt()

        val totalByCollection = QuestRepository.countActivePoisByCollection()
        val visitedExpr = Pois.id.count()
        val visitedByCollection = UserPointProgress
            .innerJoin(CollectionPois, { UserPointProgress.pointId }, { CollectionPois.poiId })
            .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
            .select(CollectionPois.collectionId, visitedExpr)
            .where {
                (UserPointProgress.userId eq userId) and
                    (UserPointProgress.visited eq true) and
                    (Pois.isActive eq true)
            }
            .groupBy(CollectionPois.collectionId)
            .associate { it[CollectionPois.collectionId] to it[visitedExpr].toInt() }

        val activeCollections = Collections
            .select(Collections.id)
            .where { Collections.isActive eq true }
            .map { it[Collections.id] }

        val completedCollectionIds = activeCollections.filter { cid ->
            val total = totalByCollection[cid] ?: 0
            val done = visitedByCollection[cid] ?: 0
            total > 0 && done >= total
        }.toSet()

        val existingEarned = UserAchievements
            .selectAll()
            .where { UserAchievements.userId eq userId }
            .associate { it[UserAchievements.achievementId] to it[UserAchievements.earnedAt] }
            .toMutableMap()

        val totalQuestsTarget = activeCollections.size.coerceAtLeast(1)

        fun progressFor(achId: String, row: ResultRow): Pair<Int, Int> = when (achId) {
            "first_step" -> visitedCount.coerceAtMost(1) to 1
            "explorer" -> visitedCount.coerceAtMost(10) to 10
            "photographer" -> photosCount.coerceAtMost(10) to 10
            "quest_master" -> completedCollectionIds.size.coerceAtMost(1) to 1
            "voronezh_expert" -> completedCollectionIds.size.coerceAtMost(totalQuestsTarget) to totalQuestsTarget
            "historian" -> collectionProgress("architecture", totalByCollection, visitedByCollection)
            "bookworm" -> collectionProgress("literature", totalByCollection, visitedByCollection)
            "music_fan" -> collectionProgress("music", totalByCollection, visitedByCollection)
            "nature_lover" -> collectionProgress("parks", totalByCollection, visitedByCollection)
            "art_critic" -> collectionProgress("street_art", totalByCollection, visitedByCollection)
            else -> {
                val reqQuests = row[Achievements.questsRequired]
                if (reqQuests > 0) {
                    completedCollectionIds.size.coerceAtMost(reqQuests) to reqQuests
                } else {
                    visitedCount.coerceAtMost(1) to 1
                }
            }
        }

        val result = mutableListOf<AchievementDto>()
        for (row in catalog) {
            val id = row[Achievements.id]
            val (current, target) = progressFor(id, row)
            val meetsCriteria = target > 0 && current >= target
            var earnedAt = existingEarned[id]

            if (meetsCriteria && earnedAt == null) {
                UserAchievements.insertIgnore {
                    it[UserAchievements.userId] = userId
                    it[UserAchievements.achievementId] = id
                    it[UserAchievements.earnedAt] = now
                }
                earnedAt = now
                existingEarned[id] = now
            }

            val iconUrl = row[Achievements.iconUrl]
            result.add(
                AchievementDto(
                    id = id,
                    title = row[Achievements.title],
                    description = row[Achievements.description],
                    iconUrl = iconUrl,
                    iconFullUrl = AppConfig.buildUploadUrl(iconUrl),
                    pointsReward = row[Achievements.pointsReward],
                    unlocked = earnedAt != null,
                    earnedAt = earnedAt?.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    current = current,
                    target = target
                )
            )
        }
        return result
    }

    private fun collectionProgress(
        collectionId: String,
        totalByCollection: Map<String, Int>,
        visitedByCollection: Map<String, Int>
    ): Pair<Int, Int> {
        val total = (totalByCollection[collectionId] ?: 0).coerceAtLeast(1)
        val done = (visitedByCollection[collectionId] ?: 0).coerceAtMost(total)
        return done to total
    }

    fun getLeaderboard(viewerUserId: String?, limit: Int = 20): LeaderboardResponse {
        if (viewerUserId != null) {
            Validation.requireUuid(viewerUserId, "userId")
        }
        val clampedLimit = limit.coerceIn(1, 100)

        return transaction {
            val activeUsers = Users
                .select(
                    Users.id,
                    Users.name,
                    Users.avatarUrl,
                    Users.streakDays
                )
                .where { Users.isActive eq true }
                .toList()

            if (activeUsers.isEmpty()) {
                return@transaction LeaderboardResponse(entries = emptyList(), currentUserEntry = null)
            }

            val questPointsSumExpr = UserQuestProgress.totalPointsEarned.sum()
            val questStatsByUser = UserQuestProgress
                .select(UserQuestProgress.userId, questPointsSumExpr)
                .groupBy(UserQuestProgress.userId)
                .associate { it[UserQuestProgress.userId] to (it[questPointsSumExpr] ?: 0) }

            val completedQuestsExpr = UserQuestProgress.questId.count()
            val completedQuestsByUser = UserQuestProgress
                .select(UserQuestProgress.userId, completedQuestsExpr)
                .where { UserQuestProgress.completedAt.isNotNull() }
                .groupBy(UserQuestProgress.userId)
                .associate { it[UserQuestProgress.userId] to it[completedQuestsExpr].toInt() }

            val visitedCountExpr = UserPointProgress.pointId.count()
            val visitedByUser = UserPointProgress
                .select(UserPointProgress.userId, visitedCountExpr)
                .where { UserPointProgress.visited eq true }
                .groupBy(UserPointProgress.userId)
                .associate { it[UserPointProgress.userId] to it[visitedCountExpr].toInt() }

            val achPointsExpr = Achievements.pointsReward.sum()
            val achCountExpr = UserAchievements.achievementId.count()
            val achStatsByUser = UserAchievements
                .innerJoin(Achievements, { UserAchievements.achievementId }, { Achievements.id })
                .select(UserAchievements.userId, achPointsExpr, achCountExpr)
                .groupBy(UserAchievements.userId)
                .associate {
                    it[UserAchievements.userId] to Pair(
                        it[achPointsExpr] ?: 0,
                        it[achCountExpr].toInt()
                    )
                }

            val unsorted = activeUsers.map { user ->
                val uid = user[Users.id]
                val qPoints = questStatsByUser[uid] ?: 0
                val (aPoints, aCount) = achStatsByUser[uid] ?: (0 to 0)
                val visited = visitedByUser[uid] ?: 0
                val completedQuests = completedQuestsByUser[uid] ?: 0
                val streak = user[Users.streakDays].coerceAtLeast(1)
                val totalScore = qPoints + aPoints
                LeaderboardEntryDto(
                    rank = 0,
                    userId = uid,
                    name = user[Users.name],
                    avatarFullUrl = AppConfig.buildUploadUrl(user[Users.avatarUrl]),
                    questPoints = qPoints,
                    achievementPoints = aPoints,
                    totalScore = totalScore,
                    visitedPoints = visited,
                    completedQuests = completedQuests,
                    achievementsCount = aCount,
                    streakDays = streak
                )
            }.sortedWith(
                compareByDescending<LeaderboardEntryDto> { it.totalScore }
                    .thenByDescending { it.visitedPoints }
                    .thenByDescending { it.achievementsCount }
                    .thenByDescending { it.streakDays }
                    .thenBy { it.name }
            )

            val ranked = unsorted.mapIndexed { index, entry ->
                entry.copy(rank = index + 1)
            }

            LeaderboardResponse(
                entries = ranked.take(clampedLimit),
                currentUserEntry = viewerUserId?.let { vid -> ranked.find { it.userId == vid } }
            )
        }
    }
}
