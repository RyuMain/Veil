package com.example.veil.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.veil.domain.model.DisplaySettings

@Entity(tableName = "platforms")
data class PlatformEntity(
    @PrimaryKey val id: String,
    /** id of the [com.example.veil.domain.model.PlatformDefinition] this was created from. */
    val catalogId: String,
    val name: String,
    val shortName: String,
    val extensions: List<String>,
    val defaultPlayerId: String? = null,
    /** Overrides the RetroArch core used for this platform. */
    val coreOverride: String? = null,
    val sortIndex: Int = 0,
    val hidden: Boolean = false,
    val recursive: Boolean = true,
    val ignorePatterns: List<String> = emptyList(),
    /** Per-platform display override; null = follow global settings. */
    val display: DisplaySettings? = null,
    val color: String = "#5B6CFF",
    val boxAspect: Float = 0.72f,
    val isAndroid: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "rom_folders",
    foreignKeys = [ForeignKey(
        entity = PlatformEntity::class, parentColumns = ["id"], childColumns = ["platformId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("platformId"), Index(value = ["platformId", "treeUri"], unique = true)],
)
data class RomFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val platformId: String,
    /** Persisted SAF tree URI (ACTION_OPEN_DOCUMENT_TREE). */
    val treeUri: String,
    val label: String,
    val lastSyncedAt: Long? = null,
)

object ScrapeState {
    const val NONE = 0
    const val DONE = 1
    const val NOT_FOUND = 2
    const val ERROR = 3
}

@Entity(
    tableName = "games",
    foreignKeys = [ForeignKey(
        entity = PlatformEntity::class, parentColumns = ["id"], childColumns = ["platformId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [
        Index(value = ["uri"], unique = true),
        Index("platformId"),
        Index("folderId"),
        Index("lastPlayedAt"),
        Index("favorite"),
        Index("sortTitle"),
    ],
)
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val platformId: String,
    /** Null for manually added files and Android apps. */
    val folderId: Long? = null,
    /** SAF document URI for ROMs, or `package:<applicationId>` for Android games. */
    val uri: String,
    val fileName: String,
    val title: String,
    val sortTitle: String,
    val fileSize: Long = 0,
    val fileModified: Long = 0,
    val description: String? = null,
    val genre: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val players: String? = null,
    /** Normalized 0..1. */
    val rating: Float? = null,
    val boxArt: String? = null,
    val screenshot: String? = null,
    val logo: String? = null,
    val hero: String? = null,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val playerOverrideId: String? = null,
    val scrapeState: Int = ScrapeState.NONE,
    val scrapedAt: Long? = null,
    /** True when the user renamed the game; scrapers then won't overwrite the title. */
    val titleLocked: Boolean = false,
)

/**
 * Lightweight projection used by the browser. Avoids loading descriptions for thousands of rows.
 */
data class GameCard(
    val id: Long,
    val platformId: String,
    val title: String,
    val sortTitle: String,
    val boxArt: String?,
    val screenshot: String?,
    val logo: String?,
    val hero: String?,
    val favorite: Boolean,
    val hidden: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long?,
    val addedAt: Long,
    val releaseYear: Int?,
    val rating: Float?,
    val genre: String?,
)

@Entity(tableName = "custom_players")
data class CustomPlayerEntity(
    @PrimaryKey val id: String,
    /** A serialized [com.example.veil.domain.model.PlayerDefinition]. */
    val json: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "collection_games",
    primaryKeys = ["collectionId", "gameId"],
    foreignKeys = [
        ForeignKey(CollectionEntity::class, ["id"], ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(GameEntity::class, ["id"], ["gameId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("gameId")],
)
data class CollectionGameCrossRef(
    val collectionId: Long,
    val gameId: Long,
    @ColumnInfo(defaultValue = "0") val addedAt: Long = System.currentTimeMillis(),
)

data class CollectionWithCount(
    val id: Long,
    val name: String,
    val count: Int,
)

data class PlatformWithCount(
    val id: String,
    val name: String,
    val shortName: String,
    val color: String,
    val isAndroid: Boolean,
    val hidden: Boolean,
    val sortIndex: Int,
    val count: Int,
)

/**
 * Files the user removed from the library. Sync skips these so a deleted game doesn't reappear the next
 * time its ROM folder is scanned.
 */
@Entity(tableName = "excluded_files")
data class ExcludedFileEntity(
    @PrimaryKey val uri: String,
    val platformId: String,
    val excludedAt: Long = System.currentTimeMillis(),
)

data class PlatformShot(val platformId: String, val screenshot: String)
