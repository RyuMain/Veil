package com.example.veil.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.example.veil.VeilApplication
import com.example.veil.data.repo.MediaFiles
import com.example.veil.di.AppContainer
import com.example.veil.ui.theme.Veil
import androidx.core.graphics.toColorInt

/** ViewModel factory helper backed by the manual [AppContainer]. */
@Composable
inline fun <reified VM : ViewModel> veilViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as VeilApplication).container
    return viewModel(key = key) { create(container) }
}

fun parseColor(hex: String, fallback: Color = Color(0xFF5B6CFF)): Color =
    runCatching { Color(hex.toColorInt()) }.getOrDefault(fallback)

/**
 * Focus treatment shared by every selectable surface: a neon ring (crisp outline + soft outer glow in the
 * theme's focus color) that fades in, plus a gentle scale-up. Essential for D-pad / controller users, who
 * otherwise can't tell where they are.
 */
fun Modifier.focusHighlight(
    shape: Shape,
    scaleOnFocus: Boolean = true,
    onFocus: (Boolean) -> Unit = {},
): Modifier = composed {
    val design = Veil.design
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (focused && scaleOnFocus) design.focusScale else 1f,
        spring(dampingRatio = 0.7f, stiffness = 500f), label = "focusScale",
    )
    val glow by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "focusGlow")
    this
        .onFocusChanged {
            focused = it.isFocused || it.hasFocus
            onFocus(it.isFocused)
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .neonBorder(design.focusRing, shape, width = design.focusRingWidth, glowRadius = 10.dp, intensity = glow)
}

/**
 * Neon outline: a solid stroke of [color] with a blurred glow of the same color bleeding outward.
 * Drawn on top of the content (so it reads over artwork) and outside the bounds (so the glow isn't
 * clipped by the element itself). Uses Paint.setShadowLayer, which is hardware-accelerated for paths on
 * API 28+ (our minSdk is 29). [intensity] 0..1 fades the whole effect; 0 draws nothing.
 */
fun Modifier.neonBorder(
    color: Color,
    shape: Shape,
    width: androidx.compose.ui.unit.Dp = 2.dp,
    glowRadius: androidx.compose.ui.unit.Dp = 8.dp,
    intensity: Float = 1f,
): Modifier = drawWithCache {
    val path = androidx.compose.ui.graphics.Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val stroke = width.toPx()
    val glowPx = glowRadius.toPx()
    onDrawWithContent {
        drawContent()
        if (intensity <= 0.01f) return@onDrawWithContent
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = stroke
            this.color = color.copy(alpha = color.alpha * intensity).toArgb()
            setShadowLayer(glowPx, 0f, 0f, color.copy(alpha = 0.85f * intensity).toArgb())
        }
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.drawPath(path.asAndroidPath(), paint)
            // A second, wider and fainter pass gives the glow a softer, more "tube light" falloff.
            paint.strokeWidth = stroke * 0.5f
            paint.setShadowLayer(glowPx * 2f, 0f, 0f, color.copy(alpha = 0.45f * intensity).toArgb())
            native.drawPath(path.asAndroidPath(), paint)
        }
    }
}

/** Artwork with a tasteful generated placeholder (platform-tinted gradient + title) when art is missing. */
@Composable
fun GameArt(
    path: String?,
    title: String,
    tint: Color,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    showPlaceholderTitle: Boolean = true,
) {
    Box(modifier) {
        if (path == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.95f), tint.copy(alpha = 0.45f), Color(0xFF101114)))),
                contentAlignment = Alignment.Center,
            ) {
                if (showPlaceholderTitle) {
                    Text(
                        title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        } else {
            AsyncImage(
                model = MediaFiles.model(path),
                contentDescription = title,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(88.dp).clip(MaterialTheme.shapes.extraLarge)
                .background(Veil.design.accentText.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Veil.design.accentText, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            Button(onClick = onAction, modifier = Modifier.focusHighlight(MaterialTheme.shapes.extraLarge)) {
                Text(actionLabel)
            }
        }
    }
}

/** Small "button glyph" hint for controller users, e.g. [Y] Favorite. */
@Composable
fun ButtonHint(glyph: String, label: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(glyph, color = MaterialTheme.colorScheme.surface, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        if (label.isNotEmpty()) {
            Spacer(Modifier.size(6.dp))
            Text(
                label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, softWrap = false,
            )
        }
    }
}
