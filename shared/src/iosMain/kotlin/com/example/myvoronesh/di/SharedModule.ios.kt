package com.example.myvoronesh.di

import com.example.myvoronesh.core.platform.AudioGuidePlayer
import com.example.myvoronesh.core.platform.KeyValueStorage
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.core.platform.PlatformBuildConfig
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
}
