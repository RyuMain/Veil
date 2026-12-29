package com.example.veil.di

import android.content.Context
import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.db.VeilDatabase
import com.example.veil.data.launch.EmulatorLauncher
import com.example.veil.data.launch.InstalledApps
import com.example.veil.data.prefs.SettingsRepository
import com.example.veil.data.repo.BackupRepository
import com.example.veil.data.repo.LibraryRepository
import com.example.veil.data.repo.MediaFiles
import com.example.veil.data.repo.PlatformRepository
import com.example.veil.data.repo.PlayerRepository
import com.example.veil.data.scan.LibrarySync
import com.example.veil.data.scan.RomScanner
import com.example.veil.data.scrape.IgdbScraper
import com.example.veil.data.scrape.ScrapeEngine
import com.example.veil.data.scrape.ScreenScraperScraper
import com.example.veil.data.scrape.SteamGridDbScraper
import com.example.veil.data.scrape.TheGamesDbScraper
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Manual dependency container. The graph is small and flat, so a hand-written container keeps builds
 * fast and avoids annotation processing beyond Room. Everything is lazily created on first use.
 */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val appContext: Context get() = app

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
        // Unknown enum values (e.g. a removed theme/view mode in saved settings) fall back to defaults.
        coerceInputValues = true
    }

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", "Veil/1.0 (Android frontend)").build())
            }
            .build()
    }

    val database by lazy { VeilDatabase.build(app) }
    val gameDao get() = database.gameDao()

    val catalog by lazy { CatalogRepository(app, json) }
    val settingsRepository by lazy { SettingsRepository(app, json) }
    val installedApps by lazy { InstalledApps(app) }
    val mediaFiles by lazy { MediaFiles(app) }

    val playerRepository by lazy { PlayerRepository(catalog, database.playerDao(), installedApps, json) }
    val platformRepository by lazy {
        PlatformRepository(app, database.platformDao(), database.romFolderDao(), catalog, playerRepository)
    }
    val libraryRepository by lazy { LibraryRepository(app, database.gameDao(), database.collectionDao(), mediaFiles, database.excludedFileDao()) }

    val romScanner by lazy { RomScanner(app) }
    val librarySync by lazy {
        LibrarySync(romScanner, database.platformDao(), database.romFolderDao(), database.gameDao(), database.excludedFileDao())
    }

    val bulkImport by lazy { com.example.veil.domain.usecase.BulkImport(romScanner, catalog, platformRepository) }

    val launcher by lazy { EmulatorLauncher(app, playerRepository, libraryRepository) }

    val scrapeEngine by lazy {
        ScrapeEngine(
            scrapers = listOf(
                ScreenScraperScraper(http, json),
                SteamGridDbScraper(http, json),
                IgdbScraper(http, json),
                TheGamesDbScraper(http, json),
            ),
            catalog = catalog,
            platformDao = database.platformDao(),
            gameDao = database.gameDao(),
            media = mediaFiles,
            http = http,
        )
    }

    val backupRepository by lazy {
        BackupRepository(
            app, database, database.platformDao(), database.romFolderDao(), database.gameDao(),
            database.collectionDao(), playerRepository, catalog, settingsRepository, json,
        )
    }
}
