package com.example.veil.ui.library

import android.text.format.DateUtils
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.focusProperties
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.data.db.GameCard
import com.example.veil.data.db.GameEntity
import com.example.veil.data.work.WorkScheduler
import com.example.veil.domain.model.LibraryFilter
import com.example.veil.ui.common.ButtonHint
import com.example.veil.ui.common.EmptyState
import com.example.veil.ui.common.GameArt
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.neonBorder
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.shell.ControllerShortcuts
import com.example.veil.ui.shell.Routes
import com.example.veil.ui.shell.Sidebar
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.delay
import com.example.veil.data.db.PlatformWithCount
import com.example.veil.ui.common.DebugFlags
import kotlin.math.absoluteValue

/** A card in the console carousel: a platform, or a virtual collection (All Games, Favorites, Recent). */
private data class GallerySystem(
    val key: String,
    val filter: LibraryFilter,
    val maker: String?,
    val title: String,
    val info: String,
    val color: String,
    val shot: String?,
)

/**
 * Gallery theme home: no sidebar. A sideways carousel of consoles (backdrop = a screenshot from one of that
 * console's games, or just the console's name until one is scraped); A opens a scrolling game list with a
 * large screenshot and info panel; Start opens the menu (the sidebar's options as a centered overlay).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun GalleryHome(onNavigate: (String) -> Unit) {
    val vm = veilViewModel { LibraryViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val shots by vm.platformShots.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val favorites by vm.favoriteCount.collectAsStateWithLifecycle()
    val recents by vm.recentCount.collectAsStateWithLifecycle()
    val focusedGame by vm.focusedGame.collectAsStateWithLifecycle()
    val focusedGameId by vm.focusedGameId.collectAsStateWithLifecycle()
    val design = Veil.design
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    RequestNotificationPermission()
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(state.scrape.error) { state.scrape.error?.let { snackbar.showSnackbar(it) } }

    // Debug builds only: show every catalog console so the card art can be reviewed without any ROMs.
    val previewAll by DebugFlags.galleryPreview(context).collectAsStateWithLifecycle()

    val systems = remember(state.platforms, state.platformMap, shots, catalog, favorites, recents, state.totalGames, previewAll) {
        buildList {
            fun real(p: PlatformWithCount): GallerySystem {
                val def = state.platformMap[p.id]?.catalogId?.let { catalog[it] }
                return GallerySystem(
                    key = "p-${p.id}", filter = LibraryFilter.Platform(p.id),
                    maker = def?.manufacturer?.takeIf { it.isNotBlank() && it != "Various" },
                    title = p.shortName,
                    info = listOfNotNull("${p.count} games", def?.name ?: p.name, def?.year?.toString()).joinToString("  ·  "),
                    color = p.color, shot = shots[p.id],
                )
            }
            if (previewAll) {
                val byCatalogId = state.platforms.groupBy { state.platformMap[it.id]?.catalogId ?: it.id }
                catalog.values.forEach { def ->
                    val owned = byCatalogId[def.id]
                    if (owned != null) owned.forEach { add(real(it)) }
                    else add(
                        GallerySystem(
                            key = "preview-${def.id}", filter = LibraryFilter.Platform(def.id),
                            maker = def.manufacturer.takeIf { it.isNotBlank() && it != "Various" },
                            title = def.shortName,
                            info = listOfNotNull("Preview", def.name, def.year?.toString()).joinToString("  ·  "),
                            color = def.color, shot = null,
                        )
                    )
                }
                // Custom platforms that aren't in the catalog.
                state.platforms.filter { (state.platformMap[it.id]?.catalogId ?: it.id) !in catalog }.forEach { add(real(it)) }
            } else {
                state.platforms.forEach { add(real(it)) }
            }
            if (state.totalGames > 0 || previewAll) {
                add(GallerySystem("all", LibraryFilter.All, null, "All Games", "${state.totalGames} games", "#118C84", shots.values.firstOrNull()))
            }
            if (favorites > 0 || previewAll) add(GallerySystem("fav", LibraryFilter.Favorites, null, "Favorites", "$favorites games", "#FF5470", null))
            if (recents > 0 || previewAll) add(GallerySystem("recent", LibraryFilter.Recent, null, "Recently Played", "$recents games", "#4CC9BD", null))
        }
    }

    var inList by rememberSaveable { mutableStateOf(false) }
    var systemIndex by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val index = systemIndex.coerceIn(0, (systems.size - 1).coerceAtLeast(0))
    val menuFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }

    // The shortcut collector below is launched once, so it must read the *latest* systems, not the list
    // captured on first composition (that stale copy made L1/R1 jump from the wrong console).
    val latestSystems by rememberUpdatedState(systems)
    fun openSystem(i: Int) {
        val list = latestSystems
        if (list.isEmpty()) return
        val target = i.mod(list.size)
        systemIndex = target
        vm.setQuery("")
        vm.setFilter(list[target].filter)
        inList = true
    }
    fun openFilter(f: LibraryFilter) {
        val i = latestSystems.indexOfFirst { it.filter == f }
        if (i >= 0) openSystem(i) else { vm.setQuery(""); vm.setFilter(f); inList = true }
    }
    fun closeList() { inList = false; searchOpen = false; vm.setQuery("") }

    BackHandler(enabled = menuOpen || inList) {
        when {
            menuOpen -> menuOpen = false
            searchOpen -> { searchOpen = false; vm.setQuery("") }
            else -> closeList()
        }
    }
    val contentFocus = remember { FocusRequester() }
    var menuWasOpen by remember { mutableStateOf(false) }
    var menuHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(menuOpen) {
        if (menuOpen) {
            menuWasOpen = true
            // The menu is still animating in when it opens, so a single focus request can land too early
            // and silently fail (leaving the D-pad driving the carousel behind it). Keep asking until focus
            // is actually inside the menu.
            repeat(20) {
                if (menuHasFocus) return@LaunchedEffect
                runCatching { menuFocus.requestFocus() }
                delay(50)
            }
        } else if (menuWasOpen) {
            // Back to the console / game you were on (focusRestorer remembers it).
            delay(200); runCatching { contentFocus.requestFocus() }
        }
    }
    LaunchedEffect(searchOpen) { if (searchOpen) { delay(60); runCatching { searchFocus.requestFocus() } } }

    LaunchedEffect(Unit) {
        ControllerShortcuts.events.collect { code ->
            when (code) {
                AndroidKeyEvent.KEYCODE_BUTTON_START, AndroidKeyEvent.KEYCODE_MENU -> menuOpen = !menuOpen
                AndroidKeyEvent.KEYCODE_BUTTON_SELECT -> if (!menuOpen) {
                    if (!inList) openFilter(LibraryFilter.All)
                    searchOpen = !searchOpen
                    if (!searchOpen) vm.setQuery("")
                }
                AndroidKeyEvent.KEYCODE_BUTTON_L1, AndroidKeyEvent.KEYCODE_BUTTON_R1 -> if (!menuOpen) {
                    val last = (latestSystems.size - 1).coerceAtLeast(0)
                    val current = systemIndex.coerceIn(0, last)
                    val delta = if (code == AndroidKeyEvent.KEYCODE_BUTTON_L1) -1 else 1
                    if (inList) openSystem(current + delta) else systemIndex = (current + delta).coerceIn(0, last)
                }
                AndroidKeyEvent.KEYCODE_BUTTON_X -> if (inList && !menuOpen) vm.focusedGameId.value?.let { vm.launch(it) }
                AndroidKeyEvent.KEYCODE_BUTTON_Y -> if (inList && !menuOpen) vm.focusedGameId.value?.let { vm.toggleFavorite(it) }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(design.background)
            // Safety net: while the menu is open, D-pad presses that aren't inside it pull focus into it
            // instead of moving around the screen behind.
            .onPreviewKeyEvent { e ->
                if (!menuOpen || menuHasFocus || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key.nativeKeyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER -> {
                        runCatching { menuFocus.requestFocus() }; true
                    }
                    else -> false
                }
            }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Slim chrome: menu (touch users have no Start button) or back, plus sync/scrape progress.
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (inList) {
                    IconButton(onClick = ::closeList, modifier = Modifier.focusHighlight(CircleShape)) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to consoles")
                    }
                } else {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.focusHighlight(CircleShape)) {
                        Icon(Icons.Outlined.Menu, "Menu")
                    }
                }
            }
            WorkProgressChip(state, vm::cancelScrape)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Nothing behind the menu can take focus while it's open.
                    .focusProperties { onEnter = { if (menuOpen) cancelFocusChange() } }
                    .focusRequester(contentFocus)
                    .focusRestorer()
            ) {
                when {
                    state.loading -> Unit
                    systems.isEmpty() -> EmptyState(
                        Icons.Outlined.SportsEsports, "Let's build your library",
                        "Add a platform, point it at your ROM folder and your consoles will appear here.",
                        actionLabel = "Add a platform", onAction = { onNavigate(Routes.ADD_PLATFORM) },
                    )
                    else -> AnimatedContent(inList, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gallery") { list ->
                        if (list) {
                            key(state.filter) {
                                GameList(
                                    state = state,
                                    system = systems.firstOrNull { it.filter == state.filter },
                                    focusedGame = focusedGame,
                                    searchOpen = searchOpen,
                                    searchFocus = searchFocus,
                                    onQuery = vm::setQuery,
                                    onFocus = { vm.focusedGameId.value = it },
                                    onOpen = { onNavigate(Routes.game(it)) },
                                    onQuickPlay = { vm.launch(it) },
                                    lastFocusedId = focusedGameId,
                                )
                            }
                        } else {
                            SystemCarousel(systems, index, onIndex = { systemIndex = it }, onOpen = ::openSystem)
                        }
                    }
                }
            }
            GalleryHints(inList)
        }

        // Start menu: the sidebar's options as a centered overlay.
        AnimatedVisibility(menuOpen, enter = fadeIn(), exit = fadeOut()) {
            // Tap-to-close scrim; uses a tap gesture rather than clickable so it can't take D-pad focus.
            Box(Modifier.fillMaxSize().background(design.sidebarScrim).pointerInput(Unit) { detectTapGestures { menuOpen = false } })
        }
        AnimatedVisibility(
            menuOpen, enter = fadeIn() + scaleIn(initialScale = 0.94f), exit = fadeOut() + scaleOut(targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(Modifier.fillMaxHeight(0.88f).clip(RoundedCornerShape(22.dp)).onFocusChanged { menuHasFocus = it.hasFocus }) {
                Sidebar(
                    state = state,
                    firstItemFocus = menuFocus,
                    isOpen = { menuOpen },
                    onClose = { menuOpen = false },
                    onFilter = { menuOpen = false; openFilter(it) },
                    onNavigate = { menuOpen = false; onNavigate(it) },
                    onSyncAll = { vm.syncAll(); menuOpen = false },
                    onScrapeMissing = { WorkScheduler.scrape(context); menuOpen = false },
                    asMenu = true,
                    onAndroid = { menuOpen = false; vm.openAndroid(onNavigate) },
                    onPlatformsOpenChange = vm::setSidebarPlatformsOpen,
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

// ---------------------------------------------------------------------------------------------
// Console carousel
// ---------------------------------------------------------------------------------------------

@Composable
private fun SystemCarousel(systems: List<GallerySystem>, index: Int, onIndex: (Int) -> Unit, onOpen: (Int) -> Unit) {
    val pager = rememberPagerState(initialPage = index) { systems.size }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val latestOnIndex by rememberUpdatedState(onIndex)
    // Short, snappy slide. Each press re-targets from pager.targetPage (where it's *heading*, not where it
    // is mid-animation), and a new animateScrollToPage cancels the running one, so rapid or held presses
    // chain smoothly instead of waiting for each animation to finish.
    val slide = remember { tween<Float>(durationMillis = 220, easing = FastOutSlowInEasing) }
    fun go(delta: Int) {
        val target = (pager.targetPage + delta).coerceIn(0, systems.lastIndex)
        if (target != pager.targetPage) scope.launch { pager.animateScrollToPage(target, animationSpec = slide) }
    }
    // External changes (L1/R1 from the shortcut handler) move the pager…
    LaunchedEffect(index) { if (index != pager.targetPage) pager.animateScrollToPage(index, animationSpec = slide) }
    // …and the pager reports where it's going (keys, swipes, taps) back up. targetPage updates immediately,
    // so the parent never "snaps back" to a stale page mid-animation.
    LaunchedEffect(pager) { snapshotFlow { pager.targetPage }.collect { latestOnIndex(it) } }
    LaunchedEffect(Unit) { delay(80); runCatching { focus.requestFocus() } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cardWidth = maxWidth * if (maxWidth > maxHeight) 0.58f else 0.8f
        val peek = (maxWidth - cardWidth) / 2
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = peek),
                pageSpacing = 18.dp,
                beyondViewportPageCount = 2,
                // The pager itself takes focus; D-pad left/right flips consoles and A opens one. Cards use tap
                // gestures (not clickable) so they don't steal D-pad focus from the pager.
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp)
                    .focusRequester(focus)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key.nativeKeyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> { go(-1); true }
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> { go(1); true }
                            AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                onOpen(pager.targetPage); true
                            }
                            else -> false
                        }
                    }
                    .focusable(),
            ) { page ->
                val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                SystemCard(
                    systems[page],
                    current = page == pager.currentPage,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale = lerp(1f, 0.84f, offset)
                            scaleX = scale; scaleY = scale
                            alpha = lerp(1f, 0.5f, offset)
                        }
                        .pointerInput(page) {
                            detectTapGestures {
                                if (page == pager.currentPage) onOpen(page)
                                else scope.launch { pager.animateScrollToPage(page, animationSpec = slide) }
                            }
                        },
                )
            }
            val sys = systems.getOrNull(pager.currentPage)
            Text(
                sys?.info.orEmpty(), style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                "${pager.currentPage + 1} / ${systems.size}", style = MaterialTheme.typography.labelSmall,
                color = Veil.design.accentText, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun SystemCard(system: GallerySystem, current: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    val tint = parseColor(system.color)
    Box(
        modifier
            .then(if (current) Modifier.neonBorder(Veil.design.focusRing, shape, width = 2.dp, glowRadius = 12.dp, intensity = 0.8f) else Modifier)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        if (system.shot != null) {
            GameArt(system.shot, system.title, tint, Modifier.fillMaxSize(), showPlaceholderTitle = false)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0x99000000)))))
        } else {
            // No screenshots scraped yet for this console: just its name on its color.
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.55f), Color(0xFF1C1D21)))))
        }
        ConsoleLogo(system.maker, system.title, big = true)
    }
}

/** Logo-style console name: small tracked maker line above a heavy, glowing title. */
@Composable
private fun ConsoleLogo(maker: String?, title: String, big: Boolean, align: Alignment.Horizontal = Alignment.CenterHorizontally) {
    val glow = Shadow(color = Color(0xCC000000), blurRadius = 18f)
    val titleSize: TextUnit = when {
        !big -> 30.sp
        title.length <= 6 -> 58.sp
        title.length <= 10 -> 46.sp
        else -> 34.sp
    }
    Column(horizontalAlignment = align, modifier = Modifier.padding(horizontal = 16.dp)) {
        maker?.let {
            Text(
                it.uppercase(), color = Color.White.copy(alpha = 0.9f),
                style = TextStyle(fontSize = if (big) 16.sp else 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp, shadow = glow),
            )
        }
        Text(
            title.uppercase(), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = if (align == Alignment.Start) TextAlign.Start else TextAlign.Center,
            style = TextStyle(fontSize = titleSize, lineHeight = titleSize, fontWeight = FontWeight.Black, letterSpacing = 3.sp, shadow = glow),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Game list
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameList(
    state: LibraryUiState,
    system: GallerySystem?,
    focusedGame: GameEntity?,
    searchOpen: Boolean,
    searchFocus: FocusRequester,
    onQuery: (String) -> Unit,
    onFocus: (Long) -> Unit,
    onOpen: (Long) -> Unit,
    onQuickPlay: (Long) -> Unit,
    lastFocusedId: Long?,
) {
    val games = state.games
    val listState = rememberLazyListState()
    // Return to the game you were on (e.g. after visiting its page); otherwise start at the top.
    val startIndex = remember { games.indexOfFirst { it.id == lastFocusedId }.coerceAtLeast(0) }
    val rowFocus = remember { FocusRequester() }
    LaunchedEffect(games.isNotEmpty()) {
        if (games.isEmpty()) return@LaunchedEffect
        listState.scrollToItem((startIndex - 3).coerceAtLeast(0))
        delay(60)
        runCatching { rowFocus.requestFocus() }
    }
    val current = focusedGame?.takeIf { g -> games.any { it.id == g.id } }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        val wide = maxWidth > maxHeight
        val paneHeight = maxHeight
        val listPane: @Composable (Modifier) -> Unit = { mod ->
            Column(mod) {
                ConsoleLogo(system?.maker, system?.title ?: state.title, big = false, align = Alignment.Start)
                Text(
                    "${games.size} games", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 8.dp),
                )
                if (searchOpen) {
                    Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        SearchField(state.query, "Search ${state.title.lowercase()}", searchFocus, onQuery)
                    }
                }
                if (games.isEmpty()) {
                    Text(
                        if (state.query.isNotBlank()) "No matches" else "No games here yet",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 6.dp)) {
                    itemsIndexed(games, key = { _, g -> g.id }) { i, g ->
                        GameRow(
                            g, Modifier.then(if (i == startIndex) Modifier.focusRequester(rowFocus) else Modifier),
                            onFocus = { onFocus(g.id) }, onOpen = { onOpen(g.id) }, onQuickPlay = { onQuickPlay(g.id) },
                        )
                    }
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                listPane(Modifier.weight(0.4f).fillMaxHeight())
                Spacer(Modifier.width(24.dp))
                InfoPanel(current, state, Modifier.weight(0.6f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                InfoPanel(current, state, Modifier.fillMaxWidth().height(paneHeight * 0.42f), compact = true)
                listPane(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameRow(game: GameCard, modifier: Modifier, onFocus: () -> Unit, onOpen: () -> Unit, onQuickPlay: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .focusHighlight(shape, scaleOnFocus = false) { focused = it }
            .clip(shape)
            .then(if (focused) Modifier.background(Veil.design.accentBrush) else Modifier)
            .combinedClickable(onClick = onOpen, onLongClick = onQuickPlay)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            game.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal),
            color = if (focused) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (game.favorite) Icon(Icons.Filled.Favorite, null, tint = Color(0xFFFF5470), modifier = Modifier.size(14.dp))
    }
}

/** Big screenshot (game logo overlaid) with the description and a small metadata column beneath. */
@Composable
private fun InfoPanel(game: GameEntity?, state: LibraryUiState, modifier: Modifier, compact: Boolean = false) {
    val tint = parseColor(game?.let { state.platformMap[it.platformId]?.color } ?: "#118C84")
    Column(modifier) {
        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier.fillMaxWidth().then(if (compact) Modifier.weight(1f) else Modifier.aspectRatio(16f / 10f)).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            if (game != null) {
                GameArt(game.screenshot ?: game.hero ?: game.boxArt, game.title, tint, Modifier.fillMaxSize())
                game.logo?.let { logo ->
                    GameArt(
                        logo, game.title, Color.Transparent,
                        Modifier.align(Alignment.BottomEnd).padding(14.dp).fillMaxWidth(0.38f).aspectRatio(2f),
                        contentScale = ContentScale.Fit, showPlaceholderTitle = false,
                    )
                }
            }
        }
        if (game != null && !compact) {
            Row(Modifier.fillMaxWidth().weight(1f).padding(top = 14.dp)) {
                Text(
                    game.description ?: "No description yet. Scrape this game, or add one with Edit info on its page.",
                    style = MaterialTheme.typography.bodyMedium, overflow = TextOverflow.Ellipsis,
                    color = if (game.description != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    game.rating?.let { r ->
                        Row {
                            repeat(5) { i ->
                                Icon(Icons.Filled.Star, null, Modifier.size(16.dp),
                                    tint = if (r * 5 >= i + 0.5f) Color(0xFFFFC94D) else MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                    Meta("Released", game.releaseYear?.toString())
                    Meta("Genre", game.genre?.substringBefore(','))
                    Meta("Players", game.players)
                    Meta("Developer", game.developer)
                    Meta(
                        "Last played",
                        game.lastPlayedAt?.let { DateUtils.getRelativeTimeSpanString(it).toString() } ?: "Never",
                    )
                    Meta("Times played", game.playCount.toString())
                }
            }
        }
    }
}

@Composable
private fun Meta(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Veil.design.accentText)
        Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GalleryHints(inList: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 560.dp) return@BoxWithConstraints
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.End),
        ) {
            if (inList) {
                ButtonHint("A", "Details"); ButtonHint("X", "Play"); ButtonHint("Y", "Favorite"); ButtonHint("B", "Consoles")
            } else {
                ButtonHint("◀▶", "Browse"); ButtonHint("A", "Open"); ButtonHint("☰", "Menu")
            }
        }
    }
}
