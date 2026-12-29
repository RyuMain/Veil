package com.example.veil.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val CARD_COLUMNS =
    "g.id, g.platformId, g.title, g.sortTitle, g.boxArt, g.screenshot, g.logo, g.hero, g.favorite, g.hidden, " +
        "g.playCount, g.lastPlayedAt, g.addedAt, g.releaseYear, g.rating, g.genre"

@Dao
interface PlatformDao {
    @Query("SELECT * FROM platforms ORDER BY sortIndex, name")
    fun observeAll(): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms ORDER BY sortIndex, name")
    suspend fun getAll(): List<PlatformEntity>

    @Query(
        """SELECT p.id, p.name, p.shortName, p.color, p.isAndroid, p.hidden, p.sortIndex,
           (SELECT COUNT(*) FROM games g WHERE g.platformId = p.id AND g.hidden = 0) AS count
           FROM platforms p ORDER BY p.sortIndex, p.name"""
    )
    fun observeWithCounts(): Flow<List<PlatformWithCount>>

    @Query("SELECT * FROM platforms WHERE id = :id")
    suspend fun get(id: String): PlatformEntity?

    @Query("SELECT * FROM platforms WHERE id = :id")
    fun observe(id: String): Flow<PlatformEntity?>

    @Upsert
    suspend fun upsert(platform: PlatformEntity)

    @Query("DELETE FROM platforms WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COALESCE(MAX(sortIndex), -1) + 1 FROM platforms")
    suspend fun nextSortIndex(): Int

    @Query("UPDATE platforms SET sortIndex = :index WHERE id = :id")
    suspend fun setSortIndex(id: String, index: Int)
}

@Dao
interface RomFolderDao {
    @Query("SELECT * FROM rom_folders WHERE platformId = :platformId")
    fun observeForPlatform(platformId: String): Flow<List<RomFolderEntity>>

    @Query("SELECT * FROM rom_folders WHERE platformId = :platformId")
    suspend fun forPlatform(platformId: String): List<RomFolderEntity>

    @Query("SELECT * FROM rom_folders")
    suspend fun getAll(): List<RomFolderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(folder: RomFolderEntity): Long

    @Query("DELETE FROM rom_folders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE rom_folders SET lastSyncedAt = :time WHERE id = :id")
    suspend fun markSynced(id: Long, time: Long)
}

@Dao
interface GameDao {
    /**
     * Single flexible query for the browser. Sorting is done in memory (cheap for tens of
     * thousands of small rows) so the user can switch sorts without re-querying.
     */
    @Query(
        """SELECT $CARD_COLUMNS FROM games g
           JOIN platforms p ON p.id = g.platformId
           WHERE (:platformId IS NULL OR g.platformId = :platformId)
             AND (:favoritesOnly = 0 OR g.favorite = 1)
             AND (:includeHidden = 1 OR (g.hidden = 0 AND p.hidden = 0))
             AND (:query = '' OR g.title LIKE '%' || :query || '%' OR g.fileName LIKE '%' || :query || '%')"""
    )
    fun observeCards(
        platformId: String?,
        favoritesOnly: Boolean,
        includeHidden: Boolean,
        query: String,
    ): Flow<List<GameCard>>

    @Query(
        """SELECT $CARD_COLUMNS FROM games g JOIN platforms p ON p.id = g.platformId
           WHERE g.lastPlayedAt IS NOT NULL AND (:includeHidden = 1 OR (g.hidden = 0 AND p.hidden = 0))
           ORDER BY g.lastPlayedAt DESC LIMIT :limit"""
    )
    fun observeRecent(limit: Int, includeHidden: Boolean): Flow<List<GameCard>>

    @Query(
        """SELECT $CARD_COLUMNS FROM games g JOIN collection_games c ON c.gameId = g.id
           WHERE c.collectionId = :collectionId AND (:includeHidden = 1 OR g.hidden = 0)"""
    )
    fun observeCollection(collectionId: Long, includeHidden: Boolean): Flow<List<GameCard>>

    @Query("SELECT DISTINCT genre FROM games WHERE genre IS NOT NULL AND genre != '' ORDER BY genre")
    fun observeGenres(): Flow<List<String>>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observe(id: Long): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun get(id: Long): GameEntity?

    @Query("SELECT * FROM games WHERE platformId = :platformId")
    suspend fun forPlatform(platformId: String): List<GameEntity>

    @Query("SELECT * FROM games")
    suspend fun getAll(): List<GameEntity>

    /** Renames a game that still has its auto-generated title, and marks it for (re)scraping. */
    @Query(
        """UPDATE games SET title = :title, sortTitle = :sortTitle, scrapeState = 0
           WHERE folderId = :folderId AND uri = :uri AND titleLocked = 0 AND title = :oldTitle"""
    )
    suspend fun retitleGeneric(folderId: Long, uri: String, oldTitle: String, title: String, sortTitle: String)

