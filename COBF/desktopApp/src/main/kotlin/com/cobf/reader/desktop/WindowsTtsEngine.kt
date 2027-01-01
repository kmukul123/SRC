package com.cobf.reader.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline Windows Text-to-Speech using built-in `System.Speech.Synthesis.SpeechSynthesizer`.
 * Zero external API keys or cloud costs.
 */
class WindowsTtsEngine {
    @Volatile
    private var currentProcess: Process? = null

    /**
     * Speaks [text] at [rate] (-10..10 SAPI scale, 0 = normal) and suspends until finished or stopped.
     */
    suspend fun speak(text: String, rate: Int = 0): Boolean = withContext(Dispatchers.IO) {
        stop()
        val escaped = text
            .replace("'", "''")
            .replace("\r", " ")
            .replace("\n", " ")
        val script = "Add-Type -AssemblyName System.Speech; " +
            "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
            "\$s.Rate = $rate; " +
            "\$s.Speak('$escaped');"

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
