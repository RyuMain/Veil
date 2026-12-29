package com.example.veil.ui.settings

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.ScraperId
import com.example.veil.ui.common.SectionHeader
import com.example.veil.ui.common.SettingRow
import com.example.veil.ui.common.SwitchRow
import com.example.veil.ui.common.TextButton
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.delay

/**
 * Settings › Scraper.
 *
 * Providers are listed in priority order. Each row expands (tap / A) to reveal that provider's
 * credentials. Reorder by dragging the handle, or with a controller: focus the handle, press A to pick
 * the row up, move it with D-pad up/down, and press A again to drop it.
 */
@Composable
internal fun ScraperSection(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var cred by remember(s.credentials) { mutableStateOf(s.credentials) }
    var expanded by remember { mutableStateOf<ScraperId?>(null) }
    var pickPlatforms by remember { mutableStateOf(false) }

    SectionHeader("Scrape")
    SwitchRow("Auto-scrape new games", "Runs in the background after each sync", s.autoScrape, vm::setAutoScrape)
    SettingRow("Scrape selected platforms…", "Choose which consoles to scrape", Icons.Outlined.Checklist) { pickPlatforms = true }
    SettingRow("Scrape missing artwork (all platforms)", null, Icons.Outlined.AutoAwesome) { vm.scrapeAll(true) }
    SettingRow("Re-scrape entire library", "Overwrites existing metadata and art", Icons.Outlined.Refresh) { vm.scrapeAll(false) }

    SectionHeader("Providers")
    Text(
        "Top provider wins; the ones below fill in anything it's missing. Drag ☰ to reorder (controller: " +
            "select ☰, press A, move with the D-pad, press A to drop). Open a provider to enter its credentials.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )

    // Local copy of the order so dragging is smooth; persisted when a drag/move finishes.
    var order by remember(s.scraperPriority) { mutableStateOf(s.scraperPriority) }
    var draggingId by remember { mutableStateOf<ScraperId?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<ScraperId, Int>() }

    fun move(id: ScraperId, delta: Int): Boolean {
        val i = order.indexOf(id)
        val t = i + delta
        if (i < 0 || t !in order.indices) return false
        order = order.toMutableList().apply { add(t, removeAt(i)) }
        return true
    }

    Column {
        order.forEach { id ->
            key(id) {
                val isDragging = draggingId == id
                ProviderRow(
                    id = id,
                    rank = order.indexOf(id) + 1,
                    enabled = id !in s.disabledScrapers,
                    configured = isConfigured(id, cred),
                    expanded = expanded == id && !isDragging,
                    cred = cred,
                    onCred = { cred = it },
                    onSave = { vm.setCredentials(cred, id.label) },
                    onToggleExpanded = { expanded = if (expanded == id) null else id },
                    onEnabled = { vm.setScraperEnabled(id, it) },
                    onControllerMove = { delta -> move(id, delta).also { if (it) vm.setScraperOrder(order) } },
                    handleModifier = Modifier.pointerInput(id) {
                        detectDragGestures(
                            onDragStart = { draggingId = id; dragOffset = 0f; expanded = null },
                            onDragEnd = { draggingId = null; dragOffset = 0f; vm.setScraperOrder(order) },
                            onDragCancel = { draggingId = null; dragOffset = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                val i = order.indexOf(id)
                                // Swap with a neighbour once the row has travelled half of that neighbour's height.
                                val next = order.getOrNull(i + 1)
                                val prev = order.getOrNull(i - 1)
                                if (next != null && dragOffset > (heights[next] ?: 0) / 2f) {
                                    dragOffset -= heights[next] ?: 0
                                    move(id, 1)
                                } else if (prev != null && dragOffset < -(heights[prev] ?: 0) / 2f) {
                                    dragOffset += heights[prev] ?: 0
                                    move(id, -1)
                                }
                            },
                        )
                    },
                    modifier = Modifier
                        .onSizeChanged { heights[id] = it.height }
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffset else 0f
                            shadowElevation = if (isDragging) 16f else 0f
                        },
                )
            }
        }
    }

    SectionHeader("Preferred region & language")
    Chips(listOf("us", "eu", "jp", "wor"), s.preferredRegion, { it.uppercase() }, vm::setRegion)
    Spacer(Modifier.size(8.dp))
    Chips(listOf("en", "fr", "de", "es", "it", "pt", "ja"), s.language, { it.uppercase() }, vm::setLanguage)

    if (pickPlatforms) {
        PlatformPickerDialog(vm, onDismiss = { pickPlatforms = false })
    }
}

internal fun isConfigured(id: ScraperId, c: ScraperCredentials) = when (id) {
    ScraperId.SCREENSCRAPER -> c.ssDevId.isNotBlank() && c.ssDevPassword.isNotBlank()
    ScraperId.STEAMGRIDDB -> c.steamGridDbKey.isNotBlank()
    ScraperId.IGDB -> c.igdbClientId.isNotBlank() && c.igdbClientSecret.isNotBlank()
    ScraperId.THEGAMESDB -> c.tgdbKey.isNotBlank()
}

