import algorithm.PoiFeature
import algorithm.TspNode
import config.AppConfig
import config.UserRoles
import io.ktor.server.config.*
import io.ktor.server.testing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.statements.StatementContext
import org.jetbrains.exposed.sql.statements.StatementInterceptor
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import repository.*
import java.io.File
import java.math.BigDecimal
import java.nio.file.Files
import java.time.LocalDateTime
import java.util.UUID

object TestSupport {
    const val TEST_JWT_SECRET = "test-jwt-secret-key-with-at-least-32-bytes-123456"
    const val TEST_JWT_ISSUER = "myvoronesh-test-api"
    const val TEST_JWT_AUDIENCE = "myvoronesh-test-clients"

    // Minimal valid 1x1 PNG image (67 bytes)
    val VALID_PNG_BYTES: ByteArray = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(),
        0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
        0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00,
        0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(),
        0x42, 0x60, 0x82.toByte()
    )

    fun initTestEnvironment(): File {
        val dbName = "ksu_test_${UUID.randomUUID().toString().replace("-", "")}"
        Database.connect(
            url = "jdbc:h2:mem:$dbName;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
            driver = "org.h2.Driver",
            user = "sa",
            password = ""
        )

        transaction {
            SchemaUtils.create(
                Users,
                UserSessions,
                PasswordResetTokens,
                Collections,
                Pois,
                CollectionPois,
                Tags,
                PoiTags,
                UserInterests,
                PoiViews,
                Favorites,
                SavedRoutes,
                UserPointProgress,
                UserQuestProgress,
                UserPhotos,
                PhotoLikes,
                Achievements,
                UserAchievements,
                GeoAnomalies
            )
        }

        val uploadDir = Files.createTempDirectory("ksu-uploads-test-").toFile()
        AppConfig.baseUrl = "http://localhost:8080"
        AppConfig.uploadDir = uploadDir.canonicalPath
        AppConfig.maxPhotoSizeBytes = 10L * 1024 * 1024
        AppConfig.maxAvatarSizeBytes = 5L * 1024 * 1024
        AppConfig.jwtSecret = TEST_JWT_SECRET
        AppConfig.jwtIssuer = TEST_JWT_ISSUER
        AppConfig.jwtAudience = TEST_JWT_AUDIENCE
        AppConfig.jwtAccessTtlMinutes = 15L
        AppConfig.jwtRefreshTtlDays = 30L
        AppConfig.storageBackend = "local"
        AppConfig.s3Endpoint = null
        AppConfig.s3AccessKey = null
        AppConfig.s3SecretKey = null
        AppConfig.corsAllowedOrigins = emptyList()
        storage.ObjectStorageProvider.resetToLocal()
        return uploadDir
    }

    fun testAppConfig(uploadDir: File): MapApplicationConfig = MapApplicationConfig(
        "app.baseUrl" to "http://localhost:8080",
        "app.uploadDir" to uploadDir.canonicalPath,
        "app.maxPhotoSizeBytes" to AppConfig.maxPhotoSizeBytes.toString(),
        "app.maxAvatarSizeBytes" to AppConfig.maxAvatarSizeBytes.toString(),
        "jwt.secret" to TEST_JWT_SECRET,
        "jwt.issuer" to TEST_JWT_ISSUER,
        "jwt.audience" to TEST_JWT_AUDIENCE,
        "jwt.realm" to "MyVoronesh Test",
        "jwt.accessTtlMin" to "15",
        "jwt.refreshTtlDays" to "30"
    )

    fun withTestApp(uploadDir: File, block: suspend ApplicationTestBuilder.() -> Unit) {
        testApplication {
            environment {
                config = testAppConfig(uploadDir)
            }
            application {
                configureApplication(initDatabase = false)
            }
            block()
        }
    }

    fun seedUser(
        login: String,
        password: String = "secret123",
        role: String = UserRoles.USER,
        id: String = UUID.randomUUID().toString(),
        email: String? = null
    ): String {
        val now = LocalDateTime.now()
        transaction {
            Users.insert {
                it[Users.id] = id
                it[Users.login] = login
                it[Users.passwordHash] = BCrypt.hashpw(password, BCrypt.gensalt())
                it[Users.email] = email
                it[Users.name] = login
                it[Users.role] = role
                it[Users.isActive] = true
                it[Users.streakDays] = 1
                it[Users.longestStreakDays] = 1
                it[Users.lastStreakDate] = now.toLocalDate()
                it[Users.createdAt] = now
                it[Users.updatedAt] = now
            }
        }
        return id
    }

    fun seedCollection(
        id: String,
        title: String,
        orderIndex: Int = 0,
        color: String = "#FFD54F"
    ) {
        transaction {
            Collections.insert {
                it[Collections.id] = id
                it[Collections.title] = title
                it[Collections.description] = "Description for $title"
                it[Collections.color] = color
                it[Collections.difficulty] = "medium"
                it[Collections.estimatedTimeMinutes] = 60
                it[Collections.orderIndex] = orderIndex
                it[Collections.isQuest] = true
                it[Collections.isActive] = true
            }
        }
    }

    fun seedPoi(
        id: String,
        collectionId: String,
        title: String,
        imageUrl: String? = "points/sample.jpg",
        pointsReward: Int = 15,
        orderIndex: Int = 0,
        latitude: Double = 51.6659,
        longitude: Double = 39.2021
    ) {
        transaction {
            Pois.insert {
                it[Pois.id] = id
                it[Pois.title] = title
                it[Pois.description] = "Description for $title"
                it[Pois.shortDescription] = "Short $title"
                it[Pois.latitude] = BigDecimal.valueOf(latitude)
                it[Pois.longitude] = BigDecimal.valueOf(longitude)
                it[Pois.address] = "Воронеж"
                it[Pois.imageUrl] = imageUrl
                it[Pois.visitDurationMin] = 30
                it[Pois.pointsReward] = pointsReward
                it[Pois.isActive] = true
            }
            CollectionPois.insert {
                it[CollectionPois.collectionId] = collectionId
                it[CollectionPois.poiId] = id
                it[CollectionPois.orderIndex] = orderIndex
            }
        }
    }

    data class SeededPoiRecord(
        val id: String,
        val questId: String,
        val title: String,
        val latitude: Double,
        val longitude: Double,
        val pointsReward: Int,
        val orderIndex: Int
    ) {
        fun toTspNode(): TspNode = TspNode(id = id, title = title, latitude = latitude, longitude = longitude)
        fun toPoiFeature(): PoiFeature = PoiFeature(
            id = id,
            title = title,
            questId = questId,
            latitude = latitude,
            longitude = longitude,
            pointsReward = pointsReward,
            tags = setOf(questId)
        )
    }

    /**
     * Parses all 39 real Voronezh POIs and 6 collections directly from `V2__seed_voronezh_data.sql`
     * so algorithm benchmarks and integration tests use the exact production dataset.
     */
    fun loadVoronezh39PoisFromV2(): List<SeededPoiRecord> {
        val v2 = this::class.java.classLoader
            .getResourceAsStream("db/migration/V2__seed_voronezh_data.sql")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Missing db/migration/V2__seed_voronezh_data.sql")

        val linksBlock = v2.substringAfter("INSERT INTO collection_poi").substringBefore(";")
        val linkRegex = Regex("""^\('([a-z_]+)',\s*'([^']+)',\s*(\d+)\)""", RegexOption.MULTILINE)
        val linksByPoi = linkRegex.findAll(linksBlock).associate { m ->
            m.groupValues[2] to (m.groupValues[1] to m.groupValues[3].toInt())
        }

        val poiBlock = v2.substringAfter("INSERT INTO poi").substringBefore("-- 3. Collection-to-POI")
        val poiRegex = Regex(
            """^\('([^']+)',\s*'((?:[^']|'')*)',\s*'(?:[^']|'')*',\s*'(?:[^']|'')*',\s*(51\.\d+),\s*(39\.\d+),\s*ST_SetSRID\(ST_MakePoint\([^)]+\),\s*4326\)::geography,\s*'[^']*',\s*'[^']*',\s*NULL,\s*\d+,\s*(\d+),\s*TRUE,""",
            RegexOption.MULTILINE
        )

        val records = poiRegex.findAll(poiBlock).map { m ->
            val id = m.groupValues[1]
            val title = m.groupValues[2].replace("''", "'")
            val lat = m.groupValues[3].toDouble()
            val lon = m.groupValues[4].toDouble()
            val reward = m.groupValues[5].toInt()
            val (questId, orderIndex) = linksByPoi[id] ?: error("Missing collection_poi link for $id")
            SeededPoiRecord(
                id = id,
                questId = questId,
                title = title,
                latitude = lat,
                longitude = lon,
                pointsReward = reward,
                orderIndex = orderIndex
            )
        }.toList()

        require(records.size == 39) { "Expected 39 POIs parsed from V2, got ${records.size}" }
        return records
    }

    fun seedFullVoronezhDatasetInDb(): List<SeededPoiRecord> {
        val records = loadVoronezh39PoisFromV2()
        val collections = listOf(
            Triple("architecture", "Архитектура", "#FF9898"),
            Triple("parks", "Парки и скверы", "#A8FFA6"),
            Triple("street_art", "Уличное искусство", "#4B0082"),
            Triple("music", "Музыкальный квест", "#FFD188"),
            Triple("literature", "Литература", "#DDA8FF"),
            Triple("memory", "Память", "#8B0000")
        )
        transaction {
            collections.forEachIndexed { idx, (id, title, color) ->
                Collections.insertIgnore {
                    it[Collections.id] = id
                    it[Collections.title] = title
                    it[Collections.description] = title
                    it[Collections.color] = color
                    it[Collections.difficulty] = "medium"
                    it[Collections.estimatedTimeMinutes] = 60
                    it[Collections.orderIndex] = idx + 1
                    it[Collections.isQuest] = true
                    it[Collections.isActive] = true
                }
                Tags.insertIgnore {
                    it[Tags.id] = id
                    it[Tags.name] = title
                    it[Tags.slug] = id.replace('_', '-')
                    it[Tags.category] = "theme"
                }
            }
            records.forEach { r ->
                Pois.insertIgnore {
                    it[Pois.id] = r.id
                    it[Pois.title] = r.title
                    it[Pois.description] = "Описание ${r.title}"
                    it[Pois.shortDescription] = r.title
                    it[Pois.latitude] = BigDecimal.valueOf(r.latitude)
                    it[Pois.longitude] = BigDecimal.valueOf(r.longitude)
                    it[Pois.address] = "Воронеж"
                    it[Pois.imageUrl] = "points/sample.jpg"
                    it[Pois.visitDurationMin] = 30
                    it[Pois.pointsReward] = r.pointsReward
                    it[Pois.isActive] = true
                }
                CollectionPois.insertIgnore {
                    it[CollectionPois.collectionId] = r.questId
                    it[CollectionPois.poiId] = r.id
                    it[CollectionPois.orderIndex] = r.orderIndex
                }
                PoiTags.insertIgnore {
                    it[PoiTags.poiId] = r.id
                    it[PoiTags.tagId] = r.questId
                }
            }

            val achievements = listOf(
                Triple("first_step", "Первый шаг", 10),
                Triple("explorer", "Исследователь", 50),
                Triple("photographer", "Фотограф", 30),
                Triple("quest_master", "Мастер квестов", 100),
                Triple("voronezh_expert", "Знаток Воронежа", 500),
                Triple("historian", "Историк", 150),
                Triple("bookworm", "Книжный червь", 150),
                Triple("music_fan", "Меломан", 100),
                Triple("nature_lover", "Любитель природы", 100),
                Triple("art_critic", "Арт-критик", 100)
            )
            achievements.forEach { (id, title, reward) ->
                Achievements.insertIgnore {
                    it[Achievements.id] = id
                    it[Achievements.title] = title
                    it[Achievements.description] = title
                    it[Achievements.iconUrl] = "achievements/$id.png"
                    it[Achievements.pointsRequired] = 0
                    it[Achievements.questsRequired] = if (id == "quest_master") 1 else if (id == "voronezh_expert") 6 else 0
                    it[Achievements.pointsReward] = reward
                }
            }
        }
        return records
    }

    fun <T> countSqlStatements(block: () -> T): Pair<T, Int> {
        var count = 0
        val interceptor = object : StatementInterceptor {
            override fun beforeExecution(transaction: Transaction, context: StatementContext) {
                count++
            }
        }
        val result = transaction {
            registerInterceptor(interceptor)
            try {
                block()
            } finally {
                unregisterInterceptor(interceptor)
            }
        }
        return result to count
    }
}
