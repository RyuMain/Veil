package com.example.veil.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.veil.data.db.CollectionWithCount
import com.example.veil.data.db.GameCard
import kotlinx.coroutines.flow.flowOf
import com.example.veil.data.db.GameEntity
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.db.PlatformWithCount
import com.example.veil.data.launch.LaunchResult
import com.example.veil.data.work.WorkProgress
import com.example.veil.data.work.WorkScheduler
import com.example.veil.di.AppContainer
import com.example.veil.domain.model.AppSettings
import com.example.veil.domain.model.DisplaySettings
import com.example.veil.domain.model.LibraryFilter
import com.example.veil.domain.model.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val loading: Boolean = true,
    val filter: LibraryFilter = LibraryFilter.All,
    val title: String = "All Games",
    val query: String = "",
    val games: List<GameCard> = emptyList(),
    val platforms: List<PlatformWithCount> = emptyList(),
    val platformMap: Map<String, PlatformEntity> = emptyMap(),
    val collections: List<CollectionWithCount> = emptyList(),
    val genres: List<String> = emptyList(),
    val display: DisplaySettings = DisplaySettings(),
    val settings: AppSettings = AppSettings(),
    val totalGames: Int = 0,
    val sync: WorkProgress = WorkProgress(false),
    val scrape: WorkProgress = WorkProgress(false),
)

private data class Query(val filter: LibraryFilter, val query: String, val showHidden: Boolean)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class LibraryViewModel(private val c: AppContainer) : ViewModel() {

    private val filter = MutableStateFlow<LibraryFilter>(LibraryFilter.All)
    private val query = MutableStateFlow("")
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()

    /** The game currently under the controller cursor, for X/Y shortcuts and the hero backdrop. */
    val focusedGameId = MutableStateFlow<Long?>(null)

    private val settings = c.settingsRepository.settings

    private val games = combine(filter, query.debounce(150).onStart { emit("") }, settings) { f, q, s ->
        Query(f, q, s.showHiddenGames)
    }.distinctUntilChanged().flatMapLatest { q ->
        c.libraryRepository.observeCards(q.filter, q.query, q.showHidden)
    }

    private val platformMap = c.platformRepository.platforms.map { list -> list.associateBy { it.id } }

    private val meta = combine(
        c.platformRepository.platformsWithCounts,
        c.libraryRepository.collections,
        c.libraryRepository.genres,
        c.libraryRepository.totalCount,
    ) { p, col, g, total -> Quad(p, col, g, total) }

    private val work = combine(
        WorkScheduler.observe(c.appContext, WorkScheduler.SYNC),
        WorkScheduler.observe(c.appContext, WorkScheduler.SCRAPE),
    ) { a, b -> a to b }

