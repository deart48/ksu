package repository

import config.ResourceNotFoundException
import config.Validation
import dto.QuestDto
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

object Collections : Table("collections") {
    val id = varchar("id", 50)
    val title = varchar("title", 100)
    val description = text("description").nullable()
    val imageUrl = varchar("image_url", 255).nullable()
    val iconUrl = varchar("icon_url", 255).nullable()
    val color = varchar("color", 7).default("#FFD54F")
    val difficulty = varchar("difficulty", 10).default("medium")
    val estimatedTimeMinutes = integer("estimated_time_minutes").default(60)
    val orderIndex = integer("order_index").default(0)
    val isQuest = bool("is_quest").default(true)
    val isActive = bool("is_active").default(true)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object UserQuestProgress : Table("user_quest_progress") {
    val userId = varchar("user_id", 36)
    val questId = varchar("quest_id", 50)
    val isSelected = bool("is_selected").default(false)
    val isEnabled = bool("is_enabled").default(false)
    val completedPoints = integer("completed_points").default(0)
    val totalPointsEarned = integer("total_points_earned").default(0)
    val startedAt = datetime("started_at").nullable()
    val completedAt = datetime("completed_at").nullable()
    val lastActivityAt = datetime("last_activity_at").nullable()

    override val primaryKey = PrimaryKey(userId, questId)
}

object QuestRepository {

    /**
     * Fetches all active collections/quests in O(1) SQL queries (2 anonymous / 3 authenticated)
     * using a single GROUP BY batch query for POI counts instead of N+1.
     */
    fun getAllQuests(userId: String?): List<QuestDto> {
        if (userId != null) {
            Validation.requireUuid(userId, "userId")
        }
        return transaction {
            val allCollections = Collections
                .selectAll()
                .where { Collections.isActive eq true }
                .orderBy(Collections.orderIndex to SortOrder.ASC, Collections.id to SortOrder.ASC)
                .toList()

            if (allCollections.isEmpty()) {
                return@transaction emptyList()
            }

            val totalPointsByCollection = countActivePoisByCollection()

            val userProgress = if (userId != null) {
                UserQuestProgress
                    .selectAll()
                    .where { UserQuestProgress.userId eq userId }
                    .associate {
                        it[UserQuestProgress.questId] to Triple(
                            it[UserQuestProgress.isSelected],
                            it[UserQuestProgress.isEnabled],
                            it[UserQuestProgress.completedPoints]
                        )
                    }
            } else {
                emptyMap()
            }

            allCollections.map { row ->
                val collectionId = row[Collections.id]
                val progress = userProgress[collectionId]
                QuestDto(
                    id = collectionId,
                    title = row[Collections.title],
                    description = row[Collections.description],
                    imageUrl = row[Collections.imageUrl],
                    iconUrl = row[Collections.iconUrl],
                    color = row[Collections.color],
                    difficulty = row[Collections.difficulty],
                    estimatedTimeMinutes = row[Collections.estimatedTimeMinutes],
                    orderIndex = row[Collections.orderIndex],
                    isSelected = if (progress?.first == true) 1 else 0,
                    isEnabled = if (progress?.second == true) 1 else 0,
                    totalPoints = totalPointsByCollection[collectionId] ?: 0,
                    completedPoints = progress?.third ?: 0
                )
            }
        }
    }

    /**
     * Fetches selected quests in at most 2 SQL queries using a batched GROUP BY count.
     */
    fun getSelectedQuests(userId: String): List<QuestDto> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            val selectedRows = Collections
                .innerJoin(UserQuestProgress, { Collections.id }, { UserQuestProgress.questId })
                .selectAll()
                .where {
                    (UserQuestProgress.userId eq userId) and
                        (UserQuestProgress.isSelected eq true) and
                        (Collections.isActive eq true)
                }
                .orderBy(Collections.orderIndex to SortOrder.ASC, Collections.id to SortOrder.ASC)
                .toList()

            if (selectedRows.isEmpty()) {
                return@transaction emptyList()
            }

            val selectedIds = selectedRows.map { it[Collections.id] }
            val totalPointsByCollection = countActivePoisByCollection(selectedIds)

            selectedRows.map { row ->
                val collectionId = row[Collections.id]
                QuestDto(
                    id = collectionId,
                    title = row[Collections.title],
                    description = row[Collections.description],
                    imageUrl = row[Collections.imageUrl],
                    iconUrl = row[Collections.iconUrl],
                    color = row[Collections.color],
                    difficulty = row[Collections.difficulty],
                    estimatedTimeMinutes = row[Collections.estimatedTimeMinutes],
                    orderIndex = row[Collections.orderIndex],
                    isSelected = 1,
                    isEnabled = if (row[UserQuestProgress.isEnabled]) 1 else 0,
                    totalPoints = totalPointsByCollection[collectionId] ?: 0,
                    completedPoints = row[UserQuestProgress.completedPoints]
                )
            }
        }
    }

    fun toggleQuest(userId: String, questId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requireCollectionId(questId, "questId")

        return transaction {
            val exists = Collections
                .select(Collections.id)
                .where { (Collections.id eq questId) and (Collections.isActive eq true) }
                .any()
            if (!exists) {
                throw ResourceNotFoundException("Quest '$questId' not found")
            }

            val existing = UserQuestProgress
                .selectAll()
                .where {
                    (UserQuestProgress.userId eq userId) and
                        (UserQuestProgress.questId eq questId)
                }
                .singleOrNull()

            val now = LocalDateTime.now()
            if (existing != null) {
                val newSelected = !existing[UserQuestProgress.isSelected]
                UserQuestProgress.update({
                    (UserQuestProgress.userId eq userId) and
                        (UserQuestProgress.questId eq questId)
                }) {
                    it[isSelected] = newSelected
                    it[isEnabled] = false
                    it[lastActivityAt] = now
                }
            } else {
                UserQuestProgress.insert {
                    it[UserQuestProgress.userId] = userId
                    it[UserQuestProgress.questId] = questId
                    it[isSelected] = true
                    it[isEnabled] = false
                    it[completedPoints] = 0
                    it[totalPointsEarned] = 0
                    it[startedAt] = now
                    it[lastActivityAt] = now
                }
            }
            true
        }
    }

    fun setQuestEnabled(userId: String, questId: String, enabled: Boolean): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requireCollectionId(questId, "questId")

        return transaction {
            val updated = UserQuestProgress.update({
                (UserQuestProgress.userId eq userId) and
                    (UserQuestProgress.questId eq questId)
            }) {
                it[isEnabled] = enabled
                it[lastActivityAt] = LocalDateTime.now()
            }
            updated > 0
        }
    }

    internal fun countActivePoisByCollection(collectionIds: List<String>? = null): Map<String, Int> {
        val countExpr = Pois.id.count()
        val query = CollectionPois
            .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
            .select(CollectionPois.collectionId, countExpr)
            .where {
                val active = Pois.isActive eq true
                if (collectionIds != null) {
                    active and (CollectionPois.collectionId inList collectionIds)
                } else {
                    active
                }
            }
            .groupBy(CollectionPois.collectionId)

        return query.associate {
            it[CollectionPois.collectionId] to it[countExpr].toInt()
        }
    }
}
