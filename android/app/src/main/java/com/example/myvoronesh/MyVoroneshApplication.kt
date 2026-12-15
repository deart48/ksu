package com.example.myvoronesh

import android.app.Application
import android.content.Context
import android.util.Log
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
        ensureMapKitInitialized(this)
        startKoin {
            androidContext(this@MyVoroneshApplication)
            modules(appModule)
        }
    }

    override fun newImageLoader(): ImageLoader = imageLoader

    companion object {
        private const val TAG = "MyVoroneshApp"

        @Volatile
        var isMapKitInitialized: Boolean = false
            private set

        @Synchronized
        fun ensureMapKitInitialized(context: Context): Boolean {
            if (isMapKitInitialized) return true

            val apiKey = BuildConfig.MAPKIT_API_KEY
            if (apiKey.isBlank()) {
                Log.w(TAG, "MAPKIT_API_KEY is blank; skipping MapKit initialization.")
                return false
            }

            return try {
                MapKitFactory.setApiKey(apiKey)
                MapKitFactory.initialize(context.applicationContext)
                isMapKitInitialized = true
                true
            } catch (t: Throwable) {
                Log.e(TAG, "MapKit initialization failed", t)
                false
            }
        }
    }
}
