package com.example.veil.ui.platforms

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DisplaySettings
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.example.veil.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.data.launch.InstalledApp
import com.example.veil.ui.common.SectionHeader
import com.example.veil.ui.common.SettingRow
import com.example.veil.ui.common.SubScreen
import com.example.veil.ui.common.SwitchRow
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.theme.Veil

@Composable
private fun ColorDot(hex: String) {
    Box(Modifier.size(12.dp).clip(CircleShape).background(parseColor(hex)))
}

@Composable
fun AddPlatformScreen(onBack: () -> Unit, onCreated: (String) -> Unit) {
    val vm = veilViewModel { AddPlatformViewModel(it) }
    val entries by vm.entries.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    SubScreen("Add a platform", onBack) {
        item {
            OutlinedTextField(
                query, { query = it }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text("Search systems") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
        }
        val list = entries.filter {
            query.isBlank() || it.def.name.contains(query, true) || it.def.shortName.contains(query, true) ||
                it.def.manufacturer.contains(query, true)
        }
        items(list, key = { it.def.id }) { e ->
            SettingRow(
                title = e.def.name,
                subtitle = when {
                    e.added -> "Already added — open to manage"
                    e.def.isAndroid -> "Pick installed apps to show as games"
                    e.bestPlayer != null -> "Will launch with ${e.bestPlayer}"
                    else -> "No emulator installed yet · ${e.def.extensions.take(5).joinToString { ".$it" }}"
                },
                onClick = { vm.add(e.def, onCreated) },
                trailing = { ColorDot(e.def.color) },
            )
        }
    }
}

@Composable
fun ManagePlatformsScreen(onBack: () -> Unit, onEdit: (String) -> Unit, onAdd: () -> Unit, onBulk: () -> Unit) {
    val vm = veilViewModel { ManagePlatformsViewModel(it) }
    val platforms by vm.platforms.collectAsStateWithLifecycle()
    SubScreen("Platforms", onBack, actions = {
        IconButton(onClick = onAdd, modifier = Modifier.focusHighlight(CircleShape)) { Icon(Icons.Outlined.Add, "Add") }
    }) {
        item {
            SettingRow("Bulk import a ROM root folder", "Auto-match sub-folders like snes, psx, ps2 to platforms",
                Icons.Outlined.FolderOpen, onClick = onBulk)
            SectionHeader("Your platforms (order is used in the sidebar and L1/R1)")
        }
        itemsIndexed(platforms, key = { _, p -> p.id }) { i, p ->
            SettingRow(
                title = p.name, subtitle = "${p.count} games" + if (p.hidden) " · hidden" else "",
                trailing = {
                    Row {
                        IconButton(onClick = { vm.setHidden(p.id, !p.hidden) }, modifier = Modifier.focusHighlight(CircleShape)) {
                            Icon(if (p.hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, "Toggle visibility")
                        }
                        IconButton(onClick = { vm.move(p.id, -1) }, enabled = i > 0, modifier = Modifier.focusHighlight(CircleShape)) {
                            Icon(Icons.Outlined.KeyboardArrowUp, "Move up")
                        }
                        IconButton(onClick = { vm.move(p.id, 1) }, enabled = i < platforms.lastIndex, modifier = Modifier.focusHighlight(CircleShape)) {
                            Icon(Icons.Outlined.KeyboardArrowDown, "Move down")
                        }
                    }
                },
                onClick = { onEdit(p.id) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlatformEditScreen(
    platformId: String,
    onBack: () -> Unit,
    onDisplay: (String) -> Unit,
    onPlayers: () -> Unit,
    /** Opened from the home screen's Android entry: show the app picker right away, and return home after. */
    pickApps: Boolean = false,
) {
    val vm = veilViewModel(key = "platform-$platformId") { PlatformEditViewModel(it, platformId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(Unit) { if (pickApps) vm.loadApps() }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::addFolder) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::addGame) }

    val p = state.platform
    SubScreen(p?.name ?: "Platform", onBack, snackbar) {
        if (p == null) return@SubScreen
        item {
            var name by remember(p.id) { mutableStateOf(p.name) }
            OutlinedTextField(
                name, { name = it; vm.setName(it) }, label = { Text("Display name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("${state.gameCount} games", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
        }

        if (p.isAndroid) {
            item {
                SectionHeader("Android games")
                SettingRow("Add installed apps", "Pick which apps appear as games", Icons.Outlined.Add, onClick = vm::loadApps)
                SettingRow("Scrape artwork", "Uses SteamGridDB / IGDB", Icons.Outlined.AutoAwesome, onClick = { vm.scrape(false) })
            }
        } else {
            item {
                SectionHeader("Default emulator")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.players.forEach { pl ->
                        FilterChip(
                            selected = p.defaultPlayerId == pl.id,
                            onClick = { vm.setDefaultPlayer(pl.id) },
                            label = { Text(if (pl.isAvailable) pl.name else "${pl.name} · not installed") },
                            modifier = Modifier.focusHighlight(MaterialTheme.shapes.small, false),
                        )
                    }
                }
                TextButton(onClick = onPlayers, modifier = Modifier.focusHighlight(CircleShape, false)) { Text("Add a custom emulator…") }
                val selected = state.players.firstOrNull { it.id == p.defaultPlayerId }
                selected?.definition?.notes?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selected?.definition?.cores?.isNotEmpty() == true) {
                    var core by remember(p.id) { mutableStateOf(p.coreOverride.orEmpty()) }
                    OutlinedTextField(
                        core, { core = it; vm.setCore(it) },
                        label = { Text("RetroArch core override") },
                        placeholder = { Text(selected.definition.cores[p.catalogId] ?: "e.g. snes9x") },
                        supportingText = { Text("Core name without _libretro_android.so. Leave blank for the default.") },
                        singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
            item {
                SectionHeader("ROM folders")
                if (state.folders.isEmpty()) {
                    Text("No folders yet. Add one or more folders — internal storage and SD cards both work.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp))
                }
            }
            items(state.folders, key = { it.id }) { f ->
                SettingRow(
                    f.label,
                    f.lastSyncedAt?.let { "Last synced " + android.text.format.DateUtils.getRelativeTimeSpanString(it) } ?: "Not synced yet",
                    Icons.Outlined.FolderOpen,
                    trailing = {
                        IconButton(onClick = { vm.removeFolder(f) }, modifier = Modifier.focusHighlight(CircleShape)) {
                            Icon(Icons.Outlined.Delete, "Remove folder")
                        }
                    },
                )
            }
            item {
                SettingRow("Add folder", null, Icons.Outlined.Add, onClick = { folderPicker.launch(null) })
                SettingRow("Sync now", "Find new and removed ROMs", Icons.Outlined.Sync, onClick = vm::sync)
                SettingRow("Add a single game file", null, Icons.Outlined.InsertDriveFile, onClick = { filePicker.launch(arrayOf("*/*")) })
                SectionHeader("Scraping")
                SettingRow("Scrape missing artwork", null, Icons.Outlined.AutoAwesome, onClick = { vm.scrape(false) })
                SettingRow("Re-scrape everything", "Overwrites metadata (renamed titles are kept)", Icons.Outlined.Refresh, onClick = { vm.scrape(true) })
            }
            item {
                SectionHeader("Scanning")
                SwitchRow("Scan sub-folders", null, p.recursive, vm::setRecursive)
                var ext by remember(p.id) { mutableStateOf(p.extensions.joinToString(", ")) }
                OutlinedTextField(ext, { ext = it; vm.setExtensions(it) }, label = { Text("File extensions") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                var ignore by remember(p.id) { mutableStateOf(p.ignorePatterns.joinToString(", ")) }
                OutlinedTextField(ignore, { ignore = it; vm.setIgnore(it) }, label = { Text("Ignore patterns") },
                    supportingText = { Text("Comma separated, * wildcards, e.g. *(Beta)*, homebrew. bios/saves/states are always skipped.") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
        item {
            SectionHeader("Appearance")
            SettingRow(
                "Display settings for this platform",
                if (p.display == null) "Using global settings" else "Custom settings active",
                Icons.Outlined.DisplaySettings, onClick = { onDisplay(p.id) },
            )
            if (p.display != null) SettingRow("Reset to global display settings", onClick = vm::clearDisplayOverride)
            SwitchRow("Hide this platform", "Its games are hidden from All Games and search", p.hidden, vm::setHidden)
            SettingRow("Remove platform", "Removes the platform and its games from Veil (files are untouched)",
                Icons.Outlined.Delete, onClick = { confirmDelete = true })
        }
    }

    apps?.let { list ->
        AppPickerDialog(
            list,
            onDismiss = { vm.dismissApps(); if (pickApps) onBack() },
            onConfirm = { vm.addApps(it); if (pickApps) onBack() },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove ${p?.name}?") },
            text = { Text("Your ROM files are not touched.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AppPickerDialog(apps: List<InstalledApp>, onDismiss: () -> Unit, onConfirm: (List<InstalledApp>) -> Unit) {
    // Apps that declare themselves as games are pre-selected.
    var selected by remember(apps) { mutableStateOf(apps.filter { it.isGame }.map { it.packageName }.toSet()) }
    var showAll by remember { mutableStateOf(false) }
    val shown = if (showAll) apps else apps.sortedByDescending { it.isGame }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Android games") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Games first" else "Alphabetical") }
                }
                items(shown, key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Row(
                        Modifier.fillMaxWidth().focusHighlight(MaterialTheme.shapes.small, false)
                            .clickable { selected = if (checked) selected - app.packageName else selected + app.packageName }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked, null)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(app.label)
                            if (app.isGame) Text("Game", style = MaterialTheme.typography.labelSmall, color = Veil.design.accentText)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(apps.filter { it.packageName in selected }) }, enabled = selected.isNotEmpty()) {
                Text("Add ${selected.size}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun BulkImportScreen(onBack: () -> Unit) {
    val vm = veilViewModel { BulkImportViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::pick) }
    SubScreen("Bulk import", onBack) {
        item {
            Text(
                "Pick the folder that contains one sub-folder per system (e.g. Roms/snes, Roms/psx). " +
                    "Matching platforms are created with their default emulator and synced.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            SettingRow("Choose ROM root folder", null, Icons.Outlined.FolderOpen, onClick = { picker.launch(null) })
            if (state.analyzing) CircularProgressIndicator(Modifier.padding(16.dp))
        }
        itemsIndexed(state.matches) { i, m ->
            SettingRow(
                m.folderName,
                m.platform?.let { "→ ${it.name}" } ?: "Not recognized — add it manually from Add platform",
                trailing = { if (m.platform != null) Checkbox(i in state.accepted, null) },
                onClick = if (m.platform != null) ({ vm.toggle(i) }) else null,
            )
        }
        if (state.matches.isNotEmpty()) {
            item {
                Button(
                    onClick = { vm.import(onBack) }, enabled = state.accepted.isNotEmpty(),
                    modifier = Modifier.padding(top = 16.dp).focusHighlight(CircleShape),
                ) { Text("Import ${state.accepted.size} folders") }
            }
        }
    }
}
