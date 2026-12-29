package com.example.veil.data.repo

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.db.PlatformDao
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.db.RomFolderDao
import com.example.veil.data.db.RomFolderEntity
import com.example.veil.data.scan.SafPaths
import com.example.veil.domain.model.PlatformDefinition
import kotlinx.coroutines.flow.Flow

class PlatformRepository(
    private val context: Context,
    private val dao: PlatformDao,
    private val folderDao: RomFolderDao,
    private val catalog: CatalogRepository,
    private val players: PlayerRepository,
) {
    val platforms: Flow<List<PlatformEntity>> = dao.observeAll()
    val platformsWithCounts = dao.observeWithCounts()

    fun observe(id: String) = dao.observe(id)
    suspend fun get(id: String) = dao.get(id)
    suspend fun all() = dao.getAll()
    fun folders(platformId: String) = folderDao.observeForPlatform(platformId)
    /**
     * Creates (or returns the existing) platform for a catalog definition, auto-selecting the best
     * installed emulator as the default player.
     */
    suspend fun ensurePlatform(def: PlatformDefinition): PlatformEntity {
        dao.get(def.id)?.let { return it }
        val entity = PlatformEntity(
            id = def.id,
            catalogId = def.id,
            name = def.name,
            shortName = def.shortName,
            extensions = def.extensions,
            defaultPlayerId = players.bestFor(def.id)?.id,
            sortIndex = dao.nextSortIndex(),
            color = def.color,
            boxAspect = def.boxAspect,
            isAndroid = def.isAndroid,
        )
        dao.upsert(entity)
        return entity
    }

    suspend fun update(platform: PlatformEntity) = dao.upsert(platform)

    suspend fun delete(id: String) {
        folderDao.forPlatform(id).forEach { releaseFolder(it.treeUri) }
        dao.delete(id)
    }

    suspend fun move(id: String, delta: Int) {
        val list = dao.getAll().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (index < 0 || index == target) return
        list.add(target, list.removeAt(index))
        list.forEachIndexed { i, p -> if (p.sortIndex != i) dao.setSortIndex(p.id, i) }
    }

    /**
     * Persists the SAF grant so the folder survives reboots and remains readable by our workers.
     * Write permission is also taken so it can be forwarded to emulators that save next to the ROM.
     */
    suspend fun addFolder(platformId: String, treeUri: Uri): Long {
        takePersistable(treeUri)
        return folderDao.insert(
            RomFolderEntity(platformId = platformId, treeUri = treeUri.toString(), label = SafPaths.describeTree(treeUri))
        )
    }

    suspend fun removeFolder(folder: RomFolderEntity) {
        folderDao.delete(folder.id)
        // Only release the grant if no other platform still uses this tree.
        if (folderDao.getAll().none { it.treeUri == folder.treeUri }) releaseFolder(folder.treeUri)
    }

    fun takePersistable(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            .onFailure {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
    }

    private fun releaseFolder(uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

}
