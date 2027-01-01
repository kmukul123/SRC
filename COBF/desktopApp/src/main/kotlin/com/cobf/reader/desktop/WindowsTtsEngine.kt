package com.cobf.reader.desktop

import com.cobf.reader.tts.SpeechTextFormatter
import com.cobf.reader.tts.TtsPauseSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline Windows Text-to-Speech using built-in `System.Speech.Synthesis.SpeechSynthesizer`.
 * Uses SSML `<break time="...ms"/>` so comma and sentence pauses are honored natively.
 */
class WindowsTtsEngine {
    @Volatile
    private var currentProcess: Process? = null

    suspend fun speak(
        text: String,
        rate: Int = 0,
        pauseSettings: TtsPauseSettings = TtsPauseSettings(),
    ): Boolean = withContext(Dispatchers.IO) {
        stop()
        val ssml = SpeechTextFormatter.toSsml(text, pauseSettings)
            .replace("'", "''")
            .replace("\r", " ")
            .replace("\n", " ")
        val script = "Add-Type -AssemblyName System.Speech; " +
            "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
            "\$s.Rate = $rate; " +
            "\$s.SpeakSsml('$ssml');"

        val process = ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-Command",
            script,
        ).start()
        currentProcess = process
        val exitCode = process.waitFor()
        if (currentProcess === process) {
            currentProcess = null
        }
        exitCode == 0
    }

    fun stop() {
        currentProcess?.destroyForcibly()
        currentProcess = null
    }
}
