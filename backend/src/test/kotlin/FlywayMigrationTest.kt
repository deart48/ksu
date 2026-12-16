import config.DataBase
import kotlin.test.*

class FlywayMigrationTest {

    private fun readResource(path: String): String {
        val stream = this::class.java.classLoader.getResourceAsStream(path)
            ?: fail("Missing classpath resource: $path")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun `V1 migration defines PostgreSQL PostGIS hybrid schema without MySQLisms`() {
        val v1 = readResource("db/migration/V1__init_postgres_postgis.sql")

        assertTrue(v1.contains("CREATE EXTENSION IF NOT EXISTS postgis;"))
        assertTrue(v1.contains("geography(Point, 4326) NOT NULL"))
        assertTrue(v1.contains("USING GIST (location)"))
        assertTrue(v1.contains("visit_duration_min INTEGER"))
        assertTrue(v1.contains("role VARCHAR(20) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN'))"))

        val expectedTables = listOf(
            "users",
            "user_sessions",
            "password_reset_tokens",
            "collections",
            "poi",
            "collection_poi",
            "tags",
            "poi_tags",
            "user_interests",
            "poi_views",
            "favorites",
            "saved_routes",
            "user_point_progress",
            "user_quest_progress",
            "user_photos",
            "achievements",
            "user_achievements"
        )
        for (table in expectedTables) {
            assertTrue(
                v1.contains(Regex("CREATE TABLE\\s+$table\\s*\\(")),
                "V1 migration must create table '$table'"
            )
        }

        // Strip SQL line comments before scanning executable DDL for MySQL-only constructs
        val ddlWithoutComments = v1.lines()
            .filterNot { it.trimStart().startsWith("--") }
            .joinToString("\n")

        // Ensure MySQL-only constructs and buggy ON UPDATE on expires_at are absent
        val forbiddenPatterns = listOf(
            "tinyint",
            "ENGINE=InnoDB",
            "ON UPDATE current_timestamp",
            "DELIMITER",
            "sp_visit_point",
            "sp_update_quest_progress",
            "v_leaderboard",
            "v_quest_stats",
            "v_user_full_stats"
        )
        for (forbidden in forbiddenPatterns) {
            assertFalse(
                ddlWithoutComments.contains(forbidden, ignoreCase = true),
                "V1 migration DDL must not contain MySQL-specific token '$forbidden'"
            )
        }
    }

    @Test
    fun `V2 seed contains all 39 Voronezh POIs 6 collections 10 achievements and valid PostGIS points`() {
        val v2 = readResource("db/migration/V2__seed_voronezh_data.sql")

        // Every POI must construct a WGS84 geography point with Voronezh longitude (39.x) first, latitude (51.x) second
        val postgisPoints = Regex(
            """ST_SetSRID\(ST_MakePoint\((39\.\d+),\s*(51\.\d+)\),\s*4326\)::geography"""
        ).findAll(v2).toList()
        assertEquals(39, postgisPoints.size, "Expected exactly 39 PostGIS geography points for Voronezh POIs")

        // Verify 6 collections
        val collectionsBlock = v2.substringAfter("INSERT INTO collections").substringBefore(";")
        val collectionRows = Regex("""^\('[a-z_]+',""", RegexOption.MULTILINE).findAll(collectionsBlock).count()
        assertEquals(6, collectionRows, "Expected exactly 6 seeded collections")

        // Verify 39 collection_poi links
        val linksBlock = v2.substringAfter("INSERT INTO collection_poi").substringBefore(";")
        val linkRows = Regex("""^\('[a-z_]+',\s*'[^']+',\s*\d+\)""", RegexOption.MULTILINE).findAll(linksBlock).count()
        assertEquals(39, linkRows, "Expected exactly 39 collection_poi mappings")

        // Verify 10 achievements
        val achBlock = v2.substringAfter("INSERT INTO achievements").substringBefore(";")
        val achRows = Regex("""^\('[a-z_]+',""", RegexOption.MULTILINE).findAll(achBlock).count()
        assertEquals(10, achRows, "Expected exactly 10 seeded achievements")

        // No MySQL-escaped quotes or double uploads/ prefix in seed
        assertFalse(v2.contains("\\\""), "PostgreSQL seed must not contain MySQL-escaped \\\" quotes")
        assertFalse(v2.contains("'uploads/points/"), "Seed image_url should be normalized to 'points/...'")
    }

    @Test
    fun `V3 migration adds Phase 4 tables columns and DESIGN md quest colors`() {
        val v3 = readResource("db/migration/V3__phase4_features.sql")
        assertTrue(v3.contains("CREATE TABLE geo_anomalies"))
        assertTrue(v3.contains("CREATE TABLE photo_likes"))
        assertTrue(v3.contains("check_in_latitude"))
        assertTrue(v3.contains("streak_days"))
        assertTrue(v3.contains("'#DDA8FF'"))
        assertTrue(v3.contains("'#FFD188'"))
        assertTrue(v3.contains("'#A8FFA6'"))
        assertTrue(v3.contains("'#4B0082'"))
    }

    @Test
    fun `Flyway migrations V1 and V2 execute cleanly on real PostgreSQL PostGIS when TEST_DB_URL is set`() {
        val dbUrl = System.getenv("TEST_DB_URL") ?: return
        val dbUser = System.getenv("TEST_DB_USER") ?: "postgres"
        val dbPassword = System.getenv("TEST_DB_PASSWORD") ?: "postgres"

        val ds = DataBase.createHikariDataSource(dbUrl, dbUser, dbPassword, maxPoolSize = 4)
        try {
            val flyway = org.flywaydb.core.Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load()

            flyway.clean()
            val result = flyway.migrate()
            assertEquals(3, result.migrationsExecuted)

            ds.connection.use { conn ->
                fun queryInt(sql: String): Int =
                    conn.createStatement().use { st ->
                        st.executeQuery(sql).use { rs ->
                            assertTrue(rs.next())
                            rs.getInt(1)
                        }
                    }

                assertEquals(39, queryInt("SELECT COUNT(*) FROM poi"))
                assertEquals(6, queryInt("SELECT COUNT(*) FROM collections"))
                assertEquals(39, queryInt("SELECT COUNT(*) FROM collection_poi"))
                assertEquals(10, queryInt("SELECT COUNT(*) FROM achievements"))
                assertTrue(
                    queryInt(
                        """
                        SELECT COUNT(*) FROM poi
                        WHERE ST_DWithin(
                            location,
                            ST_SetSRID(ST_MakePoint(39.2021, 51.6659), 4326)::geography,
                            5000
                        )
                        """.trimIndent()
                    ) > 10,
                    "PostGIS ST_DWithin around Voronezh center should match >10 POIs"
                )
                assertEquals(
                    1,
                    queryInt("SELECT COUNT(*) FROM pg_indexes WHERE tablename = 'poi' AND indexname = 'idx_poi_location_gist'")
                )
            }

            // Verify AdminRepository PostGIS location INSERT + UPDATE against real PostgreSQL + PostGIS
            DataBase.connectDataSource(ds)
            val createdPoi = repository.AdminRepository.createPoi(
                dto.AdminUpsertPoiRequest(
                    title = "PostGIS Test Point",
                    description = "Verifies geography(Point, 4326) insert and update",
                    latitude = 51.6659,
                    longitude = 39.2021,
                    visitDurationMin = 25,
                    pointsReward = 15,
                    tagIds = listOf("parks")
                )
            )
            assertEquals(25, createdPoi.visitDurationMin)
            val updatedPoi = repository.AdminRepository.updatePoi(
                createdPoi.id,
                dto.AdminUpsertPoiRequest(
                    title = "PostGIS Test Point Updated",
                    description = "Updated geography(Point, 4326)",
                    latitude = 51.6700,
                    longitude = 39.2050,
                    visitDurationMin = 40,
                    pointsReward = 20,
                    tagIds = listOf("parks")
                )
            )
            assertEquals(40, updatedPoi.visitDurationMin)
            repository.AdminRepository.deletePoi(createdPoi.id, soft = false)
        } finally {
            ds.close()
        }
    }
}
