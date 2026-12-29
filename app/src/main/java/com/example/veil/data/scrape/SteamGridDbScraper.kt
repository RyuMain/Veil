package com.example.veil.data.scrape

import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * SteamGridDB — community artwork only (grids/box art, heroes, logos). Great for modern platforms
 * (Switch, PS2+, Android) where ScreenScraper coverage is thinner. Requires a free API key.
 */
class SteamGridDbScraper(private val http: OkHttpClient, private val json: Json) : MetadataScraper {
    override val id = ScraperId.STEAMGRIDDB
    private val limiter = RateLimiter(250)
    private val base = "https://www.steamgriddb.com/api/v2"

    override fun isConfigured(c: ScraperCredentials) = c.steamGridDbKey.isNotBlank()

    override suspend fun scrape(q: ScrapeQuery, c: ScraperCredentials): ScrapeResult? {
        val wanted = q.wantedMedia.intersect(setOf(ArtType.BOX, ArtType.HERO, ArtType.LOGO))
        if (wanted.isEmpty()) return null

        val search = get("$base/search/autocomplete".toHttpUrl().newBuilder().addPathSegment(q.title).build(), c)
            ?: return null
        val hit = search["data"].arr.maxByOrNull { titleScore(q.title, it["name"].str.orEmpty()) } ?: return null
        if (titleScore(q.title, hit["name"].str.orEmpty()) < 50) return null
        val gameId = hit["id"].str ?: return null

        val media = buildMap {
            if (ArtType.BOX in wanted) {
                firstUrl("$base/grids/game/$gameId?dimensions=600x900,342x482,660x930", c)?.let { put(ArtType.BOX, it) }
            }
            if (ArtType.HERO in wanted) firstUrl("$base/heroes/game/$gameId", c)?.let { put(ArtType.HERO, it) }
            if (ArtType.LOGO in wanted) firstUrl("$base/logos/game/$gameId", c)?.let { put(ArtType.LOGO, it) }
        }
        return if (media.isEmpty()) null else ScrapeResult(media = media)
    }

    private suspend fun firstUrl(url: String, c: ScraperCredentials): String? =
        get(url.toHttpUrl(), c)?.get("data")?.arr?.firstOrNull()?.get("url").str

    private suspend fun get(url: HttpUrl, c: ScraperCredentials): JsonElement? = limiter.run {
        val req = Request.Builder().url(url).header("Authorization", "Bearer ${c.steamGridDbKey}").build()
        http.fetch(req).use { r ->
            when (r.code) {
                200 -> runCatching { json.parseToJsonElement(r.body.string()) }.getOrNull()
                404 -> null
                429 -> throw RateLimitedException(r.header("Retry-After")?.toLongOrNull()?.times(1000) ?: 3_000)
                401, 403 -> throw ProviderUnavailableException("SteamGridDB rejected the API key")
                else -> throw java.io.IOException("SteamGridDB HTTP ${r.code}")
            }
        }
    }
}
