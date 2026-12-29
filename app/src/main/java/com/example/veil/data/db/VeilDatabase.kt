package com.example.veil.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.veil.domain.model.DisplaySettings
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @TypeConverter
    fun fromList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toList(value: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromDisplay(display: DisplaySettings?): String? = display?.let { json.encodeToString(it) }

    @TypeConverter
    fun toDisplay(value: String?): DisplaySettings? =
        value?.let { runCatching { json.decodeFromString<DisplaySettings>(it) }.getOrNull() }
}

@Database(
    entities = [
        PlatformEntity::class,
        RomFolderEntity::class,
        GameEntity::class,
        CustomPlayerEntity::class,
        CollectionEntity::class,
        CollectionGameCrossRef::class,
        ExcludedFileEntity::class,
    ],
    version = 2,
    exportSchema = true,
    // v2 adds excluded_files; additive, so Room generates the migration and existing libraries are kept.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class VeilDatabase : RoomDatabase() {
    abstract fun platformDao(): PlatformDao
    abstract fun romFolderDao(): RomFolderDao
    abstract fun gameDao(): GameDao
    abstract fun playerDao(): PlayerDao
    abstract fun collectionDao(): CollectionDao
    abstract fun excludedFileDao(): ExcludedFileDao

    companion object {
        fun build(context: Context): VeilDatabase =
            Room.databaseBuilder(context, VeilDatabase::class.java, "veil.db")
                // WAL keeps the UI responsive while sync/scrape workers write in the background.
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
