import algorithm.GeoCoordinate
import algorithm.TspAlgorithm
import algorithm.TspSolver
import com.google.gson.Gson
import com.google.gson.JsonObject
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import java.io.File
import java.util.Locale
import kotlin.test.*

class Phase4TspAndRoutesTest {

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
    fun `TSP solver guarantees exact le 2-opt le nearest neighbor on Voronezh subsets and benchmarks all 39 POIs`() {
        val pois = TestSupport.loadVoronezh39PoisFromV2()
        assertEquals(39, pois.size)

        val voronezhCenter = GeoCoordinate(51.6659, 39.2021)
        val allNodes = pois.map { it.toTspNode() }

        // 1. Full 39-POI benchmark (NN vs 2-opt; exact disabled above N=14)
        val fullBundle = TspSolver.optimizeAndCompare(
            nodes = allNodes,
            algorithm = TspAlgorithm.TWO_OPT,
            start = voronezhCenter
        )
        val fullNn = fullBundle.comparisons.first { it.algorithm == TspAlgorithm.NEAREST_NEIGHBOR.apiName }
        val full2Opt = fullBundle.comparisons.first { it.algorithm == TspAlgorithm.TWO_OPT.apiName }

        assertTrue(
            full2Opt.totalDistanceMeters <= fullNn.totalDistanceMeters + 1e-6,
            "2-opt (${full2Opt.totalDistanceMeters}) must be <= NN (${fullNn.totalDistanceMeters})"
        )
        assertTrue(full2Opt.totalDistanceMeters < fullBundle.originalDistanceMeters)
        assertEquals(2, fullBundle.comparisons.size, "Exact solver must be skipped when N=39 > 14")

        println("=== TSP BENCHMARK OVER 39 VORONEZH POIs (Start: Voronezh Center 51.6659, 39.2021) ===")
        println(
            String.format(
                Locale.US,
                "All 39 POIs: Original=%.1fm | NN=%.1fm (%.2fms) | 2-opt=%.1fm (%.2fms, -%.2f%% vs Orig, -%.2f%% vs NN)",
                fullBundle.originalDistanceMeters,
                fullNn.totalDistanceMeters,
                fullNn.computationTimeMs,
                full2Opt.totalDistanceMeters,
                full2Opt.computationTimeMs,
                TspSolver.improvementPercent(fullBundle.originalDistanceMeters, full2Opt.totalDistanceMeters),
                TspSolver.improvementPercent(fullNn.totalDistanceMeters, full2Opt.totalDistanceMeters)
            )
        )

        // 2. Per-collection benchmarks comparing NN vs 2-opt vs Exact Held-Karp (N <= 12)
        val byCollection = pois.groupBy { it.questId }
        for ((questId, items) in byCollection.entries.sortedByDescending { it.value.size }) {
            val nodes = items.sortedBy { it.orderIndex }.map { it.toTspNode() }
            val bundle = TspSolver.optimizeAndCompare(
                nodes = nodes,
                algorithm = TspAlgorithm.EXACT,
                start = voronezhCenter
            )
            val nn = bundle.comparisons.first { it.algorithm == TspAlgorithm.NEAREST_NEIGHBOR.apiName }
            val twoOpt = bundle.comparisons.first { it.algorithm == TspAlgorithm.TWO_OPT.apiName }
            val exact = bundle.comparisons.first { it.algorithm == TspAlgorithm.EXACT.apiName }

            assertEquals(nodes.size, exact.orderedNodes.size)
            assertEquals(nodes.map { it.id }.toSet(), exact.orderedNodes.map { it.id }.toSet())
            assertTrue(
                exact.totalDistanceMeters <= twoOpt.totalDistanceMeters + 1e-6,
                "Exact (${exact.totalDistanceMeters}) must be <= 2-opt (${twoOpt.totalDistanceMeters}) for $questId"
            )
            assertTrue(
                twoOpt.totalDistanceMeters <= nn.totalDistanceMeters + 1e-6,
                "2-opt (${twoOpt.totalDistanceMeters}) must be <= NN (${nn.totalDistanceMeters}) for $questId"
            )

            println(
                String.format(
                    Locale.US,
                    "Collection %-12s (N=%2d): Orig=%.1fm | NN=%.1fm (%.3fms) | 2-opt=%.1fm (%.3fms) | Exact=%.1fm (%.3fms)",
                    questId,
                    nodes.size,
                    bundle.originalDistanceMeters,
                    nn.totalDistanceMeters,
                    nn.computationTimeMs,
                    twoOpt.totalDistanceMeters,
                    twoOpt.computationTimeMs,
                    exact.totalDistanceMeters,
                    exact.computationTimeMs
                )
            )
        }

        // 3. Mixed 12-POI cross-city route (deliberately scrambled order)
        val mixed12 = listOf(
            pois.first { it.id == "park_4" },
            pois.first { it.id == "mus_5" },
            pois.first { it.id == "arch_5" },
            pois.first { it.id == "art_2" },
            pois.first { it.id == "park_7" },
            pois.first { it.id == "78e6bfea-d8ef-11f0-b4b0-d88083cf072b" },
            pois.first { it.id == "78e6c2c9-d8ef-11f0-b4b0-d88083cf072b" },
            pois.first { it.id == "arch_1" },
            pois.first { it.id == "mus_1" },
            pois.first { it.id == "art_4" },
            pois.first { it.id == "park_3" },
            pois.first { it.id == "bac197f5-d8f0-11f0-b4b0-d88083cf072b" }
        ).map { it.toTspNode() }

        val mixedBundle = TspSolver.optimizeAndCompare(
            nodes = mixed12,
            algorithm = TspAlgorithm.AUTO,
            start = voronezhCenter
        )
        val mixedNn = mixedBundle.comparisons.first { it.algorithm == TspAlgorithm.NEAREST_NEIGHBOR.apiName }
        val mixed2Opt = mixedBundle.comparisons.first { it.algorithm == TspAlgorithm.TWO_OPT.apiName }
        val mixedExact = mixedBundle.comparisons.first { it.algorithm == TspAlgorithm.EXACT.apiName }

        assertEquals(TspAlgorithm.EXACT.apiName, mixedBundle.selectedResult.algorithm)
        assertTrue(mixedExact.totalDistanceMeters <= mixed2Opt.totalDistanceMeters + 1e-6)
        assertTrue(mixed2Opt.totalDistanceMeters <= mixedNn.totalDistanceMeters + 1e-6)
        println(
            String.format(
                Locale.US,
                "Mixed 12-POI tour:        Orig=%.1fm | NN=%.1fm (%.3fms) | 2-opt=%.1fm (%.3fms) | Exact=%.1fm (%.3fms)",
                mixedBundle.originalDistanceMeters,
                mixedNn.totalDistanceMeters,
                mixedNn.computationTimeMs,
                mixed2Opt.totalDistanceMeters,
                mixed2Opt.computationTimeMs,
                mixedExact.totalDistanceMeters,
                mixedExact.computationTimeMs
            )
        )

        // Exact > 14 guard
        assertFailsWith<IllegalArgumentException> {
            TspSolver.solveExactHeldKarp(allNodes.take(15))
        }
    }

