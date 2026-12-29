package com.example.veil.data.scrape

import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

data class ScrapeQuery(
    val title: String,
    val fileName: String,
    val fileSize: Long,
    val platform: PlatformDefinition,
    val region: String,
    val language: String,
    /** Art types still missing, so art-only providers can skip unnecessary requests. */
    val wantedMedia: Set<ArtType> = ArtType.entries.toSet(),
)

data class ScrapeResult(
    val title: String? = null,
    val description: String? = null,
    val genre: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val players: String? = null,
    val rating: Float? = null,
    val media: Map<ArtType, String> = emptyMap(),
) {
    /** Fills gaps in this result with values from [other] (this result wins). */
    fun mergedWith(other: ScrapeResult) = ScrapeResult(
        title = title ?: other.title,
        description = description ?: other.description,
        genre = genre ?: other.genre,
        releaseYear = releaseYear ?: other.releaseYear,
        developer = developer ?: other.developer,
        publisher = publisher ?: other.publisher,
        players = players ?: other.players,
        rating = rating ?: other.rating,
        media = other.media + media,
    )

    fun isComplete(wanted: Set<ArtType>) =
        description != null && genre != null && releaseYear != null && wanted.all { it in media }
}

/** Thrown when a provider asks us to slow down. The engine backs off and retries. */
class RateLimitedException(val retryAfterMs: Long) : IOException("Rate limited")

/** Thrown when a provider's daily quota is exhausted or credentials are rejected; the provider is skipped for the run. */
class ProviderUnavailableException(message: String) : IOException(message)

interface MetadataScraper {
    val id: ScraperId
    fun isConfigured(c: ScraperCredentials): Boolean
    /** Returns null when the game was not found. */
    suspend fun scrape(q: ScrapeQuery, c: ScraperCredentials): ScrapeResult?
}

/** Enforces a minimum spacing between requests to a single provider. */
class RateLimiter(private val minIntervalMs: Long) {
    private val mutex = Mutex()
    private var last = 0L
    suspend fun <T> run(block: suspend () -> T): T = mutex.withLock {
        val wait = last + minIntervalMs - System.currentTimeMillis()
        if (wait > 0) delay(wait)
        try { block() } finally { last = System.currentTimeMillis() }
    }
}

suspend fun OkHttpClient.fetch(request: Request): Response = withContext(Dispatchers.IO) {
    newCall(request).execute()
}

// --- Tiny null-safe JSON navigation helpers (provider schemas are loose and inconsistent). ---
operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)
operator fun JsonElement?.get(index: Int): JsonElement? = (this as? JsonArray)?.getOrNull(index)
val JsonElement?.arr: List<JsonElement> get() = (this as? JsonArray) ?: emptyList()
val JsonElement?.str: String?
    get() = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.takeIf { it.isNotBlank() }
val JsonElement?.double: Double? get() = str?.toDoubleOrNull()

fun yearFrom(date: String?): Int? = date?.let { Regex("""(19|20)\d{2}""").find(it)?.value?.toIntOrNull() }

/** Loose title similarity used to pick the best search hit. */
fun titleScore(a: String, b: String): Int {
    fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9 ]"), " ").split(" ").filter { it.isNotBlank() }.toSet()
    val ta = norm(a)
    val tb = norm(b)
    if (ta.isEmpty() || tb.isEmpty()) return 0
    return (ta.intersect(tb).size * 100) / maxOf(ta.size, tb.size)
}
