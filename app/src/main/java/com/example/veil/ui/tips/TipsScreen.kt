package com.example.veil.ui.tips

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.veil.di.AppContainer
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.PlayerDefinition
import com.example.veil.ui.common.SectionSpec
import com.example.veil.ui.common.SectionedScreen
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.shell.Routes
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private val SECTIONS = listOf(
    SectionSpec("start", "Getting started", "What Veil does & the quick setup", Icons.Outlined.RocketLaunch),
    SectionSpec("controls", "Controls", "Buttons, touch & navigation", Icons.Outlined.Gamepad),
    SectionSpec("games", "Adding games", "Import, sync & keep your library tidy", Icons.Outlined.LibraryAdd),
    SectionSpec("folders", "Folder setup", "The best way to organize ROMs", Icons.Outlined.FolderOpen),
    SectionSpec("emulators", "Emulators", "Pick, configure & customize launchers", Icons.Outlined.SportsEsports),
    SectionSpec("artwork", "Artwork & scraping", "Box art and game info", Icons.Outlined.AutoAwesome),
    SectionSpec("customize", "Make it yours", "Themes, layouts & organizing", Icons.Outlined.Palette),
    SectionSpec("trouble", "Troubleshooting", "When something doesn't work", Icons.Outlined.Build),
)

/** Loads the platform & emulator catalogs so the folder-name and emulator tables are always accurate. */
class TipsViewModel(c: AppContainer) : ViewModel() {
    private val _platforms = MutableStateFlow<List<PlatformDefinition>>(emptyList())
    val platforms: StateFlow<List<PlatformDefinition>> = _platforms
    private val _players = MutableStateFlow<List<PlayerDefinition>>(emptyList())
    val players: StateFlow<List<PlayerDefinition>> = _players

    init {
        viewModelScope.launch {
            _platforms.value = c.catalog.platforms()
            _players.value = c.playerRepository.all()
        }
    }
}

