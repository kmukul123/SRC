package com.cobf.reader.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * Renders real Compose Multiplatform UI screens directly to PNG files via Skia `ImageComposeScene`
 * so visual layout, contrast, and spacing can be inspected headlessly.
 */
object ScreenshotRenderer {

    private const val WIDTH = 1180
    private const val HEIGHT = 780
    private const val PHONE_WIDTH = 412
    private const val PHONE_HEIGHT = 915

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
        renderScene(File(outDir, "05_android_feed.png"), width = PHONE_WIDTH, height = PHONE_HEIGHT) {
            CobfReaderTheme {
                AndroidFeedPreview()
            }
        }
        renderScene(File(outDir, "06_android_thread.png"), width = PHONE_WIDTH, height = PHONE_HEIGHT) {
            CobfReaderTheme {
                AndroidThreadPreview()
            }
        }
        println("Rendered screenshots to ${outDir.absolutePath}")
    }

    private fun renderScene(
        file: File,
        width: Int = WIDTH,
        height: Int = HEIGHT,
        content: @Composable () -> Unit,
    ) {
        val scene = ImageComposeScene(
            width = width,
            height = height,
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

@Composable
private fun AndroidFeedPreview() {
    val items = listOf(
        Triple("BOC - Boston Omaha Corporation", "ValueHunter · Investment Ideas · 812 replies", "Updated sum-of-the-parts valuation after the Q3 billboard and broadband results."),
        Triple("FFH - Fairfax Financial Holdings", "PremFan · Fairfax Financial · 2450 replies", "Fixed income duration and combined ratio look very solid heading into 2027."),
        Triple("BRK - Berkshire Hathaway Q3", "Compounder · Berkshire Hathaway · 410 replies", "Buyback pace slowed while Treasury bill pile reached a new record."),
    )
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Default.People, null) }, label = { Text("Following") })
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Default.DynamicFeed, null) }, label = { Text("All") })
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Default.Bookmark, null) }, label = { Text("Saved") })
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Default.Group, null) }, label = { Text("Members") })
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") })
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Following", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = {}) { Icon(Icons.Default.Refresh, null) }
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items) { (title, meta, snippet) ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                    Spacer(Modifier.width(6.dp))
                                    Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Default.VisibilityOff, null, modifier = Modifier.size(16.dp))
                            }
                            Text(meta, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(snippet, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AndroidThreadPreview() {
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                Column(Modifier.weight(1f)) {
                    Text("BOC - Boston Omaha Corp", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Page 36/40", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = {}) { Icon(Icons.Default.OpenInBrowser, null) }
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("ValueHunter (1/2)", style = MaterialTheme.typography.labelLarge)
                Row {
                    IconButton(onClick = {}) { Icon(Icons.Default.SkipPrevious, null) }
                    IconButton(onClick = {}) { Icon(Icons.Default.PlayArrow, null) }
                    IconButton(onClick = {}) { Icon(Icons.Default.SkipNext, null) }
                    IconButton(onClick = {}) { Icon(Icons.Default.Stop, null) }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("ValueHunter", fontWeight = FontWeight.Bold)
                            Row {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Icon(Icons.Default.BookmarkBorder, null, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Updated sum-of-the-parts valuation after the Q3 billboard and broadband results.")
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Compounder", fontWeight = FontWeight.Bold)
                            Row {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Icon(Icons.Default.Bookmark, null, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Agreed. Capital allocation discipline has been the key differentiator here.")
                    }
                }
            }
        }
    }
}