@Composable
private fun ProviderRow(
    id: ScraperId,
    rank: Int,
    enabled: Boolean,
    configured: Boolean,
    expanded: Boolean,
    cred: ScraperCredentials,
    onCred: (ScraperCredentials) -> Unit,
    onSave: () -> Unit,
    onToggleExpanded: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onControllerMove: (Int) -> Boolean,
    handleModifier: Modifier,
    modifier: Modifier,
) {
    val design = Veil.design
    val shape = MaterialTheme.shapes.medium
    var moving by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f))
            .then(if (moving) Modifier.border(2.dp, design.focusRing, shape) else Modifier)
    ) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Drag handle: touch-drag, or A to pick up / drop with D-pad up/down while held.
            Box(
                handleModifier
                    .padding(6.dp)
                    .size(44.dp)
                    .onFocusChanged { if (!it.isFocused) moving = false }
                    .onPreviewKeyEvent { e ->
                        if (!moving || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key.nativeKeyCode) {
                            KeyEvent.KEYCODE_DPAD_UP -> { onControllerMove(-1); true }
                            KeyEvent.KEYCODE_DPAD_DOWN -> { onControllerMove(1); true }
                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                            else -> false
                        }
                    }
                    .focusHighlight(CircleShape, scaleOnFocus = false)
                    .clip(CircleShape)
                    .clickable { moving = !moving },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.DragHandle, "Reorder ${id.label}",
                    tint = if (moving) design.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                Modifier
                    .weight(1f)
                    .focusHighlight(shape, scaleOnFocus = false)
                    .clip(shape)
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("$rank. ${id.label}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        when {
                            moving -> "Moving — D-pad up/down, A to drop"
                            !enabled -> "Disabled"
                            configured -> "Ready"
                            else -> "Needs credentials"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            moving -> design.accentText
                            enabled && !configured -> parseColor("#F0A040")
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (expanded) "Collapse" else "Expand")
            }
            Switch(enabled, onEnabled, modifier = Modifier.padding(start = 6.dp))
        }
        AnimatedVisibility(expanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                when (id) {
                    ScraperId.SCREENSCRAPER -> {
                        Hint(
                            "A free screenscraper.fr account raises your daily quota. Developer credentials are " +
                                "required by the API; enter them here if this build doesn't include them."
                        )
                        Field("Username", cred.ssUser) { onCred(cred.copy(ssUser = it)) }
                        Field("Password", cred.ssPassword, secret = true) { onCred(cred.copy(ssPassword = it)) }
                        Field("Developer ID", cred.ssDevId) { onCred(cred.copy(ssDevId = it)) }
                        Field("Developer password", cred.ssDevPassword, secret = true) { onCred(cred.copy(ssDevPassword = it)) }
                    }
                    ScraperId.STEAMGRIDDB -> {
                        Hint("Box art, heroes and logos. Get a free key at steamgriddb.com › Preferences › API.")
                        Field("API key", cred.steamGridDbKey, secret = true) { onCred(cred.copy(steamGridDbKey = it)) }
                    }
                    ScraperId.IGDB -> {
                        Hint("Uses a Twitch developer app (dev.twitch.tv › Your Console › Applications).")
                        Field("Twitch client ID", cred.igdbClientId) { onCred(cred.copy(igdbClientId = it)) }
                        Field("Twitch client secret", cred.igdbClientSecret, secret = true) { onCred(cred.copy(igdbClientSecret = it)) }
                    }
                    ScraperId.THEGAMESDB -> {
                        Hint("Request an API key on the TheGamesDB forums.")
                        Field("API key", cred.tgdbKey, secret = true) { onCred(cred.copy(tgdbKey = it)) }
                    }
                }
                SaveButton(onSave)
            }
        }
    }
}

/** Save with visible confirmation: the button briefly flips to "Saved ✓" (plus a snackbar from the VM). */
@Composable
private fun SaveButton(onSave: () -> Unit) {
    var savedAt by remember { mutableStateOf(0L) }
    LaunchedEffect(savedAt) {
        if (savedAt != 0L) { delay(2_000); savedAt = 0L }
    }
    val saved = savedAt != 0L
    Button(
        onClick = { onSave(); savedAt = System.currentTimeMillis() },
        modifier = Modifier.padding(top = 12.dp).focusHighlight(CircleShape),
    ) {
        if (saved) {
            Icon(Icons.Outlined.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Saved")
        } else {
            Text("Save credentials")
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Checkbox list of platforms that have games; only the checked ones are scraped. */
@Composable
private fun PlatformPickerDialog(vm: SettingsViewModel, onDismiss: () -> Unit) {
    val platforms by vm.platforms.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var missingOnly by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scrape platforms") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                if (platforms.isEmpty()) {
                    Text("No platforms with games yet.")
                } else {
                    val all = selected.size == platforms.size
                    PickRow(if (all) "Select none" else "Select all", all) {
                        selected = if (all) emptySet() else platforms.map { it.id }.toSet()
                    }
                    platforms.forEach { p ->
                        val checked = p.id in selected
                        PickRow("${p.name}  (${p.count})", checked) {
                            selected = if (checked) selected - p.id else selected + p.id
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    PickRow("Only games missing artwork", missingOnly) { missingOnly = !missingOnly }
                    if (!missingOnly) {
                        Text("Existing metadata and art for these platforms will be replaced.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.scrapePlatforms(selected.toList(), missingOnly); onDismiss() }, enabled = selected.isNotEmpty()) {
                Text(if (selected.isEmpty()) "Scrape" else "Scrape ${selected.size}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PickRow(label: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().focusHighlight(MaterialTheme.shapes.small, false).clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
