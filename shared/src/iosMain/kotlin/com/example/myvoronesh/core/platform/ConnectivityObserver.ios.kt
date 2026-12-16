package com.example.myvoronesh.core.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_monitor_t
import platform.Network.nw_path_status_satisfiable
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_get_main_queue

actual class PlatformConnectivityObserver : ConnectivityObserver {
    private val _isOnline = MutableStateFlow(true)
    actual override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var monitor: nw_path_monitor_t = null

    init {
        start()
    }

    actual fun start() {
        if (monitor != null) return
        val created = nw_path_monitor_create()
        monitor = created
        nw_path_monitor_set_update_handler(created) { path ->
            val status = nw_path_get_status(path)
            _isOnline.value = status == nw_path_status_satisfied || status == nw_path_status_satisfiable
        }
        nw_path_monitor_set_queue(created, dispatch_get_main_queue())
        nw_path_monitor_start(created)
    }

    actual fun stop() {
        monitor?.let { nw_path_monitor_cancel(it) }
        monitor = null
    }

    actual override fun refresh() = Unit
}
