package com.example.myvoronesh.di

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
import com.example.myvoronesh.core.platform.TokenStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single { PlatformBuildConfig() }
    single { SecureStorage(androidContext()) } bind TokenStore::class
    single { KeyValueStorage(androidContext()) }
    single<LocationProvider> { PlatformLocationProvider(androidContext()) }
    single { AudioGuidePlayer(androidContext()) }
    single { DatabaseDriverFactory(androidContext()) }
    single<ConnectivityObserver> { PlatformConnectivityObserver(androidContext()) }
    single { buildSharedImageLoader(androidContext(), get()) }
    single<MediaPrefetcher> { CoilMediaPrefetcher(androidContext(), get()) }
}
