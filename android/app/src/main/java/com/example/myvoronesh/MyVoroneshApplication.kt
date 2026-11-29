package com.example.myvoronesh

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.myvoronesh.di.appModule
import com.yandex.mapkit.MapKitFactory
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class MyVoroneshApplication : Application(), ImageLoaderFactory {

    private val imageLoader: ImageLoader by inject()

    override fun onCreate() {
        super.onCreate()
        initMapKit()
        startKoin {
            androidContext(this@MyVoroneshApplication)
            modules(appModule)
        }
    }

    private fun initMapKit() {
        try {
            val apiKey = BuildConfig.MAPKIT_API_KEY
            if (apiKey.isNotBlank()) {
                MapKitFactory.setApiKey(apiKey)
                MapKitFactory.initialize(this)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun newImageLoader(): ImageLoader = imageLoader
}
