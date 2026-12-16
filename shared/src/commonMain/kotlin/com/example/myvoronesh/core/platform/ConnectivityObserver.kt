package com.example.myvoronesh.core.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface ConnectivityObserver {
    val isOnline: StateFlow<Boolean>
    fun refresh()
}

class StaticConnectivityObserver(initialOnline: Boolean = true) : ConnectivityObserver {
    private val _isOnline = MutableStateFlow(initialOnline)
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    fun setOnline(online: Boolean) {
        _isOnline.value = online
    }

    override fun refresh() = Unit
}

expect class PlatformConnectivityObserver : ConnectivityObserver {
    override val isOnline: StateFlow<Boolean>
    override fun refresh()
    fun start()
    fun stop()
}
