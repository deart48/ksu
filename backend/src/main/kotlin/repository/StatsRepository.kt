package repository

import config.Validation
import dto.QuestProgressDto
import dto.StatsDto
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction

object StatsRepository {

    /**
     * Fetches full user statistics in 4 batched queries (down from 9 in baseline):
     * 1. Active collections metadata
     * 2. GROUP BY active POI totals per collection (reused for completedQuests & questsProgress)
     * 3. GROUP BY visited active POIs per collection (reused for completedQuests & questsProgress)
     * 4. Single scalar summary query for (totalPoints, visitedPoints, photosCount, streak_days, longest_streak_days)
     */
    fun getStats(userId: String): StatsDto {
        Validation.requireUuid(userId, "userId")

        return transaction {
            // Query 1: Active collections
            val quests = Collections
                .select(Collections.id, Collections.title, Collections.color)
                .where { Collections.isActive eq true }
                .orderBy(Collections.orderIndex to SortOrder.ASC, Collections.id to SortOrder.ASC)
                .map { row ->
                    Triple(
                        row[Collections.id],
                        row[Collections.title],
                        row[Collections.color]
                    )
                }

            // Query 2: Total active POIs per collection (GROUP BY)
            val totalByQuest = QuestRepository.countActivePoisByCollection()

            // Query 3: Visited active POIs per collection (GROUP BY)
            val visitedExpr = Pois.id.count()
            val completedByQuest = UserPointProgress
                .innerJoin(CollectionPois, { UserPointProgress.pointId }, { CollectionPois.poiId })
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .select(CollectionPois.collectionId, visitedExpr)
                .where {
                    (UserPointProgress.userId eq userId) and
                        (UserPointProgress.visited eq true) and
                        (Pois.isActive eq true)
                }
                .groupBy(CollectionPois.collectionId)
                .associate {
                    it[CollectionPois.collectionId] to it[visitedExpr].toInt()
                }

            // Query 4: Combined scalar counts + streak info
            val summary = fetchSummaryCountsInTx(userId)

            val questsProgress = quests.map { (id, title, color) ->
                QuestProgressDto(
                    id = id,
                    title = title,
                    color = color,
                    total = totalByQuest[id] ?: 0,
                    completed = completedByQuest[id] ?: 0
                )
            }

            val completedQuests = questsProgress.count { it.total > 0 && it.completed >= it.total }

            StatsDto(
                completedQuests = completedQuests,
                totalQuests = quests.size,
                visitedPoints = summary.visitedPoints,
                totalPoints = summary.totalPoints,
                photosCount = summary.photosCount,
                questsProgress = questsProgress,
                streakDays = summary.streakDays,
                longestStreakDays = summary.longestStreakDays
            )
        }
    }

    private data class SummaryRow(
        val totalPoints: Int,
        val visitedPoints: Int,
        val photosCount: Int,
        val streakDays: Int,
        val longestStreakDays: Int
    )

    private fun fetchSummaryCountsInTx(userId: String): SummaryRow {
        val sql = """
            SELECT
                (SELECT COUNT(*) FROM poi WHERE is_active = TRUE) AS total_points,
                (SELECT COUNT(*) FROM user_point_progress upp
                    INNER JOIN poi p ON p.id = upp.point_id
                    WHERE upp.user_id = ? AND upp.visited = TRUE AND p.is_active = TRUE) AS visited_points,
                (SELECT COUNT(*) FROM user_photos WHERE user_id = ?) AS photos_count,
                COALESCE((SELECT streak_days FROM users WHERE id = ?), 1) AS streak_days,
                COALESCE((SELECT longest_streak_days FROM users WHERE id = ?), 1) AS longest_streak_days
        """.trimIndent()

        val conn = TransactionManager.current().connection
        val stmt = conn.prepareStatement(sql, false)
        try {
            stmt.fillParameters(
                listOf(
                    VarCharColumnType(36) to userId,
                    VarCharColumnType(36) to userId,
                    VarCharColumnType(36) to userId,
                    VarCharColumnType(36) to userId
                )
            )
            stmt.executeQuery().use { rs ->
                return if (rs.next()) {
                    SummaryRow(
                        totalPoints = rs.getInt("total_points"),
                        visitedPoints = rs.getInt("visited_points"),
                        photosCount = rs.getInt("photos_count"),
                        streakDays = rs.getInt("streak_days").coerceAtLeast(1),
                        longestStreakDays = rs.getInt("longest_streak_days").coerceAtLeast(1)
                    )
                } else {
                    SummaryRow(0, 0, 0, 1, 1)
                }
            }
        } finally {
            stmt.closeIfPossible()
        }
    }
}
