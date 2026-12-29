package com.example.veil.data.repo

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.veil.data.db.CollectionDao
import com.example.veil.data.db.CollectionEntity
import com.example.veil.data.db.GameCard
import com.example.veil.data.db.GameDao
import com.example.veil.data.db.GameEntity
import com.example.veil.data.launch.InstalledApp
import com.example.veil.data.scan.TitleCleaner
import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.LibraryFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(
    private val context: Context,
    private val gameDao: GameDao,
    private val collectionDao: CollectionDao,
    private val media: MediaFiles,
    private val excludedDao: com.example.veil.data.db.ExcludedFileDao,
) {
    fun observeCards(filter: LibraryFilter, query: String, includeHidden: Boolean): Flow<List<GameCard>> {
        val q = query.trim()
        return when (filter) {
            LibraryFilter.All -> gameDao.observeCards(null, false, includeHidden, q)
            LibraryFilter.Favorites -> gameDao.observeCards(null, true, includeHidden, q)
            is LibraryFilter.Platform -> gameDao.observeCards(filter.id, false, includeHidden, q)
            LibraryFilter.Recent -> gameDao.observeRecent(60, includeHidden).map { it.matching(q) }
            is LibraryFilter.Collection -> gameDao.observeCollection(filter.id, includeHidden).map { it.matching(q) }
            is LibraryFilter.Genre -> gameDao.observeCards(null, false, includeHidden, q)
                .map { list -> list.filter { it.genre?.contains(filter.name, ignoreCase = true) == true } }
        }
    }

    private fun List<GameCard>.matching(q: String) =
        if (q.isEmpty()) this else filter { it.title.contains(q, ignoreCase = true) }

    val genres: Flow<List<String>> = gameDao.observeGenres().map { raw ->
        // Scrapers return "Action, Platform" style strings; split into distinct primary genres.
        raw.flatMap { it.split(",", "/", ";") }.map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }

    val totalCount = gameDao.observeTotalCount()
    val screenshots = gameDao.observeScreenshots()
    val favoriteCount = gameDao.observeFavoriteCount()
    val recentCount = gameDao.observeRecentCount()

    fun observeGame(id: Long) = gameDao.observe(id)
    suspend fun game(id: Long) = gameDao.get(id)
    suspend fun update(game: GameEntity) = gameDao.update(game)
    suspend fun toggleFavorite(id: Long) = gameDao.toggleFavorite(id)
    suspend fun setHidden(id: Long, hidden: Boolean) = gameDao.setHidden(id, hidden)
    suspend fun markPlayed(id: Long) = gameDao.markPlayed(id, System.currentTimeMillis())
    suspend fun setPlayerOverride(id: Long, playerId: String?) = gameDao.setPlayerOverride(id, playerId)

    suspend fun rename(id: Long, title: String) {
        val g = gameDao.get(id) ?: return
        gameDao.update(g.copy(title = title.trim(), sortTitle = TitleCleaner.sortKey(title), titleLocked = true))
    }

    /**
     * Removes a game from the library. Games that came from a synced ROM folder are remembered as
     * excluded so the next sync doesn't add them back. The ROM file itself is never touched.
     */
    suspend fun delete(id: Long) {
        gameDao.get(id)?.let { g ->
            if (g.folderId != null) excludedDao.insert(com.example.veil.data.db.ExcludedFileEntity(g.uri, g.platformId))
        }
        gameDao.delete(id)
        media.deleteAll(id)
    }

    val excludedCount = excludedDao.observeCount()
    suspend fun restoreExcluded() = excludedDao.clear()

    suspend fun updateMetadata(
        id: Long, title: String, description: String?, genre: String?, releaseYear: Int?,
        developer: String?, publisher: String?, players: String?,
    ) {
        val g = gameDao.get(id) ?: return
        val newTitle = title.trim().ifBlank { g.title }
        gameDao.update(
            g.copy(
                title = newTitle, sortTitle = TitleCleaner.sortKey(newTitle),
                titleLocked = g.titleLocked || newTitle != g.title,
                description = description?.trim()?.ifBlank { null },
                genre = genre?.trim()?.ifBlank { null },
                releaseYear = releaseYear,
                developer = developer?.trim()?.ifBlank { null },
                publisher = publisher?.trim()?.ifBlank { null },
                players = players?.trim()?.ifBlank { null },
            )
        )
    }

    /**
     * Points a game at a different file (e.g. a better dump or a moved ROM). The old file, if it came
     * from a synced folder, is excluded so it doesn't come back as a duplicate.
     * @return false if another game already uses that file.
     */
    suspend fun changeFile(id: Long, documentUri: Uri): Boolean {
        val g = gameDao.get(id) ?: return false
        if (gameDao.countWithUri(documentUri.toString(), id) > 0) return false
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                documentUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        if (g.folderId != null) excludedDao.insert(com.example.veil.data.db.ExcludedFileEntity(g.uri, g.platformId))
        val (name, size) = queryNameAndSize(documentUri)
        gameDao.update(g.copy(uri = documentUri.toString(), fileName = name, fileSize = size, folderId = null))
        return true
    }

    suspend fun setArt(id: Long, type: ArtType, imageUri: Uri) {
        val path = media.importFromUri(id, type, imageUri) ?: return
        val g = gameDao.get(id) ?: return
        gameDao.update(g.withArt(type, path))
    }

    suspend fun clearArt(id: Long, type: ArtType) {
        val g = gameDao.get(id) ?: return
        media.delete(g.art(type))
        gameDao.update(g.withArt(type, null))
    }

    /** Manual "Add game" for a single picked file. */
    suspend fun addManualGame(platformId: String, documentUri: Uri): Long {
        // Single-document grants from ACTION_OPEN_DOCUMENT must be persisted or they die with the process.
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                documentUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val (name, size) = queryNameAndSize(documentUri)
        val title = TitleCleaner.clean(name)
        return gameDao.insert(
            GameEntity(
                platformId = platformId, uri = documentUri.toString(), fileName = name,
                title = title, sortTitle = TitleCleaner.sortKey(title), fileSize = size,
            )
        )
    }

    suspend fun addAndroidApps(platformId: String, apps: List<InstalledApp>) {
        gameDao.insertAll(apps.map { app ->
            GameEntity(
                platformId = platformId, uri = ANDROID_URI_PREFIX + app.packageName, fileName = app.packageName,
                title = app.label, sortTitle = TitleCleaner.sortKey(app.label),
            )
        })
    }

    suspend fun gamesFor(platformId: String) = gameDao.forPlatform(platformId)

    // Collections
    val collections = collectionDao.observeWithCounts()
    fun collectionsForGame(gameId: Long) = collectionDao.observeCollectionsForGame(gameId)
    suspend fun createCollection(name: String) = collectionDao.insert(CollectionEntity(name = name.trim()))
    suspend fun renameCollection(id: Long, name: String) = collectionDao.rename(id, name.trim())
    suspend fun deleteCollection(id: Long) = collectionDao.delete(id)
    suspend fun setInCollection(collectionId: Long, gameId: Long, inCollection: Boolean) =
        collectionDao.toggle(collectionId, gameId, inCollection)

    private fun queryNameAndSize(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "game"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        c.getString(0)?.let { name = it }
                        if (!c.isNull(1)) size = c.getLong(1)
                    }
                }
        }
        return name to size
    }

    companion object {
        const val ANDROID_URI_PREFIX = "package:"
    }
}

fun GameEntity.art(type: ArtType): String? = when (type) {
    ArtType.BOX -> boxArt
    ArtType.SCREENSHOT -> screenshot
    ArtType.LOGO -> logo
    ArtType.HERO -> hero
}

fun GameEntity.withArt(type: ArtType, path: String?): GameEntity = when (type) {
    ArtType.BOX -> copy(boxArt = path)
    ArtType.SCREENSHOT -> copy(screenshot = path)
    ArtType.LOGO -> copy(logo = path)
    ArtType.HERO -> copy(hero = path)
}

/** Preferred art with sensible fallbacks so cards are never blank when *some* art exists. */
fun GameCard.art(preferred: ArtType): String? = when (preferred) {
    ArtType.BOX -> boxArt ?: screenshot ?: hero
    ArtType.SCREENSHOT -> screenshot ?: hero ?: boxArt
    ArtType.LOGO -> logo ?: boxArt
    ArtType.HERO -> hero ?: screenshot ?: boxArt
}
