package com.example.myvoronesh

import androidx.compose.ui.window.ComposeUIViewController
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.example.myvoronesh.di.initKoin
import platform.UIKit.UIViewController

private var koinInitialized = false

fun ensureKoinInitialized() {
    if (!koinInitialized) {
        val koin = initKoin().koin
        koinInitialized = true
        runCatching {
            val imageLoader: ImageLoader = koin.get()
            SingletonImageLoader.setSafe { imageLoader }
        }
    }
}

fun MainViewController(): UIViewController {
    ensureKoinInitialized()
    return ComposeUIViewController {
        App()
    }
}
