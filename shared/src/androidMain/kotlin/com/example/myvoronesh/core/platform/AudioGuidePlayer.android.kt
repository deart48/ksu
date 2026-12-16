package com.example.myvoronesh.core.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

actual class AudioGuidePlayer(context: Context) {

    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingTtsText: String? = null
    private var pendingTtsPointId: String? = null

    private val _playingPointId = MutableStateFlow<String?>(null)
    actual val playingPointId: StateFlow<String?> = _playingPointId.asStateFlow()

    actual fun playOrStop(pointId: String, audioUrl: String?, fallbackText: String) {
        if (_playingPointId.value == pointId) {
            stop()
            return
        }

        stop()
        _playingPointId.value = pointId

        if (!audioUrl.isNullOrBlank()) {
            val started = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setDataSource(audioUrl)
                    setOnPreparedListener { it.start() }
                    setOnCompletionListener { _playingPointId.value = null }
                    setOnErrorListener { _, _, _ ->
                        speakFallback(pointId, fallbackText)
                        true
                    }
                    prepareAsync()
                }.also { mediaPlayer = it }
            }.isSuccess

            if (started) return
        }

        speakFallback(pointId, fallbackText)
    }

    private fun speakFallback(pointId: String, text: String) {
        if (text.isBlank()) {
            _playingPointId.value = null
            return
        }
        val engine = tts
        if (engine == null) {
            pendingTtsPointId = pointId
            pendingTtsText = text
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    tts?.language = Locale("ru", "RU")
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            _playingPointId.value = null
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _playingPointId.value = null
                        }
                    })
                    val queued = pendingTtsText
                    val queuedId = pendingTtsPointId
                    pendingTtsText = null
                    pendingTtsPointId = null
                    if (!queued.isNullOrBlank() && queuedId != null) {
                        _playingPointId.value = queuedId
                        tts?.speak(queued, TextToSpeech.QUEUE_FLUSH, null, queuedId)
                    }
                } else {
                    _playingPointId.value = null
                }
            }
        } else if (isTtsReady) {
            _playingPointId.value = pointId
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, pointId)
        }
    }

    actual fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { tts?.stop() }
        pendingTtsText = null
        pendingTtsPointId = null
        _playingPointId.value = null
    }

    actual fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isTtsReady = false
    }
}
