package com.example.myvoronesh.core.platform

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

object AndroidBuildConfigHolder {
    var apiBaseUrl: String = "http://10.0.2.2:8080/"
    var mapkitApiKey: String = ""
    var isDebug: Boolean = false
}

actual class PlatformBuildConfig(
    actual val apiBaseUrl: String = AndroidBuildConfigHolder.apiBaseUrl,
    actual val mapkitApiKey: String = AndroidBuildConfigHolder.mapkitApiKey,
    actual val isDebug: Boolean = AndroidBuildConfigHolder.isDebug
)
