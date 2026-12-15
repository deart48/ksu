package com.example.myvoronesh.core.platform

import kotlinx.coroutines.flow.StateFlow

expect class AudioGuidePlayer {
    val playingPointId: StateFlow<String?>
    fun playOrStop(pointId: String, audioUrl: String?, fallbackText: String)
    fun stop()
    fun release()
}
