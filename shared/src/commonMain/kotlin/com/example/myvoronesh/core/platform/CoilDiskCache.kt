package com.example.myvoronesh.core.platform

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult

const val COIL_OFFLINE_DISK_CACHE_BYTES: Long = 200L * 1024L * 1024L

expect fun buildPlatformDiskCache(context: PlatformContext): DiskCache?

interface MediaPrefetcher {
    suspend fun prefetchImages(urls: List<String>): Int
}

class CoilMediaPrefetcher(
    private val context: PlatformContext,
    private val imageLoader: ImageLoader
) : MediaPrefetcher {
    override suspend fun prefetchImages(urls: List<String>): Int {
        var prefetched = 0
        urls.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { url ->
                val result = runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(url)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .build()
                    imageLoader.execute(request)
                }.getOrNull()
                if (result is SuccessResult) {
                    prefetched++
                }
            }
        return prefetched
    }
}
