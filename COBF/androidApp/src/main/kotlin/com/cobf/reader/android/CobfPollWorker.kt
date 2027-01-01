package com.cobf.reader.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.cobf.reader.cache.CobfCacheDatabase
import com.cobf.reader.cache.LocalCacheRepository
import com.cobf.reader.domain.FeedFilter
import com.cobf.reader.network.CobfClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker (every 15–30 min) that polls COBF `Members I Follow`,
 * deduplicates against local `notified_comments` in `cobf_cache.db`, and posts notifications
 * only for followed members/topics where `notify = true` and the thread is NOT ignored.
 */
class CobfPollWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val credentialStore = AndroidKeystoreCredentialStore(applicationContext)
        val session = credentialStore.loadSession() ?: return Result.success()
        val state = AndroidLocalStateStore(applicationContext).load()

        val driver = AndroidSqliteDriver(CobfCacheDatabase.Schema, applicationContext, "cobf_cache.db")
        val cache = LocalCacheRepository(CobfCacheDatabase(driver))
        val httpClient = HttpClient(OkHttp)

        return try {
            val client = CobfClient(
                httpClient = httpClient,
                cookieHeaderProvider = { session.cookieHeader },
            )
            // Catch-up loop: keep paging until we hit an already-cached commentId (max 5 pages = 125 items).
            val cachedIds = cache.getActivityItems("followed_members", limit = 500L)
                .map { it.commentId }
                .toSet()
            val first = client.fetchStream(CobfClient.MEMBERS_I_FOLLOW_URL)
            val seenInPoll = linkedMapOf<String, com.cobf.reader.model.ActivityItem>()
            first.items.forEach { seenInPoll[it.commentId] = it }

            var hitCached = cachedIds.isNotEmpty() && first.items.any { it.commentId in cachedIds }
            var oldest = first.oldestTimestamp
            val csrfKey = first.csrfKey
            var pagesFetched = 1

            while (!hitCached && csrfKey != null && oldest != null && first.hasMore && pagesFetched < MAX_CATCHUP_PAGES) {
                kotlinx.coroutines.delay(200L)
                val next = runCatching {
                    client.loadMoreActivity(
                        streamUrl = CobfClient.MEMBERS_I_FOLLOW_URL,
                        beforeTimestamp = oldest!!,
                        csrfKey = csrfKey,
                    )
                }.getOrNull() ?: break
                if (next.items.isEmpty()) break
                var addedAny = false
                for (item in next.items) {
                    if (seenInPoll.putIfAbsent(item.commentId, item) == null) {
                        addedAny = true
                    }
                }
                pagesFetched++
                if (cachedIds.isNotEmpty() && next.items.any { it.commentId in cachedIds }) {
                    hitCached = true
                }
                oldest = next.oldestTimestamp
                if (!addedAny || !next.hasMore) break
            }

            val allFetched = seenInPoll.values.toList()
            // Deduplicated by PRIMARY KEY (stream_key, comment_id) via INSERT OR REPLACE.
            cache.saveActivityItems("followed_members", allFetched)

            val alreadyNotified = cache.getNotifiedCommentIds()
            val toNotify = FeedFilter.itemsToNotify(
                items = allFetched,
                state = state,
                alreadyNotifiedCommentIds = alreadyNotified,
            )

            if (toNotify.isNotEmpty()) {
                ensureChannel()
                val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val now = System.currentTimeMillis()
                toNotify.forEach { item ->
                    val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("${item.authorName} · ${item.title}")
                        .setContentText(item.snippet.ifBlank { "New reply on COBF" })
                        .setAutoCancel(true)
                        .build()
                    nm.notify(item.commentId.hashCode(), notification)
                    cache.markCommentNotified(item.commentId, item.topicId, now)
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        } finally {
            httpClient.close()
            driver.close()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "COBF Followed Activity",
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "cobf_followed_activity"
        private const val WORK_NAME = "cobf_poll_followed_members"
        private const val MAX_CATCHUP_PAGES = 5

        fun schedule(context: Context, intervalMinutes: Long = 30L) {
            val req = PeriodicWorkRequestBuilder<CobfPollWorker>(
                intervalMinutes.coerceAtLeast(15L),
                TimeUnit.MINUTES,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }
    }
}
