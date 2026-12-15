package com.example.myvoronesh

import androidx.compose.ui.window.ComposeUIViewController
import coil3.SingletonImageLoader
import com.example.myvoronesh.data.remote.ApiClient
import com.example.myvoronesh.di.buildSharedImageLoader
import com.example.myvoronesh.di.initKoin
import platform.UIKit.UIViewController

private var koinInitialized = false

fun ensureKoinInitialized() {
    if (!koinInitialized) {
        val koin = initKoin().koin
        koinInitialized = true
        runCatching {
            val apiClient: ApiClient = koin.get()
            SingletonImageLoader.setSafe { context ->
                buildSharedImageLoader(context, apiClient)
            }
        }
    }
}

fun MainViewController(): UIViewController {
    ensureKoinInitialized()
    return ComposeUIViewController {
        App()
    }
}
