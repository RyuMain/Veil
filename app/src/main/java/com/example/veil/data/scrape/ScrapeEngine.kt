package com.example.veil.data.scrape

import android.util.Log
import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.db.GameDao
import com.example.veil.data.db.GameEntity
import com.example.veil.data.db.PlatformDao
import com.example.veil.data.db.ScrapeState
import com.example.veil.data.repo.MediaFiles
import com.example.veil.data.repo.art
import com.example.veil.data.repo.withArt
import com.example.veil.data.scan.TitleCleaner
import com.example.veil.domain.model.AppSettings
import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.ScraperId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Runs the configured providers in the user's priority order and merges their results: the first
 * provider to supply a field wins, later providers only fill gaps. Stops early once every wanted field
 * is present to save quota.
 *
 * Resilience:
 *  - [RateLimitedException] → wait the suggested time and retry the same provider (bounded).
 *  - [ProviderUnavailableException] (quota/credentials) → provider is disabled for the rest of the run.
 *  - Any other error → logged, the next provider is tried; the game is marked ERROR only if nothing worked.
 *  - Coroutine cancellation is always rethrown so the worker stops promptly.
 */
class ScrapeEngine(
    private val scrapers: List<MetadataScraper>,
    private val catalog: CatalogRepository,
    private val platformDao: PlatformDao,
    private val gameDao: GameDao,
    private val media: MediaFiles,
    private val http: OkHttpClient,
) {
    /** Providers that failed hard during the current run (per engine session). */
    private val disabledForRun = mutableSetOf<ScraperId>()
    private val platformCache = HashMap<String, PlatformDefinition?>()

    fun resetSession() {
        disabledForRun.clear()
        platformCache.clear()
    }

    fun activeProviders(settings: AppSettings): List<MetadataScraper> =
        settings.scraperPriority
            .filter { it !in settings.disabledScrapers && it !in disabledForRun }
            .mapNotNull { id -> scrapers.firstOrNull { it.id == id } }
            .filter { it.isConfigured(settings.credentials) }

    /** @return the updated game, or null if the game no longer exists. */
    suspend fun scrapeGame(gameId: Long, settings: AppSettings, overwrite: Boolean): GameEntity? {
        val game = gameDao.get(gameId) ?: return null
        val platform = platformDao.get(game.platformId) ?: return game
        val def = platformCache.getOrPut(platform.catalogId) { catalog.platform(platform.catalogId) }
            ?: PlatformDefinition(platform.id, platform.name, platform.shortName)

        val wantedArt = if (overwrite) ArtType.entries.toSet() else ArtType.entries.filter { game.art(it) == null }.toSet()
        // "DVD.iso" tells file-name lookups (ScreenScraper) nothing; look it up as "<title>.iso" instead.
        val lookupName = if (TitleCleaner.isGenericName(game.fileName)) {
            game.title + game.fileName.substring(TitleCleaner.stem(game.fileName).length)
        } else game.fileName
        var query = ScrapeQuery(
            title = game.title,
            fileName = lookupName,
            fileSize = game.fileSize,
            platform = def,
            region = TitleCleaner.region(lookupName) ?: settings.preferredRegion,
            language = settings.language,
            wantedMedia = wantedArt,
        )

        var merged = ScrapeResult()
        var anySucceeded = false
        for (provider in activeProviders(settings)) {
            if (merged.isComplete(wantedArt)) break
            query = query.copy(wantedMedia = wantedArt - merged.media.keys)
            val result = runProvider(provider, query, settings) ?: continue
            anySucceeded = true
            merged = merged.mergedWith(result)
        }

        val hasData = merged != ScrapeResult()
        var updated = game.copy(
            title = if (!game.titleLocked && merged.title != null && overwrite) merged.title else game.title,
            description = pick(game.description, merged.description, overwrite),
            genre = pick(game.genre, merged.genre, overwrite),
            releaseYear = if (overwrite) merged.releaseYear ?: game.releaseYear else game.releaseYear ?: merged.releaseYear,
            developer = pick(game.developer, merged.developer, overwrite),
            publisher = pick(game.publisher, merged.publisher, overwrite),
            players = pick(game.players, merged.players, overwrite),
            rating = if (overwrite) merged.rating ?: game.rating else game.rating ?: merged.rating,
            scrapeState = when {
                hasData -> ScrapeState.DONE
                anySucceeded -> ScrapeState.NOT_FOUND
                activeProviders(settings).isEmpty() -> game.scrapeState
                else -> ScrapeState.NOT_FOUND
            },
            scrapedAt = System.currentTimeMillis(),
        ).let { it.copy(sortTitle = TitleCleaner.sortKey(it.title)) }

        for ((type, url) in merged.media) {
            if (type !in wantedArt) continue
            val path = download(game.id, type, url) ?: continue
            media.delete(updated.art(type))
            updated = updated.withArt(type, path)
        }
        gameDao.update(updated)
        return updated
    }

    private fun pick(old: String?, new: String?, overwrite: Boolean) =
        if (overwrite) new ?: old else old ?: new

    private suspend fun runProvider(provider: MetadataScraper, q: ScrapeQuery, settings: AppSettings): ScrapeResult? {
        var attempts = 0
        while (true) {
            try {
                return provider.scrape(q, settings.credentials)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RateLimitedException) {
                if (++attempts > 3) return null
                delay(e.retryAfterMs * attempts)
            } catch (e: ProviderUnavailableException) {
                Log.w(TAG, "${provider.id} disabled for this run: ${e.message}")
                disabledForRun += provider.id
                lastError = e.message
                return null
            } catch (e: Exception) {
                Log.w(TAG, "${provider.id} failed for ${q.title}", e)
                if (++attempts > 1) return null
                delay(1_000)
            }
        }
    }

    var lastError: String? = null
        private set

    private suspend fun download(gameId: Long, type: ArtType, url: String): String? = runCatching {
        http.fetch(Request.Builder().url(url).build()).use { r ->
            if (!r.isSuccessful) return null
            val ext = when {
                r.header("Content-Type")?.contains("png") == true -> "png"
                r.header("Content-Type")?.contains("webp") == true -> "webp"
                url.substringBefore('?').endsWith(".png", true) -> "png"
                else -> "jpg"
            }
            media.save(gameId, type, ext, r.body.byteStream())
        }
    }.onFailure { if (it is CancellationException) throw it }.getOrNull()

    companion object {
        private const val TAG = "ScrapeEngine"
    }
}
