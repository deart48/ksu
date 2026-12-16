package com.example.myvoronesh.core.platform

import coil3.PlatformContext
import coil3.disk.DiskCache
import okio.Path.Companion.toOkioPath

actual fun buildPlatformDiskCache(context: PlatformContext): DiskCache? = runCatching {
    val cacheDir = context.cacheDir.resolve("coil_image_cache")
    DiskCache.Builder()
        .directory(cacheDir.toOkioPath())
        .maxSizeBytes(COIL_OFFLINE_DISK_CACHE_BYTES)
        .build()
}.getOrNull()
