package com.example.veil.data.scrape

import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * ScreenScraper.fr — the best source for retro metadata and media.
 *
 * API notes:
 *  - Every call needs *developer* credentials (devid/devpassword, issued by ScreenScraper to app
 *    authors). User credentials (ssid/sspassword) are optional but raise quotas and thread limits.
 *  - Lookup is by ROM file name + size + system id; no search endpoint is needed for well-named sets.
 *  - Status codes: 404 = not found, 429 = too many concurrent threads, 430 = daily quota exhausted,
 *    401/403 = API closed or bad credentials. Errors come back as plain text, not JSON.
 */
class ScreenScraperScraper(private val http: OkHttpClient, private val json: Json) : MetadataScraper {
    override val id = ScraperId.SCREENSCRAPER
    private val limiter = RateLimiter(1_200)

    override fun isConfigured(c: ScraperCredentials) = c.ssDevId.isNotBlank() && c.ssDevPassword.isNotBlank()

    override suspend fun scrape(q: ScrapeQuery, c: ScraperCredentials): ScrapeResult? {
        val systemId = q.platform.screenscraperId ?: return null
        val url = "https://api.screenscraper.fr/api2/jeuInfos.php".toHttpUrl().newBuilder()
            .addQueryParameter("devid", c.ssDevId)
            .addQueryParameter("devpassword", c.ssDevPassword)
            .addQueryParameter("softname", "Veil")
            .addQueryParameter("output", "json")
            .apply {
                if (c.ssUser.isNotBlank()) {
                    addQueryParameter("ssid", c.ssUser)
                    addQueryParameter("sspassword", c.ssPassword)
                }
            }
            .addQueryParameter("systemeid", systemId.toString())
            .addQueryParameter("romtype", "rom")
            .addQueryParameter("romnom", q.fileName)
            .apply { if (q.fileSize > 0) addQueryParameter("romtaille", q.fileSize.toString()) }
            .build()

        val body = limiter.run {
            http.fetch(Request.Builder().url(url).build()).use { r ->
                when (r.code) {
                    200 -> r.body.string()
                    404 -> null
                    429 -> throw RateLimitedException(5_000)
                    430, 431 -> throw ProviderUnavailableException("ScreenScraper quota exceeded for today")
                    401, 403, 423 -> throw ProviderUnavailableException("ScreenScraper rejected the credentials or the API is closed")
                    else -> throw java.io.IOException("ScreenScraper HTTP ${r.code}")
                }
            }
        } ?: return null

        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return null
        val jeu = root["response"]["jeu"] ?: return null
        return parse(jeu, q)
    }

    private fun parse(jeu: JsonElement, q: ScrapeQuery): ScrapeResult {
        val regions = listOf(q.region, "wor", "us", "eu", "ss", "jp")
        fun byRegion(items: List<JsonElement>, key: String = "region"): JsonElement? =
            regions.firstNotNullOfOrNull { r -> items.firstOrNull { it[key].str == r } } ?: items.firstOrNull()
        fun byLang(items: List<JsonElement>): JsonElement? =
            listOf(q.language, "en").firstNotNullOfOrNull { l -> items.firstOrNull { it["langue"].str == l } }
                ?: items.firstOrNull()

        val genres = jeu["genres"].arr.mapNotNull { g -> byLang(g["noms"].arr)["text"].str }
            .distinct().take(2).joinToString(", ").ifBlank { null }

        val medias = jeu["medias"].arr
        fun media(vararg types: String): String? = types.firstNotNullOfOrNull { t ->
            byRegion(medias.filter { it["type"].str == t })?.get("url").str
        }

        return ScrapeResult(
            title = byRegion(jeu["noms"].arr)["text"].str,
            description = byLang(jeu["synopsis"].arr)["text"].str,
            genre = genres,
            releaseYear = yearFrom(byRegion(jeu["dates"].arr)["text"].str),
            developer = jeu["developpeur"]["text"].str,
            publisher = jeu["editeur"]["text"].str,
            players = jeu["joueurs"]["text"].str,
            rating = jeu["note"]["text"].double?.let { (it / 20.0).toFloat() },
            media = buildMap {
                media("box-2D")?.let { put(ArtType.BOX, it) }
                media("ss", "sstitle")?.let { put(ArtType.SCREENSHOT, it) }
                media("wheel-hd", "wheel", "screenmarquee")?.let { put(ArtType.LOGO, it) }
                media("fanart")?.let { put(ArtType.HERO, it) }
            },
        )
    }
}
