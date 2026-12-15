package com.example.myvoronesh

import androidx.compose.ui.window.ComposeUIViewController
import coil3.SingletonImageLoader
import com.example.myvoronesh.data.remote.ApiClient
import com.example.myvoronesh.di.buildSharedImageLoader
import com.example.myvoronesh.di.initKoin
import org.koin.mp.KoinPlatform
import platform.UIKit.UIViewController

private var koinInitialized = false

fun initKoinIfNeeded() {
    if (!koinInitialized) {
        initKoin()
        koinInitialized = true
        runCatching {
            val apiClient: ApiClient = KoinPlatform.getKoin().get()
            SingletonImageLoader.setSafe { context ->
                buildSharedImageLoader(context, apiClient)
            }
        }
    }
}

fun MainViewController(): UIViewController {
    initKoinIfNeeded()
    return ComposeUIViewController {
        App()
    }
}
