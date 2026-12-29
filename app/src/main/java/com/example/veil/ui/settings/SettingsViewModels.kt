package com.example.veil.ui.settings

import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.veil.data.db.CollectionWithCount
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.repo.ResolvedPlayer
import com.example.veil.data.work.WorkScheduler
import com.example.veil.di.AppContainer
import com.example.veil.domain.model.AppSettings
import com.example.veil.domain.model.DisplaySettings
import com.example.veil.domain.model.PlayerDefinition
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import com.example.veil.domain.model.SidebarMode
import com.example.veil.domain.model.ThemeId
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        c.settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()

    private val homeAlias = ComponentName(c.appContext, "com.example.veil.HomeAlias")
    val homeEnabled = MutableStateFlow(isHomeEnabled())

    private fun isHomeEnabled() =
        c.appContext.packageManager.getComponentEnabledSetting(homeAlias) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Enables/disables the HOME activity-alias so Veil only appears in the home-app picker on request. */
    fun setHomeLauncher(enabled: Boolean) {
        c.appContext.packageManager.setComponentEnabledSetting(
            homeAlias,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        homeEnabled.value = isHomeEnabled()
    }

    fun setTheme(t: ThemeId) = viewModelScope.launch { c.settingsRepository.setTheme(t) }
    fun setSidebar(m: SidebarMode) = viewModelScope.launch { c.settingsRepository.setSidebarMode(m) }
    fun setSwap(b: Boolean) = viewModelScope.launch { c.settingsRepository.setSwapConfirm(b) }
    fun setShowHidden(b: Boolean) = viewModelScope.launch { c.settingsRepository.setShowHidden(b) }
    fun setAutoScrape(b: Boolean) = viewModelScope.launch { c.settingsRepository.setAutoScrape(b) }
    fun setRegion(r: String) = viewModelScope.launch { c.settingsRepository.setRegion(r) }
    fun setLanguage(l: String) = viewModelScope.launch { c.settingsRepository.setLanguage(l) }
    /** Saves all scraper credentials and confirms with a snackbar so the user knows it went through. */
    fun setCredentials(cr: ScraperCredentials, providerLabel: String? = null) = viewModelScope.launch {
        c.settingsRepository.setCredentials(cr)
        events.send(providerLabel?.let { "$it credentials saved" } ?: "Credentials saved")
    }

    fun setScraperOrder(order: List<ScraperId>) = viewModelScope.launch { c.settingsRepository.setScraperPriority(order) }

    /** Platforms that have games, for the "scrape selected platforms" picker. */
    val platforms: StateFlow<List<com.example.veil.data.db.PlatformWithCount>> = c.platformRepository.platformsWithCounts
        .map { list -> list.filter { it.count > 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun scrapePlatforms(ids: List<String>, missingOnly: Boolean) {
        if (ids.isEmpty()) return
        WorkScheduler.scrape(c.appContext, platformIds = ids, onlyMissing = missingOnly, overwrite = !missingOnly)
        viewModelScope.launch { events.send("Scraping ${ids.size} platform${if (ids.size == 1) "" else "s"} — progress shows on the home screen") }
    }

    val excludedCount: StateFlow<Int> = c.libraryRepository.excludedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun restoreExcluded() = viewModelScope.launch {
        c.libraryRepository.restoreExcluded()
        WorkScheduler.sync(c.appContext)
        events.send("Removed games will come back on this sync")
    }
    fun setScraperEnabled(id: ScraperId, e: Boolean) = viewModelScope.launch { c.settingsRepository.setScraperEnabled(id, e) }

    fun syncAll() {
        WorkScheduler.sync(c.appContext)
        viewModelScope.launch { events.send("Syncing all ROM folders…") }
    }

    fun scrapeAll(missingOnly: Boolean) {
        WorkScheduler.scrape(c.appContext, onlyMissing = missingOnly, overwrite = !missingOnly)
        viewModelScope.launch { events.send("Scraping started — progress shows on the home screen") }
    }

    fun rescanEmulators() = viewModelScope.launch {
        c.installedApps.launchablePackages(refresh = true)
        // Fill in default players for platforms that had none (e.g. emulator installed after setup).
        c.platformRepository.all().filter { it.defaultPlayerId == null && !it.isAndroid }.forEach { p ->
            c.playerRepository.bestFor(p.catalogId)?.let { c.platformRepository.update(p.copy(defaultPlayerId = it.id)) }
        }
        events.send("Emulators re-detected")
    }

    // Backup
    fun export(uri: Uri) = viewModelScope.launch {
        runCatching { c.backupRepository.exportBackup(uri) }
            .onSuccess { events.send("Library backup saved") }
            .onFailure { events.send("Export failed: ${it.message}") }
    }

    fun import(uri: Uri) = viewModelScope.launch {
        runCatching { c.backupRepository.importBackup(uri) }
            .onSuccess { events.send("Restored ${it.games} games, ${it.platforms} platforms, ${it.collections} collections") }
            .onFailure { events.send("Import failed: ${it.message}") }
    }

    fun exportConfig(uri: Uri) = viewModelScope.launch {
        runCatching { c.backupRepository.exportConfig(uri) }
            .onSuccess { events.send("Config exported") }
            .onFailure { events.send("Export failed: ${it.message}") }
    }

    fun importConfig(uri: Uri) = viewModelScope.launch {
        runCatching { c.backupRepository.importConfig(uri) }
            .onSuccess { events.send("Imported ${it.platforms} platform definitions and ${it.players} emulators") }
            .onFailure { events.send("Import failed: ${it.message}") }
    }
}

/** Edits global display settings, or a single platform's override when [platformId] is set. */
class DisplaySettingsViewModel(private val c: AppContainer, private val platformId: String?) : ViewModel() {
    val platform: StateFlow<PlatformEntity?> = (platformId?.let { c.platformRepository.observe(it) } ?: flowOf(null))
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val display: StateFlow<DisplaySettings> = combine(c.settingsRepository.settings, platform) { s, p ->
        p?.display ?: s.display
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DisplaySettings())

    fun update(block: (DisplaySettings) -> DisplaySettings) = viewModelScope.launch {
        val next = block(display.value)
        if (platformId != null) {
            c.platformRepository.get(platformId)?.let { c.platformRepository.update(it.copy(display = next)) }
        } else {
            c.settingsRepository.setDisplay(next)
        }
    }
}

class PlayersViewModel(private val c: AppContainer) : ViewModel() {
    val players: StateFlow<List<ResolvedPlayer>> = c.playerRepository.players
        .map { list -> list.map { c.playerRepository.resolve(it) }.sortedWith(compareByDescending<ResolvedPlayer> { it.installedPackage != null }.thenBy { it.name }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class PlayerEditViewModel(private val c: AppContainer, private val playerId: String?) : ViewModel() {
    val player = MutableStateFlow<PlayerDefinition?>(null)
    val isBuiltIn = MutableStateFlow(false)
    val json = c.json

    init {
        viewModelScope.launch {
            player.value = playerId?.let { c.playerRepository.get(it) } ?: PlayerDefinition(
                id = "custom-" + System.currentTimeMillis().toString(36), name = "", custom = true,
            )
            isBuiltIn.value = playerId != null && c.playerRepository.isBuiltIn(playerId)
        }
    }

    fun save(def: PlayerDefinition, onDone: () -> Unit) = viewModelScope.launch {
        c.playerRepository.save(def)
        onDone()
    }

    /** For custom players: delete. For edited built-ins: revert to the shipped profile. */
    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        playerId?.let { c.playerRepository.delete(it) }
        onDone()
    }
}

class CollectionsViewModel(private val c: AppContainer) : ViewModel() {
    val collections: StateFlow<List<CollectionWithCount>> =
        c.libraryRepository.collections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(name: String) = viewModelScope.launch { if (name.isNotBlank()) c.libraryRepository.createCollection(name) }
    fun rename(id: Long, name: String) = viewModelScope.launch { if (name.isNotBlank()) c.libraryRepository.renameCollection(id, name) }
    fun delete(id: Long) = viewModelScope.launch { c.libraryRepository.deleteCollection(id) }
}
