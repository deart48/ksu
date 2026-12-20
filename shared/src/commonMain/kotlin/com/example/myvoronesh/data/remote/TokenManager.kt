package com.example.myvoronesh.data.remote

import com.example.myvoronesh.core.platform.TokenStore
import com.example.myvoronesh.core.platform.currentTimeMillis

class TokenManager(private val storage: TokenStore) {

    private var onTokensInvalidatedListener: (() -> Unit)? = null

    internal fun setOnTokensInvalidatedListener(listener: (() -> Unit)?) {
        onTokensInvalidatedListener = listener
    }

    private fun notifyTokensChanged() {
        onTokensInvalidatedListener?.invoke()
    }

    companion object {
        private const val KEY_ACCESS_TOKEN = "auth_access_token"
        private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        private const val KEY_EXPIRES_AT_MS = "auth_expires_at_ms"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_LOGIN = "user_login"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_ROLE = "user_role"
    }

    var accessToken: String?
        get() = storage.getString(KEY_ACCESS_TOKEN, null)
        set(value) {
            storage.putString(KEY_ACCESS_TOKEN, value)
            notifyTokensChanged()
        }

    var refreshToken: String?
        get() = storage.getString(KEY_REFRESH_TOKEN, null)
        set(value) {
            storage.putString(KEY_REFRESH_TOKEN, value)
            notifyTokensChanged()
        }

    var expiresAtEpochMs: Long
        get() = storage.getLong(KEY_EXPIRES_AT_MS, 0L)
        set(value) = storage.putLong(KEY_EXPIRES_AT_MS, value)

    var userId: String?
        get() = storage.getString(KEY_USER_ID, null)
        set(value) = storage.putString(KEY_USER_ID, value)

    var userName: String?
        get() = storage.getString(KEY_USER_NAME, null)
        set(value) = storage.putString(KEY_USER_NAME, value)

    var userLogin: String?
        get() = storage.getString(KEY_USER_LOGIN, null)
        set(value) = storage.putString(KEY_USER_LOGIN, value)

    var userEmail: String?
        get() = storage.getString(KEY_USER_EMAIL, null)
        set(value) = storage.putString(KEY_USER_EMAIL, value)

    var userRole: String?
        get() = storage.getString(KEY_USER_ROLE, null)
        set(value) = storage.putString(KEY_USER_ROLE, value)

    val isLoggedIn: Boolean
        get() = !accessToken.isNullOrEmpty() || !refreshToken.isNullOrEmpty()

    fun saveAuthData(
        accessToken: String,
        refreshToken: String?,
        expiresInSeconds: Long?,
        userId: String,
        userName: String?,
        userLogin: String?,
        email: String? = null,
        role: String? = null
    ) {
        val expiresAt = expiresInSeconds?.let { currentTimeMillis() + it * 1000L } ?: 0L
        storage.putString(KEY_ACCESS_TOKEN, accessToken)
        storage.putString(KEY_REFRESH_TOKEN, refreshToken)
        storage.putLong(KEY_EXPIRES_AT_MS, expiresAt)
        storage.putString(KEY_USER_ID, userId)
        storage.putString(KEY_USER_NAME, userName)
        storage.putString(KEY_USER_LOGIN, userLogin)
        storage.putString(KEY_USER_EMAIL, email)
        storage.putString(KEY_USER_ROLE, role)
        notifyTokensChanged()
    }

    fun updateTokens(
        accessToken: String,
        refreshToken: String?,
        expiresInSeconds: Long?,
        user: UserDto? = null
    ) {
        val expiresAt = expiresInSeconds?.let { currentTimeMillis() + it * 1000L } ?: 0L
        storage.putString(KEY_ACCESS_TOKEN, accessToken)
        if (!refreshToken.isNullOrBlank()) {
            storage.putString(KEY_REFRESH_TOKEN, refreshToken)
        }
        storage.putLong(KEY_EXPIRES_AT_MS, expiresAt)
        if (user != null) {
            storage.putString(KEY_USER_ID, user.id)
            storage.putString(KEY_USER_NAME, user.name)
            storage.putString(KEY_USER_LOGIN, user.login)
            storage.putString(KEY_USER_EMAIL, user.email)
            storage.putString(KEY_USER_ROLE, user.role)
        }
        notifyTokensChanged()
    }

    fun clear() {
        storage.clear()
        notifyTokensChanged()
    }
}
