package com.example.myvoronesh.core.platform

data class AppEnvironment(
    val apiBaseUrl: String,
    val mapkitApiKey: String,
    val isDebug: Boolean
) {
    val normalizedBaseUrl: String
        get() = apiBaseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
}

expect fun currentTimeMillis(): Long

expect class PlatformBuildConfig {
    val apiBaseUrl: String
    val mapkitApiKey: String
    val isDebug: Boolean
}
