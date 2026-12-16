package com.example.myvoronesh

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.example.myvoronesh.core.platform.AndroidBuildConfigHolder
import com.example.myvoronesh.core.platform.AndroidMapKitController
import com.example.myvoronesh.di.initKoin
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext

class MyVoroneshApplication : Application(), SingletonImageLoader.Factory {

    private val imageLoader: ImageLoader by inject()

    override fun onCreate() {
        super.onCreate()
        AndroidBuildConfigHolder.apiBaseUrl = BuildConfig.API_BASE_URL
        AndroidBuildConfigHolder.mapkitApiKey = BuildConfig.MAPKIT_API_KEY
        AndroidBuildConfigHolder.isDebug = BuildConfig.DEBUG

        AndroidMapKitController.ensureInitialized(this, BuildConfig.MAPKIT_API_KEY)

        initKoin {
            androidContext(this@MyVoroneshApplication)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader
}
