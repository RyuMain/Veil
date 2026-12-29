package com.example.veil.data.scan

import android.net.Uri
import com.example.veil.data.db.GameDao
import com.example.veil.data.db.GameEntity
import com.example.veil.data.db.PlatformDao
import com.example.veil.data.db.RomFolderDao
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

data class SyncResult(val added: Int, val removed: Int, val newGameIds: List<Long>)

/**
 * Reconciles ROM folders with the database. New files are inserted with cleaned titles; files that
 * disappeared from a folder are removed. User edits (favorites, art, titles) survive because rows
 * are matched by their stable SAF document URI.
 */
class LibrarySync(
    private val scanner: RomScanner,
    private val platformDao: PlatformDao,
    private val folderDao: RomFolderDao,
    private val gameDao: GameDao,
    private val excludedDao: com.example.veil.data.db.ExcludedFileDao,
) {
    suspend fun syncPlatform(platformId: String, onProgress: suspend (String, Int) -> Unit = { _, _ -> }): SyncResult {
        val platform = platformDao.get(platformId) ?: return SyncResult(0, 0, emptyList())
        if (platform.isAndroid) return SyncResult(0, 0, emptyList())
        var added = 0
        var removed = 0
        val newIds = ArrayList<Long>()
        val excluded = excludedDao.urisFor(platformId).toHashSet()
        for (folder in folderDao.forPlatform(platformId)) {
            coroutineContext.ensureActive()
            val scanned = runCatching {
                scanner.scan(
                    treeUri = Uri.parse(folder.treeUri),
                    extensions = platform.extensions.toSet(),
                    recursive = platform.recursive,
                    ignorePatterns = platform.ignorePatterns,
                    onProgress = { count -> onProgress(platform.shortName, count) },
                )
            }.getOrElse { continue } // Folder unavailable (SD card removed / grant revoked): keep existing games.

            val existing = gameDao.urisForFolder(folder.id).toHashSet()
            val scannedUris = scanned.mapTo(HashSet()) { it.documentUri }

            val toInsert = scanned.filter { it.documentUri !in existing && it.documentUri !in excluded }.map { file ->
                val title = TitleCleaner.clean(file.gameName)
                GameEntity(
                    platformId = platformId,
                    folderId = folder.id,
                    uri = file.documentUri,
                    fileName = file.name,
                    title = title,
                    sortTitle = TitleCleaner.sortKey(title),
                    fileSize = file.size,
                    fileModified = file.modified,
                )
            }
            // Insert in chunks to keep transactions short and the UI responsive on huge libraries.
            toInsert.chunked(500).forEach { chunk ->
                val ids = gameDao.insertAll(chunk)
                newIds += ids.filter { it > 0 }
            }
            added += toInsert.size

            // Games added before folder names were understood ("DVD" for Angry Birds Trilogy/DVD.iso): rename
            // them, unless the user already renamed them, and queue them for scraping under the real name.
            scanned.filter { it.documentUri in existing && it.gameName != it.name }.forEach { file ->
                val title = TitleCleaner.clean(file.gameName)
                gameDao.retitleGeneric(folder.id, file.documentUri, TitleCleaner.clean(file.name), title, TitleCleaner.sortKey(title))
            }

            val gone = existing.filter { it !in scannedUris }
            gone.chunked(500).forEach { gameDao.deleteByUris(folder.id, it) }
            removed += gone.size

            folderDao.markSynced(folder.id, System.currentTimeMillis())
        }
        return SyncResult(added, removed, newIds)
    }
}
