package com.example.veil.data.scrape

import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * TheGamesDB — fallback for metadata, front box art, screenshots, fanart and logos. Genres are returned as ids, so the genre table
 * is fetched once and cached for the lifetime of the scraper.
 */
class TheGamesDbScraper(private val http: OkHttpClient, private val json: Json) : MetadataScraper {
    override val id = ScraperId.THEGAMESDB
    private val limiter = RateLimiter(1_000)
    private val genreMutex = Mutex()
    private var genres: Map<String, String>? = null
    private val base = "https://api.thegamesdb.net/v1"

    override fun isConfigured(c: ScraperCredentials) = c.tgdbKey.isNotBlank()

    override suspend fun scrape(q: ScrapeQuery, c: ScraperCredentials): ScrapeResult? {
        val url = "$base/Games/ByGameName".toHttpUrl().newBuilder()
            .addQueryParameter("apikey", c.tgdbKey)
            .addQueryParameter("name", q.title)
            .addQueryParameter("fields", "players,publishers,genres,overview,rating")
            .addQueryParameter("include", "boxart")
            .apply { q.platform.tgdbId?.let { addQueryParameter("filter[platform]", it.toString()) } }
            .build()
        val root = get(url) ?: return null
        val games = root["data"]["games"].arr
        val game = games.maxByOrNull { titleScore(q.title, it["game_title"].str.orEmpty()) } ?: return null
        if (titleScore(q.title, game["game_title"].str.orEmpty()) < 50) return null
        val gameId = game["id"].str ?: return null

        val boxBase = root["include"]["boxart"]["base_url"]["large"].str
            ?: root["include"]["boxart"]["base_url"]["original"].str
        val front = root["include"]["boxart"]["data"][gameId].arr
            .firstOrNull { it["type"].str == "boxart" && it["side"].str == "front" }?.get("filename").str
        val genreNames = game["genres"].arr.mapNotNull { it.str }.mapNotNull { genreTable(c)[it] }

        return ScrapeResult(
            title = game["game_title"].str,
            description = game["overview"].str,
            genre = genreNames.take(2).joinToString(", ").ifBlank { null },
            releaseYear = yearFrom(game["release_date"].str),
            players = game["players"].str,
            media = buildMap {
                if (boxBase != null && front != null) put(ArtType.BOX, boxBase + front)
                // Screenshots, fanart and logos need a second call; only spend it when one of them is wanted.
                if (q.wantedMedia.any { it in EXTRA_IMAGES.values }) putAll(images(gameId, q.wantedMedia, c))
            },
        )
    }

    /** Screenshot / fanart / clear logo for one game, from `Games/Images`. */
    private suspend fun images(gameId: String, wanted: Set<ArtType>, c: ScraperCredentials): Map<ArtType, String> {
        val url = "$base/Games/Images".toHttpUrl().newBuilder()
            .addQueryParameter("apikey", c.tgdbKey)
            .addQueryParameter("games_id", gameId)
            .addQueryParameter("filter[type]", EXTRA_IMAGES.keys.joinToString(","))
            .build()
        val data = runCatching { get(url) }.getOrNull()?.get("data") ?: return emptyMap()
        val imageBase = data["base_url"]["large"].str ?: data["base_url"]["original"].str ?: return emptyMap()
        val images = data["images"][gameId].arr
        return buildMap {
            EXTRA_IMAGES.forEach { (tgdbType, art) ->
                if (art !in wanted) return@forEach
                images.firstOrNull { it["type"].str == tgdbType }?.get("filename").str?.let { put(art, imageBase + it) }
            }
        }
    }

    private suspend fun genreTable(c: ScraperCredentials): Map<String, String> = genreMutex.withLock {
        genres ?: run {
            val url = "$base/Genres".toHttpUrl().newBuilder().addQueryParameter("apikey", c.tgdbKey).build()
            val root = runCatching { get(url) }.getOrNull()
            val obj = root["data"]["genres"] as? kotlinx.serialization.json.JsonObject
            (obj?.mapNotNull { (k, v) -> v["name"].str?.let { k to it } }?.toMap() ?: emptyMap()).also { genres = it }
        }
    }

    private suspend fun get(url: HttpUrl): JsonElement? = limiter.run {
        http.fetch(Request.Builder().url(url).build()).use { r ->
            when (r.code) {
                200 -> runCatching { json.parseToJsonElement(r.body.string()) }.getOrNull()
                404 -> null
                429 -> throw RateLimitedException(5_000)
                401, 403 -> throw ProviderUnavailableException("TheGamesDB rejected the API key or the monthly allowance is used up")
                else -> throw java.io.IOException("TheGamesDB HTTP ${r.code}")
            }
        }
    }

    private companion object {
        /** TheGamesDB image type → the art slot it fills. */
        val EXTRA_IMAGES = mapOf("screenshot" to ArtType.SCREENSHOT, "fanart" to ArtType.HERO, "clearlogo" to ArtType.LOGO)
    }
}
