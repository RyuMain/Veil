package com.example.veil.ui.library

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.veil.data.db.GameCard
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.repo.art
import com.example.veil.domain.model.ArtType
import com.example.veil.domain.model.AspectMode
import com.example.veil.domain.model.DisplaySettings
import com.example.veil.ui.common.GameArt
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.parseColor
import com.example.veil.ui.theme.Veil

/**
 * Everything a layout needs to interact with the library.
 * [onOpen]: tap / A — opens the game page. [onQuickPlay]: long-press (and X on a controller) — launches
 * straight into the emulator.
 */
class LayoutCallbacks(
    val onOpen: (Long) -> Unit,
    val onQuickPlay: (Long) -> Unit,
    val onFocus: (Long) -> Unit,
)

fun aspectFor(display: DisplaySettings, platform: PlatformEntity?): Float = when (display.aspect) {
    AspectMode.PLATFORM -> when (display.artType) {
        ArtType.SCREENSHOT, ArtType.HERO -> 16f / 9f
        ArtType.LOGO -> 2f
        ArtType.BOX -> platform?.boxAspect ?: 0.72f
    }
    AspectMode.PORTRAIT -> 2f / 3f
    AspectMode.SQUARE -> 1f
    AspectMode.LANDSCAPE -> 16f / 9f
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameCardView(
    game: GameCard,
    display: DisplaySettings,
    platform: PlatformEntity?,
    callbacks: LayoutCallbacks,
    modifier: Modifier = Modifier,
    aspect: Float = aspectFor(display, platform),
    forceShowTitle: Boolean? = null,
    focusRequester: FocusRequester? = null,
    /** Shape of the space the card sits in (grids); the art keeps [aspect] and sits at the slot's bottom. */
    slotAspect: Float = aspect,
) {
    val corner = display.cornerRadius.dp
    val shape = RoundedCornerShape(corner)
    val tint = remember(platform?.color) { parseColor(platform?.color ?: "#5B6CFF") }
    val design = Veil.design
    var focused by remember { mutableStateOf(false) }
    // Lift the focused card above its neighbours so its neon glow isn't painted over by the next card.
    Column(modifier.zIndex(if (focused) 1f else 0f)) {
        Box(Modifier.fillMaxWidth().aspectRatio(slotAspect), contentAlignment = Alignment.BottomCenter) {
            Box(
                // Wider than the slot: full width; taller than the slot: full height. Either way it keeps its shape.
                (if (aspect >= slotAspect) Modifier.fillMaxWidth().aspectRatio(aspect)
                else Modifier.fillMaxHeight().aspectRatio(aspect, matchHeightConstraintsFirst = true))
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    // focusHighlight must precede the clickable so it observes that focus target.
                    .focusHighlight(shape) { focused = it; if (it) callbacks.onFocus(game.id) }
                    .then(if (display.shadow) Modifier.shadow(8.dp, shape, ambientColor = design.glow, spotColor = Color.Black) else Modifier)
                    .clip(shape)
                    .combinedClickable(
                        onClick = { callbacks.onOpen(game.id) },
                        onLongClick = { callbacks.onQuickPlay(game.id) },
                    )
            ) {
                GameArt(
                    path = game.art(display.artType),
                    title = game.title,
                    tint = tint,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = if (display.artType == ArtType.LOGO) ContentScale.Fit else ContentScale.Crop,
                )
                if (display.showMetadata && (game.releaseYear != null || game.genre != null)) {
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            listOfNotNull(game.releaseYear?.toString(), game.genre?.substringBefore(',')).joinToString(" · "),
                            color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (display.showPlatformBadge && platform != null) {
                    Text(
                        platform.shortName,
                        color = design.onBadge,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                            .clip(RoundedCornerShape(6.dp)).background(design.badge)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (game.favorite) {
                    Icon(
                        Icons.Filled.Favorite, "Favorite", tint = Color(0xFFFF5470),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)
                            .background(Color(0x66000000), CircleShape).padding(3.dp),
                    )
                }
            }
        }
        if (forceShowTitle ?: display.showTitle) {
            Text(
                game.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
                // Same width as the art above it, so titles line up with narrower boxes in a grid slot.
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .fillMaxWidth(if (aspect >= slotAspect) 1f else aspect / slotAspect)
                    .padding(top = 6.dp, start = 2.dp, end = 2.dp),
            )
        }
    }
}

@Composable
fun GridLayout(
    games: List<GameCard>,
    display: DisplaySettings,
    platforms: Map<String, PlatformEntity>,
    callbacks: LayoutCallbacks,
    compact: Boolean,
    firstFocus: FocusRequester,
    contentPadding: PaddingValues,
) {
    val base = if (compact) 108.dp else 164.dp
    // Regular grid: games read left to right, row by row, in sort order. Every card gets the same slot (the most
    // common box shape in the list) so rows line up even when tall PS2 cases sit next to wide SNES boxes.
    val slotAspect = remember(games, display, platforms) {
        games.groupingBy { aspectFor(display, platforms[it.platformId]) }.eachCount().maxByOrNull { it.value }?.key
            ?: aspectFor(display, null)
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(base * display.cardScale),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(games, key = { _, g -> g.id }, contentType = { _, _ -> "game" }) { index, g ->
            GameCardView(
                g, display, platforms[g.platformId], callbacks,
                focusRequester = if (index == 0) firstFocus else null,
                forceShowTitle = if (compact) false else null,
                slotAspect = slotAspect,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListLayout(
    games: List<GameCard>,
    display: DisplaySettings,
    platforms: Map<String, PlatformEntity>,
    callbacks: LayoutCallbacks,
    firstFocus: FocusRequester,
    contentPadding: PaddingValues,
) {
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
        itemsIndexed(games, key = { _, g -> g.id }) { index, g ->
            val platform = platforms[g.platformId]
            val shape = MaterialTheme.shapes.medium
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                    .focusHighlight(shape, scaleOnFocus = false) { if (it) callbacks.onFocus(g.id) }
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f))
                    .combinedClickable(onClick = { callbacks.onOpen(g.id) }, onLongClick = { callbacks.onQuickPlay(g.id) })
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameArt(
                    g.art(display.artType), g.title, parseColor(platform?.color ?: ""),
                    Modifier.size(56.dp * display.cardScale).clip(RoundedCornerShape(display.cornerRadius.dp / 2)),
                    showPlaceholderTitle = false,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(platform?.shortName, g.releaseYear?.toString(), g.genre).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                }
                if (g.favorite) Icon(Icons.Filled.Favorite, null, tint = Color(0xFFFF5470), modifier = Modifier.size(18.dp))
                if (g.playCount > 0) {
                    Text(
                        "${g.playCount}×", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

/**
 * Hero carousel: one horizontal row of covers; the focused game fills the screen as a
 * soft, darkened backdrop with large type and Play/Details actions.
 */
@Composable
fun CarouselLayout(
    games: List<GameCard>,
    display: DisplaySettings,
    platforms: Map<String, PlatformEntity>,
    callbacks: LayoutCallbacks,
    firstFocus: FocusRequester,
    topPadding: Dp,
) {
    var focusedId by remember { mutableStateOf(games.firstOrNull()?.id) }
    val focused = games.firstOrNull { it.id == focusedId } ?: games.firstOrNull()
    val wrapped = remember(callbacks) {
        LayoutCallbacks(callbacks.onOpen, callbacks.onQuickPlay) { focusedId = it; callbacks.onFocus(it) }
    }
    val listState = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Backdrop
        Crossfade(focused?.id, animationSpec = androidx.compose.animation.core.tween(450), label = "backdrop") { id ->
            val g = games.firstOrNull { it.id == id }
            if (g != null) {
                GameArt(
                    g.hero ?: g.screenshot ?: g.boxArt, g.title, parseColor(platforms[g.platformId]?.color ?: ""),
                    Modifier.fillMaxSize()
                        .graphicsLayer { alpha = 0.55f }
                        .then(if (Build.VERSION.SDK_INT >= 31 && g.hero == null && g.screenshot == null) Modifier.blur(24.dp) else Modifier),
                    showPlaceholderTitle = false,
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x66000000), 0.45f to Color(0x33000000), 1f to MaterialTheme.colorScheme.background,
                )
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.background.copy(alpha = 0.85f), Color.Transparent))
            )
        )

        val cardHeight = (maxHeight * 0.32f).coerceIn(120.dp, 260.dp) * display.cardScale
        Column(Modifier.fillMaxSize().padding(top = topPadding)) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.height(cardHeight + 40.dp),
            ) {
                itemsIndexed(games, key = { _, g -> g.id }) { index, g ->
                    val platform = platforms[g.platformId]
                    val aspect = aspectFor(display, platform)
                    GameCardView(
                        g, display.copy(showPlatformBadge = false, showMetadata = false), platform, wrapped,
                        modifier = Modifier.height(cardHeight).width(cardHeight * aspect),
                        aspect = aspect,
                        forceShowTitle = false,
                        focusRequester = if (index == 0) firstFocus else null,
                    )
                }
            }
            AnimatedContent(
                focused,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "heroInfo",
                modifier = Modifier.padding(horizontal = 40.dp, vertical = 8.dp),
            ) { g ->
                if (g == null) return@AnimatedContent
                Column(Modifier.widthIn(max = 620.dp)) {
                    if (g.logo != null) {
                        GameArt(g.logo, g.title, Color.Transparent, Modifier.height(72.dp).width(260.dp), ContentScale.Fit)
                    } else {
                        Text(
                            g.title, style = MaterialTheme.typography.displaySmall, color = Color.White,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOfNotNull(platforms[g.platformId]?.name, g.releaseYear?.toString(), g.genre).joinToString("  ·  "),
                        style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { callbacks.onQuickPlay(g.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.focusHighlight(CircleShape),
                        ) {
                            Icon(Icons.Filled.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play", fontWeight = FontWeight.SemiBold)
                        }
                        FilledTonalButton(onClick = { callbacks.onOpen(g.id) }, modifier = Modifier.focusHighlight(CircleShape)) {
                            Icon(Icons.Outlined.Info, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Details")
                        }
                    }
                }
            }
        }
    }
}

/** Round "bubbles" with a honeycomb offset on alternating columns. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubblesLayout(
    games: List<GameCard>,
    display: DisplaySettings,
    platforms: Map<String, PlatformEntity>,
    callbacks: LayoutCallbacks,
    firstFocus: FocusRequester,
    contentPadding: PaddingValues,
) {
    val size = 104.dp * display.cardScale
    LazyVerticalGrid(
        columns = GridCells.Adaptive(size),
        contentPadding = PaddingValues(
            start = 24.dp, end = 24.dp, top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + size / 2,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(games, key = { _, g -> g.id }) { index, g ->
            val platform = platforms[g.platformId]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .graphicsLayer { translationY = if (index % 2 == 1) size.toPx() / 2.4f else 0f }
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .focusHighlight(CircleShape) { if (it) callbacks.onFocus(g.id) }
                        .clip(CircleShape)
                        .combinedClickable(onClick = { callbacks.onOpen(g.id) }, onLongClick = { callbacks.onQuickPlay(g.id) })
                ) {
                    GameArt(g.art(display.artType), g.title, parseColor(platform?.color ?: ""), Modifier.fillMaxSize())
                }
            }
        }
    }
}
