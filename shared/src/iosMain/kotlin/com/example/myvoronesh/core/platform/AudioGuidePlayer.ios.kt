package com.example.myvoronesh.core.platform

import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.currentItem
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.darwin.NSObject

actual class AudioGuidePlayer {

    private var player: AVPlayer? = null
    private var endObserver: Any? = null
    private val synthesizer = AVSpeechSynthesizer()

    private val _playingPointId = MutableStateFlow<String?>(null)
    actual val playingPointId: StateFlow<String?> = _playingPointId.asStateFlow()

    private val speechDelegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(
            synthesizer: AVSpeechSynthesizer,
            didFinishSpeechUtterance: AVSpeechUtterance
        ) {
            _playingPointId.value = null
        }

        @ObjCSignatureOverride
        override fun speechSynthesizer(
            synthesizer: AVSpeechSynthesizer,
            didCancelSpeechUtterance: AVSpeechUtterance
        ) {
            _playingPointId.value = null
        }
    }

    init {
        synthesizer.delegate = speechDelegate
    }

    actual fun playOrStop(pointId: String, audioUrl: String?, fallbackText: String) {
        if (_playingPointId.value == pointId) {
            stop()
            return
        }

        stop()
        _playingPointId.value = pointId

        if (!audioUrl.isNullOrBlank()) {
            val url = NSURL.URLWithString(audioUrl)
            if (url != null) {
                val avPlayer = AVPlayer(uRL = url)
                player = avPlayer
                endObserver = NSNotificationCenter.defaultCenter.addObserverForName(
                    name = AVPlayerItemDidPlayToEndTimeNotification,
                    `object` = avPlayer.currentItem,
                    queue = NSOperationQueue.mainQueue
                ) { _ ->
                    _playingPointId.value = null
                }
                avPlayer.play()
                return
            }
        }

        if (fallbackText.isNotBlank()) {
            val utterance = AVSpeechUtterance(string = fallbackText).apply {
                voice = AVSpeechSynthesisVoice.voiceWithLanguage("ru-RU")
            }
            synthesizer.speakUtterance(utterance)
        } else {
            _playingPointId.value = null
        }
    }

    actual fun stop() {
        endObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        endObserver = null
        player?.pause()
        player = null
        if (synthesizer.speaking) {
            synthesizer.stopSpeakingAtBoundary(platform.AVFAudio.AVSpeechBoundary.AVSpeechBoundaryImmediate)
        }
        _playingPointId.value = null
    }

    actual fun release() {
        stop()
    }
}
