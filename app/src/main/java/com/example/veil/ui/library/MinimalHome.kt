package com.example.veil.ui.library

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.ui.shell.ControllerShortcuts
import com.example.veil.data.work.WorkScheduler
import com.example.veil.domain.model.LibraryFilter
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.shell.Routes
import com.example.veil.ui.shell.Sidebar
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.delay

/** One row of the Minimal theme's first screen: a console, or Favorites / Recently Played. */
private data class MinimalSystem(val label: String, val filter: LibraryFilter)

internal val MinimalItemStyle = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)

/**
 * Minimal theme home: text only, on black. The first screen lists consoles (plus Favorites and Recently Played);
 * choosing one lists its games. The highlighted row gets a white pill. The only buttons sit in the top corner: the
 * menu, which opens the regular sidebar (Start does too), and a back arrow while a game list is open.
 */
@Composable
fun MinimalHome(onNavigate: (String) -> Unit) {
    val vm = veilViewModel { LibraryViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val favorites by vm.favoriteCount.collectAsStateWithLifecycle()
    val recents by vm.recentCount.collectAsStateWithLifecycle()
    val design = Veil.design
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    RequestNotificationPermission()
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(state.scrape.error) { state.scrape.error?.let { snackbar.showSnackbar(it) } }

    val systems = remember(state.platforms, favorites, recents) {
        buildList {
            state.platforms.forEach { add(MinimalSystem(it.name, LibraryFilter.Platform(it.id))) }
            if (favorites > 0) add(MinimalSystem("Favorites", LibraryFilter.Favorites))
            if (recents > 0) add(MinimalSystem("Recently Played", LibraryFilter.Recent))
        }
    }

    var inList by rememberSaveable { mutableStateOf(false) }
    var sidebarOpen by rememberSaveable { mutableStateOf(false) }
    var systemIndex by rememberSaveable { mutableIntStateOf(0) }
    val systemsState = rememberLazyListState()
    val gamesState = rememberLazyListState()
    val systemFocus = remember { FocusRequester() }
    val gameFocus = remember { FocusRequester() }
    val sidebarFocus = remember { FocusRequester() }

    fun openSystem(i: Int) {
        systemIndex = i
        vm.setFilter(systems[i].filter)
        inList = true
    }

    // Focus: the first game when a list opens; the console you came from when you go back.
    LaunchedEffect(inList, state.filter, state.games.isEmpty(), systems.isEmpty(), sidebarOpen) {
        if (sidebarOpen) return@LaunchedEffect
        delay(60)
        if (inList) {
            if (state.games.isNotEmpty()) { gamesState.scrollToItem(0); runCatching { gameFocus.requestFocus() } }
        } else if (systems.isNotEmpty()) {
            val i = systemIndex.coerceIn(0, systems.lastIndex)
            systemsState.scrollToItem((i - 3).coerceAtLeast(0))
            delay(30)
            runCatching { systemFocus.requestFocus() }
        }
    }
    LaunchedEffect(sidebarOpen) { if (sidebarOpen) { delay(60); runCatching { sidebarFocus.requestFocus() } } }

    BackHandler(enabled = inList || sidebarOpen) {
        if (sidebarOpen) sidebarOpen = false else inList = false
    }

    val latestInList by rememberUpdatedState(inList)
    val latestSidebarOpen by rememberUpdatedState(sidebarOpen)
    LaunchedEffect(Unit) {
        ControllerShortcuts.events.collect { code ->
            val focused = vm.focusedGameId.value?.takeIf { latestInList && !latestSidebarOpen }
            when (code) {
                AndroidKeyEvent.KEYCODE_BUTTON_START, AndroidKeyEvent.KEYCODE_MENU -> sidebarOpen = !sidebarOpen
                AndroidKeyEvent.KEYCODE_BUTTON_X -> focused?.let { vm.launch(it) }
                AndroidKeyEvent.KEYCODE_BUTTON_Y -> focused?.let { vm.toggleFavorite(it) }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(design.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // The only buttons, tucked in the corner: the menu, plus a back arrow inside a game list for anyone
            // without an easy-to-reach Back button.
            Row(Modifier.padding(start = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CornerButton(Icons.Rounded.Menu, "Menu") { sidebarOpen = true }
                if (inList) CornerButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { inList = false }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!inList) {
                    if (systems.isEmpty() && !state.loading) {
                        Text("No games yet. Open the menu to add some.", style = MinimalItemStyle.copy(fontSize = 20.sp),
                            color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(start = 48.dp, top = 12.dp))
                    }
                    LazyColumn(state = systemsState, contentPadding = PaddingValues(horizontal = 40.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(systems, key = { _, s -> s.label }) { i, s ->
                            MinimalRow(
                                s.label,
                                focusRequester = if (i == systemIndex.coerceIn(0, systems.lastIndex)) systemFocus else null,
                                onFocus = { systemIndex = i },
                                onClick = { openSystem(i) },
                            )
                        }
                    }
                } else {
                    LazyColumn(state = gamesState, contentPadding = PaddingValues(horizontal = 40.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(state.games, key = { _, g -> g.id }) { i, g ->
                            MinimalRow(
                                g.title,
                                focusRequester = if (i == 0) gameFocus else null,
                                onFocus = { vm.focusedGameId.value = g.id },
                                onClick = { onNavigate(Routes.game(g.id)) },
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(sidebarOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(design.sidebarScrim).clickable { sidebarOpen = false })
        }
        AnimatedVisibility(sidebarOpen, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
            Sidebar(
                state = state,
                firstItemFocus = sidebarFocus,
                isOpen = { sidebarOpen },
                onClose = { sidebarOpen = false },
                // Picking a list in the sidebar (All Games, a collection, a genre…) shows it as a game list.
                onFilter = { vm.setFilter(it); inList = true; sidebarOpen = false },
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

/** A small, quiet icon button for the top corner (also used by the Minimal game page). */
@Composable
internal fun CornerButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(26.dp))
    }
}

/** A text row; when highlighted it sits in a white pill with black text (also used by the Minimal game page). */
@Composable
internal fun MinimalRow(
    text: String,
    focusRequester: FocusRequester? = null,
    onFocus: () -> Unit = {},
    style: TextStyle = MinimalItemStyle,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text,
        style = style,
        color = if (focused) Color.Black else Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(vertical = 3.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .clip(CircleShape)
            .background(if (focused) Color.White else Color.Transparent)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 4.dp),
    )
}
