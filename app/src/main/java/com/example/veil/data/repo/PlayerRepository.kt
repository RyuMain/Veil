package com.example.veil.data.repo

import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.db.CustomPlayerEntity
import com.example.veil.data.db.PlayerDao
import com.example.veil.data.launch.InstalledApps
import com.example.veil.domain.model.PlayerDefinition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** A player plus which of its packages (if any) is installed on this device. */
data class ResolvedPlayer(
    val definition: PlayerDefinition,
    val installedPackage: String?,
) {
    val id get() = definition.id
    val name get() = definition.name
    /** Players with no package (e.g. the system chooser) are always usable. */
    val isAvailable get() = installedPackage != null || definition.packages.isEmpty()
}

/**
 * Merges built-in player profiles (assets) with user-defined ones (Room). A custom player with the
 * same id as a built-in replaces it, which is how users tweak a shipped profile.
 */
class PlayerRepository(
    private val catalog: CatalogRepository,
    private val dao: PlayerDao,
    private val installedApps: InstalledApps,
    private val json: Json,
) {
    val players: Flow<List<PlayerDefinition>> = dao.observeAll().map { merge(it) }

    suspend fun all(): List<PlayerDefinition> = merge(dao.getAll())

    suspend fun get(id: String): PlayerDefinition? = all().firstOrNull { it.id == id }

    private suspend fun merge(custom: List<CustomPlayerEntity>): List<PlayerDefinition> {
        val customDefs = custom.mapNotNull {
            runCatching { json.decodeFromString<PlayerDefinition>(it.json).copy(custom = true) }.getOrNull()
        }
        val overridden = customDefs.map { it.id }.toSet()
        return catalog.builtInPlayers().filterNot { it.id in overridden } + customDefs
    }

    fun resolve(def: PlayerDefinition) = ResolvedPlayer(def, installedApps.firstInstalled(def.packages))

    suspend fun resolvedFor(platformId: String): List<ResolvedPlayer> =
        all().filter { it.supports(platformId) }
            .map { resolve(it) }
            .sortedWith(compareByDescending<ResolvedPlayer> { it.installedPackage != null }
                .thenByDescending { it.definition.priority })

    /** The best installed emulator for a platform, used for auto-selecting defaults. */
    suspend fun bestFor(platformId: String): PlayerDefinition? =
        resolvedFor(platformId).firstOrNull { it.installedPackage != null }?.definition

    /** Built-in players that are installed — used by onboarding to suggest platforms. */
    suspend fun detectInstalled(): List<ResolvedPlayer> =
        all().map { resolve(it) }.filter { it.installedPackage != null }

    suspend fun save(def: PlayerDefinition) =
        dao.upsert(CustomPlayerEntity(def.id, json.encodeToString(def.copy(custom = true))))

    suspend fun delete(id: String) = dao.delete(id)

    suspend fun isBuiltIn(id: String) = catalog.builtInPlayers().any { it.id == id }

    suspend fun customPlayers(): List<PlayerDefinition> = dao.observeAll().first().mapNotNull {
        runCatching { json.decodeFromString<PlayerDefinition>(it.json) }.getOrNull()
    }
}