@Composable
fun TipsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val vm = veilViewModel { TipsViewModel(it) }
    val platforms by vm.platforms.collectAsStateWithLifecycle()
    val players by vm.players.collectAsStateWithLifecycle()
    SectionedScreen(title = "Tips", sections = SECTIONS, initialKey = null, onBack = onBack) { section ->
        when (section.key) {
            "start" -> GettingStarted(onNavigate)
            "controls" -> Controls(onNavigate)
            "games" -> AddingGames(onNavigate)
            "folders" -> FolderSetup(platforms, onNavigate)
            "emulators" -> Emulators(players, platforms, onNavigate)
            "artwork" -> Artwork(onNavigate)
            "customize" -> Customize(onNavigate)
            "trouble" -> Troubleshooting(onNavigate)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Sections
// ---------------------------------------------------------------------------------------------

@Composable
private fun GettingStarted(go: (String) -> Unit) {
    Tip("What Veil is") {
        Body(
            "Veil is a launcher for your game library. It organizes your ROMs, fetches box art, and starts each " +
                "game in an emulator you already have installed. Veil doesn't emulate anything itself, so install " +
                "the emulators you want first."
        )
    }
    Tip("Quick setup") {
        Steps(
            "Install your emulators (for example RetroArch, DuckStation, NetherSX2, Dolphin, Eden, Xendroid-Plus).",
            "Open each emulator once and finish its own setup: BIOS files, firmware or keys, and storage permission.",
            "Put your ROMs in one folder per system inside a single root folder, such as Roms/snes, Roms/psx and Roms/ns. See Folder setup.",
            "In Veil go to Settings › Library › Bulk import ROM root, pick that root folder, then tap Import.",
            "Veil finds your games and, if a scraper is set up, downloads their artwork in the background.",
            "Highlight a game and press A to open its page, then press Play.",
        )
        Links(go, "Bulk import" to Routes.BULK_IMPORT, "Add a platform" to Routes.ADD_PLATFORM)
    }
    Callout("Everything you can configure is under Settings, the last item in the sidebar. Press Start to open the sidebar.")
}

@Composable
private fun Controls(go: (String) -> Unit) {
    Tip("Controller") {
        Keys(
            "D-pad / stick" to "Move around",
            "A" to "Open the highlighted game's page · select",
            "B" to "Back · close menus",
            "X" to "Play the highlighted game immediately",
            "Y" to "Favorite / unfavorite",
            "L1 / R1" to "Previous / next platform",
            "Start" to "Open or close the sidebar",
            "Select" to "Search",
        )
    }
    Tip("Touch") {
        Bullets(
            "Tap a game to open its page; long-press to launch it straight away.",
            "Tap the platform chips in the top bar to switch platforms.",
            "In Settings › Scraper, drag the ☰ handle to reorder providers.",
        )
    }
    Tip("Sidebar") {
        Bullets(
            "Start opens it. Pressing the D-pad in any direction that would leave it closes it, and puts you back on the game you were on.",
            "Platforms can be collapsed with Show/Hide platforms. Only platforms that have games are listed.",
        )
    }
    Tip("Gallery theme") {
        Keys(
            "◀ ▶ / L1 R1" to "Browse consoles",
            "A" to "Open a console's game list",
            "In the list" to "A opens the game's page · X plays · Y favorites · L1/R1 switch console",
            "B" to "Back to the consoles",
            "Start" to "Menu (everything that's in the sidebar in other themes)",
            "Select" to "Search",
        )
    }
    Callout(
        "If A and B feel reversed (handhelds with Xbox/Nintendo layout switches, like Retroid devices), turn on " +
            "Swap A / B in Settings › Controls."
    )
    Links(go, "Controls settings" to Routes.settings("controls"))
}

@Composable
private fun AddingGames(go: (String) -> Unit) {
    Tip("Option 1 · Bulk import (recommended)") {
        Steps(
            "Settings › Library › Bulk import ROM root.",
            "Tap Choose ROM root folder and pick the folder that holds your system folders (e.g. Roms). Tap Use this folder, then Allow.",
            "Veil matches each sub-folder to a system by its name. Check the matches and tap Import.",
            "Each matched system becomes a platform with its best installed emulator, and is synced right away.",
        )
        Links(go, "Bulk import" to Routes.BULK_IMPORT)
    }
    Tip("Option 2 · One platform at a time") {
        Steps(
            "Sidebar › Add platform (or Settings › Library › Add a platform) and choose the system.",
            "On the platform page tap Add folder and pick that system's ROM folder.",
            "Veil syncs it automatically. You can add several folders to one platform, for example one on internal storage and one on the SD card.",
        )
        Links(go, "Add a platform" to Routes.ADD_PLATFORM, "Manage platforms" to Routes.MANAGE_PLATFORMS)
    }
    Tip("Option 3 · A single file") {
        Body("Open a platform (Settings › Library › Manage platforms) and tap Add a single game file.")
    }
    Tip("Android games") {
        Body(
            "Add the Android Games platform, then tap Add installed apps. Apps that mark themselves as games are " +
                "pre-selected; tick any others you want on your shelf."
        )
    }
    Tip("Keeping the library up to date") {
        Bullets(
            "Use Sync now on a platform, the Sync icon on the home screen, or Sync all folders in the sidebar.",
            "New files are added and removed files disappear. Favorites, play history and artwork are kept.",
            "Deleting a game from its page keeps it out of future syncs. Settings › Library › Restore removed games brings them back.",
        )
    }
    Tip("Multi-disc games & tracks") {
        Bullets(
            "Use an .m3u playlist that lists the discs. Veil shows the playlist as one game and hides the individual discs.",
            "When a folder has a .cue or .gdi file, its .bin and .raw track files are hidden automatically.",
        )
    }
    Tip("What sync skips") {
        Bullets(
            "Folders named bios, saves, save, states, savestates, screenshots, media, images, videos, manuals, cheats, system, covers, thumbnails.",
            "Hidden files (starting with a dot) and non-game files such as .sav, .srm, .cfg, .txt, .png.",
            "Anything matching a platform's Ignore patterns, e.g. *(Beta)*, *(Proto)*, homebrew.",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderSetup(platforms: List<PlatformDefinition>, go: (String) -> Unit) {
    Tip("Recommended layout") {
        Code(
            """
            Roms/
            ├── nes/
            ├── snes/
            ├── n64/
            ├── gba/
            ├── nds/
            ├── psx/         (or ps1)
            ├── ps2/
            ├── psp/
            ├── gc/          (GameCube)
            ├── ns/          (Switch, or switch)
            ├── xbox360/
            └── …
            """.trimIndent()
        )
        Bullets(
            "Use one folder per system. Names are matched without regard to case, spaces or punctuation, so NS, ns and \"Nintendo Switch\" all work.",
            "Sub-folders inside a system folder are scanned too. You can turn this off per platform (Scan sub-folders).",
            "Internal storage and SD cards both work. For an SD card, pick it in the folder picker's side menu.",
        )
    }
    Callout(
        "Don't keep ROMs inside Android/data or Android/obb. Android blocks other apps from those folders, so " +
            "Veil can't choose them in the folder picker.",
        warning = true,
    )
    Tip("Folder names Veil recognizes") {
        Body("A folder whose name matches any of these becomes that platform during bulk import.")
        Spacer(Modifier.height(8.dp))
        platforms.filter { !it.isAndroid }.forEach { p ->
            val names = (listOf(p.id, p.shortName) + p.folderAliases).map { it.lowercase() }.distinct()
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(9.dp).clip(CircleShape).background(parseColor(p.color)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        names.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall,
                        color = Veil.design.accentText,
                    )
                    Text(
                        p.extensions.joinToString(" ") { ".$it" }, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Tip("File names") {
        Body(
            "No-Intro / Redump style names scrape best, e.g. \"Super Mario World (USA).sfc\". Veil hides the " +
                "region and version tags in the title it shows, but scrapers use the full name to find the right release."
        )
    }
    Links(go, "Bulk import" to Routes.BULK_IMPORT)
}

@Composable
private fun Emulators(players: List<PlayerDefinition>, platforms: List<PlatformDefinition>, go: (String) -> Unit) {
    Tip("How Veil picks an emulator") {
        Steps(
            "Per-game choice: on a game's page, tap Emulator.",
            "Otherwise the platform's default: Manage platforms › (platform) › Default emulator.",
            "If neither is set, the best installed emulator for that system is used.",
        )
        Body("Installed a new emulator? Use Settings › Emulators › Re-detect installed emulators so platforms without a default pick it up.")
        Links(go, "Emulators" to Routes.settings("emulators"), "Manage platforms" to Routes.MANAGE_PLATFORMS)
    }
    Tip("Set up each emulator first") {
        Bullets(
            "Add BIOS files, firmware or keys inside the emulator itself (e.g. PS1/PS2 BIOS, Switch keys and firmware). Veil only launches games.",
            "Launch one game directly in the emulator once to confirm it works before launching from Veil.",
            "Grant storage access when the emulator asks for it.",
        )
    }
    Tip("RetroArch") {
        Bullets(
            "RetroArch needs a real file path, so give it All files access: Android Settings › Apps › RetroArch › Permissions.",
            "Download the cores you need in RetroArch (Main Menu › Online Updater › Core Downloader).",
            "Veil chooses a core per platform. To use a different one, set RetroArch core override on the platform page (the core name without _libretro_android.so).",
        )
    }
    Tip("Notes for specific emulators") {
        players.filter { !it.notes.isNullOrBlank() && it.id != "retroarch" }.forEach { p ->
            val systems = platforms.filter { p.supports(it.id) && "*" !in p.platforms }.joinToString(", ") { it.shortName }
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(p.name + if (systems.isNotEmpty()) "  ·  $systems" else "", style = MaterialTheme.typography.titleSmall)
                Text(p.notes.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Tip("Adding an emulator Veil doesn't know") {
        Steps(
            "Settings › Emulators › Add a custom emulator.",
            "Enter its package name(s) and the systems it handles (platform ids such as snes, psx, switch).",
            "Fill in the Intent: activity, action, data and extras. Use placeholders such as {rom_uri}, {rom_path} and {rom_name} where the ROM goes.",
            "Or paste an am start command from the emulator's docs into the Advanced box.",
        )
        Body("Built-in profiles can be edited the same way, and reverted to the default if something breaks.")
    }
}

@Composable
private fun Artwork(go: (String) -> Unit) {
    Tip("Choose your sources") {
        Keys(
            "ScreenScraper" to "Best for retro systems. Free account; developer credentials required.",
            "SteamGridDB" to "Great box art, heroes and logos for modern and Android games. Free API key.",
            "IGDB" to "Broad coverage. Needs a Twitch developer client ID and secret.",
            "TheGamesDB" to "Fallback metadata and box art. API key.",
        )
        Steps(
            "Settings › Scraper › open a provider and enter its credentials.",
            "Tap Save credentials. You'll see Saved ✓ and the provider shows Ready.",
            "Drag providers into the order you prefer. The top one wins; the ones below fill in anything missing.",
        )
        Links(go, "Scraper settings" to Routes.settings("scraping"))
    }
    Tip("Scraping") {
        Bullets(
            "Auto-scrape fetches art for new games after every sync.",
            "Scrape selected platforms lets you tick only the systems you want.",
            "Progress shows at the top of the home screen; you can cancel it there.",
            "ScreenScraper has a daily quota. A free account raises it, and the scrape stops that provider when the quota is used up.",
        )
    }
    Tip("Fixing a wrong or missing match") {
        Steps(
            "Open the game's page and choose Edit info. Correct the title to the official name and save.",
            "Choose Edit artwork › Re-scrape this game.",
            "Or pick your own images under Edit artwork (box art, screenshot, logo, hero).",
        )
    }
}

@Composable
private fun Customize(go: (String) -> Unit) {
    Tip("Look & layout") {
        Bullets(
            "Themes: Dark (charcoal & turquoise), Light, or Gallery, under Settings › Appearance.",
            "Gallery swaps the grid and sidebar for a console carousel and game list. Each console card shows a screenshot from one of its games once they're scraped; until then it shows the console's name. Start opens the menu.",
            "View modes: compact grid, large grid, list, hero carousel or bubbles, from the grid icon on the home screen.",
            "Card size, corner radius, artwork type, title and badge overlays: Settings › Appearance.",
            "Each platform can have its own layout: platform page › Display settings for this platform.",
        )
        Links(go, "Appearance" to Routes.settings("appearance"))
    }
    Tip("Organizing") {
        Bullets(
            "Favorites: press Y on a game or use Favorite on its page. They appear under Favorites in the sidebar.",
            "Collections: on a game's page tap Collections to add it to one or create a new one.",
            "Hide games or whole platforms to keep them off your shelves without deleting them.",
            "Sort by title, recently played, recently added, most played, year, rating or platform with the sort icon.",
        )
    }
    Tip("Use Veil as your home screen") {
        Body("Settings › Controls › Use Veil as home screen, then choose Veil in Android's Home app picker.")
    }
}

@Composable
private fun Troubleshooting(go: (String) -> Unit) {
    Tip("The emulator opens but the game doesn't start") {
        Bullets(
            "Check the game launches when opened from inside the emulator itself (BIOS, keys or firmware missing?).",
            "RetroArch: make sure it has All files access and the core is downloaded.",
            "Try another emulator for that game: game page › Emulator.",
            "Still stuck? Edit the emulator's profile under Settings › Emulators; newer emulator versions sometimes change how they accept games.",
        )
    }
    Tip("\"No emulator installed\" or the wrong emulator opens") {
        Bullets(
            "Install the emulator, then Settings › Emulators › Re-detect installed emulators.",
            "Set the platform's Default emulator on its platform page.",
        )
    }
    Tip("A sync found no games") {
        Bullets(
            "Check the platform's File extensions include your files' extensions (e.g. .chd, .rvz).",
            "Make sure the files aren't in a skipped folder (bios, saves, media…) or matched by an ignore pattern.",
            "If the SD card was removed or access was revoked, re-add the folder on the platform page.",
        )
    }
    Tip("Scraping finds nothing or the wrong game") {
        Bullets(
            "In Settings › Scraper, providers showing Needs credentials are skipped.",
            "Rename unusual files to their official title, or fix the title with Edit info, then re-scrape.",
            "ScreenScraper may have hit today's quota; the other providers keep going.",
        )
    }
    Tip("Back up your setup") {
        Body(
            "Settings › Backup & configs exports your platforms, games, favorites, play history, collections and " +
                "custom emulators to a file. Artwork and passwords aren't included."
        )
        Links(go, "Backup & configs" to Routes.settings("data"))
    }
}

// ---------------------------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------------------------

/**
 * A focusable card, so a controller can step through the tips card by card and the page scrolls to follow.
 */
@Composable
private fun Tip(title: String, icon: ImageVector? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .focusHighlight(shape, scaleOnFocus = false)
            .focusable()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon ?: Icons.Outlined.Lightbulb, null, Modifier.size(20.dp), tint = Veil.design.accentText)
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun Body(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

@Composable
private fun Steps(vararg steps: String) {
    steps.forEachIndexed { i, step ->
        Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(Veil.design.accentBrush),
                contentAlignment = Alignment.Center,
            ) {
                Text("${i + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = if (Veil.design.isDark) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(12.dp))
            Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun Bullets(vararg items: String) {
    items.forEach { item ->
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(Veil.design.accentText))
            Spacer(Modifier.width(12.dp))
            Text(item, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Keys(vararg rows: Pair<String, String>) {
    rows.forEach { (key, action) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.widthIn(min = 118.dp).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(key, style = MaterialTheme.typography.labelLarge, color = Veil.design.accentText)
            }
            Spacer(Modifier.width(12.dp))
            Text(action, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp).weight(1f))
        }
    }
}

@Composable
private fun Code(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(14.dp),
    )
}

/** Highlighted note with a turquoise (or amber, for warnings) edge. */
@Composable
private fun Callout(text: String, warning: Boolean = false) {
    val edge = if (warning) parseColor("#F0A040") else Veil.design.accentText
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).height(IntrinsicSize.Min).clip(shape)
            .background(edge.copy(alpha = 0.12f)).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(edge))
        Spacer(Modifier.width(12.dp))
        Icon(if (warning) Icons.Outlined.WarningAmber else Icons.Outlined.Lightbulb, null, Modifier.size(20.dp), tint = edge)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 12.dp).padding(end = 14.dp))
    }
}

/** Shortcut buttons that jump straight to the screen a tip talks about. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Links(go: (String) -> Unit, vararg links: Pair<String, String>) {
    FlowRow(
        Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        links.forEach { (label, route) ->
            FilledTonalButton(onClick = { go(route) }, modifier = Modifier.focusHighlight(CircleShape, false)) {
                Text(label)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(16.dp))
            }
        }
    }
}
