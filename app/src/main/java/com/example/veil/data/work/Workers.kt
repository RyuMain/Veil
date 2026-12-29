package com.example.veil.data.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CancellationException
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.veil.R
import com.example.veil.VeilApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val CHANNEL_ID = "library"

fun createWorkNotificationChannel(context: Context) {
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, "Library sync & scraping", NotificationManager.IMPORTANCE_LOW)
    )
}

private fun progressNotification(context: Context, id: Int, title: String, text: String, progress: Int, max: Int, workId: java.util.UUID): ForegroundInfo {
    val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workId)
    val n = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_veil)
        .setContentTitle(title)
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(max, progress, max == 0)
        .addAction(0, "Cancel", cancel)
        .build()
    // minSdk 29 always supports typed foreground services; API 34+ requires the type.
    return ForegroundInfo(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
}

/** Scans ROM folders for one or all platforms, then optionally queues a scrape of the new games. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val container get() = (applicationContext as VeilApplication).container

    override suspend fun getForegroundInfo() =
        progressNotification(applicationContext, 1001, "Syncing library", "Scanning folders…", 0, 0, id)

    override suspend fun doWork(): Result {
        val platformId = inputData.getString(KEY_PLATFORM)
        val ids = platformId?.let { listOf(it) } ?: container.platformRepository.all().map { it.id }
        var added = 0
        var removed = 0
        val newGameIds = mutableListOf<Long>()
        for ((index, pid) in ids.withIndex()) {
            val result = container.librarySync.syncPlatform(pid) { name, found ->
                setProgress(workDataOf(KEY_LABEL to name, KEY_FOUND to found, KEY_DONE to index, KEY_TOTAL to ids.size))
            }
            added += result.added
            removed += result.removed
            newGameIds += result.newGameIds
        }
        // Auto-scrape only what this sync added, so a sync never re-queries the whole library. WorkManager input
        // is capped at 10 KB, so a huge first import falls back to "never scraped" games instead of an id list.
        if (newGameIds.isNotEmpty() && container.settingsRepository.current().autoScrape) {
            if (newGameIds.size <= MAX_ID_LIST) {
                WorkScheduler.scrape(applicationContext, gameIds = newGameIds, onlyMissing = true, overwrite = false)
            } else {
                WorkScheduler.scrape(applicationContext, platformId = platformId, onlyMissing = true, overwrite = false)
            }
        }
        return Result.success(workDataOf(KEY_ADDED to added, KEY_REMOVED to removed))
    }

    companion object {
        const val KEY_PLATFORM = "platform"
        const val KEY_LABEL = "label"
        const val KEY_FOUND = "found"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_ADDED = "added"
        const val KEY_REMOVED = "removed"
        /** 1 000 ids ≈ 8 KB, safely under WorkManager's 10 KB input limit. */
        private const val MAX_ID_LIST = 1_000
    }
}

