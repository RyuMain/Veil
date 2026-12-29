package com.example.veil.data.repo

import android.content.Context
import android.net.Uri
import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.db.CollectionDao
import com.example.veil.data.db.CollectionEntity
import com.example.veil.data.db.CollectionGameCrossRef
import com.example.veil.data.db.GameDao
import com.example.veil.data.db.GameEntity
import com.example.veil.data.db.PlatformDao
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.db.RomFolderDao
import com.example.veil.data.db.RomFolderEntity
import com.example.veil.data.prefs.SettingsRepository
import com.example.veil.data.scan.SafPaths
import com.example.veil.data.scan.TitleCleaner
import com.example.veil.domain.model.DisplaySettings
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.PlayerDefinition
import androidx.core.net.toUri
import androidx.room.withTransaction
import com.example.veil.data.db.VeilDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val format: String = "veil-backup",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val platforms: List<PlatformBackup> = emptyList(),
    val customPlayers: List<PlayerDefinition> = emptyList(),
    val games: List<GameBackup> = emptyList(),
    val collections: List<CollectionBackup> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
)

@Serializable
data class PlatformBackup(
    val id: String, val catalogId: String, val name: String, val shortName: String,
    val extensions: List<String>, val defaultPlayerId: String? = null, val coreOverride: String? = null,
    val sortIndex: Int = 0, val hidden: Boolean = false, val recursive: Boolean = true,
    val ignorePatterns: List<String> = emptyList(), val display: DisplaySettings? = null,
    val color: String = "#5B6CFF", val boxAspect: Float = 0.72f, val isAndroid: Boolean = false,
    val folders: List<String> = emptyList(),
)

@Serializable
data class GameBackup(
    val platformId: String, val uri: String, val fileName: String, val title: String,
    val titleLocked: Boolean = false, val description: String? = null, val genre: String? = null,
    val releaseYear: Int? = null, val developer: String? = null, val publisher: String? = null,
    val players: String? = null, val rating: Float? = null, val favorite: Boolean = false,
    val hidden: Boolean = false, val playCount: Int = 0, val lastPlayedAt: Long? = null,
    val playerOverrideId: String? = null,
)

@Serializable
data class CollectionBackup(val name: String, val gameUris: List<String>)

/** Shareable platform + emulator definitions for power users. */
@Serializable
data class ShareableConfig(
    val format: String = "veil-config",
    val platforms: List<PlatformDefinition> = emptyList(),
    val players: List<PlayerDefinition> = emptyList(),
)

data class ImportSummary(val platforms: Int, val players: Int, val games: Int, val collections: Int)

/**
 * Full library backup / restore and shareable configs. Artwork files are not included (they can be
 * re-scraped); SAF folder grants can't be transferred between devices, so restored folders need to
 * be re-picked if the device changed.
 */