    @Query("SELECT uri FROM games WHERE folderId = :folderId")
    suspend fun urisForFolder(folderId: Long): List<String>

    @Query("SELECT id FROM games WHERE (:platformId IS NULL OR platformId = :platformId) AND (:onlyMissing = 0 OR scrapeState = 0 OR boxArt IS NULL OR screenshot IS NULL)")
    suspend fun idsToScrape(platformId: String?, onlyMissing: Boolean): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(games: List<GameEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(game: GameEntity): Long

    @Update
    suspend fun update(game: GameEntity)

    @Query("DELETE FROM games WHERE folderId = :folderId AND uri IN (:uris)")
    suspend fun deleteByUris(folderId: Long, uris: List<String>)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE games SET favorite = NOT favorite WHERE id = :id")
    suspend fun toggleFavorite(id: Long)

    @Query("UPDATE games SET hidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Query("UPDATE games SET lastPlayedAt = :time, playCount = playCount + 1 WHERE id = :id")
    suspend fun markPlayed(id: Long, time: Long)

    @Query("UPDATE games SET playerOverrideId = :playerId WHERE id = :id")
    suspend fun setPlayerOverride(id: Long, playerId: String?)

    @Query("SELECT COUNT(*) FROM games")
    fun observeTotalCount(): Flow<Int>

    /**
     * A backdrop for every visible game, for the Gallery console carousel: its screenshot, or its wide hero
     * art when no screenshot was found (SteamGridDB, for example, supplies heroes but never screenshots).
     */
    @Query(
        """SELECT platformId, COALESCE(screenshot, hero) AS screenshot FROM games
           WHERE (screenshot IS NOT NULL OR hero IS NOT NULL) AND hidden = 0"""
    )
    fun observeScreenshots(): Flow<List<PlatformShot>>

    @Query("SELECT COUNT(*) FROM games WHERE favorite = 1 AND hidden = 0")
    fun observeFavoriteCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM games WHERE lastPlayedAt IS NOT NULL AND hidden = 0")
    fun observeRecentCount(): Flow<Int>

    @Query("SELECT id FROM games WHERE platformId IN (:platformIds) AND (:onlyMissing = 0 OR scrapeState = 0 OR boxArt IS NULL OR screenshot IS NULL)")
    suspend fun idsToScrapeIn(platformIds: List<String>, onlyMissing: Boolean): List<Long>

    @Query("SELECT COUNT(*) FROM games WHERE uri = :uri AND id != :exceptId")
    suspend fun countWithUri(uri: String, exceptId: Long): Int
}

@Dao
interface PlayerDao {
    @Query("SELECT * FROM custom_players")
    fun observeAll(): Flow<List<CustomPlayerEntity>>

    @Query("SELECT * FROM custom_players")
    suspend fun getAll(): List<CustomPlayerEntity>

    @Upsert
    suspend fun upsert(player: CustomPlayerEntity)

    @Query("DELETE FROM custom_players WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CollectionDao {
    @Query(
        """SELECT c.id, c.name, (SELECT COUNT(*) FROM collection_games cg WHERE cg.collectionId = c.id) AS count
           FROM collections c ORDER BY c.name COLLATE NOCASE"""
    )
    fun observeWithCounts(): Flow<List<CollectionWithCount>>

    @Query("SELECT * FROM collections")
    suspend fun getAll(): List<CollectionEntity>

    @Query("SELECT * FROM collection_games")
    suspend fun getAllRefs(): List<CollectionGameCrossRef>

    @Query("SELECT collectionId FROM collection_games WHERE gameId = :gameId")
    fun observeCollectionsForGame(gameId: Long): Flow<List<Long>>

    @Insert
    suspend fun insert(collection: CollectionEntity): Long

    @Query("UPDATE collections SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addGame(ref: CollectionGameCrossRef)

    @Query("DELETE FROM collection_games WHERE collectionId = :collectionId AND gameId = :gameId")
    suspend fun removeGame(collectionId: Long, gameId: Long)

    @Transaction
    suspend fun toggle(collectionId: Long, gameId: Long, add: Boolean) {
        if (add) addGame(CollectionGameCrossRef(collectionId, gameId)) else removeGame(collectionId, gameId)
    }
}

@Dao
interface ExcludedFileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(file: ExcludedFileEntity)

    @Query("SELECT uri FROM excluded_files WHERE platformId = :platformId")
    suspend fun urisFor(platformId: String): List<String>

    @Query("SELECT COUNT(*) FROM excluded_files")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM excluded_files")
    suspend fun clear()
}
