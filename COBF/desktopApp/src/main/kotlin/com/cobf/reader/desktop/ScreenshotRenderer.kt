package com.cobf.reader.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * Renders real Compose Multiplatform UI screens directly to PNG files via Skia `ImageComposeScene`
 * so visual layout, contrast, and spacing can be inspected headlessly.
 */
object ScreenshotRenderer {

    private const val WIDTH = 1180
    private const val HEIGHT = 780

    fun renderAll(outDir: File = File("build/screenshots")) {
        outDir.mkdirs()

        renderScene(File(outDir, "01_login.png")) {
            CobfReaderTheme {
                CobfReaderApp(initialDemoMode = false)
            }
        }
        renderScene(File(outDir, "02_followed_members.png")) {
            CobfReaderTheme {
                CobfReaderApp(
                    initialDemoMode = true,
                    initialTab = AppTab.MEMBERS,
                    initialOpenFirstTopic = true,
                )
            }
        }
        renderScene(File(outDir, "03_feed_and_thread.png")) {
            CobfReaderTheme {
                CobfReaderApp(
                    initialDemoMode = true,
                    initialTab = AppTab.MEMBERS_STREAM,
                    initialOpenFirstTopic = true,
                )
            }
        }
        renderScene(File(outDir, "04_settings_logs.png")) {
            CobfReaderTheme {
                CobfReaderApp(
                    initialDemoMode = true,
                    initialTab = AppTab.SETTINGS,
                    initialOpenFirstTopic = true,
                )
            }
        }
        println("Rendered screenshots to ${outDir.absolutePath}")
    }

    private fun renderScene(file: File, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(
            width = WIDTH,
            height = HEIGHT,
            density = Density(1f),
            content = content,
        )
        try {
            val image = scene.render(nanoTime = 0L)
            val data = image.encodeToData(EncodedImageFormat.PNG)
                ?: error("Failed to encode PNG for ${file.name}")
            file.writeBytes(data.bytes)
        } finally {
            scene.close()
        }
    }
}
