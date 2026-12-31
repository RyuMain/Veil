package com.example.veil.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LabelImportant
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.veil.domain.model.LibraryFilter
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.neonBorder
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.library.LibraryUiState
import com.example.veil.ui.theme.Veil

/** Android's brand green, for the Android games entry. */
internal val AndroidGreen = androidx.compose.ui.graphics.Color(0xFF3DDC84)

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val ADD_PLATFORM = "platform/add"
    const val MANAGE_PLATFORMS = "platform/manage"
    const val BULK_IMPORT = "platform/bulk"
    /** A platform's settings page; [pickApps] opens the installed-app picker straight away (Android games). */
    fun editPlatform(id: String, pickApps: Boolean = false) = "platform/edit/$id" + if (pickApps) "?pick=true" else ""
    /** The all-in-one settings menu; optionally opened on a specific [section] (see SettingsSection.key). */
    const val TIPS = "tips"
    const val SETTINGS = "settings"
    fun settings(section: String) = "settings?section=$section"
    fun displayFor(platformId: String) = "settings/display?platform=$platformId"
    fun editPlayer(id: String) = "settings/player/$id"
    fun game(id: Long) = "game/$id"
}

/**
 * The retractable sidebar: browsing and quick library actions only. Every configuration screen lives
 * behind the pinned Settings button at the bottom.
 */
@Composable
fun Sidebar(
    state: LibraryUiState,
    firstItemFocus: FocusRequester,
    onFilter: (LibraryFilter) -> Unit,
    onNavigate: (String) -> Unit,
    onSyncAll: () -> Unit,
    onScrapeMissing: () -> Unit,
    isOpen: () -> Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shown as the Gallery theme's centered Start menu: sized by the caller, no system-bar padding. */
    asMenu: Boolean = false,
    /** Opens (or, the first time, sets up) Android games; listed under Platforms until Android has games. */
    onAndroid: (() -> Unit)? = null,
    /** Saves the Platforms section's expanded state, so it stays as you left it the next time the sidebar opens. */
    onPlatformsOpenChange: (Boolean) -> Unit = {},
) {
    var genresOpen by rememberSaveable { mutableStateOf(false) }
    // Starts from the saved choice; flips instantly on toggle while the new value is saved.
    var platformsOpen by remember(state.settings.sidebarPlatformsOpen) { mutableStateOf(state.settings.sidebarPlatformsOpen) }
    val design = Veil.design
    Column(
        modifier
            // D-pad focus trap: any attempt to move focus out of the sidebar (left, right, past the top
            // or bottom) is cancelled and closes the sidebar instead, so the cursor can never wander
            // onto the dimmed screen behind it. Programmatic focus changes after closing pass through.
            .focusProperties {
                onExit = {
                    if (isOpen()) {
                        cancelFocusChange()
                        onClose()
                    }
                }
            }
            .focusGroup()
            // Rows are full-width, so left/right never moves focus inside the menu. Treat them as "leave":
            // they close it even when there's nothing beside it to move to (left screen edge, or the centered
            // Gallery menu), where the onExit rule above would never fire.
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && isOpen() &&
                    (e.key.nativeKeyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT || e.key.nativeKeyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
                ) { onClose(); true } else false
            }
            .fillMaxHeight()
            // Never wider than 300dp (340dp as a menu), and never more than 85% of a small phone screen.
            .fillMaxWidth(0.85f)
            .widthIn(max = if (asMenu) 340.dp else 300.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .then(if (asMenu) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.SportsEsports, null, tint = design.accentText)
            Spacer(Modifier.width(10.dp))
            Text("Veil", style = MaterialTheme.typography.titleLarge, maxLines = 1, modifier = Modifier.weight(1f))
            Text(
                "${state.totalGames} games", style = MaterialTheme.typography.labelMedium, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 12.dp)) {
            item { Item(Icons.Outlined.Dashboard, "All Games", modifier = Modifier.focusRequester(firstItemFocus), selected = state.filter == LibraryFilter.All) { onFilter(LibraryFilter.All) } }
            item { Item(Icons.Outlined.FavoriteBorder, "Favorites", selected = state.filter == LibraryFilter.Favorites) { onFilter(LibraryFilter.Favorites) } }
            item { Item(Icons.Outlined.History, "Recently Played", selected = state.filter == LibraryFilter.Recent) { onFilter(LibraryFilter.Recent) } }

            item {
                Header("Platforms")
                Item(
                    Icons.Outlined.ViewModule,
                    if (platformsOpen) "Hide platforms" else "Show platforms (${state.platforms.size})",
                    trailingIcon = if (platformsOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                ) { platformsOpen = !platformsOpen; onPlatformsOpenChange(platformsOpen) }
            }
            // Only platforms that have games are listed; empty ones live in Settings › Library.
            if (platformsOpen) {
                items(state.platforms, key = { "p-" + it.id }) { p ->
                    Item(
                        icon = null, dot = parseColor(p.color), label = p.name, trailing = p.count.toString(),
                        selected = (state.filter as? LibraryFilter.Platform)?.id == p.id, indent = true,
                    ) { onFilter(LibraryFilter.Platform(p.id)) }
                }
                val hasAndroid = state.platforms.any { state.platformMap[it.id]?.isAndroid == true }
                if (onAndroid != null && !hasAndroid) {
                    item { Item(icon = null, dot = AndroidGreen, label = "Android games", trailing = "Add", indent = true, onClick = onAndroid) }
                }
                item { Item(Icons.Outlined.Add, "Add platform", indent = true) { onNavigate(Routes.ADD_PLATFORM) } }
            }

            if (state.collections.isNotEmpty()) {
                item { Header("Collections") }
                items(state.collections, key = { "c-" + it.id }) { c ->
                    Item(Icons.Outlined.CollectionsBookmark, c.name, trailing = c.count.toString(),
                        selected = (state.filter as? LibraryFilter.Collection)?.id == c.id) { onFilter(LibraryFilter.Collection(c.id)) }
                }
            }

            if (state.genres.isNotEmpty()) {
                item {
                    Item(Icons.Outlined.Category, "Genres", trailingIcon = if (genresOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore) {
                        genresOpen = !genresOpen
                    }
                }
                item {
                    AnimatedVisibility(genresOpen, enter = expandVertically(), exit = shrinkVertically()) {
                        Column {
                            state.genres.forEach { g ->
                                Item(Icons.AutoMirrored.Outlined.LabelImportant, g, indent = true,
                                    selected = (state.filter as? LibraryFilter.Genre)?.name == g) { onFilter(LibraryFilter.Genre(g)) }
                            }
                        }
                    }
                }
            }

            item { Header("Library tools") }
            item { Item(Icons.Outlined.Sync, "Sync all folders", onClick = onSyncAll) }
            item { Item(Icons.Outlined.AutoAwesome, "Scrape missing artwork", onClick = onScrapeMissing) }
            item { Item(Icons.Outlined.ViewModule, "Manage platforms") { onNavigate(Routes.MANAGE_PLATFORMS) } }
            item { Item(Icons.Outlined.Tune, "Scraper") { onNavigate(Routes.settings("scraping")) } }
            // Settings sits with the other options (not pinned), always last.
            item { Item(Icons.Outlined.Lightbulb, "Tips") { onNavigate(Routes.TIPS) } }
            item { Item(Icons.Outlined.Settings, "Settings") { onNavigate(Routes.SETTINGS) } }
        }
    }
}

@Composable
private fun Header(text: String) {
    Column {
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text.uppercase(), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 6.dp),
        )
    }
}

