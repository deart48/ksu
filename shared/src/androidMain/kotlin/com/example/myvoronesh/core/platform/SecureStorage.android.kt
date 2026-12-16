package com.example.myvoronesh.core.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File

actual class SecureStorage(context: Context) : TokenStore {

    private val prefs: SharedPreferences = createEncryptedPrefs(context.applicationContext)

    @Suppress("DEPRECATION")
    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        fun build(): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }

        return try {
            build()
        } catch (_: Exception) {
            runCatching {
                context.deleteSharedPreferences(PREFS_FILE_NAME)
                val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/$PREFS_FILE_NAME.xml")
                if (prefsFile.exists()) prefsFile.delete()
            }
            build()
        }
    }

    actual override fun getString(key: String, defaultValue: String?): String? =
        prefs.getString(key, defaultValue)

    actual override fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
    }

    actual override fun getLong(key: String, defaultValue: Long): Long =
        prefs.getLong(key, defaultValue)

    actual override fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }

    actual override fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_FILE_NAME = "myvoronesh_secure_prefs"
    }
}
