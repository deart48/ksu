package com.example.myvoronesh.core.platform

import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual class PlatformBuildConfig {
    private val info = NSBundle.mainBundle.infoDictionary

    actual val apiBaseUrl: String
        get() = (info?.get("API_BASE_URL") as? String)
            ?.takeIf { it.isNotBlank() }
            ?: "https://myvoronez.deartdevops.tech/"

    actual val mapkitApiKey: String
        get() = (info?.get("MAPKIT_API_KEY") as? String).orEmpty()

    actual val isDebug: Boolean
        get() = (info?.get("IS_DEBUG") as? Boolean) ?: false
}
