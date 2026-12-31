package com.example.veil.ui.library

import android.Manifest
import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.data.work.WorkScheduler
import com.example.veil.domain.model.HomeStyle
import com.example.veil.domain.model.LibraryFilter
import com.example.veil.domain.model.SidebarMode
import com.example.veil.domain.model.SortOrder
import com.example.veil.domain.model.ViewMode
import com.example.veil.ui.common.ButtonHint
import com.example.veil.ui.common.EmptyState
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.neonBorder
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.shell.ControllerShortcuts
import com.example.veil.ui.shell.Routes
import com.example.veil.ui.shell.Sidebar
import com.example.veil.ui.shell.SidebarRail
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sign
import com.example.veil.ui.shell.AndroidGreen
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    when (Veil.design.homeStyle) {
        HomeStyle.GALLERY -> { GalleryHome(onNavigate); return }
        HomeStyle.MINIMAL -> { MinimalHome(onNavigate); return }
        HomeStyle.SHELF -> Unit
    }
    val vm = veilViewModel { LibraryViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val design = Veil.design
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var sidebarOpen by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val firstGameFocus = remember { FocusRequester() }
    val contentFocus = remember { FocusRequester() }
    val sidebarFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }

    RequestNotificationPermission()
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(state.scrape.error) { state.scrape.error?.let { snackbar.showSnackbar(it) } }

    // Put the controller cursor on the first game whenever the shelf changes.
    LaunchedEffect(state.filter, state.games.isEmpty(), state.display.viewMode) {
        if (state.games.isNotEmpty() && !sidebarOpen && !searchOpen) {
            delay(80)
            runCatching { firstGameFocus.requestFocus() }
        }
    }
    var sidebarWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(sidebarOpen) {
        if (sidebarOpen) {
            sidebarWasOpen = true
            delay(60); runCatching { sidebarFocus.requestFocus() }
        } else if (sidebarWasOpen) {
            // Hand focus back to the game you were on (focusRestorer remembers it), after the slide-out.
            delay(220); runCatching { contentFocus.requestFocus() }
        }
    }
    LaunchedEffect(searchOpen) {
        if (searchOpen) { delay(60); runCatching { searchFocus.requestFocus() } }
    }

    BackHandler(enabled = sidebarOpen || searchOpen) {
        if (sidebarOpen) sidebarOpen = false else { searchOpen = false; vm.setQuery("") }
    }

    // Switching consoles (L1/R1, chips, sidebar): the shelf slides in from the side you moved towards and fades up,
    // so it reads as one smooth motion with the chip row gliding along, rather than a hard cut.
    val shelfAlpha = remember { Animatable(1f) }
    val shelfShift = remember { Animatable(0f) }
    val density = LocalDensity.current
    var lastFilterIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.filter) {
        val order = listOf<LibraryFilter>(LibraryFilter.All) + state.platforms.map { LibraryFilter.Platform(it.id) }
        val index = order.indexOf(state.filter)
        val previous = lastFilterIndex
        lastFilterIndex = index
        if (previous == -1 && index == 0 && shelfAlpha.value == 1f) return@LaunchedEffect // first show: no animation
        val direction = if (index >= 0 && previous >= 0) (index - previous).sign else 0
        val easing = tween<Float>(320, easing = FastOutSlowInEasing)
        launch { shelfAlpha.snapTo(0.25f); shelfAlpha.animateTo(1f, easing) }
        launch { shelfShift.snapTo(direction * with(density) { 36.dp.toPx() }); shelfShift.animateTo(0f, easing) }
    }

    val viewMode = state.display.viewMode.let { if (it == ViewMode.AUTO) design.signatureView else it }
    val callbacks = remember(vm) {
        LayoutCallbacks(
            onOpen = { onNavigate(Routes.game(it)) },
            onQuickPlay = { vm.launch(it) },
            onFocus = { vm.focusedGameId.value = it },
        )
    }

    // Global controller shortcuts, delivered from MainActivity so they work even when nothing has focus
    // (fresh launch, empty library). A opens the focused game's page; B is Back.
    LaunchedEffect(Unit) {
        ControllerShortcuts.events.collect { code ->
            val focused = vm.focusedGameId.value?.takeIf { !sidebarOpen }
            when (code) {
                AndroidKeyEvent.KEYCODE_BUTTON_START, AndroidKeyEvent.KEYCODE_MENU -> sidebarOpen = !sidebarOpen
                AndroidKeyEvent.KEYCODE_BUTTON_SELECT -> if (!sidebarOpen) searchOpen = !searchOpen
                AndroidKeyEvent.KEYCODE_BUTTON_L1 -> if (!sidebarOpen) vm.cyclePlatform(-1)
                AndroidKeyEvent.KEYCODE_BUTTON_R1 -> if (!sidebarOpen) vm.cyclePlatform(1)
                AndroidKeyEvent.KEYCODE_BUTTON_Y -> focused?.let { vm.toggleFavorite(it) }
                AndroidKeyEvent.KEYCODE_BUTTON_X -> focused?.let { vm.launch(it) }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(design.background)) {
        Row(Modifier.fillMaxSize()) {
            if (state.settings.sidebarMode == SidebarMode.RAIL) {
                SidebarRail(
                    state, onOpen = { sidebarOpen = true }, onFilter = vm::setFilter, onNavigate = onNavigate,
                )
            }
            // The top bar and the controller hint bar both float over the shelf. The shelf runs under them with
            // matching padding, and fades out beneath the top bar's lower edge (revealing the page background) the
            // same way it dissolves into the hint bar at the bottom.
            BoxWithConstraints(Modifier.weight(1f).fillMaxSize()) {
                val showHints = maxWidth >= HintsMinWidth
                val density = LocalDensity.current
                var topBarPx by remember { mutableIntStateOf(0) }
                val topInset = with(density) { topBarPx.toDp() }
                Box(
                    Modifier
                        .fillMaxSize()
                        .fadeBelow(topBarPx.toFloat(), with(density) { 40.dp.toPx() })
                        // Slide + fade between consoles instead of swapping the shelf in one frame.
                        .graphicsLayer { alpha = shelfAlpha.value; translationX = shelfShift.value }
                        // Lets us return focus to the last focused game after the sidebar closes.
                        .focusRequester(contentFocus)
                        .focusRestorer(firstGameFocus)
                ) {
                    // D-pad scrolling only brings the selected card's art into view, which would leave it partly under
                    // a bar; keep the selected card (and its title) clear of both bars instead.
                    val top = with(density) { (topInset + 8.dp).toPx() }
                    val bottom = with(density) { (if (showHints) HintsBarHeight + 44.dp else 0.dp).toPx() }
                    CompositionLocalProvider(LocalBringIntoViewSpec provides remember(top, bottom) { clearanceSpec(top, bottom) }) {
                        Body(
                            state, viewMode, callbacks, firstGameFocus, onNavigate,
                            topInset = topInset, bottomInset = if (showHints) HintsBarHeight else 0.dp,
                        )
                    }
                }
                if (showHints) ControllerHints(Modifier.align(Alignment.BottomCenter))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .onSizeChanged { topBarPx = it.height }
                        // The shelf runs underneath this bar, so the D-pad's "move down" search sees it as overlapping
                        // rather than below, and finds nothing. Send Down from anywhere in the bar into the shelf
                        // explicitly (focusRestorer puts it back on the last game you were on).
                        .onKeyEvent { e ->
                            if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown && state.games.isNotEmpty()) {
                                contentFocus.requestFocus()
                            } else false
                        },
                ) {
                    TopBar(
                        state = state,
                        searchOpen = searchOpen,
                        searchFocus = searchFocus,
                        onMenu = { sidebarOpen = true },
                        onSearchToggle = { searchOpen = !searchOpen; if (!searchOpen) vm.setQuery("") },
                        onQuery = vm::setQuery,
                        onFilter = vm::setFilter,
                        onCycle = vm::cyclePlatform,
                        onAndroid = { vm.openAndroid(onNavigate) },
                        onViewMode = vm::setViewMode,
                        onSort = vm::setSort,
                        onSync = vm::syncCurrent,
                        onCancelScrape = vm::cancelScrape,
                    )
                }
            }
        }

        // Scrim + sliding sidebar overlay.
        AnimatedVisibility(sidebarOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(design.sidebarScrim).clickable { sidebarOpen = false })
        }
        AnimatedVisibility(
            sidebarOpen,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it },
        ) {
            Sidebar(
                state = state,
                firstItemFocus = sidebarFocus,
                isOpen = { sidebarOpen },
                onClose = { sidebarOpen = false },
                onFilter = { vm.setFilter(it); sidebarOpen = false },
                onNavigate = { sidebarOpen = false; onNavigate(it) },
                onSyncAll = { vm.syncAll(); sidebarOpen = false },
                onScrapeMissing = { WorkScheduler.scrape(context); sidebarOpen = false },
                onAndroid = { sidebarOpen = false; vm.openAndroid(onNavigate) },
                onPlatformsOpenChange = vm::setSidebarPlatformsOpen,
            )
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

/** Ask once for notification permission (Android 13+) so sync/scrape progress can be shown. */
@Composable
internal fun RequestNotificationPermission() {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
private fun Body(
    state: LibraryUiState,
    viewMode: ViewMode,
    callbacks: LayoutCallbacks,
    firstFocus: FocusRequester,
    onNavigate: (String) -> Unit,
    /** Space taken by the floating top bar: the shelf starts below it and scrolls up underneath it. */
    topInset: Dp = 0.dp,
    /** Extra space at the bottom so the last row can scroll above the floating hint bar. */
    bottomInset: Dp = 0.dp,
) {
    if (state.loading) return
    if (state.games.isEmpty()) {
        Box(Modifier.padding(top = topInset)) {
            when {
                state.platformMap.isEmpty() -> EmptyState(
                    Icons.Outlined.SportsEsports, "Let's build your library",
                    "Add a platform, point it at your ROM folder and Veil will find your games and their artwork.",
                    actionLabel = "Add a platform", onAction = { onNavigate(Routes.ADD_PLATFORM) },
                )
                state.query.isNotBlank() -> EmptyState(
                    Icons.Outlined.SearchOff, "No matches", "Nothing in ${state.title} matches \"${state.query}\".",
                )
                state.filter == LibraryFilter.Favorites -> EmptyState(
                    Icons.Outlined.FavoriteBorder, "No favorites yet",
                    "Press Y on any game (or use Favorite on its page) to add it to your favorites.",
                )
                state.filter == LibraryFilter.Recent -> EmptyState(
                    Icons.Outlined.History, "Nothing played yet", "Games you launch from Veil show up here.",
                )
                state.filter is LibraryFilter.Platform -> EmptyState(
                    Icons.Outlined.FolderOpen, "No games found",
                    "Add a ROM folder for ${state.title} and sync it.",
                    actionLabel = "Platform settings",
                    onAction = { onNavigate(Routes.editPlatform(state.filter.id)) },
                )
                else -> EmptyState(
                    Icons.Outlined.FolderOpen, "Your shelves are empty",
                    "Add ROM folders to your platforms, then sync.",
                    actionLabel = "Manage platforms", onAction = { onNavigate(Routes.MANAGE_PLATFORMS) },
                )
            }
        }
        return
    }
    val padding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp + topInset, bottom = 32.dp + bottomInset)
    AnimatedContent(viewMode, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "viewMode") { mode ->
        when (mode) {
            ViewMode.GRID_COMPACT -> GridLayout(state.games, state.display, state.platformMap, callbacks, true, firstFocus, padding)
            ViewMode.GRID_LARGE, ViewMode.AUTO -> GridLayout(state.games, state.display, state.platformMap, callbacks, false, firstFocus, padding)
            ViewMode.LIST -> ListLayout(state.games, state.display, state.platformMap, callbacks, firstFocus, padding)
            ViewMode.CAROUSEL -> CarouselLayout(state.games, state.display, state.platformMap, callbacks, firstFocus, topInset)
            ViewMode.BUBBLES -> BubblesLayout(state.games, state.display, state.platformMap, callbacks, firstFocus, padding)
        }
    }
}

/**
 * The home bar: menu · title · console chips (or the search field) · search/view/sort/sync, with a hairline
 * underneath. On wide screens the chips sit inline; on narrow ones (a phone held upright) they get their own row.
 */
@Composable
private fun TopBar(
    state: LibraryUiState,
    searchOpen: Boolean,
    searchFocus: FocusRequester,
    onMenu: () -> Unit,
    onSearchToggle: () -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (LibraryFilter) -> Unit,
    onCycle: (Int) -> Unit,
    onAndroid: () -> Unit,
    onViewMode: (ViewMode) -> Unit,
    onSort: (SortOrder) -> Unit,
    onSync: () -> Unit,
    onCancelScrape: () -> Unit,
) {
    var viewMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 600.dp
        val chipsInline = maxWidth >= 720.dp
        val showChips = state.display.showPlatformBar
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarIcon(Icons.Outlined.Menu, "Menu", onMenu)
                // Title: a fixed width when the chips sit beside it, so switching to a console with a long name
                // ("Sega Genesis / Mega Drive") doesn't resize the chip row. Hidden on phones while searching.
                if (!(compact && searchOpen)) {
                    val titleWidth = if (chipsInline) Modifier.width(190.dp) else Modifier.widthIn(max = if (compact) 150.dp else 220.dp)
                    Column(Modifier.padding(start = 10.dp, end = 4.dp).then(titleWidth)) {
                        Text(
                            state.title, style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            state.games.size.let { if (it == 1) "1 game" else "$it games" }, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box(Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (searchOpen) {
                        SearchField(state.query, "Search ${state.title.lowercase()}", searchFocus, onQuery)
                    } else if (chipsInline && showChips) {
                        PlatformChips(state, onFilter, onCycle, onAndroid)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BarIcon(if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search, "Search", onSearchToggle)
                    Box {
                        BarIcon(Icons.Outlined.GridView, "View") { viewMenu = true }
                        DropdownMenu(viewMenu, onDismissRequest = { viewMenu = false }) {
                            ViewMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label + if (m == state.display.viewMode) "  ✓" else "") },
                                    onClick = { onViewMode(m); viewMenu = false },
                                )
                            }
                        }
                    }
                    Box {
                        @Suppress("DEPRECATION")
                        BarIcon(Icons.Outlined.Sort, "Sort") { sortMenu = true }
                        DropdownMenu(sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortOrder.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.label + if (s == state.display.sort) "  ✓" else "") },
                                    onClick = { onSort(s); sortMenu = false },
                                )
                            }
                        }
                    }
                    BarIcon(Icons.Outlined.Sync, "Sync", onSync)
                }
            }
            if (!chipsInline && showChips && !searchOpen) {
                Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
                    PlatformChips(state, onFilter, onCycle, onAndroid)
                }
            }
            WorkProgressChip(state, onCancelScrape)
        }
    }
}

