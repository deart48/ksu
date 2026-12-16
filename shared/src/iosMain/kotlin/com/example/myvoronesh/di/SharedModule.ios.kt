package com.example.myvoronesh.di

import coil3.PlatformContext
import com.example.myvoronesh.core.platform.AudioGuidePlayer
import com.example.myvoronesh.core.platform.CoilMediaPrefetcher
import com.example.myvoronesh.core.platform.ConnectivityObserver
import com.example.myvoronesh.core.platform.DatabaseDriverFactory
import com.example.myvoronesh.core.platform.KeyValueStorage
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.core.platform.MediaPrefetcher
import com.example.myvoronesh.core.platform.PlatformBuildConfig
import com.example.myvoronesh.core.platform.PlatformConnectivityObserver
import com.example.myvoronesh.core.platform.PlatformLocationProvider
import com.example.myvoronesh.core.platform.SecureStorage
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single { PlatformBuildConfig() }
    single { SecureStorage() }
    single { KeyValueStorage() }
    single<LocationProvider> { PlatformLocationProvider() }
    single { AudioGuidePlayer() }
    single { DatabaseDriverFactory() }
    single<ConnectivityObserver> { PlatformConnectivityObserver() }
    single { buildSharedImageLoader(PlatformContext.INSTANCE, get()) }
    single<MediaPrefetcher> { CoilMediaPrefetcher(PlatformContext.INSTANCE, get()) }
}
