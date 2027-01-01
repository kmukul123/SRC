package com.cobf.reader.android

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.cobf.reader.tts.SpeechTextFormatter
import com.cobf.reader.tts.TtsPauseSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Offline Android Text-to-Speech engine wrapping [TextToSpeech] with suspendable playback
 * and configurable comma / sentence pauses via [SpeechTextFormatter.toPauseSegments].
 */
class AndroidTtsEngine(context: Context) {
    @Volatile
    private var ready = false

    private val tts = TextToSpeech(context.applicationContext) { status ->
        ready = (status == TextToSpeech.SUCCESS)
        if (ready) {
            setLanguageSafely()
        }
    }

    private fun setLanguageSafely() {
        runCatching { tts.language = Locale.getDefault() }
    }

    suspend fun speak(
        text: String,
        speechRate: Float = 1.0f,
        pauseSettings: TtsPauseSettings = TtsPauseSettings(),
    ): Boolean {
        val segments = SpeechTextFormatter.toPauseSegments(text, pauseSettings)
        for (segment in segments) {
            val ok = speakSingleChunk(segment.text, speechRate)
            if (!ok) return false
            if (segment.pauseAfterMs > 0) {
                delay(segment.pauseAfterMs.toLong())
            }
        }
        return true
    }

    private suspend fun speakSingleChunk(text: String, speechRate: Float): Boolean =
        suspendCancellableCoroutine { cont ->
            if (!ready) {
                cont.resume(false)
                return@suspendCancellableCoroutine
            }
            val utteranceId = UUID.randomUUID().toString()
            tts.setSpeechRate(speechRate)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(true)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(false)
                }
                override fun onStop(id: String?, interrupted: Boolean) {
                    if (id == utteranceId && cont.isActive) cont.resume(false)
                }
            })
            cont.invokeOnCancellation { stop() }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }

    fun stop() {
        runCatching { tts.stop() }
    }

    fun shutdown() {
        runCatching {
            tts.stop()
            tts.shutdown()
        }
    }
}
