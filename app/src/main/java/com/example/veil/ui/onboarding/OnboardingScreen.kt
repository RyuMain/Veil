package com.example.veil.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.example.veil.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.settings.ThemeCards
import com.example.veil.ui.theme.Veil

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val vm = veilViewModel { OnboardingViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(state.step) { runCatching { primaryFocus.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Veil.design.background).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp)) {
            // Step dots
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OnboardingStep.entries.forEach { s ->
                    Box(
                        Modifier.padding(4.dp).height(6.dp).width(if (s == state.step) 28.dp else 6.dp).clip(CircleShape)
                            .background(if (s.ordinal <= state.step.ordinal) Veil.design.accentText else MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
            AnimatedContent(
                state.step,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    slideInHorizontally { it * dir / 3 } togetherWith slideOutHorizontally { -it * dir / 3 }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "step",
            ) { step ->
                when (step) {
                    OnboardingStep.WELCOME -> Welcome(primaryFocus, onStart = vm::next, onQuick = vm::quickSetup, onSkip = { vm.skip(onFinished) })
                    OnboardingStep.EMULATORS -> Emulators(state)
                    OnboardingStep.SYSTEMS -> Systems(state, vm::toggle, vm::setSearch)
                    OnboardingStep.FOLDERS -> Folders(state, vm::pickRoot, vm::toggleFolder)
                    OnboardingStep.THEME -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
                        Title("Pick a look", "You can switch any time from the sidebar.")
                        ThemeCards(state.theme, vm::setTheme)
                    }
                }
            }
            if (state.step != OnboardingStep.WELCOME) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = vm::back, modifier = Modifier.focusHighlight(CircleShape, false)) { Text("Back") }
                    Spacer(Modifier.weight(1f))
                    Text("${state.selected.size} systems selected", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(16.dp))
                    if (state.step == OnboardingStep.THEME) {
                        Button(
                            onClick = { vm.finish(onFinished) }, enabled = !state.finishing,
                            modifier = Modifier.focusRequester(primaryFocus).focusHighlight(CircleShape),
                        ) { Text("Finish setup") }
                    } else {
                        Button(onClick = vm::next, modifier = Modifier.focusRequester(primaryFocus).focusHighlight(CircleShape)) {
                            Text("Continue")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun Welcome(focus: FocusRequester, onStart: () -> Unit, onQuick: () -> Unit, onSkip: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(96.dp).clip(CircleShape).background(Veil.design.accentText.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.SportsEsports, null, Modifier.size(52.dp), tint = Veil.design.accentText) }
        Spacer(Modifier.height(24.dp))
        Text("Welcome to Veil", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Your games, front and center. Veil organizes your ROMs and launches them in the emulators you already have.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 520.dp),
        )
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onQuick, modifier = Modifier.focusRequester(focus).focusHighlight(CircleShape)) { Text("Quick setup") }
            FilledTonalButton(onClick = onStart, modifier = Modifier.focusHighlight(CircleShape)) { Text("Choose systems myself") }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onSkip, modifier = Modifier.focusHighlight(CircleShape, false)) { Text("Skip for now") }
    }
}

@Composable
private fun Emulators(state: OnboardingState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
        Title(
            if (state.detected.isEmpty()) "No emulators found yet" else "Found ${state.detected.size} emulators",
            "Veil launches games in apps you already have. Install more any time — they're detected automatically.",
        )
        if (state.detected.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.HelpOutline, null)
                Spacer(Modifier.width(10.dp))
                Text("You can still set up your systems now and install emulators later.")
            }
        }
        state.detected.forEach { p ->
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    val systems = state.catalog.filter { p.definition.supports(it.id) && "*" !in p.definition.platforms }
                        .joinToString(", ") { it.shortName }
                    Text(systems.ifBlank { p.installedPackage.orEmpty() }, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun Systems(state: OnboardingState, onToggle: (String) -> Unit, onSearch: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        Title("Which systems do you play?", "Systems with an installed emulator are pre-selected.")
        OutlinedTextField(
            state.search, onSearch, leadingIcon = { Icon(Icons.Outlined.Search, null) },
            placeholder = { Text("Search systems") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        val list = state.catalog.filter {
            state.search.isBlank() || it.name.contains(state.search, true) || it.shortName.contains(state.search, true) ||
                it.manufacturer.contains(state.search, true)
        }
        LazyVerticalGrid(GridCells.Adaptive(260.dp), Modifier.weight(1f)) {
            items(list, key = { it.id }) { p ->
                val selected = p.id in state.selected
                Row(
                    Modifier.padding(4.dp).fillMaxWidth()
                        .focusHighlight(MaterialTheme.shapes.medium, false)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { onToggle(p.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(parseColor(p.color)))
                    Spacer(Modifier.width(12.dp))
                    // Names only — systems with an installed emulator are already pre-checked.
                    Text(
                        p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    )
                    Checkbox(selected, onCheckedChange = null)
                }
            }
        }
    }
}

@Composable
private fun Folders(
    state: OnboardingState,
    onPick: (android.net.Uri) -> Unit,
    onToggleFolder: (com.example.veil.domain.usecase.FolderMatch) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(onPick) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
        Title(
            "Where are your ROMs?",
            "Pick your ROM root folder (e.g. \"Roms\" with snes, psx, ps2… inside). Veil matches sub-folders to systems automatically. Optional — you can add folders per platform later.",
        )
        FilledTonalButton(onClick = { picker.launch(null) }, modifier = Modifier.focusHighlight(CircleShape)) {
            Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Choose ROM root folder")
        }
        Spacer(Modifier.height(16.dp))
        if (state.analyzing) CircularProgressIndicator()
        val matched = state.rootMatches.filter { it.platform != null }
        val unmatched = state.rootMatches.filter { it.platform == null }
        if (matched.isNotEmpty()) {
            val chosen = matched.count { it.folderUri.toString() !in state.skippedFolders }
            Text("Found ${matched.size} console folders  ·  $chosen will be imported", style = MaterialTheme.typography.titleSmall,
                color = Veil.design.accentText)
            Text("Uncheck any console you don't want to import.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            matched.forEach { m ->
                val checked = m.folderUri.toString() !in state.skippedFolders
                Row(
                    Modifier.padding(vertical = 3.dp).fillMaxWidth()
                        .focusHighlight(MaterialTheme.shapes.medium, false)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { onToggleFolder(m) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(parseColor(m.platform?.color ?: "")))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.platform?.name.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Folder: ${m.folderName}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Checkbox(checked, onCheckedChange = null)
                }
            }
        }
        if (unmatched.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Not recognized (assign later in platform settings): " + unmatched.joinToString { it.folderName },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
