import config.AppConfig
import config.ResourceNotFoundException
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import repository.*
import java.io.File
import java.util.UUID
import kotlin.test.*

class PointAndQueryOptimizationTest {

    private lateinit var uploadDir: File

    @BeforeTest
    fun setUp() {
        uploadDir = TestSupport.initTestEnvironment()
    }

    @AfterTest
    fun tearDown() {
        uploadDir.deleteRecursively()
    }

    @Test
    fun `point image urls never duplicate uploads prefix`() {
        TestSupport.seedCollection("architecture", "Архитектура", orderIndex = 1)
        TestSupport.seedPoi("arch_1", "architecture", "Legacy prefix", imageUrl = "uploads/points/bridge.jpg", orderIndex = 0)
        TestSupport.seedPoi("arch_2", "architecture", "Clean prefix", imageUrl = "points/uspenskiy.jpg", orderIndex = 1)
        TestSupport.seedPoi("arch_3", "architecture", "Leading slash", imageUrl = "/uploads/points/museum.jpg", orderIndex = 2)

        val points = PointRepository.getPoints("architecture", null)
        assertEquals(3, points.size)

        assertEquals("points/bridge.jpg", points[0].imageUrl)
        assertEquals("http://localhost:8080/uploads/points/bridge.jpg", points[0].imageFullUrl)
        assertFalse(points[0].imageFullUrl!!.contains("/uploads/uploads/"))

        assertEquals("points/uspenskiy.jpg", points[1].imageUrl)
        assertEquals("http://localhost:8080/uploads/points/uspenskiy.jpg", points[1].imageFullUrl)

        assertEquals("points/museum.jpg", points[2].imageUrl)
        assertEquals("http://localhost:8080/uploads/points/museum.jpg", points[2].imageFullUrl)

        // Direct helper checks
        assertEquals("https://cdn.example.com/a.jpg", AppConfig.buildUploadUrl("https://cdn.example.com/a.jpg"))
        assertNull(AppConfig.buildUploadUrl(null))
        assertNull(AppConfig.buildUploadUrl("   "))
    }

    @Test
    fun `point visited toggle and upsert update user_point_progress and user_quest_progress atomically`() {
        val userId = TestSupport.seedUser("explorer_user")
        TestSupport.seedCollection("parks", "Парки и скверы", orderIndex = 1)
        val uuidPoi = UUID.randomUUID().toString()
        TestSupport.seedPoi("park_1", "parks", "Кольцовский сквер", pointsReward = 15, orderIndex = 0)
        TestSupport.seedPoi(uuidPoi, "parks", "Петровский сквер", pointsReward = 20, orderIndex = 1)

        // First toggle inserts both user_point_progress AND user_quest_progress even if quest wasn't selected yet
        assertTrue(PointRepository.togglePointVisited(userId, "park_1"))

        val progressAfterFirst = transaction {
            UserQuestProgress.selectAll()
                .where { (UserQuestProgress.userId eq userId) and (UserQuestProgress.questId eq "parks") }
                .single()
        }
        assertEquals(1, progressAfterFirst[UserQuestProgress.completedPoints])
        assertEquals(15, progressAfterFirst[UserQuestProgress.totalPointsEarned])
        assertNull(progressAfterFirst[UserQuestProgress.completedAt])

        // Idempotent setPointVisited(true) does not fail or double count
        assertTrue(PointRepository.setPointVisited(userId, "park_1", true))
        assertTrue(PointRepository.setPointVisited(userId, uuidPoi, true))

        val progressAfterAll = transaction {
            UserQuestProgress.selectAll()
                .where { (UserQuestProgress.userId eq userId) and (UserQuestProgress.questId eq "parks") }
                .single()
        }
        assertEquals(2, progressAfterAll[UserQuestProgress.completedPoints])
        assertEquals(35, progressAfterAll[UserQuestProgress.totalPointsEarned])
        assertNotNull(progressAfterAll[UserQuestProgress.completedAt])

        // Toggling back to unvisited clears completedAt and decrements counts
        assertFalse(PointRepository.togglePointVisited(userId, uuidPoi))
        val progressAfterUnvisit = transaction {
            UserQuestProgress.selectAll()
                .where { (UserQuestProgress.userId eq userId) and (UserQuestProgress.questId eq "parks") }
                .single()
        }
        assertEquals(1, progressAfterUnvisit[UserQuestProgress.completedPoints])
        assertEquals(15, progressAfterUnvisit[UserQuestProgress.totalPointsEarned])
        assertNull(progressAfterUnvisit[UserQuestProgress.completedAt])

        // Non-existent point raises 404
        assertFailsWith<ResourceNotFoundException> {
            PointRepository.togglePointVisited(userId, UUID.randomUUID().toString())
        }
    }

    @Test
    fun `stats and quests repositories use batched GROUP BY queries without N+1`() {
        val userId = TestSupport.seedUser("perf_user")

        // Seed 8 collections with 2 POIs each (16 POIs total)
        for (i in 1..8) {
            val cid = "collection_$i"
            TestSupport.seedCollection(cid, "Collection $i", orderIndex = i)
            val p1 = UUID.randomUUID().toString()
            val p2 = UUID.randomUUID().toString()
            TestSupport.seedPoi(p1, cid, "POI $i-1", pointsReward = 10, orderIndex = 0)
            TestSupport.seedPoi(p2, cid, "POI $i-2", pointsReward = 10, orderIndex = 1)
            if (i <= 5) {
                QuestRepository.toggleQuest(userId, cid)
            }
            if (i == 1) {
                PointRepository.setPointVisited(userId, p1, true)
                PointRepository.setPointVisited(userId, p2, true)
            } else if (i == 2) {
                PointRepository.setPointVisited(userId, p1, true)
            }
        }

        // getAllQuests: O(1) <= 3 queries for 8 collections (baseline N+1 would be 2 + 8 = 10 queries)
        val (allQuests, allQuestsQueries) = TestSupport.countSqlStatements {
            QuestRepository.getAllQuests(userId)
        }
        assertEquals(8, allQuests.size)
        assertTrue(allQuests.all { it.totalPoints == 2 })
        assertTrue(allQuestsQueries <= 3, "Expected <= 3 SQL queries for getAllQuests, got $allQuestsQueries")

        // getSelectedQuests: O(1) <= 2 queries for 5 selected collections (baseline N+1 would be 1 + 5 = 6)
        val (selectedQuests, selectedQueries) = TestSupport.countSqlStatements {
            QuestRepository.getSelectedQuests(userId)
        }
        assertEquals(5, selectedQuests.size)
        assertTrue(selectedQuests.all { it.totalPoints == 2 })
        assertTrue(selectedQueries <= 2, "Expected <= 2 SQL queries for getSelectedQuests, got $selectedQueries")

        // getStats: <= 4 queries (baseline was 9 queries)
        val (stats, statsQueries) = TestSupport.countSqlStatements {
            StatsRepository.getStats(userId)
        }
        assertEquals(8, stats.totalQuests)
        assertEquals(1, stats.completedQuests)
        assertEquals(16, stats.totalPoints)
        assertEquals(3, stats.visitedPoints)
        assertEquals(0, stats.photosCount)
        assertEquals(8, stats.questsProgress.size)
        assertTrue(statsQueries <= 4, "Expected <= 4 SQL queries for getStats, got $statsQueries")
    }
}
