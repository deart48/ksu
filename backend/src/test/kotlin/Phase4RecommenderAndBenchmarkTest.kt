import algorithm.HybridRecommender
import algorithm.SyntheticRecommenderEvaluator
import com.google.gson.Gson
import com.google.gson.JsonObject
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import repository.PointRepository
import repository.RecommenderRepository
import java.io.File
import java.util.Locale
import kotlin.test.*

class Phase4RecommenderAndBenchmarkTest {

    private val gson = Gson()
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
    fun `synthetic 39-POI recommender benchmark evaluates Content CF and Switching Hybrid precision at k`() {
        val pois = TestSupport.loadVoronezh39PoisFromV2().map { it.toPoiFeature() }
        assertEquals(39, pois.size)

        val report = SyntheticRecommenderEvaluator.evaluateOnPois(
            pois = pois,
            warmUsersCount = 50,
            coldStartUsersCount = 10
        )

        println("=== RECOMMENDER PRECISION@K BENCHMARK OVER 39 VORONEZH POIs ===")
        println("Users: warm=${report.warmUsersCount}, cold-start=${report.coldStartUsersCount}, train interactions=${report.totalInteractions}")
        for (m in listOf(report.contentOnly, report.cfOnly, report.switchingHybrid)) {
            println(
                String.format(
                    Locale.US,
                    "%-24s | Overall P@5=%.4f P@10=%.4f | Warm P@5=%.4f P@10=%.4f | Cold P@5=%.4f P@10=%.4f",
                    m.strategyName,
                    m.precisionAt5,
                    m.precisionAt10,
                    m.warmPrecisionAt5,
                    m.warmPrecisionAt10,
                    m.coldPrecisionAt5,
                    m.coldPrecisionAt10
                )
            )
        }

        // Switching hybrid must match Content-Based on cold-start (beating CF-only) and achieve strong overall precision
        assertEquals(report.contentOnly.coldPrecisionAt5, report.switchingHybrid.coldPrecisionAt5, 1e-4)
        assertTrue(
            report.switchingHybrid.coldPrecisionAt5 > report.cfOnly.coldPrecisionAt5,
            "Switching hybrid must outperform CF-only on cold-start users"
        )
        assertTrue(
            report.switchingHybrid.warmPrecisionAt5 >= report.contentOnly.warmPrecisionAt5,
            "Switching hybrid warm P@5 (${report.switchingHybrid.warmPrecisionAt5}) should be >= Content-Only (${report.contentOnly.warmPrecisionAt5})"
        )
        assertTrue(
            report.switchingHybrid.precisionAt5 > report.cfOnly.precisionAt5 &&
                report.switchingHybrid.precisionAt5 >= report.contentOnly.precisionAt5,
            "Overall Switching Hybrid P@5 (${report.switchingHybrid.precisionAt5}) should beat CF-only (${report.cfOnly.precisionAt5}) and >= Content-Only (${report.contentOnly.precisionAt5})"
        )
    }

    @Test
    fun `switching hybrid falls back to content-based on sparse data and switches to HYBRID_CF once threshold met`() {
        val pois = TestSupport.seedFullVoronezhDatasetInDb()
        val targetUserId = TestSupport.seedUser("target_explorer")
        val targetToken = Security.generateAccessToken(targetUserId, UserRoles.USER)

        // Cold-start user selects interests via API -> feed uses CONTENT_BASED_FALLBACK
        TestSupport.withTestApp(uploadDir) {
            val tagsRes = client.get("/api/v1/tags")
            assertEquals(HttpStatusCode.OK, tagsRes.status)
            assertEquals(6, gson.fromJson(tagsRes.bodyAsText(), JsonObject::class.java)["data"].asJsonArray.size())

            val putInterests = client.put("/api/v1/profile/interests") {
                header(HttpHeaders.Authorization, "Bearer $targetToken")
                contentType(ContentType.Application.Json)
                setBody("""{"tagIds":["architecture","literature"]}""")
            }
            assertEquals(HttpStatusCode.OK, putInterests.status)

            val getInterests = client.get("/api/v1/profile/interests") {
                header(HttpHeaders.Authorization, "Bearer $targetToken")
            }
            assertEquals(HttpStatusCode.OK, getInterests.status)
            assertTrue(gson.fromJson(getInterests.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["hasCompletedOnboarding"].asBoolean)

            // Record POI view
            val viewRes = client.post("/api/v1/poi/arch_1/view") {
                header(HttpHeaders.Authorization, "Bearer $targetToken")
            }
            assertEquals(HttpStatusCode.Created, viewRes.status)

            // Sparse DB -> CONTENT_BASED_FALLBACK
            val coldFeed = client.get("/api/v1/feed?lat=51.6659&lon=39.2021&limit=10") {
                header(HttpHeaders.Authorization, "Bearer $targetToken")
            }
            assertEquals(HttpStatusCode.OK, coldFeed.status)
            val coldData = gson.fromJson(coldFeed.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(HybridRecommender.STRATEGY_CONTENT_FALLBACK, coldData["strategy"].asString)
            assertFalse(coldData["switchingThresholdMet"].asBoolean)
            val topTags = coldData["items"].asJsonArray.first().asJsonObject["tags"].asJsonArray.map { it.asString }
            assertTrue(topTags.any { it == "architecture" || it == "literature" })
        }

        // Seed collaborative neighborhood (>= 5 users, >= 20 interactions, target user >= 5 interactions)
        val archPois = pois.filter { it.questId == "architecture" }.take(6).map { it.id }
        val peerIds = (1..5).map { TestSupport.seedUser("cf_peer_$it") }
        for (peerId in peerIds) {
            for (pid in archPois) {
                PointRepository.setPointVisited(peerId, pid, true)
                PointRepository.ratePoint(peerId, pid, 5, null)
            }
        }
        // Target user rates/visits 5 overlapping POIs
        for (pid in archPois.take(5)) {
            PointRepository.setPointVisited(targetUserId, pid, true)
            PointRepository.ratePoint(targetUserId, pid, 5, null)
        }

        val warmFeed = RecommenderRepository.getFeed(
            userId = targetUserId,
            latitude = 51.6659,
            longitude = 39.2021,
            limit = 10
        )
        assertEquals(HybridRecommender.STRATEGY_HYBRID_CF, warmFeed.strategy)
        assertTrue(warmFeed.switchingThresholdMet)
        assertTrue(warmFeed.items.any { it.cfScore != null })
    }
}
