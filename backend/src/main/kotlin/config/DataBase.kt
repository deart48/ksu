package config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.application.*
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import javax.sql.DataSource

object DataBase {
    @Volatile
    private var hikariDataSource: HikariDataSource? = null

    fun init(application: Application) {
        val cfg = application.environment.config

        val url = System.getenv("DB_URL")
            ?: cfg.propertyOrNull("database.url")?.getString()
            ?: "jdbc:postgresql://localhost:5432/myvoronesh"

        val user = System.getenv("DB_USER")
            ?: cfg.propertyOrNull("database.user")?.getString()
            ?: "myvoronesh"

        val password = System.getenv("DB_PASSWORD")
            ?: cfg.propertyOrNull("database.password")?.getString()
            ?: ""

        val poolSize = System.getenv("DB_POOL_SIZE")?.toIntOrNull()
            ?: cfg.propertyOrNull("database.poolSize")?.getString()?.toIntOrNull()
            ?: 10

        val runMigrations = (System.getenv("DB_MIGRATE")
            ?: cfg.propertyOrNull("database.migrate")?.getString()
            ?: "true").toBooleanStrictOrNull() ?: true

        val dataSource = createHikariDataSource(
            jdbcUrl = url,
            user = user,
            password = password,
            maxPoolSize = poolSize
        )
        hikariDataSource = dataSource

        if (runMigrations) {
            val result = migrate(dataSource)
            application.environment.log.info(
                "Flyway migrations complete: executed={}, targetVersion={}",
                result.migrationsExecuted,
                result.targetSchemaVersion
            )
        }

        Database.connect(dataSource)
        application.environment.log.info("Database connected via HikariCP: {}", url)

        application.monitor.subscribe(ApplicationStopped) {
            close()
        }
    }

    fun createHikariDataSource(
        jdbcUrl: String,
        user: String,
        password: String,
        maxPoolSize: Int = 10
    ): HikariDataSource {
        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            this.username = user
            this.password = password
            if (jdbcUrl.startsWith("jdbc:postgresql:", ignoreCase = true)) {
                driverClassName = "org.postgresql.Driver"
            }
            maximumPoolSize = maxPoolSize
            minimumIdle = minOf(2, maxPoolSize)
            connectionTimeout = 10_000
            idleTimeout = 600_000
            maxLifetime = 1_800_000
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_READ_COMMITTED"
            poolName = "myvoronesh-hikari"
            validate()
        }
        return HikariDataSource(hikariConfig)
    }

    fun migrate(dataSource: DataSource) =
        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .baselineOnMigrate(true)
            .validateOnMigrate(true)
            .load()
            .migrate()

    fun connectDataSource(dataSource: DataSource): Database =
        Database.connect(dataSource)

    fun close() {
        hikariDataSource?.let {
            if (!it.isClosed) {
                it.close()
            }
        }
        hikariDataSource = null
    }
}
