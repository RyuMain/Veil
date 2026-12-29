package com.example.veil.data.catalog

import android.content.Context
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.PlayerDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Loads the bundled, data-driven platform and emulator catalogs from `assets/catalog`.
 * To add a new system or emulator out of the box, edit those JSON files — no code changes needed.
 */
class CatalogRepository(private val context: Context, private val json: Json) {
    private val mutex = Mutex()
    private var platforms: List<PlatformDefinition>? = null
    private var players: List<PlayerDefinition>? = null

    private val userFile get() = java.io.File(context.filesDir, "user_platforms.json")

    /** Bundled definitions plus user-imported ones (user definitions override bundled ids). */
    suspend fun platforms(): List<PlatformDefinition> = mutex.withLock {
        platforms ?: run {
            val bundled = load<List<PlatformDefinition>>("catalog/platforms.json")
            val user = loadUser()
            val userIds = user.map { it.id }.toSet()
            (bundled.filterNot { it.id in userIds } + user).also { platforms = it }
        }
    }

    private suspend fun loadUser(): List<PlatformDefinition> = withContext(Dispatchers.IO) {
        if (!userFile.exists()) emptyList()
        else runCatching { json.decodeFromString<List<PlatformDefinition>>(userFile.readText()) }.getOrDefault(emptyList())
    }

    /** Persists imported platform definitions so they behave exactly like bundled ones. */
    suspend fun addUserPlatforms(defs: List<PlatformDefinition>) {
        mutex.withLock {
            val merged = (loadUser().filterNot { old -> defs.any { it.id == old.id } } + defs)
            withContext(Dispatchers.IO) { userFile.writeText(json.encodeToString(merged)) }
            platforms = null
        }
    }

    suspend fun builtInPlayers(): List<PlayerDefinition> = mutex.withLock {
        players ?: load<List<PlayerDefinition>>("catalog/players.json").also { players = it }
    }

    suspend fun platform(id: String): PlatformDefinition? = platforms().firstOrNull { it.id == id }

    /** Matches a folder name like "Super Nintendo" or "snes" to a catalog platform. */
    suspend fun matchFolder(folderName: String): PlatformDefinition? = matchFolder(platforms(), folderName)

    private suspend inline fun <reified T> load(path: String): T = withContext(Dispatchers.IO) {
        context.assets.open(path).bufferedReader().use { json.decodeFromString<T>(it.readText()) }
    }

    companion object {
        fun normalize(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

        /** Case/punctuation-insensitive match on id, short name, full name or any alias ("NS" → Switch). */
        fun matchFolder(platforms: List<PlatformDefinition>, folderName: String): PlatformDefinition? {
            val key = normalize(folderName)
            if (key.isEmpty()) return null
            return platforms.firstOrNull { p ->
                normalize(p.id) == key || normalize(p.shortName) == key || normalize(p.name) == key ||
                    p.folderAliases.any { normalize(it) == key }
            }
        }
    }
}
