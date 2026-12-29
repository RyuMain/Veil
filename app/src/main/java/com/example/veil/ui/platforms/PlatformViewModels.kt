package com.example.veil.ui.platforms

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.db.PlatformWithCount
import com.example.veil.data.db.RomFolderEntity
import com.example.veil.data.launch.InstalledApp
import com.example.veil.data.repo.ResolvedPlayer
import com.example.veil.data.work.WorkScheduler
import com.example.veil.di.AppContainer
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.usecase.FolderMatch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---------------- Add platform ----------------

data class CatalogEntry(val def: PlatformDefinition, val added: Boolean, val bestPlayer: String?)

class AddPlatformViewModel(private val c: AppContainer) : ViewModel() {
    val entries = MutableStateFlow<List<CatalogEntry>>(emptyList())
    val query = MutableStateFlow("")

    init {
        viewModelScope.launch {
            val existing = c.platformRepository.all().map { it.catalogId }.toSet()
            entries.value = c.catalog.platforms().map { def ->
                CatalogEntry(def, def.id in existing, if (def.isAndroid) null else c.playerRepository.bestFor(def.id)?.name)
            }.sortedWith(compareBy({ it.added }, { it.bestPlayer == null }, { it.def.name }))
        }
    }

    fun add(def: PlatformDefinition, onCreated: (String) -> Unit) = viewModelScope.launch {
        onCreated(c.platformRepository.ensurePlatform(def).id)
    }
}

// ---------------- Manage platforms ----------------

class ManagePlatformsViewModel(private val c: AppContainer) : ViewModel() {
    val platforms: StateFlow<List<PlatformWithCount>> =
        c.platformRepository.platformsWithCounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun move(id: String, delta: Int) = viewModelScope.launch { c.platformRepository.move(id, delta) }
    fun setHidden(id: String, hidden: Boolean) = viewModelScope.launch {
        c.platformRepository.get(id)?.let { c.platformRepository.update(it.copy(hidden = hidden)) }
    }
}

// ---------------- Edit platform ----------------

data class PlatformEditState(
    val platform: PlatformEntity? = null,
    val folders: List<RomFolderEntity> = emptyList(),
    val players: List<ResolvedPlayer> = emptyList(),
    val gameCount: Int = 0,
)

class PlatformEditViewModel(private val c: AppContainer, private val platformId: String) : ViewModel() {
    private val players = MutableStateFlow<List<ResolvedPlayer>>(emptyList())
    private val count = MutableStateFlow(0)
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()
    val apps = MutableStateFlow<List<InstalledApp>?>(null)

    val state: StateFlow<PlatformEditState> = combine(
        c.platformRepository.observe(platformId), c.platformRepository.folders(platformId), players, count,
    ) { p, f, pl, n -> PlatformEditState(p, f, pl, n) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlatformEditState())

    init {
        viewModelScope.launch {
            val p = c.platformRepository.get(platformId) ?: return@launch
            players.value = c.playerRepository.resolvedFor(p.catalogId)
            count.value = c.libraryRepository.gamesFor(platformId).size
        }
    }

    private fun edit(block: (PlatformEntity) -> PlatformEntity) = viewModelScope.launch {
        c.platformRepository.get(platformId)?.let { c.platformRepository.update(block(it)) }
    }

    fun setName(name: String) = edit { it.copy(name = name) }
    fun setDefaultPlayer(id: String?) = edit { it.copy(defaultPlayerId = id) }
    fun setCore(core: String) = edit { it.copy(coreOverride = core.trim().ifBlank { null }) }
    fun setRecursive(r: Boolean) = edit { it.copy(recursive = r) }
    fun setHidden(h: Boolean) = edit { it.copy(hidden = h) }
    fun setExtensions(text: String) = edit {
        it.copy(extensions = text.split(',', ' ').map { e -> e.trim().removePrefix(".").lowercase() }.filter { e -> e.isNotEmpty() }.distinct())
    }
    fun setIgnore(text: String) = edit { it.copy(ignorePatterns = text.split(',').map { e -> e.trim() }.filter { e -> e.isNotEmpty() }) }
    fun clearDisplayOverride() = edit { it.copy(display = null) }

    fun addFolder(uri: Uri) = viewModelScope.launch {
        c.platformRepository.addFolder(platformId, uri)
        WorkScheduler.sync(c.appContext, platformId)
        events.send("Folder added — syncing…")
    }

    fun removeFolder(folder: RomFolderEntity) = viewModelScope.launch { c.platformRepository.removeFolder(folder) }

    fun sync() {
        WorkScheduler.sync(c.appContext, platformId)
        viewModelScope.launch { events.send("Syncing ${state.value.platform?.shortName}…") }
    }

    fun scrape(all: Boolean) {
        WorkScheduler.scrape(c.appContext, platformId = platformId, onlyMissing = !all, overwrite = all)
        viewModelScope.launch { events.send(if (all) "Re-scraping every game…" else "Scraping missing artwork…") }
    }

    fun addGame(uri: Uri) = viewModelScope.launch {
        val id = c.libraryRepository.addManualGame(platformId, uri)
        if (id > 0) {
            count.update { it + 1 }
            if (c.settingsRepository.current().autoScrape) WorkScheduler.scrape(c.appContext, gameIds = listOf(id))
            events.send("Game added")
        } else events.send("That file is already in your library")
    }

    fun loadApps() = viewModelScope.launch {
        val existing = c.libraryRepository.gamesFor(platformId).map { it.fileName }.toSet()
        apps.value = c.installedApps.launchableApps().filter { it.packageName !in existing }
    }

    fun addApps(list: List<InstalledApp>) = viewModelScope.launch {
        c.libraryRepository.addAndroidApps(platformId, list)
        count.update { it + list.size }
        apps.value = null
        if (c.settingsRepository.current().autoScrape) WorkScheduler.scrape(c.appContext, platformId = platformId)
        events.send("Added ${list.size} apps")
    }

    fun dismissApps() { apps.value = null }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        c.platformRepository.delete(platformId)
        onDone()
    }
}

// ---------------- Bulk import ----------------

data class BulkState(
    val analyzing: Boolean = false,
    val matches: List<FolderMatch> = emptyList(),
    val accepted: Set<Int> = emptySet(),
    val done: Boolean = false,
)

class BulkImportViewModel(private val c: AppContainer) : ViewModel() {
    val state = MutableStateFlow(BulkState())

    fun pick(uri: Uri) = viewModelScope.launch {
        state.value = BulkState(analyzing = true)
        val matches = runCatching { c.bulkImport.analyze(uri) }.getOrDefault(emptyList())
        state.value = BulkState(matches = matches, accepted = matches.indices.filter { matches[it].platform != null }.toSet())
    }

    fun toggle(i: Int) = state.update { s -> s.copy(accepted = if (i in s.accepted) s.accepted - i else s.accepted + i) }

    fun import(onDone: () -> Unit) = viewModelScope.launch {
        val s = state.value
        c.bulkImport.apply(s.matches.filterIndexed { i, _ -> i in s.accepted })
        WorkScheduler.sync(c.appContext)
        onDone()
    }
}
