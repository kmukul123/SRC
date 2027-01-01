package com.cobf.reader.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.cobf.reader.auth.StoredSession
import com.cobf.reader.domain.FeedFilter
import com.cobf.reader.logging.AppLogger
import com.cobf.reader.logging.LogLevel
import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.FollowNotifyPref
import com.cobf.reader.model.FollowedMember
import com.cobf.reader.model.IgnoredThreadPref
import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.ReadWatermark
import com.cobf.reader.model.SavedPostEntry
import com.cobf.reader.model.TopicPage
import com.cobf.reader.model.TopicPost
import com.cobf.reader.network.CobfClient
import com.cobf.reader.parser.LinkifyHelper
import com.cobf.reader.parser.PostImagesHelper
import com.cobf.reader.parser.TimestampFormatter
import com.cobf.reader.parser.formatIsoLocal
import com.cobf.reader.sync.LocalFolderSyncTransport
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.cobf.reader.sync.SyncEngine
import com.cobf.reader.tts.SpeechTextFormatter
import com.cobf.reader.tts.TtsPauseSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.awt.Desktop
import java.io.File
import java.net.URI

private val HighContrastDarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0B1220),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF0B1220),
    secondaryContainer = Color(0xFF25354F),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF0F141E),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF131926),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E2636),
    onSurfaceVariant = Color(0xFFDDE3EE),
    surfaceContainerLowest = Color(0xFF0B1019),
    surfaceContainerLow = Color(0xFF131926),
    surfaceContainer = Color(0xFF182030),
    surfaceContainerHigh = Color(0xFF1E2636),
    surfaceContainerHighest = Color(0xFF263145),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF334155),
)

internal enum class AppTab(val label: String) {
    MEMBERS_STREAM("Following"),
    ALL_ACTIVITY("All"),
    SAVED("Saved"),
    MEMBERS("Members"),
    IGNORED("Ignored"),
    SETTINGS("Settings"),
}

fun main(args: Array<String>) {
    if ("--screenshots" in args) {
        ScreenshotRenderer.renderAll()
        return
    }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "COBF Reader (Preview)",
            state = rememberWindowState(width = 1180.dp, height = 780.dp),
        ) {
            MaterialTheme(colorScheme = HighContrastDarkColors) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CobfReaderApp()
                }
            }
        }
    }
}

