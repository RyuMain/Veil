package com.example.veil.ui.detail

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.data.db.GameEntity
import com.example.veil.data.repo.art
import com.example.veil.data.scan.SafPaths
import com.example.veil.domain.model.ArtType
import com.example.veil.ui.common.GameArt
import com.example.veil.ui.common.TextButton
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.common.veilViewModel
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.example.veil.ui.library.MinimalRow
import com.example.veil.ui.library.MinimalItemStyle
import com.example.veil.ui.library.CornerButton
import com.example.veil.domain.model.HomeStyle

private enum class GameDialog { NONE, INFO, ARTWORK, EMULATOR, COLLECTIONS, DELETE }

/**
 * The page shown when a game is selected: inflated box art, key info, and every per-game action.
 * Play is focused first so A → A still launches quickly from the shelf.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameDetailScreen(gameId: Long, onBack: () -> Unit) {
    val vm = veilViewModel(key = "game-$gameId") { GameDetailViewModel(it, gameId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val design = Veil.design
    var dialog by rememberSaveable { mutableStateOf(GameDialog.NONE) }
    var pendingArt by rememberSaveable { mutableStateOf(ArtType.BOX) }
    val artPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.setArt(pendingArt, uri)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.changeFile(uri)
    }
    val playFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val game = state.game
    val platform = state.platform
    LaunchedEffect(game?.id) { if (game != null) { delay(100); runCatching { playFocus.requestFocus() } } }

    Box(Modifier.fillMaxSize().background(design.background)) {
        if (game == null) return@Box
        val tint = parseColor(platform?.color ?: "")

        if (design.homeStyle == HomeStyle.MINIMAL) {
            MinimalGamePage(
                game, platform?.name, state.effectivePlayerName, playFocus, vm, onBack,
                onChangeFile = { filePicker.launch(arrayOf("*/*")) },
            ) { dialog = it }
        } else {
            // Soft backdrop from the game's own art.
            GameArt(
                game.hero ?: game.screenshot ?: game.boxArt, game.title, tint,
                Modifier.fillMaxSize().graphicsLayer { alpha = 0.28f }
                    .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(28.dp) else Modifier),
                showPlaceholderTitle = false,
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.92f)))
                )
            )

            BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                val wide = maxWidth >= 700.dp
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.focusHighlight(CircleShape)) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                        }
                        Text(
                            platform?.name.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (wide) {
                        Row(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, bottom = 20.dp)) {
                            BoxArt(game, platform?.boxAspect ?: 0.72f, tint, Modifier.fillMaxHeight().widthIn(max = 420.dp))
                            Spacer(Modifier.width(32.dp))
                            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                                Info(game, platform?.name, state.effectivePlayerName, playFocus, vm) { dialog = it }
                                FileRow(game) { filePicker.launch(arrayOf("*/*")) }
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BoxArt(game, platform?.boxAspect ?: 0.72f, tint, Modifier.heightIn(max = 340.dp))
                            Spacer(Modifier.height(20.dp))
                            Column(Modifier.fillMaxWidth()) {
                                Info(game, platform?.name, state.effectivePlayerName, playFocus, vm) { dialog = it }
                                FileRow(game) { filePicker.launch(arrayOf("*/*")) }
                                Spacer(Modifier.height(24.dp))
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))

        when (dialog) {
            GameDialog.INFO -> EditInfoDialog(game, onDismiss = { dialog = GameDialog.NONE }) { t, d, g, y, dev, pub, pl ->
                vm.updateMetadata(t, d, g, y, dev, pub, pl); dialog = GameDialog.NONE
            }
            GameDialog.ARTWORK -> ArtworkDialog(
                game, tint,
                onChoose = { pendingArt = it; artPicker.launch(arrayOf("image/*")) },
                onClear = vm::clearArt,
                onRescrape = { vm.rescrape(); dialog = GameDialog.NONE },
                onDismiss = { dialog = GameDialog.NONE },
            )
            GameDialog.EMULATOR -> AlertDialog(
                onDismissRequest = { dialog = GameDialog.NONE },
                title = { Text("Launch with") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ChoiceRow("Platform default", game.playerOverrideId == null) { vm.setPlayer(null) }
                        state.players.forEach { p ->
                            ChoiceRow(
                                if (p.isAvailable) p.name else "${p.name} (not installed)",
                                game.playerOverrideId == p.id, enabled = p.isAvailable,
                            ) { vm.setPlayer(p.id) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { dialog = GameDialog.NONE }) { Text("Done") } },
            )
            GameDialog.COLLECTIONS -> {
                var newName by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { dialog = GameDialog.NONE },
                    title = { Text("Collections") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            state.collections.forEach { c ->
                                val member = c.id in state.memberOf
                                Row(
                                    Modifier.fillMaxWidth().focusHighlight(MaterialTheme.shapes.small, false)
                                        .clickable { vm.toggleCollection(c.id, !member) }.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) { Checkbox(member, null); Spacer(Modifier.width(8.dp)); Text(c.name) }
                            }
                            OutlinedTextField(newName, { newName = it }, label = { Text("New collection") }, singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (newName.isNotBlank()) vm.createCollectionAndAdd(newName)
                            dialog = GameDialog.NONE
                        }) { Text(if (newName.isNotBlank()) "Create & add" else "Done") }
                    },
                )
            }
            GameDialog.DELETE -> AlertDialog(
                onDismissRequest = { dialog = GameDialog.NONE },
                title = { Text("Delete ${game.title}?") },
                text = {
                    Text(
                        "Removes the game from your Veil library. It won't come back when its folder is synced " +
                            "(you can restore removed games in Settings › Library). The ROM file itself is not deleted."
                    )
                },
                confirmButton = { TextButton(onClick = { dialog = GameDialog.NONE; vm.remove(onBack) }) { Text("Delete") } },
                dismissButton = { TextButton(onClick = { dialog = GameDialog.NONE }) { Text("Cancel") } },
            )
            GameDialog.NONE -> Unit
        }
    }
}

