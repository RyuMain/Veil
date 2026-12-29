package com.example.veil.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.example.veil.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.BuildConfig
import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.AspectMode
import com.example.veil.domain.model.SidebarMode
import com.example.veil.domain.model.SortOrder
import com.example.veil.domain.model.ViewMode
import com.example.veil.ui.common.DebugFlags
import com.example.veil.ui.common.SectionHeader
import com.example.veil.ui.common.SectionSpec
import com.example.veil.ui.common.SectionedScreen
import com.example.veil.ui.common.SettingRow
import com.example.veil.ui.common.SubScreen
import com.example.veil.ui.common.SwitchRow
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.shell.Routes
import com.example.veil.ui.theme.Veil

/** The sections of the all-in-one settings menu. [key] is used in `settings?section=<key>` deep links. */
enum class SettingsSection(val key: String, val title: String, val subtitle: String, val icon: ImageVector) {
    LIBRARY("library", "Library", "Platforms, ROM folders, collections", Icons.Outlined.ViewModule),
    APPEARANCE("appearance", "Appearance", "Theme, layout, cards & sidebar", Icons.Outlined.Palette),
    CONTROLS("controls", "Controls", "Buttons, shortcuts & home screen", Icons.Outlined.Gamepad),
    EMULATORS("emulators", "Emulators", "Detected players & custom launch profiles", Icons.Outlined.SportsEsports),
    SCRAPING("scraping", "Scraper", "Providers, credentials & what to scrape", Icons.Outlined.AutoAwesome),
    DATA("data", "Backup & configs", "Export, restore and share", Icons.Outlined.Backup),
    ABOUT("about", "About", "Version & info", Icons.Outlined.Info);

    val spec get() = SectionSpec(key, title, subtitle, icon)

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key }
    }
}

@Composable
private fun rememberSettingsVm(snackbar: SnackbarHostState): SettingsViewModel {
    val vm = veilViewModel(key = "settings") { SettingsViewModel(it) }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    return vm
}