@Composable
internal fun CobfReaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = HighContrastDarkColors) {
        Surface(modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
internal fun CobfReaderApp(
    initialDemoMode: Boolean = false,
    initialTab: AppTab = AppTab.MEMBERS_STREAM,
    initialOpenFirstTopic: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val stateStore = remember { LocalFileStateStore() }
    val cache = remember { if (initialDemoMode) null else DesktopCacheProvider.open() }
    val credentialStore = remember { WindowsDpapiCredentialStore() }
    var syncFolderPath by remember { mutableStateOf(cache?.getMeta("sync_folder_path").orEmpty()) }
    var cloudSyncEnabled by remember { mutableStateOf(cache?.getMeta("cloud_sync_enabled") == "true") }
    var commaPauseMs by remember {
        mutableIntStateOf(cache?.getMeta("tts_comma_pause_ms")?.toIntOrNull() ?: 250)
    }
    var sentencePauseMs by remember {
        mutableIntStateOf(cache?.getMeta("tts_sentence_pause_ms")?.toIntOrNull() ?: 2000)
    }
    var ttsSpeed by remember {
        mutableStateOf(cache?.getMeta("tts_speed")?.toFloatOrNull() ?: 1.0f)
    }
    var includeQuotesInTts by remember {
        mutableStateOf(cache?.getMeta("tts_include_quotes") == "true")
    }
    var pendingIgnoreItem by remember { mutableStateOf<ActivityItem?>(null) }
    val logger = remember {
        AppLogger(
            initialEnabled = true,
            clock = { System.currentTimeMillis() },
        ).also {
            it.i("App", "COBF Reader started (logging enabled by default)")
            if (initialDemoMode) {
                it.i("Demo", "Loaded sample COBF stream and followed members")
                it.d("Sync", "Local state ready; Drive sync not connected yet")
            }
        }
    }
    val loggingEnabled by logger.enabledFlow.collectAsState()
    val logEntries by logger.entriesFlow.collectAsState()
    val errorCount = logEntries.count { it.level == LogLevel.ERROR }
    var showErrorsOnly by remember { mutableStateOf(false) }
    val tts = remember { WindowsTtsEngine() }
    val httpClient = remember { HttpClient(OkHttp) }

    val savedSession = remember {
        if (initialDemoMode) null else credentialStore.loadSession()
    }

    var syncState by remember { mutableStateOf(stateStore.load()) }
    var cookieHeader by remember { mutableStateOf(savedSession?.cookieHeader.orEmpty()) }
    var loggedIn by remember { mutableStateOf(initialDemoMode || savedSession != null) }
    var demoMode by remember { mutableStateOf(initialDemoMode) }

    var activeTab by remember { mutableStateOf(initialTab) }
    var streamItems by remember {
        mutableStateOf(
            if (initialDemoMode) sampleItems()
            else cache?.getActivityItems("followed_members", limit = 500L).orEmpty(),
        )
    }
    var followedMembersOnServer by remember {
        mutableStateOf(if (initialDemoMode) sampleFollowedMembers() else emptyList())
    }
    var csrfKey by remember { mutableStateOf<String?>(savedSession?.csrfKey) }
    var selectedItem by remember {
        mutableStateOf(if (initialDemoMode && initialOpenFirstTopic) sampleItems().firstOrNull() else null)
    }
    var openTopic by remember {
        mutableStateOf(
            if (initialDemoMode && initialOpenFirstTopic) {
                sampleItems().firstOrNull()?.let { sampleTopic(it) }
            } else {
                null
            },
        )
    }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember {
        mutableStateOf<String?>(if (initialDemoMode) "Demo mode — showing sample COBF data" else null)
    }

    // TTS state
    var ttsPlaying by remember { mutableStateOf(false) }
    var ttsIndex by remember { mutableIntStateOf(-1) }
    var ttsJob by remember { mutableStateOf<Job?>(null) }

    val client = remember(cookieHeader) {
        CobfClient(
            httpClient = httpClient,
            cookieHeaderProvider = { cookieHeader.trim().ifBlank { null } },
        )
    }

    fun persist(next: LocalSyncState) {
        syncState = next
        stateStore.save(next)
    }

    fun stopTts() {
        ttsJob?.cancel()
        ttsJob = null
        tts.stop()
        ttsPlaying = false
        ttsIndex = -1
    }

        fun startTtsFrom(index: Int, posts: List<TopicPost>) {
        if (posts.isEmpty()) return
        stopTts()
        logger.i("TTS", "Starting read-aloud from post ${index + 1}/${posts.size}")
        ttsPlaying = true
        ttsJob = scope.launch {
            var i = index.coerceIn(0, posts.lastIndex)
            while (i < posts.size) {
                ttsIndex = i
                val speech = SpeechTextFormatter.formatForSpeech(posts[i], includeQuotes = includeQuotesInTts)
                val sapiRate = ((ttsSpeed - 1.0f) * 5.0f).toInt().coerceIn(-10, 10)
                val completed = tts.speak(
                    text = speech,
                    rate = sapiRate,
                    pauseSettings = TtsPauseSettings(
                        commaPauseMs = commaPauseMs,
                        sentencePauseMs = sentencePauseMs,
                    ),
                )
                if (!completed) break
                openTopic?.let { topic ->
                    val currentPost = posts[i]
                    val prevWm = syncState.readWatermarks[topic.topicId]
                    val newTs = maxOf(prevWm?.lastReadTimestampUnix ?: 0L, System.currentTimeMillis() / 1000L)
                    persist(
                        syncState.copy(
                            readWatermarks = syncState.readWatermarks + (
                                topic.topicId to ReadWatermark(
                                    topicId = topic.topicId,
                                    lastReadCommentId = currentPost.commentId,
                                    lastReadTimestampUnix = newTs,
                                )
                                ),
                        ),
                    )
                }
                i++
            }
            ttsPlaying = false
            ttsIndex = -1
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopTts()
            httpClient.close()
        }
    }

    fun loadStream(tab: AppTab) {
        if (demoMode) {
            streamItems = sampleItems()
            followedMembersOnServer = sampleFollowedMembers()
            statusMessage = "Demo mode — showing sample COBF data"
            return
        }
        val url = when (tab) {
            AppTab.MEMBERS_STREAM -> CobfClient.MEMBERS_I_FOLLOW_URL
            AppTab.ALL_ACTIVITY -> CobfClient.ALL_ACTIVITY_URL
            else -> return
        }
        val streamKey = if (tab == AppTab.MEMBERS_STREAM) "followed_members" else "all"
        scope.launch {
            isLoading = true
            statusMessage = null
            runCatching {
                val page = client.fetchStream(url)
                streamItems = page.items
                csrfKey = page.csrfKey
                cache?.saveActivityItems(streamKey, page.items)
                statusMessage = "Loaded ${page.items.size} items"
                logger.i("Net", "Loaded and cached ${page.items.size} items ($streamKey)")
            }.onFailure { err ->
                val cached = cache?.getActivityItems(streamKey).orEmpty()
                if (cached.isNotEmpty()) {
                    streamItems = cached
                    statusMessage = "Offline — showing ${cached.size} cached items"
                    logger.w("Cache", "Network failed; loaded ${cached.size} cached items ($streamKey)")
                } else {
                    statusMessage = "Error: ${err.message}"
                    logger.e("Net", "Stream load failed ($streamKey)", err)
                }
            }
            isLoading = false
        }
    }

    fun loadMore() {
        if (demoMode) {
            statusMessage = "No older items in demo mode"
            return
        }
        val oldest = streamItems.minOfOrNull { it.timestampUnix } ?: return
        val key = csrfKey ?: run {
            statusMessage = "Missing csrfKey — refresh stream first"
            return
        }
        val url = if (activeTab == AppTab.MEMBERS_STREAM) {
            CobfClient.MEMBERS_I_FOLLOW_URL
        } else {
            CobfClient.ALL_ACTIVITY_URL
        }
        scope.launch {
            isLoading = true
            runCatching {
                val page = client.loadMoreActivity(url, beforeTimestamp = oldest, csrfKey = key)
                val existingIds = streamItems.map { it.commentId }.toSet()
                streamItems = streamItems + page.items.filterNot { it.commentId in existingIds }
                statusMessage = "Appended ${page.items.size} older items"
            }.onFailure { err ->
                statusMessage = "Load more failed: ${err.message}"
            }
            isLoading = false
        }
    }

    // Background 15-minute auto-poll while logged in on Windows (skipped in demo mode).
    LaunchedEffect(loggedIn, demoMode, cookieHeader) {
        if (!loggedIn || demoMode || cookieHeader.isBlank()) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(15L * 60L * 1000L)
            logger.d("Poll", "Running 15-minute background refresh")
            loadStream(activeTab)
        }
    }

    fun openThread(item: ActivityItem) {
        stopTts()
        selectedItem = item
        if (demoMode) {
            openTopic = sampleTopic(item)
            return
        }
        scope.launch {
            isLoading = true
            runCatching {
                val page = client.fetchTopicPage(item.url)
                openTopic = page
                cache?.saveTopicPage(page, System.currentTimeMillis())
                logger.i("Cache", "Opened and cached topic ${page.topicId} (${page.posts.size} posts)")
            }.onFailure { err ->
                val cached = cache?.getTopicPage(item.topicId, 1)
                if (cached != null) {
                    openTopic = cached
                    statusMessage = "Offline — showing cached thread"
                    logger.w("Cache", "Loaded cached topic ${item.topicId}")
                } else {
                    statusMessage = "Failed to open thread: ${err.message}"
                    logger.e("Net", "Failed to open topic ${item.topicId}", err)
                }
            }
            isLoading = false
        }
    }

    if (!loggedIn) {
        LoginScreen(
            cookieHeader = cookieHeader,
            isSigningIn = isLoading,
            statusMessage = statusMessage,
            onCookieChange = { cookieHeader = it },
            onBrowserLogin = {
                scope.launch {
                    isLoading = true
                    statusMessage = "Opening Microsoft Edge for COBF sign-in..."
                    logger.i("Auth", "Launching Edge browser window for login")
                    runCatching {
                        val capturedCookies = WindowsBrowserLogin.loginAndCaptureCookies()
                        cookieHeader = capturedCookies
                        demoMode = false
                        loggedIn = true
                        activeTab = AppTab.MEMBERS_STREAM
                        val browserClient = CobfClient(
                            httpClient = httpClient,
                            cookieHeaderProvider = { capturedCookies },
                        )
                        val stream = browserClient.fetchStream(CobfClient.MEMBERS_I_FOLLOW_URL)
                        streamItems = stream.items
                        csrfKey = stream.csrfKey
                        cache?.saveActivityItems("followed_members", stream.items)
                        followedMembersOnServer = browserClient.fetchFollowedMembers()
                        credentialStore.saveSession(
                            StoredSession(
                                cookieHeader = capturedCookies,
                                csrfKey = stream.csrfKey,
                                savedAtEpochMs = System.currentTimeMillis(),
                            ),
                        )
                        logger.i("Auth", "Captured & DPAPI-encrypted session · ${stream.items.size} items, ${followedMembersOnServer.size} followed members")
                        statusMessage = "Signed in · ${stream.items.size} items · ${followedMembersOnServer.size} followed members"
                    }.onFailure { err ->
                        logger.e("Auth", "Browser login failed", err)
                        statusMessage = "Login failed: ${err.message}"
                    }
                    isLoading = false
                }
            },
            onSignIn = {
                demoMode = false
                loggedIn = true
                activeTab = AppTab.MEMBERS_STREAM
                scope.launch {
                    isLoading = true
                    runCatching {
                        val stream = client.fetchStream(CobfClient.MEMBERS_I_FOLLOW_URL)
                        streamItems = stream.items
                        csrfKey = stream.csrfKey
                        cache?.saveActivityItems("followed_members", stream.items)
                        followedMembersOnServer = client.fetchFollowedMembers()
                        credentialStore.saveSession(
                            StoredSession(
                                cookieHeader = cookieHeader.trim(),
                                csrfKey = stream.csrfKey,
                                savedAtEpochMs = System.currentTimeMillis(),
                            ),
                        )
                        statusMessage = "Saved encrypted session (DPAPI) · loaded ${stream.items.size} items and ${followedMembersOnServer.size} followed members"
                    }.onFailure { err ->
                        statusMessage = "Sign-in load failed: ${err.message}"
                    }
                    isLoading = false
                }
            },
            onUseDemo = {
                demoMode = true
                loggedIn = true
                streamItems = sampleItems()
                followedMembersOnServer = sampleFollowedMembers()
                activeTab = AppTab.MEMBERS
                statusMessage = "Demo mode — select followed members to track"
            },
        )
        return
    }

    Row(modifier = Modifier.fillMaxSize()) {
        NavigationRail(modifier = Modifier.fillMaxHeight()) {
            Spacer(Modifier.height(12.dp))
            AppTab.entries.forEach { tab ->
                NavigationRailItem(
                    selected = activeTab == tab,
                    onClick = {
                        activeTab = tab
                        if (tab == AppTab.MEMBERS_STREAM || tab == AppTab.ALL_ACTIVITY) {
                            loadStream(tab)
                        }
                    },
                    icon = {
                        val icon = when (tab) {
                            AppTab.MEMBERS_STREAM -> Icons.Default.People
                            AppTab.ALL_ACTIVITY -> Icons.Default.DynamicFeed
                            AppTab.SAVED -> Icons.Default.Bookmark
                            AppTab.MEMBERS -> Icons.Default.Group
                            AppTab.IGNORED -> Icons.Default.VisibilityOff
                            AppTab.SETTINGS -> Icons.Default.Settings
                        }
                        if (tab == AppTab.SETTINGS && errorCount > 0) {
                            BadgedBox(badge = { Badge { Text(errorCount.toString()) } }) {
                                Icon(icon, contentDescription = tab.label)
                            }
                        } else {
                            Icon(icon, contentDescription = tab.label)
                        }
                    },
                    label = { Text(tab.label, maxLines = 1) },
                )
            }
            Spacer(Modifier.weight(1f))
            NavigationRailItem(
                selected = false,
                onClick = {
                    stopTts()
                    if (!demoMode) credentialStore.clearSession()
                    cookieHeader = ""
                    csrfKey = null
                    streamItems = emptyList()
                    openTopic = null
                    selectedItem = null
                    loggedIn = false
                    demoMode = false
                    statusMessage = null
                },
                icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out") },
                label = { Text("Sign out", maxLines = 1) },
            )
            Spacer(Modifier.height(8.dp))
        }

        // Left pane: Feed / Saved / Followed Members / Ignored Threads
        Column(
            modifier = Modifier
                .width(420.dp)
                .fillMaxHeight()
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = activeTab.label,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (activeTab == AppTab.MEMBERS_STREAM || activeTab == AppTab.ALL_ACTIVITY) {
                        IconButton(onClick = {
                            if (demoMode) {
                                statusMessage = "Demo: marked all items read"
                                logger.i("Read", "Demo: mark site read")
                            } else {
                                val key = csrfKey ?: run {
                                    statusMessage = "Missing csrfKey — refresh first"
                                    return@IconButton
                                }
                                scope.launch {
                                    runCatching {
                                        val ok = client.markSiteRead(key)
                                        if (ok) {
                                            statusMessage = "Marked site read on COBF"
                                            logger.i("Read", "Marked site read on server")
                                            loadStream(activeTab)
                                        }
                                    }.onFailure { err ->
                                        logger.e("Read", "Mark site read failed", err)
                                    }
                                }
                            }
                        }) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Mark site read")
                        }
                    }
                    IconButton(onClick = { loadStream(activeTab) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            when (activeTab) {
                AppTab.MEMBERS_STREAM, AppTab.ALL_ACTIVITY -> {
                    val visible = FeedFilter.groupByTopic(FeedFilter.hideIgnored(streamItems, syncState))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visible, key = { it.commentId }) { item ->
                            val isUnread = FeedFilter.isEffectivelyUnread(item, syncState)
                            ActivityCard(
                                item = item,
                                isUnread = isUnread,
                                isSelected = selectedItem?.commentId == item.commentId,
                                onClick = { openThread(item) },
                                onPlay = {
                                    stopTts()
                                    selectedItem = item
                                    if (demoMode) {
                                        val t = sampleTopic(item)
                                        openTopic = t
                                        startTtsFrom(0, t.posts)
                                    } else {
                                        val cached = cache?.getTopicPage(item.topicId, 1)
                                        if (cached != null) {
                                            openTopic = cached
                                            startTtsFrom(0, cached.posts)
                                        } else {
                                            scope.launch {
                                                runCatching {
                                                    val fresh = client.fetchTopicPage(item.url)
                                                    openTopic = fresh
                                                    cache?.saveTopicPage(fresh, System.currentTimeMillis())
                                                    startTtsFrom(0, fresh.posts)
                                                }.onFailure { err ->
                                                    logger.e("Net", "Failed to open topic for TTS", err)
                                                }
                                            }
                                        }
                                    }
                                },
                                onIgnore = { pendingIgnoreItem = item },
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { loadMore() },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            ) {
                                Text("Load more activity")
                            }
                        }
                    }
                }

                AppTab.SAVED -> {
                    val saved = syncState.savedPosts.values.filterNot { it.isDeleted }
                        .sortedByDescending { it.savedAt }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(saved, key = { it.commentId }) { entry ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(entry.title, fontWeight = FontWeight.SemiBold)
                                    Text(entry.authorName, style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(entry.excerpt, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        TextButton(onClick = { openInBrowser(entry.url) }) {
                                            Text("Open in browser")
                                        }
                                        TextButton(onClick = {
                                            val now = System.currentTimeMillis()
                                            persist(
                                                syncState.copy(
                                                    savedPosts = syncState.savedPosts + (
                                                        entry.commentId to entry.copy(isDeleted = true, updatedAt = now)
                                                        ),
                                                ),
                                            )
                                        }) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AppTab.MEMBERS -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(followedMembersOnServer, key = { it.memberId }) { member ->
                            val pref = syncState.followedMembers[member.memberId]
                            val notify = pref?.let { !it.isDeleted && it.notify } ?: false
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(member.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            member.notifyFrequency ?: "COBF Member",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (notify) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                                            contentDescription = "Notifications",
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Switch(
                                            checked = notify,
                                            onCheckedChange = { on ->
                                                val now = System.currentTimeMillis()
                                                persist(
                                                    syncState.copy(
                                                        followedMembers = syncState.followedMembers + (
                                                            member.memberId to FollowNotifyPref(
                                                                id = member.memberId,
                                                                displayName = member.name,
                                                                enabledInApp = true,
                                                                notify = on,
                                                                updatedAt = now,
                                                            )
                                                            ),
                                                    ),
                                                )
                                                val key = csrfKey
                                                if (!demoMode && key != null) {
                                                    scope.launch {
                                                        runCatching {
                                                            client.followOrUpdateNotify(
                                                                followApp = "core",
                                                                followArea = "member",
                                                                followId = member.memberId,
                                                                followType = if (on) "immediate" else "none",
                                                                csrfKey = key,
                                                            )
                                                            logger.i("Follow", "Synced member ${member.memberId} notify=$on to COBF")
                                                        }.onFailure { err ->
                                                            logger.e("Follow", "Server follow sync failed for member ${member.memberId}", err)
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AppTab.IGNORED -> {
                    val ignored = syncState.ignoredThreads.values.filterNot { it.isDeleted }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ignored, key = { it.topicId }) { entry ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(entry.title.ifBlank { "Topic ${entry.topicId}" })
                                    TextButton(onClick = {
                                        persist(
                                            syncState.copy(
                                                ignoredThreads = syncState.ignoredThreads + (
                                                    entry.topicId to entry.copy(
                                                        isDeleted = true,
                                                        updatedAt = System.currentTimeMillis(),
                                                    )
                                                    ),
                                            ),
                                        )
                                    }) {
                                        Text("Unignore")
                                    }
                                }
                            }
                        }
                    }
                }

                AppTab.SETTINGS -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Local cache & Sync", fontWeight = FontWeight.SemiBold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Cloud / folder sync", fontWeight = FontWeight.Medium)
                                        Text(
                                            "Off = local device only (still fetches from COBF normally).",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    Switch(
                                        checked = cloudSyncEnabled,
                                        onCheckedChange = { on ->
                                            cloudSyncEnabled = on
                                            cache?.setMeta("cloud_sync_enabled", on.toString())
                                            logger.i("Sync", if (on) "Cloud/folder sync enabled" else "Cloud/folder sync disabled (local only)")
                                        },
                                    )
                                }
                                Text(
                                    "Synced state (cobf_state.json) is separate from offline cache (cobf_cache.db).",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                OutlinedTextField(
                                    value = syncFolderPath,
                                    onValueChange = {
                                        syncFolderPath = it
                                        cache?.setMeta("sync_folder_path", it.trim())
                                    },
                                    label = { Text("Shared sync folder path") },
                                    singleLine = true,
                                    enabled = cloudSyncEnabled,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = cloudSyncEnabled,
                                        onClick = {
                                            val path = syncFolderPath.trim()
                                            if (path.isBlank()) {
                                                logger.w("Sync", "Enter a shared folder path before syncing")
                                                return@Button
                                            }
                                            scope.launch {
                                                runCatching {
                                                    val engine = SyncEngine(LocalFolderSyncTransport(File(path)))
                                                    val result = engine.sync(syncState)
                                                    persist(result.mergedState)
                                                    logger.i("Sync", "Synced cobf_state.json (uploaded=${result.uploadedToRemote})")
                                                }.onFailure { err ->
                                                    logger.e("Sync", "Folder sync failed", err)
                                                }
                                            }
                                        },
                                    ) {
                                        Text("Sync Now")
                                    }
                                    OutlinedButton(onClick = {
                                        cache?.clearContentCache()
                                        logger.i("Cache", "Cleared offline cache (preferences & bookmarks preserved)")
                                    }) {
                                        Text("Clear Cache")
                                    }
                                }
                                if (cloudSyncEnabled) {
                                    OutlinedButton(
                                        onClick = {
                                            GoogleDriveOAuthHelper.openBrowserForDriveConnect()
                                                .onSuccess { msg ->
                                                    statusMessage = msg
                                                    logger.i("Drive", msg)
                                                }
                                                .onFailure { err ->
                                                    statusMessage = err.message
                                                    logger.w("Drive", err.message ?: "Google Drive not configured")
                                                }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Connect Google Drive (Browser)")
                                    }
                                }
                            }
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("Read aloud pauses (TTS)", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Comma pause: ${commaPauseMs} ms",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Slider(
                                    value = commaPauseMs.toFloat(),
                                    onValueChange = {
                                        val v = (it.toInt() / 50) * 50
                                        commaPauseMs = v
                                        cache?.setMeta("tts_comma_pause_ms", v.toString())
                                    },
                                    valueRange = 0f..1000f,
                                )
                                Text(
                                    "Sentence pause: ${sentencePauseMs} ms",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Slider(
                                    value = sentencePauseMs.toFloat(),
                                    onValueChange = {
                                        val v = (it.toInt() / 50) * 50
                                        sentencePauseMs = v
                                        cache?.setMeta("tts_sentence_pause_ms", v.toString())
                                    },
                                    valueRange = 0f..3000f,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Read quoted replies aloud", style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = includeQuotesInTts,
                                        onCheckedChange = { on ->
                                            includeQuotesInTts = on
                                            cache?.setMeta("tts_include_quotes", on.toString())
                                        },
                                    )
                                }
                            }
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Enable app logging", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "On by default. Secrets (cookies, csrfKey, passwords) are auto-redacted.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Switch(
                                    checked = loggingEnabled,
                                    onCheckedChange = { on ->
                                        if (on) {
                                            logger.enabled = true
                                            logger.i("Settings", "Logging enabled")
                                        } else {
                                            logger.i("Settings", "Logging disabled")
                                            logger.enabled = false
                                        }
                                    },
                                )
                            }
                        }
                        val visibleLogs = if (showErrorsOnly) {
                            logEntries.filter { it.level == LogLevel.ERROR || it.level == LogLevel.WARN }
                        } else {
                            logEntries
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = !showErrorsOnly,
                                onClick = { showErrorsOnly = false },
                                label = { Text("All (${logEntries.size})") },
                            )
                            FilterChip(
                                selected = showErrorsOnly,
                                onClick = { showErrorsOnly = true },
                                label = { Text("Errors ($errorCount)") },
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { logger.clear() }) {
                                Text("Clear")
                            }
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (visibleLogs.isEmpty()) {
                                item {
                                    Text(
                                        if (showErrorsOnly) "No errors or warnings recorded." else "No logs recorded.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                items(visibleLogs.asReversed()) { entry ->
                                    val levelColor = when (entry.level) {
                                        LogLevel.ERROR -> Color(0xFFF87171)
                                        LogLevel.WARN -> Color(0xFFFBBF24)
                                        LogLevel.INFO -> MaterialTheme.colorScheme.primary
                                        LogLevel.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Text(
                                        text = "[${entry.level}] ${entry.tag}: ${entry.message}",
                                        color = levelColor,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Divider between list & detail panes
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant),
        )

        // Right pane: Thread Reader + TTS Auto-Advance Controls
        Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp)) {
            val topic = openTopic
            if (topic == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Select a thread from the feed to read or listen aloud.")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(topic.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Page ${topic.currentPage} of ${topic.totalPages} · ${topic.posts.size} posts",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val topicPref = syncState.followedTopics[topic.topicId]
                        val topicNotify = topicPref?.let { !it.isDeleted && it.notify } ?: false
                        IconButton(onClick = {
                            val now = System.currentTimeMillis()
                            persist(
                                syncState.copy(
                                    followedTopics = syncState.followedTopics + (
                                        topic.topicId to FollowNotifyPref(
                                            id = topic.topicId,
                                            displayName = topic.title,
                                            enabledInApp = true,
                                            notify = !topicNotify,
                                            updatedAt = now,
                                        )
                                        ),
                                ),
                            )
                        }) {
                            Icon(
                                if (topicNotify) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                                contentDescription = "Toggle thread notifications",
                            )
                        }
                        selectedItem?.let { item ->
                            IconButton(onClick = { openInBrowser(item.url) }) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = "Open in browser")
                            }
                        }
                    }
                }

                // TTS Read-Aloud Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Read aloud:", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = {
                        val prev = (ttsIndex - 1).coerceAtLeast(0)
                        startTtsFrom(prev, topic.posts)
                    }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous post")
                    }
                    IconButton(onClick = {
                        if (ttsPlaying) {
                            stopTts()
                        } else {
                            startTtsFrom(if (ttsIndex >= 0) ttsIndex else 0, topic.posts)
                        }
                    }) {
                        Icon(
                            if (ttsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                        )
                    }
                    IconButton(onClick = {
                        val next = (ttsIndex + 1).coerceAtMost(topic.posts.lastIndex)
                        startTtsFrom(next, topic.posts)
                    }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next post")
                    }
                    IconButton(onClick = { stopTts() }) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop")
                    }
                    TextButton(onClick = {
                        val next = (((ttsSpeed - 0.1f) * 10f).roundToInt() / 10f).coerceAtLeast(0.5f)
                        ttsSpeed = next
                        cache?.setMeta("tts_speed", next.toString())
                    }) { Text("-") }
                    Text(String.format("%.1fx", ttsSpeed), style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = {
                        val next = (((ttsSpeed + 0.1f) * 10f).roundToInt() / 10f).coerceAtMost(2.5f)
                        ttsSpeed = next
                        cache?.setMeta("tts_speed", next.toString())
                    }) { Text("+") }
                    if (ttsIndex in topic.posts.indices) {
                        Text(
                            "Speaking ${topic.posts[ttsIndex].authorName} (${ttsIndex + 1}/${topic.posts.size})",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val lastReadId = syncState.readWatermarks[topic.topicId]?.lastReadCommentId
                    val lastReadIdx = if (lastReadId != null) {
                        topic.posts.indexOfFirst { it.commentId == lastReadId }
                    } else {
                        -1
                    }
                    itemsIndexed(topic.posts, key = { _, p -> p.commentId }) { idx, post ->
                        val isSaved = syncState.savedPosts[post.commentId]?.isDeleted == false
                        val isSpeaking = idx == ttsIndex
                        val isFirstUnread = (lastReadIdx >= 0 && idx == lastReadIdx + 1) ||
                            (demoMode && idx == 1 && lastReadIdx < 0)
                        val isUnreadPost = (lastReadIdx >= 0 && idx > lastReadIdx) ||
                            (demoMode && idx == 1 && lastReadIdx < 0)
                        if (isFirstUnread) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Unread messages",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSpeaking) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isUnreadPost) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(post.authorName, fontWeight = FontWeight.Bold)
                                        }
                                        formatIsoLocal(post.timestampIso)?.let { ts ->
                                            Text(ts, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            val newLastReadId = if (isUnreadPost) {
                                                post.commentId
                                            } else {
                                                topic.posts.getOrNull(idx - 1)?.commentId
                                            }
                                            val updatedMap = if (newLastReadId == null) {
                                                syncState.readWatermarks - topic.topicId
                                            } else {
                                                syncState.readWatermarks + (
                                                    topic.topicId to ReadWatermark(
                                                        topicId = topic.topicId,
                                                        lastReadCommentId = newLastReadId,
                                                        lastReadTimestampUnix = System.currentTimeMillis() / 1000L,
                                                    )
                                                    )
                                            }
                                            persist(syncState.copy(readWatermarks = updatedMap))
                                        }) {
                                            Icon(
                                                if (isUnreadPost) Icons.Default.MarkEmailRead else Icons.Default.MarkEmailUnread,
                                                contentDescription = if (isUnreadPost) "Mark read" else "Mark unread",
                                            )
                                        }
                                        IconButton(onClick = { startTtsFrom(idx, topic.posts) }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Read from here")
                                        }
                                        IconButton(onClick = {
                                            val now = System.currentTimeMillis()
                                            val entry = SavedPostEntry(
                                                commentId = post.commentId,
                                                topicId = topic.topicId,
                                                title = topic.title,
                                                authorName = post.authorName,
                                                excerpt = post.bodyPlainText.take(400),
                                                url = post.permalink ?: selectedItem?.url.orEmpty(),
                                                savedAt = now,
                                                updatedAt = now,
                                                isDeleted = isSaved,
                                            )
                                            persist(
                                                syncState.copy(
                                                    savedPosts = syncState.savedPosts + (post.commentId to entry),
                                                ),
                                            )
                                        }) {
                                            Icon(
                                                if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = "Save post",
                                            )
                                        }
                                    }
                                }
                                if (post.quotes.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    post.quotes.forEach { q ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .padding(8.dp),
                                        ) {
                                            Text(
                                                "${q.username ?: "Quote"}: ${q.bodyText}",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                val rawPostText = post.bodyPlainText.ifBlank { "(No plain text)" }
                                val linkColor = MaterialTheme.colorScheme.primary
                                val annotated = remember(rawPostText, linkColor) {
                                    buildAnnotatedString {
                                        append(rawPostText)
                                        LinkifyHelper.findLinks(rawPostText).forEach { range ->
                                            addLink(
                                                LinkAnnotation.Url(
                                                    url = range.url,
                                                    styles = TextLinkStyles(
                                                        style = SpanStyle(
                                                            color = linkColor,
                                                            textDecoration = TextDecoration.Underline,
                                                        ),
                                                    ),
                                                ),
                                                start = range.start,
                                                end = range.endExclusive,
                                            )
                                        }
                                    }
                                }
                                Text(annotated)
                                val imageUrls = remember(post.bodyHtml) { PostImagesHelper.extractImageUrls(post.bodyHtml) }
                                if (imageUrls.isNotEmpty()) {
                                    val platformContext = LocalPlatformContext.current
                                    Spacer(Modifier.height(8.dp))
                                    imageUrls.forEach { imageUrl ->
                                        val req = remember(imageUrl, cookieHeader) {
                                            ImageRequest.Builder(platformContext)
                                                .data(imageUrl)
                                                .httpHeaders(
                                                    NetworkHeaders.Builder().apply {
                                                        cookieHeader.takeIf { it.isNotBlank() }?.let { set("Cookie", it) }
                                                        set("Referer", CobfClient.BASE_FORUM_URL)
                                                    }.build(),
                                                )
                                                .build()
                                        }
                                        AsyncImage(
                                            model = req,
                                            contentDescription = "Post image",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingIgnoreItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingIgnoreItem = null },
            title = { Text("Ignore thread?") },
            text = { Text("Hide \"${item.title}\" from your feeds and mute its notifications?") },
            confirmButton = {
                Button(onClick = {
                    persist(
                        syncState.copy(
                            ignoredThreads = syncState.ignoredThreads + (
                                item.topicId to IgnoredThreadPref(
                                    topicId = item.topicId,
                                    title = item.title,
                                    updatedAt = System.currentTimeMillis(),
                                    isDeleted = false,
                                )
                                ),
                        ),
                    )
                    pendingIgnoreItem = null
                }) {
                    Text("Ignore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingIgnoreItem = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun LoginScreen(
    cookieHeader: String,
    isSigningIn: Boolean,
    statusMessage: String?,
    onCookieChange: (String) -> Unit,
    onBrowserLogin: () -> Unit,
    onSignIn: () -> Unit,
    onUseDemo: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(modifier = Modifier.width(520.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("COBF Reader", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Sign in once via Microsoft Edge — cookies are captured automatically and " +
                        "encrypted locally with Windows DPAPI (password is never stored or synced).",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(onClick = onBrowserLogin, enabled = !isSigningIn) {
                        Text(if (isSigningIn) "Waiting for login..." else "Sign in with Browser (Edge)")
                    }
                    OutlinedButton(onClick = onUseDemo, enabled = !isSigningIn) {
                        Text("Open Demo Mode")
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                OutlinedTextField(
                    value = cookieHeader,
                    onValueChange = onCookieChange,
                    label = { Text("Optional: manual Cookie header") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = onSignIn,
                    enabled = cookieHeader.isNotBlank() && !isSigningIn,
                ) {
                    Text("Load with Cookie")
                }
            }
        }
    }
}

@Composable
private fun ActivityCard(
    item: ActivityItem,
    isUnread: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onIgnore: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        item.title,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                        color = if (isUnread) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlay, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Listen", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onIgnore, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = "Ignore thread", modifier = Modifier.size(16.dp))
                    }
                }
            }
            val ts = formatIsoLocal(item.timestampIso)
            Text(
                buildString {
                    append(item.authorName)
                    if (!item.forumName.isNullOrBlank()) append(" · ${item.forumName}")
                    if (item.replyCount != null) append(" · ${item.replyCount} replies")
                    if (ts != null) append(" · $ts")
                },
                style = MaterialTheme.typography.labelSmall,
            )
            if (item.snippet.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    item.snippet,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun openInBrowser(url: String) {
    if (url.isBlank()) return
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(url))
        }
    }
}

private fun sampleFollowedMembers() = listOf(
    FollowedMember("1", "PremFan", "https://thecobf.com/forum/profile/1-premfan/", notifyFrequency = "Immediate notification"),
    FollowedMember("2", "ValueHunter", "https://thecobf.com/forum/profile/2-valuehunter/", notifyFrequency = "No notifications"),
    FollowedMember("3", "Compounder", "https://thecobf.com/forum/profile/3-compounder/", notifyFrequency = "Immediate notification"),
)

private fun sampleItems() = listOf(
    ActivityItem(
        commentId = "720077",
        topicId = "14738",
        title = "BOC - Boston Omaha Corporation",
        url = "https://thecobf.com/forum/topic/14738-boc-boston-omaha-corporation/?do=findComment&comment=720077",
        isUnread = true,
        authorName = "ValueHunter",
        authorId = "2",
        forumName = "Investment Ideas",
        snippet = "Updated sum-of-the-parts valuation after the Q3 billboard and broadband results.",
        timestampUnix = 1798755900L,
        replyCount = 812,
    ),
    ActivityItem(
        commentId = "720050",
        topicId = "10200",
        title = "FFH - Fairfax Financial Holdings",
        url = "https://thecobf.com/forum/topic/10200-ffh/?do=findComment&comment=720050",
        isUnread = false,
        authorName = "PremFan",
        authorId = "1",
        forumName = "Fairfax Financial",
        snippet = "Fixed income duration and combined ratio look very solid heading into 2027.",
        timestampUnix = 1798755714L,
        replyCount = 2450,
    ),
)

private fun sampleTopic(item: ActivityItem) = TopicPage(
    topicId = item.topicId,
    title = item.title,
    currentPage = 1,
    totalPages = 3,
    isFollowing = true,
    followId = item.topicId,
    posts = listOf(
        TopicPost(
            commentId = item.commentId,
            authorName = item.authorName,
            timestampIso = "2027-01-01T00:10:00Z",
            permalink = item.url,
            bodyHtml = "<p>${item.snippet}</p>",
            bodyPlainText = item.snippet,
        ),
        TopicPost(
            commentId = "${item.commentId}_2",
            authorName = "Compounder",
            timestampIso = "2027-01-01T00:15:00Z",
            permalink = item.url,
            bodyHtml = "<p>Agreed. Capital allocation discipline has been the key differentiator here.</p>",
            bodyPlainText = "Agreed. Capital allocation discipline has been the key differentiator here.",
        ),
    ),
)