@Composable
private fun BarIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp).focusHighlight(CircleShape)) {
        Icon(icon, label, Modifier.size(22.dp))
    }
}

@Composable
internal fun SearchField(query: String, placeholder: String, focus: FocusRequester, onQuery: (String) -> Unit) {
    val shape = CircleShape
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(Veil.design.accentText),
        modifier = Modifier.fillMaxWidth().height(38.dp).focusRequester(focus),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
            }
        },
    )
}

/** One chip in the console row. */
private data class ChipEntry(val key: String, val label: String, val filter: LibraryFilter?, val android: Boolean = false)

/**
 * The console row: All, every platform that has games, and Android (until Android games are set up, the Android
 * chip opens the app picker). L1/R1 keycaps sit at the ends; the selected chip glides to the middle of the row and
 * its highlight fades across, and the row's edges fade out instead of clipping chips.
 */
@Composable
private fun PlatformChips(
    state: LibraryUiState,
    onFilter: (LibraryFilter) -> Unit,
    onCycle: (Int) -> Unit,
    onAndroid: () -> Unit,
) {
    val listState = rememberLazyListState()
    val entries = remember(state.platforms, state.platformMap) {
        buildList {
            add(ChipEntry("all", "All", LibraryFilter.All))
            state.platforms.forEach { add(ChipEntry("p-" + it.id, it.shortName, LibraryFilter.Platform(it.id))) }
            if (state.platforms.none { state.platformMap[it.id]?.isAndroid == true }) add(ChipEntry("android", "Android", null, android = true))
        }
    }
    val selectedIndex = entries.indexOfFirst { it.filter == state.filter }
    // Glide the selected chip to the middle of the row (an eased tween, not a jump).
    LaunchedEffect(selectedIndex, entries.size) {
        if (selectedIndex < 0) return@LaunchedEffect
        val info = listState.layoutInfo
        val viewport = info.viewportEndOffset - info.viewportStartOffset
        val item = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        if (item != null) {
            val delta = item.offset + item.size / 2f - (info.viewportStartOffset + viewport / 2f)
            listState.animateScrollBy(delta, tween(360, easing = FastOutSlowInEasing))
        } else {
            listState.animateScrollToItem(selectedIndex, -viewport / 3)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        ShoulderKey("L1") { onCycle(-1) }
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f, fill = false).fadingEdges(14.dp),
        ) {
            itemsIndexed(entries, key = { _, e -> e.key }) { index, e ->
                ConsoleChip(e.label, selected = index == selectedIndex, android = e.android) {
                    if (e.filter != null) onFilter(e.filter) else onAndroid()
                }
            }
        }
        ShoulderKey("R1") { onCycle(1) }
    }
}