@Composable
private fun Item(
    icon: ImageVector?,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    trailing: String? = null,
    trailingIcon: ImageVector? = null,
    dot: Color? = null,
    indent: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            // Selected entry: always-on soft neon outline; focus adds the brighter ring on top.
            .then(
                if (selected) Modifier.neonBorder(Veil.design.focusRing, shape, width = 1.5.dp, glowRadius = 6.dp, intensity = 0.6f)
                else Modifier
            )
            .focusHighlight(shape, scaleOnFocus = false)
            .clip(shape)
            .then(if (selected) Modifier.background(Veil.design.accentBrush) else Modifier)
            .clickable(onClick = onClick)
            .padding(start = if (indent) 36.dp else 14.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            dot != null -> Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
            }
            icon != null -> Icon(icon, null, Modifier.size(22.dp),
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        trailingIcon?.let { Icon(it, null, Modifier.size(18.dp)) }
    }
}

/** Collapsed rail variant (icons only) used when the sidebar mode is RAIL. */
@Composable
fun SidebarRail(
    state: LibraryUiState,
    onOpen: () -> Unit,
    onFilter: (LibraryFilter) -> Unit,
    onNavigate: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxHeight().width(72.dp).background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f))
            .statusBarsPadding().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailButton(Icons.Outlined.ViewModule, "Menu", false, onOpen)
        Spacer(Modifier.height(16.dp))
        RailButton(Icons.Outlined.Dashboard, "All", state.filter == LibraryFilter.All) { onFilter(LibraryFilter.All) }
        RailButton(Icons.Outlined.FavoriteBorder, "Favorites", state.filter == LibraryFilter.Favorites) { onFilter(LibraryFilter.Favorites) }
        RailButton(Icons.Outlined.History, "Recent", state.filter == LibraryFilter.Recent) { onFilter(LibraryFilter.Recent) }
        Spacer(Modifier.weight(1f))
        RailButton(Icons.Outlined.Settings, "Settings", false) { onNavigate(Routes.SETTINGS) }
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(vertical = 4.dp).size(48.dp)
            .focusHighlight(CircleShape)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label) }
}
