package com.example.veil.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.veil.ui.theme.Veil
import kotlinx.coroutines.delay

/** One entry in a [SectionedScreen]'s section list. */
data class SectionSpec(val key: String, val title: String, val subtitle: String, val icon: ImageVector)

/**
 * Console-style sectioned menu used by Settings and Tips.
 *
 * Wide screens (handhelds in landscape, tablets): two panes — moving the D-pad through the section list
 * previews each section on the right, D-pad right jumps into it. Narrow phones: list → detail, with Back
 * returning to the list. [content] is placed in a scrolling column under the section's title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionedScreen(
    title: String,
    sections: List<SectionSpec>,
    initialKey: String?,
    onBack: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable ColumnScope.(SectionSpec) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Veil.design.background)) {
        val wide = maxWidth >= 720.dp
        fun find(key: String?) = sections.firstOrNull { it.key == key }
        var sectionKey by rememberSaveable {
            mutableStateOf(find(initialKey)?.key ?: if (wide) sections.first().key else null)
        }
        val section = find(sectionKey) ?: if (wide) sections.first() else null
        val showingDetailOnPhone = !wide && section != null

        BackHandler(enabled = showingDetailOnPhone) { sectionKey = null }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = { Text(if (showingDetailOnPhone) section.title else title) },
                    navigationIcon = {
                        IconButton(
                            onClick = { if (showingDetailOnPhone) sectionKey = null else onBack() },
                            modifier = Modifier.focusHighlight(CircleShape),
                        ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when {
                    wide && section != null -> Row(Modifier.fillMaxSize()) {
                        SectionList(sections, section, selectOnFocus = true, Modifier.width(300.dp).fillMaxHeight()) {
                            sectionKey = it.key
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SectionPane(section, showHeader = true, Modifier.weight(1f), content)
                    }
                    section == null -> SectionList(sections, null, selectOnFocus = false, Modifier.fillMaxSize()) {
                        sectionKey = it.key
                    }
                    else -> SectionPane(section, showHeader = false, Modifier.fillMaxSize(), content)
                }
            }
        }
    }
}

@Composable
private fun SectionList(
    sections: List<SectionSpec>,
    selected: SectionSpec?,
    selectOnFocus: Boolean,
    modifier: Modifier,
    onSelect: (SectionSpec) -> Unit,
) {
    val design = Veil.design
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { firstFocus.requestFocus() } }
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        items(sections, key = { it.key }) { s ->
            val isSelected = s == selected
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .then(if (s == (selected ?: sections.first())) Modifier.focusRequester(firstFocus) else Modifier)
                    .focusHighlight(shape, scaleOnFocus = false) { if (it && selectOnFocus) onSelect(s) }
                    .clip(shape)
                    .then(
                        if (isSelected) Modifier.background(design.accentBrush)
                        else Modifier.background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
                    )
                    .clickable { onSelect(s) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    s.icon, null, Modifier.size(24.dp),
                    tint = if (isSelected) Color.White.takeIf { design.isDark } ?: MaterialTheme.colorScheme.onSurface else design.accentText,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        s.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SectionPane(
    section: SectionSpec,
    showHeader: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.(SectionSpec) -> Unit,
) {
    AnimatedContent(section, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "section", modifier = modifier) { s ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 780.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp).padding(bottom = 40.dp)
            ) {
                if (showHeader) {
                    Text(s.title, style = MaterialTheme.typography.headlineSmall)
                    Text(s.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.padding(top = 10.dp).width(72.dp).height(4.dp).clip(CircleShape).background(Veil.design.accentBrush))
                }
                content(s)
            }
        }
    }
}
