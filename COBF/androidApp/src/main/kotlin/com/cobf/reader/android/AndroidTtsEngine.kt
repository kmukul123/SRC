package com.cobf.reader.android

import android.content.Context
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.cobf.reader.tts.SpeechTextFormatter
import com.cobf.reader.tts.TtsPauseSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

data class TtsVoiceOption(
    val name: String,
    val localeLabel: String,
    val isNetwork: Boolean,
    val quality: Int,
)

/**
 * Offline Android Text-to-Speech engine wrapping [TextToSpeech] with suspendable playback
 * and configurable comma / sentence pauses via [SpeechTextFormatter.toPauseSegments].
 */
class AndroidTtsEngine(context: Context) {
    @Volatile
    private var ready = false

    @Volatile
    private var preferredVoiceName: String? = null

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val wakeLock = powerManager.newWakeLock(
        PowerManager.PARTIAL_WAKE_LOCK,
        "COBFReader::TtsPlayback",
    ).apply { setReferenceCounted(false) }

    private val tts = TextToSpeech(appContext) { status ->
        ready = (status == TextToSpeech.SUCCESS)
        if (ready) {
            setLanguageSafely()
        }
    }

    private fun setLanguageSafely() {
        runCatching {
            tts.language = Locale.getDefault()
            preferredVoiceName?.let { applyVoice(it) }
        }
    }

    fun listEnglishVoices(): List<TtsVoiceOption> {
        if (!ready) return emptyList()
        return runCatching {
            tts.voices
                ?.filter { it.locale.language.equals("en", ignoreCase = true) }
                ?.map { v: Voice ->
                    TtsVoiceOption(
                        name = v.name,
                        localeLabel = v.locale.displayName,
                        isNetwork = v.isNetworkConnectionRequired,
                        quality = v.quality,
                    )
                }
                ?.sortedWith(
                    compareByDescending<TtsVoiceOption> { it.isNetwork }
                        .thenByDescending { it.quality }
                        .thenBy { it.name },
                )
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    fun setPreferredVoice(voiceName: String?) {
        preferredVoiceName = voiceName
        if (ready && !voiceName.isNullOrBlank()) {
            applyVoice(voiceName)
        }
    }

    private fun applyVoice(voiceName: String) {
        runCatching {
            val match = tts.voices?.firstOrNull { it.name == voiceName }
            if (match != null) {
                tts.voice = match
            }
        }
    }

    suspend fun speak(
        text: String,
        speechRate: Float = 1.0f,
        pauseSettings: TtsPauseSettings = TtsPauseSettings(),
    ): Boolean {
        val segments = SpeechTextFormatter.toPauseSegments(text, pauseSettings)
        acquireWakeLock()
        try {
            for (segment in segments) {
                val ok = speakSingleChunk(segment.text, speechRate)
                if (!ok) return false
                if (segment.pauseAfterMs > 0) {
                    delay(segment.pauseAfterMs.toLong())
                }
            }
            return true
        } finally {
            releaseWakeLock()
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (!wakeLock.isHeld) {
                // Safety timeout: 30 minutes max per post playback.
                wakeLock.acquire(30L * 60L * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock.isHeld) wakeLock.release()
        }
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
        releaseWakeLock()
        runCatching { tts.stop() }
    }

    fun shutdown() {
        releaseWakeLock()
        runCatching {
            tts.stop()
            tts.shutdown()
        }
    }
}
