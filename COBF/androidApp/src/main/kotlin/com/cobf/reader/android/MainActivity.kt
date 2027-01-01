package com.cobf.reader.android

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.cobf.reader.auth.StoredSession
import com.cobf.reader.cache.CobfCacheDatabase
import com.cobf.reader.cache.LocalCacheRepository
import com.cobf.reader.domain.FeedFilter
import com.cobf.reader.logging.AppLogger
import com.cobf.reader.logging.LogLevel
import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.FollowNotifyPref
import com.cobf.reader.model.FollowedMember
import com.cobf.reader.model.FollowedTopic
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
import com.cobf.reader.tts.SpeechTextFormatter
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val HighContrastSlateDark = darkColorScheme(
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

private enum class MobileTab(val label: String) {
    FOLLOWING("Following"),
    ALL("All"),
    SAVED("Saved"),
    MEMBERS("Members"),
    SETTINGS("Settings"),
}

private enum class FollowingFilter(val label: String) {
    BOTH("Both"),
    MEMBERS("Members"),
    TOPICS("Topics"),
}

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CobfPollWorker.schedule(this, intervalMinutes = 30L)
        setContent {
            MaterialTheme(colorScheme = HighContrastSlateDark) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CobfAndroidApp(activity = this)
                }
            }
        }
    }

    fun authenticateWithBiometric(onSuccess: () -> Unit, onFallback: () -> Unit) {
        val manager = BiometricManager.from(this)
        val canAuth = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            onFallback()
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock COBF Session")
            .setSubtitle("Use your fingerprint to decrypt your saved COBF login")
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CobfAndroidApp(activity: MainActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stateStore = remember { AndroidLocalStateStore(context) }
    val cacheHolder = remember {
        val driver = AndroidSqliteDriver(CobfCacheDatabase.Schema, context.applicationContext, "cobf_cache.db")
        driver to LocalCacheRepository(CobfCacheDatabase(driver))
    }
    val cache = cacheHolder.second
    val credentialStore = remember { AndroidKeystoreCredentialStore(context) }
    val logger = remember {
        AppLogger(initialEnabled = true, clock = { System.currentTimeMillis() }).also { log ->
            log.i("App", "COBF Android started (logging enabled by default)")
            cache.getMeta(CobfPollWorker.POLL_LOG_KEY)
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                ?.forEach { raw ->
                    val parts = raw.split("|", limit = 4)
                    if (parts.size == 4) {
                        val level = runCatching { LogLevel.valueOf(parts[0]) }.getOrDefault(LogLevel.INFO)
                        log.log(level, parts[1], parts[3])
                    }
                }
        }
    }
    val loggingEnabled by logger.enabledFlow.collectAsState()
    val logEntries by logger.entriesFlow.collectAsState()
    val errorCount = logEntries.count { it.level == LogLevel.ERROR }
    val tts = remember { AndroidTtsEngine(context) }
    val httpClient = remember { HttpClient(OkHttp) }

    var syncState by remember { mutableStateOf(stateStore.load()) }
    var session by remember { mutableStateOf<StoredSession?>(null) }
    var showWebLogin by remember { mutableStateOf(false) }
    var demoMode by remember { mutableStateOf(false) }
    var loggedIn by remember { mutableStateOf(false) }

    val jsonCodec = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true } }
    var activeTab by remember { mutableStateOf(MobileTab.FOLLOWING) }
    var followingFilter by remember { mutableStateOf(FollowingFilter.BOTH) }
    var streamItems by remember {
        mutableStateOf(cache.getActivityItems("followed_members", limit = 500L))
    }
    var allStreamItems by remember {
        mutableStateOf(cache.getActivityItems("all", limit = 500L))
    }
    var followedMembers by remember {
        mutableStateOf(
            runCatching {
                cache.getMeta("followed_members_json")?.let {
                    jsonCodec.decodeFromString<List<FollowedMember>>(it)
                }
            }.getOrNull().orEmpty(),
        )
    }
    var followedTopics by remember {
        mutableStateOf(
            runCatching {
                cache.getMeta("followed_topics_json")?.let {
                    jsonCodec.decodeFromString<List<FollowedTopic>>(it)
                }
            }.getOrNull().orEmpty(),
        )
    }
    var showTopicsTab by remember { mutableStateOf(false) }
    var csrfKey by remember { mutableStateOf<String?>(null) }
    var openTopic by remember { mutableStateOf<TopicPage?>(null) }
    var openTopicUrl by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var lastSyncEpochMs by remember {
        mutableStateOf(cache.getMeta(CobfPollWorker.LAST_SYNC_KEY)?.toLongOrNull())
    }
    var lastSyncCount by remember {
        mutableStateOf(cache.getMeta(CobfPollWorker.LAST_SYNC_COUNT_KEY)?.toIntOrNull())
    }
    var showErrorsOnly by remember { mutableStateOf(false) }
    val feedSnackbar = remember { SnackbarHostState() }

    var ttsPlaying by remember { mutableStateOf(false) }
    var ttsIndex by remember { mutableIntStateOf(-1) }
    var ttsJob by remember { mutableStateOf<Job?>(null) }
    var ttsSpeed by remember {
        mutableStateOf(cache.getMeta("tts_speed")?.toFloatOrNull() ?: 1.0f)
    }
    var includeQuotesInTts by remember {
        mutableStateOf(cache.getMeta("tts_include_quotes") == "true")
    }
    var selectedVoiceName by remember {
        mutableStateOf(cache.getMeta("tts_voice_name"))
    }
    var showVoicePicker by remember { mutableStateOf(false) }
    var showIgnoredThreads by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var serverSearchResults by remember { mutableStateOf<List<ActivityItem>>(emptyList()) }
    var isSearchingServer by remember { mutableStateOf(false) }
    var pendingIgnoreItem by remember { mutableStateOf<ActivityItem?>(null) }

    LaunchedEffect(selectedVoiceName) {
        tts.setPreferredVoice(selectedVoiceName)
    }

    val client = remember(session?.cookieHeader) {
        CobfClient(
            httpClient = httpClient,
            cookieHeaderProvider = { session?.cookieHeader },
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
        logger.i("TTS", "Starting read-aloud at post ${index + 1}/${posts.size}")
        ttsPlaying = true
        ttsJob = scope.launch {
            var i = index.coerceIn(0, posts.lastIndex)
            while (i < posts.size) {
                ttsIndex = i
                val text = SpeechTextFormatter.formatForSpeech(posts[i], includeQuotes = includeQuotesInTts)
                if (!tts.speak(text, speechRate = ttsSpeed)) break
                i++
            }
            ttsPlaying = false
            ttsIndex = -1
        }
    }

    fun saveMembers(list: List<FollowedMember>) {
        followedMembers = list
        runCatching {
            cache.setMeta(
                "followed_members_json",
                jsonCodec.encodeToString(kotlinx.serialization.builtins.ListSerializer(FollowedMember.serializer()), list),
            )
        }
    }

    fun saveFollowedTopics(list: List<FollowedTopic>) {
        followedTopics = list
        runCatching {
            cache.setMeta(
                "followed_topics_json",
                jsonCodec.encodeToString(kotlinx.serialization.builtins.ListSerializer(FollowedTopic.serializer()), list),
            )
        }
    }

    fun loadFollowedMembers() {
        if (demoMode) return
        scope.launch {
            isLoading = true
            runCatching {
                val list = client.fetchFollowedMembers()
                val topics = runCatching { client.fetchFollowedTopics() }
                    .onFailure { err -> logger.e("Net", "Failed to load followed topics", err) }
                    .getOrDefault(followedTopics)
                saveMembers(list)
                saveFollowedTopics(topics)
                statusMessage = "Loaded ${list.size} members · ${topics.size} topics"
                logger.i("Net", "Loaded and cached ${list.size} followed members, ${topics.size} topics")
            }.onFailure { err ->
                statusMessage = "Members load failed: ${err.message}"
                logger.e("Net", "Failed to load followed members", err)
            }
            isLoading = false
        }
    }

    suspend fun fetchInitialBatch(
        url: String,
        streamKey: String,
        targetCount: Int = 250,
        updateMainStream: Boolean = true,
    ): Triple<List<ActivityItem>, String?, Int> {
        val existingCached = cache.getActivityItems(streamKey, limit = 500L)
        val cachedIds = existingCached.map { it.commentId }.toSet()
        val isIncremental = existingCached.size >= targetCount

        val first = client.fetchStream(url)
        val key = first.csrfKey
        val seen = mutableSetOf<String>()
        val fresh = mutableListOf<ActivityItem>()
        for (item in first.items) {
            if (seen.add(item.commentId)) fresh.add(item)
        }

        if (fresh.isNotEmpty()) {
            cache.saveActivityItems(streamKey, fresh)
        }
        val mergedInitial = cache.getActivityItems(streamKey, limit = 500L)
        if (streamKey == "all") allStreamItems = mergedInitial
        if (updateMainStream) streamItems = mergedInitial
        csrfKey = key

        // If we already have cached history and hit an already-seen item, stop early (fast & gentle on Cloudflare).
        val hitCached = isIncremental && first.items.any { it.commentId in cachedIds }
        if (key == null || !first.hasMore || hitCached) {
            return Triple(mergedInitial, key, fresh.size)
        }

        var oldest = first.oldestTimestamp
        while (fresh.size < targetCount && oldest != null) {
            kotlinx.coroutines.delay(200L)
            val next = runCatching {
                client.loadMoreActivity(streamUrl = url, beforeTimestamp = oldest, csrfKey = key)
            }.getOrNull() ?: break
            val added = next.items.filter { seen.add(it.commentId) }
            if (added.isEmpty()) break
            fresh.addAll(added)
            cache.saveActivityItems(streamKey, added)
            val updated = cache.getActivityItems(streamKey, limit = 500L)
            if (streamKey == "all") allStreamItems = updated
            if (updateMainStream) {
                streamItems = updated
                statusMessage = "Loaded ${updated.size} items..."
            }
            if (isIncremental && next.items.any { it.commentId in cachedIds }) break
            oldest = next.oldestTimestamp
            if (!next.hasMore) break
        }
        return Triple(cache.getActivityItems(streamKey, limit = 500L), key, fresh.size)
    }

    fun loadStream(tab: MobileTab) {
        if (demoMode) return
        if (tab == MobileTab.MEMBERS) {
            loadFollowedMembers()
            return
        }
        val url = when (tab) {
            MobileTab.FOLLOWING -> CobfClient.MEMBERS_I_FOLLOW_URL
            MobileTab.ALL -> CobfClient.ALL_ACTIVITY_URL
            else -> return
        }
        val streamKey = if (tab == MobileTab.FOLLOWING) "followed_members" else "all"
        // Show cached items immediately before hitting the network.
        val cachedNow = cache.getActivityItems(streamKey, limit = 500L)
        if (cachedNow.isNotEmpty()) {
            streamItems = cachedNow
        }
        scope.launch {
            isLoading = true
            statusMessage = "Refreshing from COBF..."
            runCatching {
                val (items, key, refreshedCount) = fetchInitialBatch(url, streamKey = streamKey, targetCount = 250)
                streamItems = items
                if (streamKey == "all") allStreamItems = items
                csrfKey = key
                if (tab == MobileTab.FOLLOWING && followingFilter != FollowingFilter.MEMBERS) {
                    runCatching {
                        val (allItems, _, allFetched) = fetchInitialBatch(
                            CobfClient.ALL_ACTIVITY_URL,
                            streamKey = "all",
                            targetCount = 250,
                            updateMainStream = false,
                        )
                        allStreamItems = allItems
                        logger.i("Net", "Backfilled all activity for followed topics: $allFetched fetched, ${allItems.size} cached")
                    }.onFailure { err ->
                        logger.e("Net", "Failed to refresh All Activity for followed topics", err)
                    }
                    if (followedTopics.isEmpty()) {
                        runCatching { client.fetchFollowedTopics() }
                            .onSuccess { saveFollowedTopics(it) }
                            .onFailure { err -> logger.e("Net", "Failed to load followed topics", err) }
                    }
                }
                val syncedNow = System.currentTimeMillis()
                lastSyncEpochMs = syncedNow
                lastSyncCount = refreshedCount
                cache.setMeta(CobfPollWorker.LAST_SYNC_KEY, syncedNow.toString())
                cache.setMeta(CobfPollWorker.LAST_SYNC_COUNT_KEY, refreshedCount.toString())
                val topicCount = FeedFilter.groupByTopic(FeedFilter.hideIgnored(items, syncState)).size
                statusMessage = null
                logger.i("Net", "Refreshed · $refreshedCount items fetched, ${items.size} cached ($topicCount topics)")
            }.onFailure { err ->
                if (cachedNow.isNotEmpty()) {
                    val msg = "Offline — showing ${cachedNow.size} cached replies"
                    statusMessage = msg
                    logger.w("Cache", msg)
                    feedSnackbar.showSnackbar(msg)
                } else {
                    val msg = "Refresh failed: ${err.message}"
                    statusMessage = msg
                    logger.e("Net", "Failed to load ${tab.label}", err)
                    feedSnackbar.showSnackbar(msg)
                }
            }
            isLoading = false
        }
    }

    fun loadMore() {
        if (demoMode) return
        val useAllStream = activeTab == MobileTab.ALL ||
            (activeTab == MobileTab.FOLLOWING && followingFilter == FollowingFilter.TOPICS)
        val sourceList = if (useAllStream) allStreamItems else streamItems
        val oldest = sourceList.minOfOrNull { it.timestampUnix } ?: return
        val key = csrfKey ?: run {
            statusMessage = "Missing csrfKey — tap Refresh first"
            return
        }
        val streamKey = if (useAllStream) "all" else "followed_members"
        val url = if (useAllStream) {
            CobfClient.ALL_ACTIVITY_URL
        } else {
            CobfClient.MEMBERS_I_FOLLOW_URL
        }
        scope.launch {
            isLoading = true
            runCatching {
                val page = client.loadMoreActivity(streamUrl = url, beforeTimestamp = oldest, csrfKey = key)
                cache.saveActivityItems(streamKey, page.items)
                val updated = cache.getActivityItems(streamKey, limit = 500L)
                if (useAllStream) {
                    allStreamItems = updated
                    if (activeTab == MobileTab.ALL) streamItems = updated
                } else {
                    streamItems = updated
                }
                statusMessage = "Loaded ${page.items.size} older items (${updated.size} total)"
                logger.i("Net", "Appended ${page.items.size} older items from ${activeTab.label}")
            }.onFailure { err ->
                statusMessage = "Load more failed: ${err.message}"
                logger.e("Net", "Load more failed", err)
            }
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopTts()
            tts.shutdown()
            httpClient.close()
            cacheHolder.first.close()
        }
    }

    fun completeLoginFromCookies(cookies: String) {
        val stored = StoredSession(
            cookieHeader = cookies,
            savedAtEpochMs = System.currentTimeMillis(),
        )
        credentialStore.saveSession(stored)
        session = stored
        showWebLogin = false
        loggedIn = true
        demoMode = false
        activeTab = MobileTab.FOLLOWING
        logger.i("Auth", "Captured and encrypted COBF session via Keystore")
        scope.launch {
            isLoading = true
            runCatching {
                val (items, key, refreshedCount) = fetchInitialBatch(
                    CobfClient.MEMBERS_I_FOLLOW_URL,
                    streamKey = "followed_members",
                    targetCount = 250,
                )
                streamItems = items
                csrfKey = key
                val syncedNow = System.currentTimeMillis()
                lastSyncEpochMs = syncedNow
                lastSyncCount = refreshedCount
                cache.setMeta(CobfPollWorker.LAST_SYNC_KEY, syncedNow.toString())
                cache.setMeta(CobfPollWorker.LAST_SYNC_COUNT_KEY, refreshedCount.toString())
                saveMembers(client.fetchFollowedMembers())
                statusMessage = null
            }.onFailure { err ->
                logger.e("Net", "Post-login load failed", err)
                statusMessage = "Post-login load failed: ${err.message}"
            }
            isLoading = false
        }
    }

    if (showWebLogin) {
        var autoCompleted by remember { mutableStateOf(false) }
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = { showWebLogin = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        Spacer(Modifier.width(4.dp))
                        Text("Back")
                    }
                    Button(onClick = {
                        val cookies = CookieManager.getInstance().getCookie(CobfClient.BASE_FORUM_URL).orEmpty()
                        if (cookies.isNotBlank()) {
                            autoCompleted = true
                            completeLoginFromCookies(cookies)
                        } else {
                            logger.w("Auth", "No COBF session cookies detected yet")
                        }
                    }) {
                        Text("Done — Save Session")
                    }
                }
            },
        ) { padding ->
            AndroidView(
                modifier = Modifier.fillMaxSize().padding(padding),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (autoCompleted || url == null) return
                                val isForum = url.startsWith(CobfClient.BASE_FORUM_URL)
                                val isLoginPage = url.contains("/login", ignoreCase = true)
                                val cookies = CookieManager.getInstance()
                                    .getCookie(CobfClient.BASE_FORUM_URL)
                                    .orEmpty()
                                if (isForum && !isLoginPage && cookies.contains("ips4_member_id=")) {
                                    autoCompleted = true
                                    logger.i("Auth", "Auto-detected COBF login redirect; saving session")
                                    completeLoginFromCookies(cookies)
                                }
                            }
                        }
                        loadUrl("${CobfClient.BASE_FORUM_URL}login/")
                    }
                },
            )
        }
        return
    }

    if (!loggedIn) {
        val hasSavedSession = remember { credentialStore.loadSession() != null }
        val unlockSavedSession = {
            val saved = credentialStore.loadSession()
            if (saved != null) {
                session = saved
                loggedIn = true
                logger.i("Auth", "Unlocked saved session with biometric/keystore")
                val latestSync = cache.getMeta(CobfPollWorker.LAST_SYNC_KEY)?.toLongOrNull()
                lastSyncEpochMs = latestSync
                lastSyncCount = cache.getMeta(CobfPollWorker.LAST_SYNC_COUNT_KEY)?.toIntOrNull()
                val stale = latestSync == null || (System.currentTimeMillis() - latestSync) > 30L * 60L * 1000L
                if (stale || streamItems.isEmpty()) {
                    loadStream(MobileTab.FOLLOWING)
                }
                if (followedMembers.isEmpty() || followedTopics.isEmpty()) {
                    loadFollowedMembers()
                }
            }
        }
        LaunchedEffect(hasSavedSession) {
            if (hasSavedSession) {
                activity.authenticateWithBiometric(
                    onSuccess = unlockSavedSession,
                    onFallback = unlockSavedSession,
                )
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("COBF Reader", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    if (hasSavedSession) {
                        Text(
                            "Use your fingerprint to unlock your saved COBF session.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = {
                                activity.authenticateWithBiometric(
                                    onSuccess = unlockSavedSession,
                                    onFallback = unlockSavedSession,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Unlock with Fingerprint")
                        }
                        TextButton(
                            onClick = {
                                credentialStore.clearSession()
                                showWebLogin = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Sign in with a different account")
                        }
                    } else {
                        Text(
                            "Sign in on thecobf.com to capture your session encrypted with Android Keystore & fingerprint unlock.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = { showWebLogin = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Sign in to COBF")
                        }
                        OutlinedButton(
                            onClick = {
                                demoMode = true
                                loggedIn = true
                                streamItems = listOf(
                                    ActivityItem(
                                        commentId = "720077",
                                        topicId = "14738",
                                        title = "BOC - Boston Omaha Corporation",
                                        url = "https://thecobf.com/forum/topic/14738-boc-boston-omaha-corporation/?do=findComment&comment=720077",
                                        isUnread = true,
                                        authorName = "ValueHunter",
                                        authorId = "2",
                                        forumName = "Investment Ideas",
                                        snippet = "Updated sum-of-the-parts valuation after Q3 results.",
                                        timestampUnix = 1798755900L,
                                        replyCount = 812,
                                    ),
                                )
                                followedMembers = listOf(
                                    FollowedMember("1", "PremFan", "https://thecobf.com/forum/profile/1-premfan/", notifyFrequency = "Immediate notification"),
                                    FollowedMember("2", "ValueHunter", "https://thecobf.com/forum/profile/2-valuehunter/", notifyFrequency = "No notifications"),
                                )
                                logger.i("Demo", "Opened Android Demo Mode")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Open Demo Mode")
                        }
                    }
                }
            }
        }
        return
    }

    // Full-screen Search (instant local cache search + optional server search)
    if (showSearch) {
        val q = searchQuery.trim()
        val cachedMatches = remember(q, streamItems) {
            if (q.isBlank()) emptyList()
            else {
                val needle = q.lowercase()
                val pool = (cache.getActivityItems("followed_members", 500L) + cache.getActivityItems("all", 500L))
                    .distinctBy { it.commentId }
                FeedFilter.groupByTopic(
                    pool.filter {
                        it.title.lowercase().contains(needle) ||
                            it.snippet.lowercase().contains(needle) ||
                            it.authorName.lowercase().contains(needle) ||
                            (it.forumName?.lowercase()?.contains(needle) == true) ||
                            it.tags.any { t -> t.lowercase().contains(needle) }
                    },
                )
            }
        }
        val combinedResults = remember(cachedMatches, serverSearchResults) {
            FeedFilter.groupByTopic(cachedMatches + serverSearchResults)
        }
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showSearch = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Search", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search topics, posts, authors (e.g. insider)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        enabled = q.isNotBlank() && !isSearchingServer && !demoMode,
                        onClick = {
                            scope.launch {
                                isSearchingServer = true
                                runCatching {
                                    val page = client.search(q)
                                    serverSearchResults = page.items
                                    logger.i("Search", "Server search '$q' returned ${page.items.size} items")
                                }.onFailure { err ->
                                    logger.e("Search", "Server search failed for '$q'", err)
                                }
                                isSearchingServer = false
                            }
                        },
                    ) {
                        Text(if (isSearchingServer) "Searching..." else "Search COBF")
                    }
                    Text(
                        "${combinedResults.size} topic(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(combinedResults, key = { it.commentId }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                showSearch = false
                                openTopicUrl = item.url
                                val cachedTopic = cache.getLatestCachedTopicPage(item.topicId)
                                if (cachedTopic != null && cachedTopic.posts.isNotEmpty()) {
                                    openTopic = cachedTopic
                                }
                                if (!demoMode) {
                                    scope.launch {
                                        runCatching {
                                            val fresh = client.fetchTopicPage(item.url)
                                            openTopic = fresh
                                            cache.saveTopicPage(fresh, System.currentTimeMillis())
                                        }.onFailure { err ->
                                            logger.e("Net", "Failed to open search result", err)
                                        }
                                    }
                                }
                            },
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(item.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val ts = formatIsoLocal(item.timestampIso)
                                Text(
                                    buildString {
                                        append(item.authorName)
                                        if (!item.forumName.isNullOrBlank()) append(" · ${item.forumName}")
                                        if (ts != null) append(" · $ts")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                if (item.snippet.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Full-screen Ignored Threads manager (opened from Settings)
    if (showIgnoredThreads) {
        val ignoredList = syncState.ignoredThreads.values
            .filterNot { it.isDeleted }
            .sortedByDescending { it.updatedAt }
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showIgnoredThreads = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Ignored Threads (${ignoredList.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (ignoredList.isEmpty()) {
                    item {
                        Text(
                            "No ignored threads.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(ignoredList, key = { it.topicId }) { entry ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    entry.title.ifBlank { "Topic ${entry.topicId}" },
                                    modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                                    logger.i("Ignore", "Unignored topic ${entry.topicId}")
                                }) {
                                    Text("Unignore")
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Full-screen Voice Picker (opened from Settings)
    if (showVoicePicker) {
        val voices = remember(showVoicePicker) { tts.listEnglishVoices() }
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        stopTts()
                        showVoicePicker = false
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Choose Voice", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (voices.isEmpty()) {
                    item {
                        Text(
                            "No English voices reported yet. Make sure Speech Services by Google is installed on your phone, then reopen this screen.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    itemsIndexed(voices, key = { _, v -> v.name }) { idx, voice ->
                        val isSelected = voice.name == selectedVoiceName
                        val isRecommended = idx == 0
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedVoiceName = voice.name
                                cache.setMeta("tts_voice_name", voice.name)
                                tts.setPreferredVoice(voice.name)
                                logger.i("TTS", "Selected voice: ${voice.name}")
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (isRecommended) "★ ${voice.name} (Recommended)" else voice.name,
                                        fontWeight = if (isSelected || isRecommended) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${voice.localeLabel} · ${if (voice.isNetwork) "Network (HD)" else "Offline"} · Q${voice.quality}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                TextButton(onClick = {
                                    stopTts()
                                    tts.setPreferredVoice(voice.name)
                                    scope.launch {
                                        tts.speak("Hello, this is a sample of your selected COBF reading voice.", speechRate = ttsSpeed)
                                    }
                                }) {
                                    Text("Test")
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Full-screen Thread View (mobile single-pane flow)
    val topic = openTopic
    if (topic != null) {
        val threadSnackbar = remember { SnackbarHostState() }
        Scaffold(
            snackbarHost = { SnackbarHost(threadSnackbar) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        stopTts()
                        openTopic = null
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(topic.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Page ${topic.currentPage}/${topic.totalPages} · ${topic.posts.size} posts", style = MaterialTheme.typography.labelSmall)
                    }
                    fun openFeedTopic(targetItem: ActivityItem) {
                        stopTts()
                        openTopicUrl = targetItem.url
                        val cachedTopic = cache.getTopicPage(targetItem.topicId, 1)
                        if (cachedTopic != null && cachedTopic.posts.isNotEmpty()) {
                            openTopic = cachedTopic
                        } else {
                            openTopic = TopicPage(
                                topicId = targetItem.topicId,
                                title = targetItem.title,
                                currentPage = 1,
                                totalPages = 1,
                                posts = listOf(
                                    TopicPost(
                                        commentId = "loading_${targetItem.commentId}",
                                        authorName = "Loading...",
                                        bodyHtml = "<p>Fetching thread posts...</p>",
                                        bodyPlainText = "Fetching thread posts...",
                                    ),
                                ),
                            )
                        }
                        if (!demoMode) {
                            scope.launch {
                                runCatching {
                                    val fresh = client.fetchTopicPage(targetItem.url)
                                    openTopic = fresh
                                    cache.saveTopicPage(fresh, System.currentTimeMillis())
                                }.onFailure { err ->
                                    if (cachedTopic == null) {
                                        logger.e("Net", "Failed to open topic ${targetItem.topicId}", err)
                                    }
                                }
                            }
                        }
                    }
                    val groupedFeed = FeedFilter.groupByTopic(FeedFilter.hideIgnored(streamItems, syncState))
                    val currentFeedIndex = groupedFeed.indexOfFirst { it.topicId == topic.topicId }
                    if (currentFeedIndex > 0) {
                        TextButton(onClick = { openFeedTopic(groupedFeed[currentFeedIndex - 1]) }) {
                            Text("Prev")
                        }
                    }
                    if (currentFeedIndex in 0 until groupedFeed.lastIndex) {
                        TextButton(onClick = { openFeedTopic(groupedFeed[currentFeedIndex + 1]) }) {
                            Text("Next")
                        }
                    }
                    openTopicUrl?.let { url ->
                        IconButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = "Open in browser")
                        }
                    }
                }
            },
            bottomBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        if (ttsIndex in topic.posts.indices) {
                            "${topic.posts[ttsIndex].authorName} (${ttsIndex + 1}/${topic.posts.size})"
                        } else {
                            "Read aloud"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            val next = (((ttsSpeed - 0.1f) * 10f).roundToInt() / 10f).coerceAtLeast(0.5f)
                            ttsSpeed = next
                            cache.setMeta("tts_speed", next.toString())
                        }) { Text("-") }
                        Text(String.format("%.1fx", ttsSpeed), style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = {
                            val next = (((ttsSpeed + 0.1f) * 10f).roundToInt() / 10f).coerceAtMost(2.5f)
                            ttsSpeed = next
                            cache.setMeta("tts_speed", next.toString())
                        }) { Text("+") }
                        IconButton(onClick = { startTtsFrom((ttsIndex - 1).coerceAtLeast(0), topic.posts) }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
                        }
                        IconButton(onClick = {
                            if (ttsPlaying) stopTts()
                            else startTtsFrom(if (ttsIndex >= 0) ttsIndex else 0, topic.posts)
                        }) {
                            Icon(
                                if (ttsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                            )
                        }
                        IconButton(onClick = { startTtsFrom((ttsIndex + 1).coerceAtMost(topic.posts.lastIndex), topic.posts) }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next")
                        }
                        IconButton(onClick = { stopTts() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop")
                        }
                    }
                }
            },
        ) { padding ->
            val threadListState = rememberLazyListState()
            var isLoadingMorePosts by remember(topic.topicId) { mutableStateOf(false) }

            fun appendNextThreadPage() {
                if (isLoadingMorePosts || topic.currentPage >= topic.totalPages) return
                val nextPage = topic.currentPage + 1
                val baseUrl = (openTopicUrl ?: return)
                    .substringBefore("?")
                    .substringBefore("#")
                    .replace(Regex("""/page/\d+/?$"""), "/")
                    .trimEnd('/')
                val targetUrl = "$baseUrl/page/$nextPage/"

                val cachedNext = cache.getTopicPage(topic.topicId, nextPage)
                if (cachedNext != null && cachedNext.posts.isNotEmpty()) {
                    val existing = topic.posts.map { it.commentId }.toSet()
                    val added = cachedNext.posts.filterNot { it.commentId in existing }
                    openTopic = topic.copy(
                        currentPage = nextPage,
                        totalPages = maxOf(topic.totalPages, cachedNext.totalPages),
                        posts = topic.posts + added,
                    )
                    logger.i("Cache", "Appended ${added.size} cached posts from page $nextPage")
                    return
                }
                if (demoMode) return
                isLoadingMorePosts = true
                scope.launch {
                    runCatching {
                        val fresh = client.fetchTopicPage(targetUrl)
                        cache.saveTopicPage(fresh, System.currentTimeMillis())
                        val current = openTopic ?: return@runCatching
                        if (current.topicId == fresh.topicId) {
                            val existing = current.posts.map { it.commentId }.toSet()
                            val added = fresh.posts.filterNot { it.commentId in existing }
                            openTopic = current.copy(
                                currentPage = fresh.currentPage,
                                totalPages = maxOf(current.totalPages, fresh.totalPages),
                                posts = current.posts + added,
                            )
                            logger.i("Net", "Appended ${added.size} posts from topic ${fresh.topicId} page ${fresh.currentPage}")
                        }
                    }.onFailure { err ->
                        logger.e("Net", "Failed to load next thread page $nextPage", err)
                    }
                    isLoadingMorePosts = false
                }
            }

            LaunchedEffect(threadListState, topic.topicId, topic.posts.size, topic.currentPage, topic.totalPages) {
                snapshotFlow {
                    val lastVisible = threadListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    lastVisible to threadListState.layoutInfo.totalItemsCount
                }.collect { (lastVisible, total) ->
                    if (total > 0 && lastVisible >= total - 2 && topic.currentPage < topic.totalPages) {
                        appendNextThreadPage()
                    }
                }
            }

            LaunchedEffect(ttsIndex, topic.topicId) {
                if (ttsIndex in topic.posts.indices) {
                    threadListState.animateScrollToItem(ttsIndex)
                }
            }

            LazyColumn(
                state = threadListState,
                modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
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
                    val isUnreadPost = lastReadIdx >= 0 && idx > lastReadIdx
                    if (lastReadIdx >= 0 && idx == lastReadIdx + 1) {
                        Text(
                            "── Unread messages ──",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (idx == ttsIndex) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isUnreadPost) {
                                            Box(
                                                Modifier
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
                                        val nextState = com.cobf.reader.domain.ReadWatermarkHelper.togglePostReadState(
                                            state = syncState,
                                            topicId = topic.topicId,
                                            posts = topic.posts,
                                            postIndex = idx,
                                            currentlyUnread = isUnreadPost,
                                            nowUnixSeconds = System.currentTimeMillis() / 1000L,
                                        )
                                        persist(nextState)
                                        scope.launch {
                                            threadSnackbar.showSnackbar(
                                                if (isUnreadPost) "Marked read" else "Marked unread from here",
                                            )
                                        }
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
                                            url = post.permalink ?: openTopicUrl.orEmpty(),
                                            savedAt = now,
                                            updatedAt = now,
                                            isDeleted = isSaved,
                                        )
                                        persist(syncState.copy(savedPosts = syncState.savedPosts + (post.commentId to entry)))
                                        scope.launch {
                                            threadSnackbar.showSnackbar(
                                                if (isSaved) "Removed from Saved" else "Saved for later",
                                            )
                                        }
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
                                            "Replying to ${q.username ?: "member"}: ${q.bodyText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            val linkColor = MaterialTheme.colorScheme.primary
                            val annotated = remember(post.bodyPlainText, linkColor) {
                                buildAnnotatedString {
                                    append(post.bodyPlainText)
                                    LinkifyHelper.findLinks(post.bodyPlainText).forEach { range ->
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
                                Spacer(Modifier.height(8.dp))
                                imageUrls.forEach { imageUrl ->
                                    val req = remember(imageUrl, session?.cookieHeader) {
                                        ImageRequest.Builder(context)
                                            .data(imageUrl)
                                            .httpHeaders(
                                                NetworkHeaders.Builder().apply {
                                                    session?.cookieHeader?.takeIf { it.isNotBlank() }?.let { set("Cookie", it) }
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
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoadingMorePosts) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("Loading next page...", style = MaterialTheme.typography.bodySmall)
                            }
                        } else if (topic.currentPage >= topic.totalPages) {
                            Text(
                                "— End of thread —",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        snackbarHost = { SnackbarHost(feedSnackbar) },
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                MobileTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = {
                            activeTab = tab
                            if (tab == MobileTab.FOLLOWING || tab == MobileTab.ALL) {
                                loadStream(tab)
                            } else if (tab == MobileTab.MEMBERS && followedMembers.isEmpty()) {
                                loadFollowedMembers()
                            }
                        },
                        icon = {
                            val icon = when (tab) {
                                MobileTab.FOLLOWING -> Icons.Default.People
                                MobileTab.ALL -> Icons.Default.DynamicFeed
                                MobileTab.SAVED -> Icons.Default.Bookmark
                                MobileTab.MEMBERS -> Icons.Default.Group
                                MobileTab.SETTINGS -> Icons.Default.Settings
                            }
                            if (tab == MobileTab.SETTINGS && errorCount > 0) {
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
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(activeTab.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    IconButton(onClick = { showSearch = true }) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                    IconButton(onClick = { loadStream(activeTab) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = {
                        stopTts()
                        if (!demoMode) credentialStore.clearSession()
                        session = null
                        loggedIn = false
                        demoMode = false
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            }
            lastSyncEpochMs?.let { epochMs ->
                val iso = java.time.Instant.ofEpochMilli(epochMs).toString()
                val formatted = formatIsoLocal(iso)
                if (formatted != null) {
                    val countSuffix = lastSyncCount?.let { " ($it)" }.orEmpty()
                    Text(
                        "Last synced: $formatted$countSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
            statusMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(6.dp))
            }

            when (activeTab) {
                MobileTab.FOLLOWING, MobileTab.ALL -> {
                    val followedTopicIds = remember(followedTopics, syncState.followedTopics) {
                        followedTopics.map { it.topicId }.toSet() + syncState.followedTopics.keys
                    }
                    val displaySource = if (activeTab == MobileTab.FOLLOWING) {
                        when (followingFilter) {
                            FollowingFilter.MEMBERS -> streamItems
                            FollowingFilter.TOPICS -> allStreamItems.filter { it.topicId in followedTopicIds }
                            FollowingFilter.BOTH -> (
                                streamItems + allStreamItems.filter { it.topicId in followedTopicIds }
                            ).distinctBy { it.commentId }.sortedByDescending { it.timestampUnix }
                        }
                    } else {
                        streamItems
                    }
                    val visible = FeedFilter.groupByTopic(FeedFilter.hideIgnored(displaySource, syncState))
                    if (activeTab == MobileTab.FOLLOWING) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            FollowingFilter.entries.forEach { option ->
                                FilterChip(
                                    selected = followingFilter == option,
                                    onClick = {
                                        followingFilter = option
                                        if (option != FollowingFilter.MEMBERS && !demoMode) {
                                            if (allStreamItems.size < 100 || followedTopics.isEmpty()) {
                                                scope.launch {
                                                    if (followedTopics.isEmpty()) {
                                                        runCatching { client.fetchFollowedTopics() }
                                                            .onSuccess { saveFollowedTopics(it) }
                                                            .onFailure { err -> logger.e("Net", "Failed to load followed topics", err) }
                                                    }
                                                    if (allStreamItems.size < 100) {
                                                        isLoading = true
                                                        runCatching {
                                                            val (allItems, allKey, fetched) = fetchInitialBatch(
                                                                CobfClient.ALL_ACTIVITY_URL,
                                                                streamKey = "all",
                                                                targetCount = 250,
                                                                updateMainStream = false,
                                                            )
                                                            allStreamItems = allItems
                                                            if (allKey != null) csrfKey = allKey
                                                            logger.i("Net", "Loaded $fetched All Activity items for Topics filter (${allItems.size} cached)")
                                                        }.onFailure { err ->
                                                            logger.e("Net", "Failed to backfill All Activity for Topics filter", err)
                                                        }
                                                        isLoading = false
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    label = { Text(option.label) },
                                )
                            }
                        }
                    }
                    if (activeTab == MobileTab.FOLLOWING && followingFilter == FollowingFilter.TOPICS && visible.isEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 12.dp),
                        ) {
                            Text(
                                if (followedTopicIds.isEmpty()) {
                                    "No followed topics loaded yet — tap Refresh or check the Members → Topics tab."
                                } else {
                                    "No matches in ${allStreamItems.size} cached All Activity posts across ${followedTopicIds.size} followed topic(s)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (followedTopicIds.isNotEmpty() && !isLoading) {
                                OutlinedButton(onClick = { loadMore() }) {
                                    Text("Load older All Activity")
                                }
                            }
                        }
                    }
                    val listState = rememberLazyListState()
                    LaunchedEffect(listState, visible.size, isLoading) {
                        snapshotFlow {
                            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                            lastVisible to listState.layoutInfo.totalItemsCount
                        }.collect { (lastVisible, total) ->
                            if (!isLoading && total > 0 && lastVisible >= total - 3) {
                                loadMore()
                            }
                        }
                    }
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visible, key = { it.commentId }) { item ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    openTopicUrl = item.url
                                    if (demoMode) {
                                        openTopic = TopicPage(
                                            topicId = item.topicId,
                                            title = item.title,
                                            currentPage = 1,
                                            totalPages = 1,
                                            posts = listOf(
                                                TopicPost(
                                                    commentId = item.commentId,
                                                    authorName = item.authorName,
                                                    bodyHtml = "<p>${item.snippet}</p>",
                                                    bodyPlainText = item.snippet,
                                                ),
                                            ),
                                        )
                                    } else {
                                        val cachedTopic = cache.getLatestCachedTopicPage(item.topicId)
                                        if (cachedTopic != null && cachedTopic.posts.isNotEmpty()) {
                                            openTopic = cachedTopic
                                        }
                                        scope.launch {
                                            runCatching {
                                                val fresh = client.fetchTopicPage(item.url)
                                                openTopic = fresh
                                                cache.saveTopicPage(fresh, System.currentTimeMillis())
                                                logger.i("Cache", "Loaded and cached topic ${fresh.topicId} (${fresh.posts.size} posts)")
                                            }.onFailure { err ->
                                                if (cachedTopic != null && cachedTopic.posts.isNotEmpty()) {
                                                    statusMessage = "Offline — showing cached thread"
                                                    logger.w("Cache", "Using cached topic ${item.topicId} after network error")
                                                } else {
                                                    logger.e("Net", "Failed to open topic", err)
                                                }
                                            }
                                        }
                                    }
                                },
                            ) {
                                val isCardUnread = FeedFilter.isEffectivelyUnread(item, syncState)
                                Column(Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            if (isCardUnread) {
                                                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(
                                                item.title,
                                                fontWeight = if (isCardUnread) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCardUnread) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(onClick = {
                                            openTopicUrl = item.url
                                            if (demoMode) {
                                                val t = TopicPage(
                                                    topicId = item.topicId,
                                                    title = item.title,
                                                    currentPage = 1,
                                                    totalPages = 1,
                                                    posts = listOf(
                                                        TopicPost(
                                                            commentId = item.commentId,
                                                            authorName = item.authorName,
                                                            bodyHtml = "<p>${item.snippet}</p>",
                                                            bodyPlainText = item.snippet,
                                                        ),
                                                    ),
                                                )
                                                openTopic = t
                                                startTtsFrom(0, t.posts)
                                            } else {
                                                val cachedTopic = cache.getLatestCachedTopicPage(item.topicId)
                                                if (cachedTopic != null && cachedTopic.posts.isNotEmpty()) {
                                                    openTopic = cachedTopic
                                                    startTtsFrom(0, cachedTopic.posts)
                                                } else {
                                                    // Show a clear loading card immediately instead of a blank screen.
                                                    openTopic = TopicPage(
                                                        topicId = item.topicId,
                                                        title = item.title,
                                                        currentPage = 1,
                                                        totalPages = 1,
                                                        posts = listOf(
                                                            TopicPost(
                                                                commentId = "loading_${item.commentId}",
                                                                authorName = "Loading...",
                                                                bodyHtml = "<p>Fetching thread posts...</p>",
                                                                bodyPlainText = "Fetching thread posts...",
                                                            ),
                                                        ),
                                                    )
                                                    scope.launch {
                                                        runCatching {
                                                            val fresh = client.fetchTopicPage(item.url)
                                                            if (fresh.posts.isNotEmpty()) {
                                                                openTopic = fresh
                                                                cache.saveTopicPage(fresh, System.currentTimeMillis())
                                                                startTtsFrom(0, fresh.posts)
                                                            } else {
                                                                statusMessage = "No posts found in thread"
                                                                logger.w("Net", "Thread ${item.topicId} returned 0 posts")
                                                            }
                                                        }.onFailure { err ->
                                                            statusMessage = "Failed to load thread: ${err.message}"
                                                            logger.e("Net", "Failed to open topic for TTS", err)
                                                        }
                                                    }
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Listen")
                                        }
                                        IconButton(onClick = { pendingIgnoreItem = item }) {
                                            Icon(Icons.Default.VisibilityOff, contentDescription = "Ignore")
                                        }
                                    }
                                    val ts = formatIsoLocal(item.timestampIso)
                                    Text(
                                        buildString {
                                            append(item.authorName)
                                            if (!item.forumName.isNullOrBlank()) append(" · ${item.forumName}")
                                            if (ts != null) append(" · $ts")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    if (item.snippet.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(item.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { loadMore() },
                                enabled = !isLoading && streamItems.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            ) {
                                Text(if (isLoading) "Loading..." else "Load more activity")
                            }
                        }
                    }
                }

                MobileTab.SAVED -> {
                    val saved = syncState.savedPosts.values.filterNot { it.isDeleted }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(saved, key = { it.commentId }) { entry ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(entry.title, fontWeight = FontWeight.SemiBold)
                                    Text(entry.authorName, style = MaterialTheme.typography.labelSmall)
                                    Text(entry.excerpt, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                MobileTab.MEMBERS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !showTopicsTab,
                                onClick = { showTopicsTab = false },
                                label = { Text("Members (${followedMembers.size})") },
                            )
                            FilterChip(
                                selected = showTopicsTab,
                                onClick = { showTopicsTab = true },
                                label = { Text("Topics (${followedTopics.size})") },
                            )
                        }
                        if (!showTopicsTab) {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(followedMembers, key = { it.memberId }) { member ->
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
                                                member.notifyFrequency?.let {
                                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                                }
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
                                                        persist(
                                                            syncState.copy(
                                                                followedMembers = syncState.followedMembers + (
                                                                    member.memberId to FollowNotifyPref(
                                                                        id = member.memberId,
                                                                        displayName = member.name,
                                                                        enabledInApp = true,
                                                                        notify = on,
                                                                        updatedAt = System.currentTimeMillis(),
                                                                    )
                                                                    ),
                                                            ),
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (followedTopics.isEmpty()) {
                                    item {
                                        Text(
                                            "No followed topics loaded yet — tap Refresh.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    items(followedTopics, key = { it.topicId }) { ft ->
                                        val pref = syncState.followedTopics[ft.topicId]
                                        val notify = pref?.let { !it.isDeleted && it.notify } ?: false
                                        Card(
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                openTopicUrl = ft.url
                                                val cached = cache.getLatestCachedTopicPage(ft.topicId)
                                                if (cached != null && cached.posts.isNotEmpty()) {
                                                    openTopic = cached
                                                }
                                                if (!demoMode) {
                                                    scope.launch {
                                                        runCatching {
                                                            val fresh = client.fetchTopicPage(ft.url)
                                                            openTopic = fresh
                                                            cache.saveTopicPage(fresh, System.currentTimeMillis())
                                                        }.onFailure { err ->
                                                            logger.e("Net", "Failed to open followed topic", err)
                                                        }
                                                    }
                                                }
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(ft.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    ft.notifyFrequency?.let {
                                                        Text(it, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        if (notify) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                                                        contentDescription = "Topic notifications",
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Switch(
                                                        checked = notify,
                                                        onCheckedChange = { on ->
                                                            persist(
                                                                syncState.copy(
                                                                    followedTopics = syncState.followedTopics + (
                                                                        ft.topicId to FollowNotifyPref(
                                                                            id = ft.topicId,
                                                                            displayName = ft.title,
                                                                            enabledInApp = true,
                                                                            notify = on,
                                                                            updatedAt = System.currentTimeMillis(),
                                                                        )
                                                                        ),
                                                                ),
                                                            )
                                                        },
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

                MobileTab.SETTINGS -> {
                    val visibleLogs = if (showErrorsOnly) {
                        logEntries.filter { it.level == LogLevel.ERROR || it.level == LogLevel.WARN }
                    } else {
                        logEntries
                    }
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Reading voice", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        selectedVoiceName ?: "System default",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(onClick = { showVoicePicker = true }) {
                                    Text("Choose")
                                }
                            }
                        }
                        val ignoredCount = syncState.ignoredThreads.values.count { !it.isDeleted }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Ignored threads", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "$ignoredCount hidden thread(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                OutlinedButton(onClick = { showIgnoredThreads = true }) {
                                    Text("Manage")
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
                                    Text("Read quoted replies aloud", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Announce \"Quoting <member>\" and the original message before the reply.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Switch(
                                    checked = includeQuotesInTts,
                                    onCheckedChange = { on ->
                                        includeQuotesInTts = on
                                        cache.setMeta("tts_include_quotes", on.toString())
                                    },
                                )
                            }
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Enable app logging", fontWeight = FontWeight.SemiBold)
                                Switch(checked = loggingEnabled, onCheckedChange = { logger.enabled = it })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(selected = !showErrorsOnly, onClick = { showErrorsOnly = false }, label = { Text("All (${logEntries.size})") })
                            FilterChip(selected = showErrorsOnly, onClick = { showErrorsOnly = true }, label = { Text("Errors ($errorCount)") })
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { logger.clear() }) { Text("Clear") }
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
                            items(visibleLogs.asReversed()) { entry ->
                                val color = when (entry.level) {
                                    LogLevel.ERROR -> Color(0xFFF87171)
                                    LogLevel.WARN -> Color(0xFFFBBF24)
                                    LogLevel.INFO -> MaterialTheme.colorScheme.primary
                                    LogLevel.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Text("[${entry.level}] ${entry.tag}: ${entry.message}", color = color, style = MaterialTheme.typography.bodySmall)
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
                                item.topicId to IgnoredThreadPref(item.topicId, item.title, System.currentTimeMillis())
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