    val state: StateFlow<LibraryUiState> = combine(
        combine(filter, query, games, platformMap, settings) { f, q, g, pm, s -> Five(f, q, g, pm, s) },
        meta,
        work,
    ) { core, m, w ->
        val platform = (core.filter as? LibraryFilter.Platform)?.let { core.platformMap[it.id] }
        val display = platform?.display ?: core.settings.display
        val sorted = sort(core.games, if (core.filter == LibraryFilter.Recent) SortOrder.RECENT else display.sort, core.platformMap)
        LibraryUiState(
            loading = false,
            filter = core.filter,
            title = titleFor(core.filter, core.platformMap, m.b),
            query = core.query,
            games = sorted,
            // Browsing (sidebar, platform chips, L1/R1) only lists platforms that actually have games.
            platforms = m.a.filter { !it.hidden && it.count > 0 },
            platformMap = core.platformMap,
            collections = m.b,
            genres = m.c,
            display = display,
            settings = core.settings,
            totalGames = m.d,
            sync = w.first,
            scrape = w.second,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    private fun sort(list: List<GameCard>, order: SortOrder, platforms: Map<String, PlatformEntity>): List<GameCard> =
        when (order) {
            SortOrder.TITLE -> list.sortedBy { it.sortTitle }
            SortOrder.RECENT -> list.sortedWith(compareByDescending<GameCard> { it.lastPlayedAt ?: 0L }.thenBy { it.sortTitle })
            SortOrder.ADDED -> list.sortedByDescending { it.addedAt }
            SortOrder.MOST_PLAYED -> list.sortedWith(compareByDescending<GameCard> { it.playCount }.thenBy { it.sortTitle })
            SortOrder.YEAR -> list.sortedWith(compareBy<GameCard> { it.releaseYear ?: Int.MAX_VALUE }.thenBy { it.sortTitle })
            SortOrder.RATING -> list.sortedWith(compareByDescending<GameCard> { it.rating ?: -1f }.thenBy { it.sortTitle })
            SortOrder.PLATFORM -> list.sortedWith(
                compareBy<GameCard> { platforms[it.platformId]?.sortIndex ?: 0 }.thenBy { it.sortTitle }
            )
        }

    private fun titleFor(f: LibraryFilter, platforms: Map<String, PlatformEntity>, cols: List<CollectionWithCount>) = when (f) {
        LibraryFilter.All -> "All Games"
        LibraryFilter.Favorites -> "Favorites"
        LibraryFilter.Recent -> "Recently Played"
        is LibraryFilter.Platform -> platforms[f.id]?.name ?: "Platform"
        is LibraryFilter.Collection -> cols.firstOrNull { it.id == f.id }?.name ?: "Collection"
        is LibraryFilter.Genre -> f.name
    }

    // ---- Gallery home ----

    /** Full record of the highlighted game (description, players…) for the Gallery info panel. */
    val focusedGame: StateFlow<GameEntity?> = focusedGameId
        .flatMapLatest { id -> id?.let { c.libraryRepository.observeGame(it) } ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val chosenShots = HashMap<String, String>()

    /**
     * One backdrop screenshot per platform. Picked at random from that platform's games, then kept for
     * the session so the carousel doesn't flicker while a scrape adds more screenshots.
     */
    val platformShots: StateFlow<Map<String, String>> = c.libraryRepository.screenshots.map { shots ->
        val byPlatform = shots.groupBy({ it.platformId }, { it.screenshot })
        synchronized(chosenShots) {
            chosenShots.keys.retainAll { pid -> byPlatform[pid]?.contains(chosenShots[pid]) == true }
            byPlatform.forEach { (pid, list) -> chosenShots.getOrPut(pid) { list.random() } }
            chosenShots.toMap()
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Catalog definitions (manufacturer, year…) keyed by catalog id, for the Gallery console cards. */
    val catalog: StateFlow<Map<String, com.example.veil.domain.model.PlatformDefinition>> =
        kotlinx.coroutines.flow.flow { emit(c.catalog.platforms().associateBy { it.id }) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val favoriteCount: StateFlow<Int> = c.libraryRepository.favoriteCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val recentCount: StateFlow<Int> = c.libraryRepository.recentCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setFilter(f: LibraryFilter) { filter.value = f }
    fun setQuery(q: String) { query.value = q }

    /** L1/R1: cycle All → each platform → All. */
    /**
     * The home screen's Android entry: shows your Android games, or — the first time — creates the Android
     * platform and opens the picker for apps installed on this device.
     */
    fun openAndroid(onNavigate: (String) -> Unit) = viewModelScope.launch {
        val existing = state.value.platforms.firstOrNull { state.value.platformMap[it.id]?.isAndroid == true }
        if (existing != null) { setFilter(LibraryFilter.Platform(existing.id)); return@launch }
        val def = c.catalog.platforms().firstOrNull { it.isAndroid } ?: return@launch
        val platform = c.platformRepository.ensurePlatform(def)
        onNavigate(com.example.veil.ui.shell.Routes.editPlatform(platform.id, pickApps = true))
    }

    fun cyclePlatform(delta: Int) {
        val ids = listOf<LibraryFilter>(LibraryFilter.All) + state.value.platforms.map { LibraryFilter.Platform(it.id) }
        val i = ids.indexOf(filter.value).let { if (it < 0) 0 else it }
        filter.value = ids[(i + delta).mod(ids.size)]
    }

    fun launch(gameId: Long) = viewModelScope.launch {
        val game = c.libraryRepository.game(gameId) ?: return@launch
        val platform = c.platformRepository.get(game.platformId) ?: return@launch
        val r = c.launcher.launch(game, platform)
        if (r is LaunchResult.Failure) events.send(r.message)
    }

    fun toggleFavorite(gameId: Long) = viewModelScope.launch { c.libraryRepository.toggleFavorite(gameId) }

    fun syncAll() = WorkScheduler.sync(c.appContext)
    fun syncCurrent() {
        val f = filter.value
        WorkScheduler.sync(c.appContext, (f as? LibraryFilter.Platform)?.id)
    }
    fun cancelScrape() = WorkScheduler.cancelScrape(c.appContext)

    /** Remembers whether the sidebar's Platforms section is expanded. */
    fun setSidebarPlatformsOpen(open: Boolean) = viewModelScope.launch { c.settingsRepository.setSidebarPlatformsOpen(open) }

    fun setViewMode(mode: com.example.veil.domain.model.ViewMode) = viewModelScope.launch {
        val f = filter.value
        val platform = (f as? LibraryFilter.Platform)?.let { c.platformRepository.get(it.id) }
        if (platform?.display != null) {
            c.platformRepository.update(platform.copy(display = platform.display.copy(viewMode = mode)))
        } else {
            val s = c.settingsRepository.current()
            c.settingsRepository.setDisplay(s.display.copy(viewMode = mode))
        }
    }

    fun setSort(order: SortOrder) = viewModelScope.launch {
        val s = c.settingsRepository.current()
        c.settingsRepository.setDisplay(s.display.copy(sort = order))
    }
}

private data class Five<A, B, C, D, E>(val filter: A, val query: B, val games: C, val platformMap: D, val settings: E)
private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