/** The one place to configure everything; layout is the shared [SectionedScreen]. */
@Composable
fun SettingsHub(initialSection: String?, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val vm = rememberSettingsVm(snackbar)
    SectionedScreen(
        title = "Settings",
        sections = SettingsSection.entries.map { it.spec },
        initialKey = initialSection,
        onBack = onBack,
        snackbar = snackbar,
    ) { spec ->
        when (SettingsSection.fromKey(spec.key)) {
            SettingsSection.LIBRARY -> LibrarySection(vm, onNavigate)
            SettingsSection.APPEARANCE -> AppearanceSection(vm)
            SettingsSection.CONTROLS -> ControlsSection(vm)
            SettingsSection.EMULATORS -> EmulatorsSection(vm) { onNavigate(Routes.editPlayer(it)) }
            SettingsSection.SCRAPING -> ScraperSection(vm)
            SettingsSection.DATA -> DataSection(vm)
            SettingsSection.ABOUT, null -> AboutSection()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Sections
// ---------------------------------------------------------------------------------------------

@Composable
private fun LibrarySection(vm: SettingsViewModel, onNavigate: (String) -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    SectionHeader("Platforms")
    SettingRow("Manage platforms", "Reorder, hide, set emulators, ROM folders and scanning", Icons.Outlined.ViewModule) {
        onNavigate(Routes.MANAGE_PLATFORMS)
    }
    SettingRow("Add a platform", null, Icons.Outlined.Add) { onNavigate(Routes.ADD_PLATFORM) }
    SettingRow("Bulk import ROM root", "Auto-match sub-folders like snes, psx, ps2 to platforms", Icons.Outlined.CreateNewFolder) {
        onNavigate(Routes.BULK_IMPORT)
    }
    SettingRow("Sync all folders", "Find new and removed ROMs everywhere", Icons.Outlined.Sync, onClick = vm::syncAll)
    SectionHeader("Collections")
    CollectionsContent()
    SectionHeader("Visibility")
    SwitchRow("Show hidden games", "Hidden games and platforms appear in the browser again", s.showHiddenGames, vm::setShowHidden)
    val removed by vm.excludedCount.collectAsStateWithLifecycle()
    if (removed > 0) {
        SettingRow(
            "Restore removed games", "$removed deleted game${if (removed == 1) "" else "s"} will be re-added on the next sync",
            Icons.Outlined.Refresh, onClick = vm::restoreExcluded,
        )
    }
}

@Composable
private fun AppearanceSection(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    SectionHeader("Theme")
    ThemeCards(s.theme, vm::setTheme)
    SectionHeader("Sidebar")
    SwitchRow(
        "Always show navigation rail", "Off keeps the sidebar fully hidden until you open it",
        s.sidebarMode == SidebarMode.RAIL,
    ) { vm.setSidebar(if (it) SidebarMode.RAIL else SidebarMode.HIDDEN) }
    Text(
        "Layout settings below apply to every platform. Individual platforms can override them from their platform settings.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp),
    )
    DisplayContent(platformId = null)
}

@Composable
private fun ControlsSection(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val home by vm.homeEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SectionHeader("Buttons")
    SwitchRow("Swap A / B", "For Nintendo-style layouts where the right face button confirms", s.swapConfirmButtons, vm::setSwap)
    SectionHeader("Shortcuts")
    listOf(
        "A" to "Open the selected game's page",
        "B" to "Back / close",
        "X" to "Play the selected game right away",
        "Y" to "Toggle favorite",
        "L1 / R1" to "Previous / next platform",
        "Start" to "Open the sidebar",
        "Select" to "Search",
    ).forEach { (button, action) -> SettingRow(action, null, trailing = { Text(button, style = MaterialTheme.typography.labelLarge, color = Veil.design.accentText) }) }
    SectionHeader("Home screen")
    SwitchRow("Use Veil as home screen", "Adds Veil to Android's Home app picker", home) { enabled ->
        vm.setHomeLauncher(enabled)
        if (enabled) runCatching {
            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Composable
private fun EmulatorsSection(vm: SettingsViewModel, onEdit: (String) -> Unit) {
    val pvm = veilViewModel { PlayersViewModel(it) }
    val players by pvm.players.collectAsStateWithLifecycle()
    SectionHeader("Manage")
    SettingRow("Add a custom emulator", "Any app that can open a file via an Intent", Icons.Outlined.Add) { onEdit("new") }
    SettingRow("Re-detect installed emulators", "Also fills in missing platform defaults", Icons.Outlined.Refresh, onClick = vm::rescanEmulators)
    SectionHeader("Profiles")
    players.forEach { p ->
        SettingRow(
            p.name + if (p.definition.custom) "  · custom" else "",
            when {
                p.installedPackage != null -> "Installed · ${p.installedPackage}"
                p.definition.packages.isEmpty() -> "Always available"
                else -> "Not installed · ${p.definition.packages.first()}"
            },
            if (p.installedPackage != null) Icons.Outlined.CheckCircle else Icons.Outlined.SportsEsports,
            trailing = { Icon(Icons.Outlined.Edit, "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            onClick = { onEdit(p.id) },
        )
    }
}

@Composable
private fun DataSection(vm: SettingsViewModel) {
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::export) }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::import) }
    val exportConfig = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportConfig) }
    val importConfig = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importConfig) }
    SectionHeader("Library backup")
    Text(
        "Includes platforms, folders, games, favorites, play history, collections, custom emulators and settings. " +
            "Artwork and passwords are not included.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SettingRow("Export library backup", null, Icons.Outlined.Upload) { exportBackup.launch("veil-backup.json") }
    SettingRow("Restore library backup", "Merges with your current library", Icons.Outlined.Download) {
        importBackup.launch(arrayOf("application/json", "*/*"))
    }
    SectionHeader("Shareable configs")
    Text(
        "Platform definitions and custom emulator profiles as JSON — share them or import ones made by others.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SettingRow("Export platform & emulator config", null, Icons.Outlined.Upload) { exportConfig.launch("veil-config.json") }
    SettingRow("Import platform / emulator definitions", null, Icons.Outlined.Download) {
        importConfig.launch(arrayOf("application/json", "*/*"))
    }
}

@Composable
private fun AboutSection() {
    SectionHeader("Veil")
    SettingRow("Version", BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")", Icons.Outlined.Info)
    Text(
        "Veil is a frontend: it organizes your games and launches them in emulators you install separately. " +
            "Artwork and metadata come from ScreenScraper, SteamGridDB, IGDB and TheGamesDB.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
    if (BuildConfig.DEBUG) {
        val context = LocalContext.current
        val galleryPreview by DebugFlags.galleryPreview(context).collectAsStateWithLifecycle()
        SectionHeader("Developer (debug builds only)")
        SwitchRow(
            "Preview every Gallery console",
            "Show a card for every supported console in the Gallery theme, even ones with no games",
            galleryPreview,
        ) { DebugFlags.setGalleryPreview(context, it) }
    }
}

// ---------------------------------------------------------------------------------------------
// Reusable content blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun CollectionsContent() {
    val vm = veilViewModel { CollectionsViewModel(it) }
    val collections by vm.collections.collectAsStateWithLifecycle()
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<Pair<Long, String>?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(newName, { newName = it }, label = { Text("New collection") }, singleLine = true, modifier = Modifier.weight(1f))
        Spacer(Modifier.size(8.dp))
        Button(onClick = { vm.create(newName); newName = "" }, enabled = newName.isNotBlank(),
            modifier = Modifier.padding(top = 8.dp).focusHighlight(CircleShape)) { Text("Create") }
    }
    Text(
        "Add games to collections from their details sheet (press X or long-press a game).",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
    collections.forEach { c ->
        SettingRow(c.name, "${c.count} games", Icons.Outlined.CollectionsBookmark, trailing = {
            Row {
                IconButton(onClick = { renaming = c.id to c.name }, modifier = Modifier.focusHighlight(CircleShape)) { Icon(Icons.Outlined.Edit, "Rename") }
                IconButton(onClick = { vm.delete(c.id) }, modifier = Modifier.focusHighlight(CircleShape)) { Icon(Icons.Outlined.Delete, "Delete") }
            }
        })
    }
    renaming?.let { (id, current) ->
        var text by remember(id) { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename collection") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.rename(id, text); renaming = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
}

/** Display controls; global when [platformId] is null, otherwise that platform's override. */
@Composable
fun DisplayContent(platformId: String?) {
    val vm = veilViewModel(key = "display-$platformId") { DisplaySettingsViewModel(it, platformId) }
    val d by vm.display.collectAsStateWithLifecycle()
    SectionHeader("View mode")
    Chips(ViewMode.entries, d.viewMode, { it.label }) { m -> vm.update { it.copy(viewMode = m) } }
    SectionHeader("Artwork shown on cards")
    Chips(ArtType.entries, d.artType, { it.label }) { a -> vm.update { it.copy(artType = a) } }
    SectionHeader("Aspect ratio")
    Chips(AspectMode.entries, d.aspect, { it.label }) { a -> vm.update { it.copy(aspect = a) } }
    SectionHeader("Sort")
    Chips(SortOrder.entries, d.sort, { it.label }) { o -> vm.update { it.copy(sort = o) } }
    SectionHeader("Card size  ·  ${"%.0f".format(d.cardScale * 100)}%")
    Slider(d.cardScale, { v -> vm.update { it.copy(cardScale = v) } }, valueRange = 0.6f..1.8f, steps = 11,
        modifier = Modifier.focusHighlight(MaterialTheme.shapes.small, false))
    SectionHeader("Corner radius  ·  ${d.cornerRadius} dp")
    Slider(d.cornerRadius.toFloat(), { v -> vm.update { it.copy(cornerRadius = v.toInt()) } }, valueRange = 0f..32f, steps = 15,
        modifier = Modifier.focusHighlight(MaterialTheme.shapes.small, false))
    SectionHeader("Overlays")
    SwitchRow("Show titles", null, d.showTitle) { b -> vm.update { it.copy(showTitle = b) } }
    SwitchRow("Platform badge", null, d.showPlatformBadge) { b -> vm.update { it.copy(showPlatformBadge = b) } }
    SwitchRow("Metadata overlay", "Year and genre on the art", d.showMetadata) { b -> vm.update { it.copy(showMetadata = b) } }
    SwitchRow("Drop shadows", null, d.shadow) { b -> vm.update { it.copy(shadow = b) } }
    SwitchRow("Platform bar", "Quick platform chips above the shelf", d.showPlatformBar) { b -> vm.update { it.copy(showPlatformBar = b) } }
}

/** Per-platform display override screen (opened from a platform's settings). */
@Composable
fun DisplaySettingsScreen(platformId: String?, onBack: () -> Unit) {
    val vm = veilViewModel(key = "display-$platformId") { DisplaySettingsViewModel(it, platformId) }
    val platform by vm.platform.collectAsStateWithLifecycle()
    SubScreen(if (platformId == null) "Display & layout" else "Display · ${platform?.shortName ?: ""}", onBack) {
        item {
            if (platformId != null) {
                Text("These settings apply only to this platform's shelf.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column { DisplayContent(platformId) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> Chips(values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { v ->
            FilterChip(selected = v == selected, onClick = { onSelect(v) }, label = { Text(label(v)) },
                modifier = Modifier.focusHighlight(MaterialTheme.shapes.small, false))
        }
    }
}
