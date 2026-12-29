package com.example.veil.domain.usecase

import android.net.Uri
import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.repo.PlatformRepository
import com.example.veil.data.scan.RomScanner
import com.example.veil.data.scan.SafPaths
import com.example.veil.domain.model.PlatformDefinition

data class FolderMatch(val folderName: String, val folderUri: Uri, val platform: PlatformDefinition?)

/**
 * Daijisho-style bulk import: the user picks one ROM root (e.g. `/Roms`) and every sub-folder whose
 * name matches a known system ("snes", "Super Nintendo", "psx", "PS1"…) becomes a platform with that
 * folder attached. Unmatched folders are reported so the user can assign them manually.
 */
class BulkImport(
    private val scanner: RomScanner,
    private val catalog: CatalogRepository,
    private val platforms: PlatformRepository,
) {
    suspend fun analyze(rootTree: Uri): List<FolderMatch> {
        platforms.takePersistable(rootTree)
        // The picked folder itself may already be a platform folder.
        catalog.matchFolder(SafPaths.treeName(rootTree))?.let { return listOf(FolderMatch(SafPaths.treeName(rootTree), rootTree, it)) }
        return scanner.listSubdirectories(rootTree)
            .map { dir -> FolderMatch(dir.name, scanner.childTreeUri(rootTree, dir.documentId), catalog.matchFolder(dir.name)) }
            .sortedWith(compareBy({ it.platform == null }, { it.folderName.lowercase() }))
    }

    /** Creates platforms + folders for the accepted matches. Returns the platform ids touched. */
    suspend fun apply(matches: List<FolderMatch>): List<String> {
        val ids = mutableListOf<String>()
        for (m in matches) {
            val def = m.platform ?: continue
            val platform = platforms.ensurePlatform(def)
            platforms.addFolder(platform.id, m.folderUri)
            ids += platform.id
        }
        return ids.distinct()
    }
}
