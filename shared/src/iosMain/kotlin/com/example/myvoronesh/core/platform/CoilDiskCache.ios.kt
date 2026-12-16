package com.example.myvoronesh.core.platform

import coil3.PlatformContext
import coil3.disk.DiskCache
import okio.Path.Companion.toPath
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

actual fun buildPlatformDiskCache(context: PlatformContext): DiskCache? = runCatching {
    val paths = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true)
    val baseDir = paths.firstOrNull() as? String ?: return@runCatching null
    DiskCache.Builder()
        .directory("$baseDir/coil_image_cache".toPath())
        .maxSizeBytes(COIL_OFFLINE_DISK_CACHE_BYTES)
        .build()
}.getOrNull()