/** Scrapes metadata + art sequentially (providers are rate limited) with live progress. */
class ScrapeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val container get() = (applicationContext as VeilApplication).container

    override suspend fun getForegroundInfo() =
        progressNotification(applicationContext, NOTIFICATION_ID, "Scraping artwork", "Starting…", 0, 0, id)

    override suspend fun doWork(): Result {
        val settings = container.settingsRepository.current()
        val engine = container.scrapeEngine
        engine.resetSession()
        if (engine.activeProviders(settings).isEmpty()) {
            return Result.failure(workDataOf(KEY_ERROR to "No scraper is configured. Add credentials in Settings › Scraper."))
        }
        val onlyMissing = inputData.getBoolean(KEY_ONLY_MISSING, true)
        val platformIds = inputData.getStringArray(KEY_PLATFORMS)?.toList()
        val ids = inputData.getLongArray(KEY_GAME_IDS)?.toList()
            ?: platformIds?.let { container.gameDao.idsToScrapeIn(it, onlyMissing) }
            ?: container.gameDao.idsToScrape(inputData.getString(SyncWorker.KEY_PLATFORM), onlyMissing)
        val overwrite = inputData.getBoolean(KEY_OVERWRITE, false)

        // Promote to a foreground service exactly ONCE. Calling setForeground() repeatedly makes WorkManager
        // re-issue startForegroundService() each time; on long runs one of those can miss the system's
        // deadline and the OS kills the whole process (ForegroundServiceDidNotStartInTimeException) —
        // which is what crashed big library scrapes partway through. Progress updates below just re-post
        // the same notification id instead.
        runCatching { setForeground(getForegroundInfo()) }
        val notifications = NotificationManagerCompat.from(applicationContext)
        var lastNotify = 0L

        for ((index, gameId) in ids.withIndex()) {
            if (isStopped) break
            // One bad game (odd file name, malformed provider response, disk error) must never end the run.
            val game = try {
                engine.scrapeGame(gameId, settings, overwrite)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ScrapeWorker", "Skipping game $gameId", e)
                null
            }
            setProgress(workDataOf(KEY_DONE to index + 1, KEY_TOTAL to ids.size, KEY_LABEL to (game?.title ?: "")))
            val now = System.currentTimeMillis()
            if (now - lastNotify > 1_000 && notifications.areNotificationsEnabled()) {
                lastNotify = now
                runCatching {
                    @Suppress("MissingPermission") // guarded by areNotificationsEnabled()
                    notifications.notify(
                        NOTIFICATION_ID,
                        progressNotification(applicationContext, NOTIFICATION_ID, "Scraping artwork", game?.title ?: "", index + 1, ids.size, id).notification,
                    )
                }
            }
            if (engine.activeProviders(settings).isEmpty()) {
                return Result.failure(workDataOf(KEY_ERROR to (engine.lastError ?: "All scrapers became unavailable")))
            }
        }
        return Result.success(workDataOf(KEY_TOTAL to ids.size))
    }

    companion object {
        private const val NOTIFICATION_ID = 1002
        const val KEY_PLATFORMS = "platforms"
        const val KEY_GAME_IDS = "game_ids"
        const val KEY_ONLY_MISSING = "only_missing"
        const val KEY_OVERWRITE = "overwrite"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_LABEL = "label"
        const val KEY_ERROR = "error"
    }
}

data class WorkProgress(
    val running: Boolean,
    val label: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val found: Int = 0,
    val error: String? = null,
)

object WorkScheduler {
    const val SYNC = "veil-sync"
    const val SCRAPE = "veil-scrape"

    fun sync(context: Context, platformId: String? = null) {
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInputData(workDataOf(SyncWorker.KEY_PLATFORM to platformId))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        // APPEND_OR_REPLACE queues syncs for different platforms instead of dropping them.
        WorkManager.getInstance(context).enqueueUniqueWork(SYNC, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    fun scrape(
        context: Context,
        platformId: String? = null,
        gameIds: List<Long>? = null,
        onlyMissing: Boolean = true,
        overwrite: Boolean = false,
        platformIds: List<String>? = null,
    ) {
        val req = OneTimeWorkRequestBuilder<ScrapeWorker>()
            .setInputData(
                workDataOf(
                    SyncWorker.KEY_PLATFORM to platformId,
                    ScrapeWorker.KEY_PLATFORMS to platformIds?.toTypedArray(),
                    ScrapeWorker.KEY_GAME_IDS to gameIds?.toLongArray(),
                    ScrapeWorker.KEY_ONLY_MISSING to onlyMissing,
                    ScrapeWorker.KEY_OVERWRITE to overwrite,
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(SCRAPE, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    fun cancelScrape(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(SCRAPE)

    fun observe(context: Context, name: String): Flow<WorkProgress> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(name).map { infos ->
            val active = infos.firstOrNull { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
            val last = infos.lastOrNull()
            when {
                active != null -> WorkProgress(
                    running = true,
                    label = active.progress.getString(ScrapeWorker.KEY_LABEL).orEmpty(),
                    done = active.progress.getInt(ScrapeWorker.KEY_DONE, 0),
                    total = active.progress.getInt(ScrapeWorker.KEY_TOTAL, 0),
                    found = active.progress.getInt(SyncWorker.KEY_FOUND, 0),
                )
                last?.state == WorkInfo.State.FAILED -> WorkProgress(
                    running = false, error = last.outputData.getString(ScrapeWorker.KEY_ERROR),
                )
                else -> WorkProgress(running = false)
            }
        }
}
