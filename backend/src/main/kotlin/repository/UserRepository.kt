package repository

import config.AppConfig
import config.UserRoles
import config.Validation
import dto.UserDto
import models.UserAuth
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

object Users : Table("users") {
    val id = varchar("id", 36)
    val login = varchar("login", 50)
    val passwordHash = varchar("password_hash", 255)
    val email = varchar("email", 100).nullable()
    val name = varchar("name", 100)
    val role = varchar("role", 20).default(UserRoles.USER)
    val birthDate = date("birth_date").nullable()
    val avatarUrl = varchar("avatar_url", 255).nullable()
    val isActive = bool("is_active").default(true)
    val streakDays = integer("streak_days").default(1)
    val longestStreakDays = integer("longest_streak_days").default(1)
    val lastStreakDate = date("last_streak_date").nullable()
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)
    val updatedAt = datetime("updated_at").defaultExpression(CurrentDateTime)
    val lastLoginAt = datetime("last_login_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

object UserRepository {

    fun findAuthByLogin(loginValue: String): UserAuth? = transaction {
        Users
            .selectAll()
            .where { Users.login eq loginValue.trim() }
            .map {
                UserAuth(
                    id = it[Users.id],
                    login = it[Users.login],
                    passwordHash = it[Users.passwordHash],
                    name = it[Users.name],
                    role = it[Users.role],
                    isActive = it[Users.isActive]
                )
            }
            .singleOrNull()
    }

    fun findByEmailOrLogin(emailOrLogin: String): UserAuth? = transaction {
        val clean = emailOrLogin.trim()
        if (clean.isEmpty()) return@transaction null
        Users
            .selectAll()
            .where {
                (Users.email.lowerCase() eq clean.lowercase()) or (Users.login eq clean)
            }
            .limit(1)
            .map {
                UserAuth(
                    id = it[Users.id],
                    login = it[Users.login],
                    passwordHash = it[Users.passwordHash],
                    name = it[Users.name],
                    role = it[Users.role],
                    isActive = it[Users.isActive]
                )
            }
            .singleOrNull()
    }

    fun findById(userId: String): UserDto? {
        Validation.requireUuid(userId, "userId")
        return transaction {
            Users
                .selectAll()
                .where { Users.id eq userId }
                .map { it.toUserDto() }
                .singleOrNull()
        }
    }

    fun createUser(
        login: String,
        password: String,
        role: String = UserRoles.USER
    ): UserDto = transaction {
        val cleanLogin = login.trim()
        val normalizedRole = role.uppercase().takeIf { it in UserRoles.ALL } ?: UserRoles.USER
        val id = UUID.randomUUID().toString()
        val hash = BCrypt.hashpw(password, BCrypt.gensalt())
        val now = LocalDateTime.now()
        val today = now.toLocalDate()

        Users.insert {
            it[Users.id] = id
            it[Users.login] = cleanLogin
            it[Users.passwordHash] = hash
            it[Users.name] = cleanLogin
            it[Users.role] = normalizedRole
            it[Users.isActive] = true
            it[Users.streakDays] = 1
            it[Users.longestStreakDays] = 1
            it[Users.lastStreakDate] = today
            it[Users.createdAt] = now
            it[Users.updatedAt] = now
            it[Users.lastLoginAt] = now
        }

        UserDto(
            id = id,
            login = cleanLogin,
            name = cleanLogin,
            role = normalizedRole,
            email = null,
            birthDate = null,
            avatarUrl = null,
            avatarFullUrl = null,
            streakDays = 1,
            longestStreakDays = 1
        )
    }

    fun touchLastLogin(userId: String, today: LocalDate = LocalDate.now()) {
        Validation.requireUuid(userId, "userId")
        transaction {
            val now = LocalDateTime.now()
            updateActivityStreakInTx(userId, today, now)
            Users.update({ Users.id eq userId }) {
                it[lastLoginAt] = now
                it[updatedAt] = now
            }
        }
    }

    fun updateActivityStreak(userId: String, today: LocalDate = LocalDate.now()): Pair<Int, Int> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            updateActivityStreakInTx(userId, today, LocalDateTime.now())
        }
    }

    internal fun updateActivityStreakInTx(
        userId: String,
        today: LocalDate = LocalDate.now(),
        now: LocalDateTime = LocalDateTime.now()
    ): Pair<Int, Int> {
        val row = Users
            .select(Users.streakDays, Users.longestStreakDays, Users.lastStreakDate)
            .where { Users.id eq userId }
            .singleOrNull() ?: return 1 to 1

        val currentStreak = row[Users.streakDays].coerceAtLeast(1)
        val currentLongest = row[Users.longestStreakDays].coerceAtLeast(currentStreak)
        val lastDate = row[Users.lastStreakDate]

        val nextStreak = when {
            lastDate == null -> 1
            lastDate == today -> currentStreak
            lastDate == today.minusDays(1) -> currentStreak + 1
            lastDate.isAfter(today) -> currentStreak
            else -> 1
        }
        val nextLongest = maxOf(currentLongest, nextStreak)

        if (lastDate != today || nextStreak != currentStreak || nextLongest != currentLongest) {
            Users.update({ Users.id eq userId }) {
                it[streakDays] = nextStreak
                it[longestStreakDays] = nextLongest
                it[lastStreakDate] = today
                it[updatedAt] = now
            }
        }
        return nextStreak to nextLongest
    }

    fun updatePassword(userId: String, newPassword: String): Boolean {
        Validation.requireUuid(userId, "userId")
        val hash = BCrypt.hashpw(newPassword, BCrypt.gensalt())
        return transaction {
            Users.update({ Users.id eq userId }) {
                it[passwordHash] = hash
                it[updatedAt] = LocalDateTime.now()
            } > 0
        }
    }

    fun updateProfile(
        userId: String,
        name: String,
        email: String?,
        birthDate: String?
    ): UserDto? {
        Validation.requireUuid(userId, "userId")
        return transaction {
            val parsedDate = birthDate?.takeIf { it.isNotBlank() }?.let {
                try {
                    LocalDate.parse(it)
                } catch (_: Exception) {
                    null
                }
            }

            val updated = Users.update({ Users.id eq userId }) {
                it[Users.name] = name.trim()
                it[Users.email] = email?.trim()?.takeIf { e -> e.isNotEmpty() }
                it[Users.birthDate] = parsedDate
                it[Users.updatedAt] = LocalDateTime.now()
            }
            if (updated == 0) return@transaction null

            Users
                .selectAll()
                .where { Users.id eq userId }
                .map { it.toUserDto() }
                .singleOrNull()
        }
    }

    internal fun ResultRow.toUserDto(): UserDto {
        val avatarUrl = this[Users.avatarUrl]
        return UserDto(
            id = this[Users.id],
            login = this[Users.login],
            name = this[Users.name],
            role = this[Users.role],
            email = this[Users.email],
            birthDate = this[Users.birthDate]?.toString(),
            avatarUrl = avatarUrl,
            avatarFullUrl = AppConfig.buildUploadUrl(avatarUrl, cacheBuster = true),
            streakDays = this[Users.streakDays],
            longestStreakDays = this[Users.longestStreakDays]
        )
    }
}
