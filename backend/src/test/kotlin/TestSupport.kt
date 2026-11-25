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
                Collections,
                Pois,
                CollectionPois,
                UserPointProgress,
                UserQuestProgress,
                UserPhotos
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
        id: String = UUID.randomUUID().toString()
    ): String {
        val now = LocalDateTime.now()
        transaction {
            Users.insert {
                it[Users.id] = id
                it[Users.login] = login
                it[Users.passwordHash] = BCrypt.hashpw(password, BCrypt.gensalt())
                it[Users.name] = login
                it[Users.role] = role
                it[Users.isActive] = true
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
        orderIndex: Int = 0
    ) {
        transaction {
            Pois.insert {
                it[Pois.id] = id
                it[Pois.title] = title
                it[Pois.description] = "Description for $title"
                it[Pois.shortDescription] = "Short $title"
                it[Pois.latitude] = BigDecimal("51.66590000")
                it[Pois.longitude] = BigDecimal("39.20210000")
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
