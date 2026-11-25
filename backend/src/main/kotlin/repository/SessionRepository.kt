package repository

import config.AppConfig
import config.Security
import config.Validation
import dto.UserDto
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import repository.UserRepository.toUserDto
import java.time.LocalDateTime
import java.util.UUID

object UserSessions : Table("user_sessions") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36)
    val refreshTokenHash = varchar("refresh_token_hash", 128)
    val deviceInfo = varchar("device_info", 255).nullable()
    val ipAddress = varchar("ip_address", 45).nullable()
    val expiresAt = datetime("expires_at")
    val revokedAt = datetime("revoked_at").nullable()
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

data class RotatedSession(
    val user: UserDto,
    val refreshToken: String
)

object SessionRepository {

    fun createSession(
        userId: String,
        deviceInfo: String? = null,
        ipAddress: String? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): String {
        Validation.requireUuid(userId, "userId")
        val rawRefreshToken = Security.generateRefreshToken()
        val tokenHash = Security.hashToken(rawRefreshToken)
        val expiresAt = now.plusDays(AppConfig.jwtRefreshTtlDays)

        transaction {
            UserSessions.insert {
                it[id] = UUID.randomUUID().toString()
                it[UserSessions.userId] = userId
                it[refreshTokenHash] = tokenHash
                it[UserSessions.deviceInfo] = deviceInfo?.take(255)
                it[UserSessions.ipAddress] = ipAddress?.take(45)
                it[UserSessions.expiresAt] = expiresAt
                it[revokedAt] = null
                it[createdAt] = now
            }
        }
        return rawRefreshToken
    }

    /**
     * Validates an active, non-expired, non-revoked refresh token, revokes the old session,
     * and issues a rotated refresh token atomically within a single transaction.
     */
    fun rotateRefreshSession(
        rawRefreshToken: String,
        deviceInfo: String? = null,
        ipAddress: String? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): RotatedSession? {
        if (rawRefreshToken.isBlank()) return null
        val tokenHash = Security.hashToken(rawRefreshToken)

        return transaction {
            val sessionRow = UserSessions
                .selectAll()
                .where {
                    (UserSessions.refreshTokenHash eq tokenHash) and
                        UserSessions.revokedAt.isNull() and
                        (UserSessions.expiresAt greater now)
                }
                .singleOrNull() ?: return@transaction null

            val sessionId = sessionRow[UserSessions.id]
            val userId = sessionRow[UserSessions.userId]

            val userRow = Users
                .selectAll()
                .where { (Users.id eq userId) and (Users.isActive eq true) }
                .singleOrNull() ?: return@transaction null

            // Revoke the consumed refresh token (rotation prevents replay)
            UserSessions.update({ UserSessions.id eq sessionId }) {
                it[revokedAt] = now
            }

            val newRawRefreshToken = Security.generateRefreshToken()
            val newHash = Security.hashToken(newRawRefreshToken)

            UserSessions.insert {
                it[id] = UUID.randomUUID().toString()
                it[UserSessions.userId] = userId
                it[refreshTokenHash] = newHash
                it[UserSessions.deviceInfo] = (deviceInfo ?: sessionRow[UserSessions.deviceInfo])?.take(255)
                it[UserSessions.ipAddress] = (ipAddress ?: sessionRow[UserSessions.ipAddress])?.take(45)
                it[expiresAt] = now.plusDays(AppConfig.jwtRefreshTtlDays)
                it[revokedAt] = null
                it[createdAt] = now
            }

            RotatedSession(
                user = userRow.toUserDto(),
                refreshToken = newRawRefreshToken
            )
        }
    }

    fun revokeByRefreshToken(rawRefreshToken: String, expectedUserId: String? = null): Boolean {
        if (rawRefreshToken.isBlank()) return false
        expectedUserId?.let { Validation.requireUuid(it, "userId") }

        val tokenHash = Security.hashToken(rawRefreshToken)
        return transaction {
            val updated = UserSessions.update({
                val base = (UserSessions.refreshTokenHash eq tokenHash) and UserSessions.revokedAt.isNull()
                if (expectedUserId != null) base and (UserSessions.userId eq expectedUserId) else base
            }) {
                it[revokedAt] = LocalDateTime.now()
            }
            updated > 0
        }
    }

    fun revokeAllForUser(userId: String): Int {
        Validation.requireUuid(userId, "userId")
        return transaction {
            UserSessions.update({
                (UserSessions.userId eq userId) and UserSessions.revokedAt.isNull()
            }) {
                it[revokedAt] = LocalDateTime.now()
            }
        }
    }
}
