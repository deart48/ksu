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

        Users.insert {
            it[Users.id] = id
            it[Users.login] = cleanLogin
            it[Users.passwordHash] = hash
            it[Users.name] = cleanLogin
            it[Users.role] = normalizedRole
            it[Users.isActive] = true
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
            avatarFullUrl = null
        )
    }

    fun touchLastLogin(userId: String) {
        Validation.requireUuid(userId, "userId")
        transaction {
            val now = LocalDateTime.now()
            Users.update({ Users.id eq userId }) {
                it[lastLoginAt] = now
                it[updatedAt] = now
            }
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
            avatarFullUrl = AppConfig.buildUploadUrl(avatarUrl, cacheBuster = true)
        )
    }
}
