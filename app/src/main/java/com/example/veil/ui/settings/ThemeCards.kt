package com.example.veil.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.veil.domain.model.HomeStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import com.example.veil.domain.model.ThemeId
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.theme.designFor
import com.example.veil.ui.theme.schemeFor

private fun descriptionFor(id: ThemeId) = when (id) {
    ThemeId.DARK -> "Clean, high-contrast dark. The default."
    ThemeId.LIGHT -> "Bright and airy for daylight play."
    ThemeId.GALLERY -> "Console carousel and game list, like a coffee-table art book. Start opens the menu."
    ThemeId.MINIMAL -> "Text only, on black. A list of consoles, then a list of games."
}

/** Mini mock-ups of each theme's layout language, rendered with that theme's own colors. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeCards(selected: ThemeId, onSelect: (ThemeId) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ThemeId.entries.forEach { id ->
            val scheme = schemeFor(id)
            val design = designFor(id)
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.width(220.dp)
                    .focusHighlight(shape)
                    .clip(shape)
                    .clickable { onSelect(id) }
                    .border(if (id == selected) 3.dp else 1.dp, if (id == selected) design.focusRing else MaterialTheme.colorScheme.outlineVariant, shape)
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(design.background)) {
                    if (design.homeStyle == HomeStyle.MINIMAL) {
                        // Mini text menu: a few white lines, one highlighted in a pill.
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(60, 84, 72, 54, 66).forEachIndexed { i, w ->
                                if (i == 2) {
                                    Box(Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 5.dp, vertical = 3.dp)) {
                                        Box(Modifier.width(w.dp).height(5.dp).clip(CircleShape).background(Color.Black))
                                    }
                                } else {
                                    Box(Modifier.padding(horizontal = 5.dp).width(w.dp).height(5.dp).clip(CircleShape).background(Color.White))
                                }
                            }
                        }
                    } else if (design.homeStyle == HomeStyle.GALLERY) {
                        // Mini carousel: a big centered console card with neighbours peeking in.
                        Row(
                            Modifier.fillMaxSize().padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(26.dp).fillMaxHeight(0.75f).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceVariant))
                            Box(
                                Modifier.width(118.dp).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                                    .background(design.accentBrush),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("CONSOLE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black,
                                    color = Color.White, letterSpacing = 2.sp)
                            }
                            Box(Modifier.width(26.dp).fillMaxHeight(0.75f).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceVariant))
                        }
                    } else {
                        Column(Modifier.padding(10.dp)) {
                            Box(Modifier.width(70.dp).height(8.dp).clip(CircleShape).background(scheme.onBackground.copy(alpha = 0.8f)))
                            Spacer(Modifier.height(8.dp))
                            repeat(2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    repeat(5) { i ->
                                        Box(Modifier.width(26.dp).height(34.dp).clip(RoundedCornerShape(4.dp))
                                            .background(if (it == 0 && i == 0) scheme.primary else scheme.surfaceVariant))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)) {
                    Text(id.label, style = MaterialTheme.typography.titleSmall)
                    Text(descriptionFor(id), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