class BackupRepository(
    private val context: Context,
    private val db: VeilDatabase,
    private val platformDao: PlatformDao,
    private val folderDao: RomFolderDao,
    private val gameDao: GameDao,
    private val collectionDao: CollectionDao,
    private val players: PlayerRepository,
    private val catalog: CatalogRepository,
    private val settings: SettingsRepository,
    private val json: Json,
) {
    private val prettyJson = Json(json) { prettyPrint = true }

    suspend fun exportBackup(target: Uri) = withContext(Dispatchers.IO) {
        val folders = folderDao.getAll().groupBy { it.platformId }
        val games = gameDao.getAll()
        val byId = games.associateBy { it.id }
        val refs = collectionDao.getAllRefs().groupBy { it.collectionId }
        val backup = BackupFile(
            platforms = platformDao.getAll().map { p ->
                PlatformBackup(
                    p.id, p.catalogId, p.name, p.shortName, p.extensions, p.defaultPlayerId, p.coreOverride,
                    p.sortIndex, p.hidden, p.recursive, p.ignorePatterns, p.display, p.color, p.boxAspect,
                    p.isAndroid, folders[p.id].orEmpty().map { it.treeUri },
                )
            },
            customPlayers = players.customPlayers(),
            games = games.map { g ->
                GameBackup(
                    g.platformId, g.uri, g.fileName, g.title, g.titleLocked, g.description, g.genre, g.releaseYear,
                    g.developer, g.publisher, g.players, g.rating, g.favorite, g.hidden, g.playCount,
                    g.lastPlayedAt, g.playerOverrideId,
                )
            },
            collections = collectionDao.getAll().map { c ->
                CollectionBackup(c.name, refs[c.id].orEmpty().mapNotNull { byId[it.gameId]?.uri })
            },
            settings = settings.exportable(),
        )
        write(target, prettyJson.encodeToString(backup))
    }

    suspend fun importBackup(source: Uri): ImportSummary = withContext(Dispatchers.IO) {
        val backup = json.decodeFromString<BackupFile>(read(source))
        require(backup.format == "veil-backup") { "Not a Veil backup file" }
        backup.customPlayers.forEach { players.save(it) }
        db.withTransaction {
            backup.platforms.forEach { p ->
                platformDao.upsert(
                    PlatformEntity(
                        p.id, p.catalogId, p.name, p.shortName, p.extensions, p.defaultPlayerId, p.coreOverride,
                        p.sortIndex, p.hidden, p.recursive, p.ignorePatterns, p.display, p.color, p.boxAspect, p.isAndroid,
                    )
                )
                p.folders.forEach { tree ->
                    folderDao.insert(RomFolderEntity(platformId = p.id, treeUri = tree, label = SafPaths.describeTree(tree.toUri())))
                }
            }
            val folderByPlatform = folderDao.getAll().groupBy { it.platformId }
            val existing = gameDao.getAll().associateBy { it.uri }
            backup.games.forEach { g ->
                val old = existing[g.uri]
                val folderId = folderByPlatform[g.platformId]?.firstOrNull { g.uri.startsWith(it.treeUri) }?.id
                val merged = (old ?: GameEntity(platformId = g.platformId, uri = g.uri, fileName = g.fileName, title = g.title, sortTitle = "", folderId = folderId))
                    .copy(
                        title = g.title, sortTitle = TitleCleaner.sortKey(g.title), titleLocked = g.titleLocked,
                        description = g.description, genre = g.genre, releaseYear = g.releaseYear,
                        developer = g.developer, publisher = g.publisher, players = g.players, rating = g.rating,
                        favorite = g.favorite, hidden = g.hidden, playCount = g.playCount,
                        lastPlayedAt = g.lastPlayedAt, playerOverrideId = g.playerOverrideId,
                    )
                if (old == null) gameDao.insert(merged) else gameDao.update(merged)
            }
            val gamesByUri = gameDao.getAll().associateBy { it.uri }
            backup.collections.forEach { c ->
                val id = collectionDao.insert(CollectionEntity(name = c.name))
                c.gameUris.mapNotNull { gamesByUri[it]?.id }.forEach { collectionDao.addGame(CollectionGameCrossRef(id, it)) }
            }
        }
        settings.importFrom(backup.settings)
        ImportSummary(backup.platforms.size, backup.customPlayers.size, backup.games.size, backup.collections.size)
    }

    suspend fun exportConfig(target: Uri) = withContext(Dispatchers.IO) {
        val ids = platformDao.getAll().map { it.catalogId }.toSet()
        val config = ShareableConfig(
            platforms = catalog.platforms().filter { it.id in ids },
            players = players.customPlayers(),
        )
        write(target, prettyJson.encodeToString(config))
    }

    /** Imports platform definitions + players. Accepts a [ShareableConfig], a bare platform list or a bare player list. */
    suspend fun importConfig(source: Uri): ImportSummary = withContext(Dispatchers.IO) {
        val text = read(source)
        val config = runCatching { json.decodeFromString<ShareableConfig>(text) }.getOrNull()
            ?: runCatching { ShareableConfig(platforms = json.decodeFromString<List<PlatformDefinition>>(text)) }.getOrNull()
            ?: runCatching { ShareableConfig(players = json.decodeFromString<List<PlayerDefinition>>(text)) }.getOrNull()
            ?: throw IllegalArgumentException("Unrecognized config file")
        if (config.platforms.isNotEmpty()) catalog.addUserPlatforms(config.platforms)
        config.players.forEach { players.save(it) }
        ImportSummary(config.platforms.size, config.players.size, 0, 0)
    }

    private fun write(uri: Uri, text: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) }
            ?: error("Cannot write to destination")
    }

    private fun read(uri: Uri): String =
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("Cannot read file")
}