/**
 * The Minimal theme's game page: text only, on black. Title and a dim info line, then every action as a plain
 * text row (the highlighted one sits in a white pill), and the description. Play is focused first.
 */
@Composable
private fun MinimalGamePage(
    game: GameEntity,
    platformName: String?,
    playerName: String?,
    playFocus: FocusRequester,
    vm: GameDetailViewModel,
    onBack: () -> Unit,
    onChangeFile: () -> Unit,
    openDialog: (GameDialog) -> Unit,
) {
    val dim = Color.White.copy(alpha = 0.55f)
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val wide = maxWidth >= 700.dp
        val actions: @Composable () -> Unit = {
            MinimalRow("Play", focusRequester = playFocus, onClick = vm::play)
            MinimalRow(if (game.favorite) "Remove from favorites" else "Add to favorites", onClick = vm::toggleFavorite)
            MinimalRow("Edit info") { openDialog(GameDialog.INFO) }
            MinimalRow("Edit artwork") { openDialog(GameDialog.ARTWORK) }
            MinimalRow("Emulator") { openDialog(GameDialog.EMULATOR) }
            MinimalRow("Collections") { openDialog(GameDialog.COLLECTIONS) }
            MinimalRow("Change file", onClick = onChangeFile)
            MinimalRow(if (game.hidden) "Unhide" else "Hide") { vm.setHidden(!game.hidden) }
            MinimalRow("Delete") { openDialog(GameDialog.DELETE) }
        }
        val details: @Composable () -> Unit = {
            playerName?.let { Text("Launches with $it", style = MaterialTheme.typography.bodyMedium, color = dim) }
            game.description?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 12.dp))
            }
            Text(game.fileName, style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis, modifier = Modifier.padding(top = 12.dp))
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.padding(start = 16.dp, top = 8.dp)) { CornerButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }
            Column(Modifier.padding(horizontal = 54.dp)) {
                Text(game.title, style = MinimalItemStyle.copy(fontSize = 34.sp), color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                val line = listOfNotNull(platformName, game.releaseYear?.toString(), game.genre?.substringBefore(','))
                if (line.isNotEmpty()) {
                    Text(line.joinToString("  ·  "), style = MaterialTheme.typography.titleMedium, color = dim,
                        modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 16.dp, bottom = 12.dp)) {
                    Column(Modifier.widthIn(min = 300.dp).verticalScroll(rememberScrollState())) { actions() }
                    Spacer(Modifier.width(40.dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 6.dp)) { details() }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 40.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)) {
                    actions()
                    Column(Modifier.padding(start = 14.dp, top = 20.dp)) { details() }
                }
            }
        }
    }
}

