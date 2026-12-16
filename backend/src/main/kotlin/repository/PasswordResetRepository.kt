package repository

import config.Security
import config.ValidationException
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import java.time.LocalDateTime
import java.util.UUID

object PasswordResetTokens : Table("password_reset_tokens") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36)
    val tokenHash = varchar("token_hash", 128)
    val expiresAt = datetime("expires_at")
    val usedAt = datetime("used_at").nullable()
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object PasswordResetRepository {
    const val DEFAULT_TTL_MINUTES = 30L

    /**
     * Issues a single-use password reset token with TTL for an active user identified by email or login.
     * Invalidates previous unused tokens for that user. Returns the raw token (to be sent out-of-band)
     * or null when no matching active account exists.
     */
    fun createResetToken(
        emailOrLogin: String,
        ttlMinutes: Long = DEFAULT_TTL_MINUTES,
        now: LocalDateTime = LocalDateTime.now()
    ): String? {
        val auth = UserRepository.findByEmailOrLogin(emailOrLogin) ?: return null
        if (!auth.isActive) return null

        val rawToken = Security.generateRefreshToken()
        val hash = Security.hashToken(rawToken)
        val expiresAt = now.plusMinutes(ttlMinutes)

        transaction {
            // Invalidate any previously unused tokens for this user
            PasswordResetTokens.update({
                (PasswordResetTokens.userId eq auth.id) and PasswordResetTokens.usedAt.isNull()
            }) {
                it[usedAt] = now
            }

            PasswordResetTokens.insert {
                it[id] = UUID.randomUUID().toString()
                it[userId] = auth.id
                it[tokenHash] = hash
                it[PasswordResetTokens.expiresAt] = expiresAt
                it[usedAt] = null
                it[createdAt] = now
            }
        }
        return rawToken
    }

    /**
     * Validates a reset token (unexpired and unused), updates the user's password hash,
     * marks the token consumed, and revokes all active refresh sessions.
     */
    fun resetPasswordWithToken(
        rawToken: String,
        newPassword: String,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        if (rawToken.isBlank()) {
            throw ValidationException("Токен сброса пароля обязателен")
        }
        if (newPassword.length < 6) {
            throw ValidationException("Пароль должен быть не менее 6 символов")
        }

        val tokenHash = Security.hashToken(rawToken.trim())

        return transaction {
            val tokenRow = PasswordResetTokens
                .selectAll()
                .where {
                    (PasswordResetTokens.tokenHash eq tokenHash) and
                        PasswordResetTokens.usedAt.isNull() and
                        (PasswordResetTokens.expiresAt greater now)
                }
                .singleOrNull() ?: return@transaction false

            val tokenId = tokenRow[PasswordResetTokens.id]
            val userId = tokenRow[PasswordResetTokens.userId]

            val activeUser = Users
                .select(Users.id)
                .where { (Users.id eq userId) and (Users.isActive eq true) }
                .any()
            if (!activeUser) return@transaction false

            val newHash = BCrypt.hashpw(newPassword, BCrypt.gensalt())
            Users.update({ Users.id eq userId }) {
                it[passwordHash] = newHash
                it[updatedAt] = now
            }

            PasswordResetTokens.update({ PasswordResetTokens.id eq tokenId }) {
                it[usedAt] = now
            }

            // Revoke all refresh sessions so compromised tokens cannot persist
            UserSessions.update({
                (UserSessions.userId eq userId) and UserSessions.revokedAt.isNull()
            }) {
                it[revokedAt] = now
            }
            true
        }
    }
}