@Composable
private fun ConsoleChip(label: String, selected: Boolean, android: Boolean, onClick: () -> Unit) {
    val design = Veil.design
    val shape = CircleShape
    // 0 → 1 as the chip becomes selected, so the highlight fades across chips instead of snapping.
    val t by animateFloatAsState(if (selected) 1f else 0f, tween(240, easing = FastOutSlowInEasing), label = "chip")
    val outline = MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier
            .height(34.dp)
            .then(if (t > 0.01f) Modifier.neonBorder(design.focusRing, shape, width = 1.5.dp, glowRadius = 6.dp, intensity = 0.6f * t) else Modifier)
            .focusHighlight(shape, scaleOnFocus = false)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f))
            .background(design.accentBrush, alpha = t)
            .border(1.dp, outline.copy(alpha = 0.7f * (1f - t)), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (android) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(AndroidGreen))
                Spacer(Modifier.width(8.dp))
            }
            val base = MaterialTheme.colorScheme.onSurface
            Text(
                label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
                color = if (design.isDark) lerp(base.copy(alpha = 0.85f), Color.White, t) else base,
            )
        }
    }
}

/** A shoulder-button keycap (L1 / R1): flat-bottomed and rounded on top like the real button. Tap to switch too. */
@Composable
private fun ShoulderKey(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    Box(
        Modifier
            .size(width = 30.dp, height = 22.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
}

/** Fades content out over [width] at both horizontal edges, so a scrolling row doesn't end in a hard cut. */
private fun Modifier.fadingEdges(width: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = (width.toPx() / size.width).coerceIn(0f, 0.5f)
        drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, f to Color.Black, 1f - f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
internal fun WorkProgressChip(state: LibraryUiState, onCancelScrape: () -> Unit) {
    val work = when {
        state.sync.running -> "Scanning ${state.sync.label}… ${state.sync.found} found" to null
        state.scrape.running -> "Scraping ${state.scrape.done}/${state.scrape.total}  ${state.scrape.label}" to
            (if (state.scrape.total > 0) state.scrape.done / state.scrape.total.toFloat() else null)
        else -> null
    }
    AnimatedVisibility(work != null) {
        // Sync/scrape progress chip, tinted with the theme's accent gradient.
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
            Box(Modifier.background(Veil.design.accentBrush, alpha = 0.55f)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(work?.first.orEmpty(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f), maxLines = 1)
                        if (state.scrape.running) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Veil.design.accentText,
                                modifier = Modifier.focusHighlight(CircleShape, false).clickable(onClick = onCancelScrape).padding(6.dp))
                        }
                    }
                    val p = work?.second
                    if (p != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = Veil.design.accentText)
                    else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp), color = Veil.design.accentText)
                }
            }
        }
    }
}

