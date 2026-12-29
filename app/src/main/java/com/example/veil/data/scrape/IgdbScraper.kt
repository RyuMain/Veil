package com.example.veil.data.scrape

import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * IGDB (Twitch). Authenticates with an app access token obtained via the OAuth client-credentials
 * flow, cached until shortly before expiry. Limit is 4 requests/second.
 */
class IgdbScraper(private val http: OkHttpClient, private val json: Json) : MetadataScraper {
    override val id = ScraperId.IGDB
    private val limiter = RateLimiter(300)
    private val tokenMutex = Mutex()
    private var token: String? = null
    private var tokenExpiry = 0L
    private var tokenOwner = ""

    override fun isConfigured(c: ScraperCredentials) = c.igdbClientId.isNotBlank() && c.igdbClientSecret.isNotBlank()

    private suspend fun token(c: ScraperCredentials): String = tokenMutex.withLock {
        val now = System.currentTimeMillis()
        token?.takeIf { now < tokenExpiry && tokenOwner == c.igdbClientId }?.let { return it }
        val req = Request.Builder().url("https://id.twitch.tv/oauth2/token").post(
            FormBody.Builder()
                .add("client_id", c.igdbClientId)
                .add("client_secret", c.igdbClientSecret)
                .add("grant_type", "client_credentials")
                .build()
        ).build()
        val root = http.fetch(req).use { r ->
            if (!r.isSuccessful) throw ProviderUnavailableException("IGDB/Twitch rejected the client credentials")
            json.parseToJsonElement(r.body.string())
        }
        val t = root["access_token"].str ?: throw ProviderUnavailableException("IGDB token missing")
        val expiresIn = root["expires_in"].str?.toLongOrNull() ?: 3600
        token = t
        tokenOwner = c.igdbClientId
        tokenExpiry = now + (expiresIn - 300).coerceAtLeast(60) * 1000
        t
    }

    override suspend fun scrape(q: ScrapeQuery, c: ScraperCredentials): ScrapeResult? {
        val safeTitle = q.title.replace("\"", "")
        val where = q.platform.igdbId?.let { " where platforms = ($it);" } ?: ""
        val body = """search "$safeTitle"; fields name,summary,first_release_date,total_rating,genres.name,
            |cover.image_id,screenshots.image_id,artworks.image_id,game_modes.name,
            |involved_companies.company.name,involved_companies.developer,involved_companies.publisher;$where limit 8;"""
            .trimMargin()
        val bearer = token(c)
        val results = limiter.run {
            val req = Request.Builder().url("https://api.igdb.com/v4/games")
                .header("Client-ID", c.igdbClientId)
                .header("Authorization", "Bearer $bearer")
                .post(body.toRequestBody("text/plain".toMediaType()))
                .build()
            http.fetch(req).use { r ->
                when (r.code) {
                    200 -> json.parseToJsonElement(r.body.string())
                    429 -> throw RateLimitedException(1_000)
                    401, 403 -> {
                        token = null
                        throw ProviderUnavailableException("IGDB authorization failed")
                    }
                    else -> throw java.io.IOException("IGDB HTTP ${r.code}")
                }
            }
        }.arr
        val game = results.maxByOrNull { titleScore(q.title, it["name"].str.orEmpty()) } ?: return null
        if (titleScore(q.title, game["name"].str.orEmpty()) < 50) return null

        fun img(id: String?, size: String) = id?.let { "https://images.igdb.com/igdb/image/upload/$size/$it.jpg" }
        val companies = game["involved_companies"].arr
        return ScrapeResult(
            title = game["name"].str,
            description = game["summary"].str,
            genre = game["genres"].arr.mapNotNull { it["name"].str }.take(2).joinToString(", ").ifBlank { null },
            releaseYear = game["first_release_date"].str?.toLongOrNull()?.let {
                java.util.Calendar.getInstance().apply { timeInMillis = it * 1000 }.get(java.util.Calendar.YEAR)
            },
            developer = companies.firstOrNull { it["developer"].str == "true" }?.get("company")?.get("name").str,
            publisher = companies.firstOrNull { it["publisher"].str == "true" }?.get("company")?.get("name").str,
            players = game["game_modes"].arr.mapNotNull { it["name"].str }.joinToString(", ").ifBlank { null },
            rating = game["total_rating"].double?.let { (it / 100.0).toFloat() },
            media = buildMap {
                img(game["cover"]["image_id"].str, "t_cover_big_2x")?.let { put(ArtType.BOX, it) }
                img(game["screenshots"][0]["image_id"].str, "t_screenshot_big")?.let { put(ArtType.SCREENSHOT, it) }
                img(game["artworks"][0]["image_id"].str, "t_1080p")?.let { put(ArtType.HERO, it) }
            },
        )
    }
}