@Composable
private fun BoxArt(game: GameEntity, aspect: Float, tint: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    GameArt(
        game.boxArt ?: game.screenshot, game.title, tint,
        modifier.aspectRatio(aspect).shadow(18.dp, shape, ambientColor = Veil.design.glow).clip(shape),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Info(
    game: GameEntity,
    platformName: String?,
    playerName: String?,
    playFocus: FocusRequester,
    vm: GameDetailViewModel,
    openDialog: (GameDialog) -> Unit,
) {
    val design = Veil.design
    Text(game.title, style = MaterialTheme.typography.headlineMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    Text(
        listOfNotNull(platformName, game.releaseYear?.toString(), game.genre).joinToString("  ·  "),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
    val credits = listOfNotNull(game.developer, game.publisher?.takeIf { it != game.developer }, game.players?.let { "Players: $it" })
    if (credits.isNotEmpty()) {
        Text(credits.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
    game.rating?.let { r ->
        Row(Modifier.padding(top = 8.dp)) {
            repeat(5) { i ->
                Icon(Icons.Filled.Star, null, Modifier.size(18.dp),
                    tint = if (r * 5 >= i + 0.5f) Color(0xFFFFC94D) else MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = vm::play,
            modifier = Modifier.height(48.dp).focusRequester(playFocus).focusHighlight(CircleShape),
        ) {
            Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Play", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.width(12.dp))
        FilledTonalButton(onClick = vm::toggleFavorite, modifier = Modifier.height(48.dp).focusHighlight(CircleShape)) {
            Icon(
                if (game.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null,
                tint = if (game.favorite) Color(0xFFFF5470) else MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(8.dp))
            Text(if (game.favorite) "Favorited" else "Favorite")
        }
    }
    playerName?.let {
        Text("Launches with $it", style = MaterialTheme.typography.labelMedium, color = design.accentText,
            modifier = Modifier.padding(top = 8.dp))
    }
    game.description?.let { desc ->
        var expanded by remember { mutableStateOf(false) }
        Text(
            desc, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 16.dp).focusHighlight(MaterialTheme.shapes.small, false)
                .clickable { expanded = !expanded },
        )
    }
    Text("Manage", style = MaterialTheme.typography.titleSmall, color = design.accentText,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Action(Icons.Outlined.Edit, "Edit info") { openDialog(GameDialog.INFO) }
        Action(Icons.Outlined.Image, "Edit artwork") { openDialog(GameDialog.ARTWORK) }
        Action(Icons.Outlined.SportsEsports, "Emulator") { openDialog(GameDialog.EMULATOR) }
        Action(Icons.Outlined.CollectionsBookmark, "Collections") { openDialog(GameDialog.COLLECTIONS) }
        Action(if (game.hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, if (game.hidden) "Unhide" else "Hide") {
            vm.setHidden(!game.hidden)
        }
        Action(Icons.Outlined.Delete, "Delete") { openDialog(GameDialog.DELETE) }
    }
}

@Composable
private fun FileRow(game: GameEntity, onChange: () -> Unit) {
    val path = SafPaths.toFilePath(game.uri) ?: game.uri
    Text("File", style = MaterialTheme.typography.titleSmall, color = Veil.design.accentText,
        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
    Row(
        Modifier.fillMaxWidth().focusHighlight(MaterialTheme.shapes.medium, false).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f))
            .clickable(onClick = onChange).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.FolderOpen, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(game.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(path, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.MiddleEllipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Text("Change", style = MaterialTheme.typography.labelLarge, color = Veil.design.accentText)
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.focusHighlight(CircleShape, false)) {
        Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(label)
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().focusHighlight(MaterialTheme.shapes.small, false)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EditInfoDialog(
    game: GameEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit,
) {
    var title by remember { mutableStateOf(game.title) }
    var description by remember { mutableStateOf(game.description.orEmpty()) }
    var genre by remember { mutableStateOf(game.genre.orEmpty()) }
    var year by remember { mutableStateOf(game.releaseYear?.toString().orEmpty()) }
    var developer by remember { mutableStateOf(game.developer.orEmpty()) }
    var publisher by remember { mutableStateOf(game.publisher.orEmpty()) }
    var players by remember { mutableStateOf(game.players.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit game info") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text("Release year") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(genre, { genre = it }, label = { Text("Genre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(developer, { developer = it }, label = { Text("Developer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(publisher, { publisher = it }, label = { Text("Publisher") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(players, { players = it }, label = { Text("Players") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, description, genre, year, developer, publisher, players) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ArtworkDialog(
    game: GameEntity,
    tint: Color,
    onChoose: (ArtType) -> Unit,
    onClear: (ArtType) -> Unit,
    onRescrape: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Artwork") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ArtType.entries.forEach { type ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        GameArt(
                            game.art(type), type.label, tint.copy(alpha = 0.4f),
                            Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                            contentScale = if (type == ArtType.LOGO) ContentScale.Fit else ContentScale.Crop,
                            showPlaceholderTitle = false,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(type.label, Modifier.weight(1f))
                        TextButton(onClick = { onChoose(type) }) { Text("Choose") }
                        if (game.art(type) != null) TextButton(onClick = { onClear(type) }) { Text("Clear") }
                    }
                }
                TextButton(onClick = onRescrape) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Re-scrape this game")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