    @Test
    fun `routes optimize and saved routes CRUD endpoints work end to end`() {
        TestSupport.seedFullVoronezhDatasetInDb()
        val userId = TestSupport.seedUser("route_planner")
        val otherUserId = TestSupport.seedUser("other_planner")
        val token = Security.generateAccessToken(userId, UserRoles.USER)
        val otherToken = Security.generateAccessToken(otherUserId, UserRoles.USER)

        TestSupport.withTestApp(uploadDir) {
            // 1. Optimize route with exact Held-Karp + comparison metrics
            val optRes = client.post("/api/v1/routes/optimize") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "poiIds": ["park_4", "arch_5", "art_2", "mus_1", "park_1"],
                      "algorithm": "exact",
                      "startLatitude": 51.6659,
                      "startLongitude": 39.2021
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.OK, optRes.status)
            val optJson = gson.fromJson(optRes.bodyAsText(), JsonObject::class.java)
            assertTrue(optJson["success"].asBoolean)
            val optData = optJson["data"].asJsonObject
            assertEquals("exact", optData["algorithmUsed"].asString)
            assertEquals(5, optData["orderedPoiIds"].asJsonArray.size())
            assertEquals(3, optData["comparisons"].asJsonArray.size())
            val totalDist = optData["totalDistanceMeters"].asDouble
            assertTrue(totalDist > 0.0)

            // 2. Reject exact for > 14 POIs
            val manyIds = (1..12).map { "\"arch_$it\"" } + listOf("\"art_1\"", "\"art_2\"", "\"art_3\"")
            val tooLargeExact = client.post("/api/v1/routes/optimize") {
                contentType(ContentType.Application.Json)
                setBody("""{"poiIds":[${manyIds.joinToString(",")}],"algorithm":"exact"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, tooLargeExact.status)

            // 3. Save route to saved_routes
            val saveRes = client.post("/api/v1/routes") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "title": "Прогулка по центру",
                      "poiIds": ["park_1", "arch_5", "mus_1"],
                      "algorithm": "2-opt"
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.Created, saveRes.status)
            val savedJson = gson.fromJson(saveRes.bodyAsText(), JsonObject::class.java)
            val savedId = savedJson["data"].asJsonObject["id"].asString
            assertTrue(savedJson["data"].asJsonObject["totalDistanceMeters"].asDouble > 0.0)

            // 4. List saved routes (isolated per user)
            val listRes = client.get("/api/v1/routes") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, listRes.status)
            val listJson = gson.fromJson(listRes.bodyAsText(), JsonObject::class.java)
            assertEquals(1, listJson["data"].asJsonArray.size())

            val otherListRes = client.get("/api/v1/routes") {
                header(HttpHeaders.Authorization, "Bearer $otherToken")
            }
            assertEquals(0, gson.fromJson(otherListRes.bodyAsText(), JsonObject::class.java)["data"].asJsonArray.size())

            // 5. Other user cannot delete my route (404), owner deletes (200)
            val otherDelete = client.delete("/api/v1/routes/$savedId") {
                header(HttpHeaders.Authorization, "Bearer $otherToken")
            }
            assertEquals(HttpStatusCode.NotFound, otherDelete.status)

            val ownerDelete = client.delete("/api/v1/routes/$savedId") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, ownerDelete.status)
        }
    }
}