/**
 * Scrolls just enough to show a focused item, like the default, but treats the top [top] and bottom [bottom] pixels
 * of the container as off-limits (that's where the top bar and hint bar float). Items too tall to fit the space in
 * between are aligned to its top.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun clearanceSpec(top: Float, bottom: Float) = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val visibleEnd = containerSize - bottom
        val trailing = offset + size
        return when {
            offset < top || size > visibleEnd - top -> offset - top
            trailing > visibleEnd -> trailing - visibleEnd
            else -> 0f
        }
    }
}

/**
 * Hides content above [edge] (pixels from the top) and fades it in over [fade] around that edge, so a scrolling list
 * dissolves under a floating bar instead of being cut off or drawn behind it.
 */
private fun Modifier.fadeBelow(edge: Float, fade: Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (edge <= 0f) return@drawWithContent
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = edge - fade * 0.6f, endY = edge + fade * 0.4f),
            blendMode = BlendMode.DstIn,
        )
    }

/** Hint bar height; the shelf's bottom padding grows by this much while the bar is shown. */
private val HintsBarHeight = 56.dp

/** Hints are for controller play on handhelds and tablets; on a phone held upright they're hidden. */
private val HintsMinWidth = 560.dp

/**
 * Controller hints along the bottom of the shelf. The background is the page color fading out upward, so cards
 * scrolling underneath dissolve into it instead of being cut off by a hard edge; the buttons sit centered in the bar.
 */
@Composable
private fun ControllerHints(modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.background
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.45f to page.copy(alpha = 0.78f), 1f to page.copy(alpha = 0.96f)))
            .navigationBarsPadding()
            .height(HintsBarHeight),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonHint("A", "Open")
            ButtonHint("X", "Play")
            ButtonHint("Y", "Favorite")
            ButtonHint("☰", "Menu")
        }
    }
}
