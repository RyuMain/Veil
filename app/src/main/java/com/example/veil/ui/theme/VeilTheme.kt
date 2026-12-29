package com.example.veil.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.veil.domain.model.HomeStyle
import com.example.veil.domain.model.ThemeId
import com.example.veil.domain.model.ViewMode

/**
 * Design tokens beyond Material's ColorScheme/Typography/Shapes (backgrounds, focus treatment, accents)
 * shared by the Dark and Light themes.
 */
@Immutable
data class VeilDesign(
    val id: ThemeId,
    val isDark: Boolean,
    /** The view mode used when the user leaves "Theme default" selected. */
    val signatureView: ViewMode,
    val background: Brush,
    val focusRing: Color,
    val focusRingWidth: Dp,
    val focusScale: Float,
    val glow: Color,
    val sidebarScrim: Color,
    val badge: Color,
    val onBadge: Color,
    /**
     * Readable accent for headers, icons and small highlights on the theme's background. Kept separate
     * from `colorScheme.primary` because a deep brand color (e.g. #118C84) makes a great button fill but
     * is too dark to read as text on black.
     */
    val accentText: Color,
    /** Brand gradient used for selected items, the settings button, headers and progress chips. */
    val accentBrush: Brush,
    /** Shelf (grid + sidebar), Gallery (console carousel, game list, Start menu) or Minimal (text lists). */
    val homeStyle: HomeStyle = HomeStyle.SHELF,
)

/** Veil's brand turquoise — deep enough that white button labels stay readable (4.1:1). */
val VeilTurquoise = Color(0xFF118C84)

/** Bright turquoise for text, icons and focus on charcoal (10.8:1). */
val VeilTurquoiseLight = Color(0xFF5FE3D6)

val LocalVeilDesign = staticCompositionLocalOf { designFor(ThemeId.DARK) }

object Veil {
    val design: VeilDesign @Composable get() = LocalVeilDesign.current
}

private val Sans = FontFamily.SansSerif

private fun typography(
    displayWeight: FontWeight,
    titleWeight: FontWeight,
    letterSpacing: Float,
    family: FontFamily = Sans,
): Typography {
    val base = Typography()
    fun TextStyle.t(w: FontWeight? = null, ls: Float? = null) =
        copy(fontFamily = family, fontWeight = w ?: fontWeight, letterSpacing = (ls ?: letterSpacing).sp)
    return Typography(
        displayLarge = base.displayLarge.t(displayWeight, -0.5f),
        displayMedium = base.displayMedium.t(displayWeight, -0.25f),
        displaySmall = base.displaySmall.t(displayWeight, 0f),
        headlineLarge = base.headlineLarge.t(titleWeight),
        headlineMedium = base.headlineMedium.t(titleWeight),
        headlineSmall = base.headlineSmall.t(titleWeight),
        titleLarge = base.titleLarge.t(titleWeight),
        titleMedium = base.titleMedium.t(FontWeight.SemiBold),
        titleSmall = base.titleSmall.t(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.t(),
        bodyMedium = base.bodyMedium.t(),
        bodySmall = base.bodySmall.t(),
        labelLarge = base.labelLarge.t(FontWeight.SemiBold),
        labelMedium = base.labelMedium.t(FontWeight.Medium),
        labelSmall = base.labelSmall.t(FontWeight.Medium, 0.4f),
    )
}

private fun shapes(small: Int, medium: Int, large: Int) = Shapes(
    extraSmall = RoundedCornerShape((small / 2).dp),
    small = RoundedCornerShape(small.dp),
    medium = RoundedCornerShape(medium.dp),
    large = RoundedCornerShape(large.dp),
    extraLarge = RoundedCornerShape((large + 8).dp),
)

// --- Dark (default): charcoal gray, white text, turquoise (#118C84) fills and gradient accents ---
private val DarkScheme = darkColorScheme(
    primary = VeilTurquoise, onPrimary = Color.White,
    primaryContainer = VeilTurquoise, onPrimaryContainer = Color.White,
    inversePrimary = VeilTurquoiseLight,
    // Snackbars use the inverse pair; keep them dark-blue with white text instead of light grey.
    inverseSurface = Color(0xFF17433F), inverseOnSurface = Color.White,
    secondary = Color(0xFF8FE8DE), onSecondary = Color(0xFF06201E),
    secondaryContainer = Color(0xFF17433F), onSecondaryContainer = Color.White,
    tertiary = Color(0xFF4CC9BD), onTertiary = Color(0xFF06201E),
    background = Color(0xFF1C1D21), onBackground = Color.White,
    surface = Color(0xFF222327), onSurface = Color.White,
    surfaceVariant = Color(0xFF2D3235), onSurfaceVariant = Color(0xFFC4CBCB),
    surfaceTint = VeilTurquoise,
    surfaceContainerLowest = Color(0xFF18191C), surfaceContainerLow = Color(0xFF25262B),
    surfaceContainer = Color(0xFF2A2B31), surfaceContainerHigh = Color(0xFF313238),
    surfaceContainerHighest = Color(0xFF383A41),
    outline = Color(0xFF4F5A5C), outlineVariant = Color(0xFF383F41),
    error = Color(0xFFFF8A80),
)

// --- Light: bright, airy ---
private val LightScheme = lightColorScheme(
    primary = Color(0xFF4652D8), onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE1FF), onPrimaryContainer = Color(0xFF0E1663),
    secondary = Color(0xFF00897B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8F1EA), onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFFE67E22),
    background = Color(0xFFF5F6FA), onBackground = Color(0xFF16181F),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF16181F),
    surfaceVariant = Color(0xFFE6E8F0), onSurfaceVariant = Color(0xFF545868),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = Color(0xFFF0F1F6), surfaceContainerHigh = Color(0xFFEAEBF2),
    surfaceContainerHighest = Color(0xFFE2E4EC),
    outline = Color(0xFFB5B9C8), outlineVariant = Color(0xFFDADCE5),
)

// --- Minimal: pure black and white; the turquoise only survives as the button fill ---
private val MinimalScheme = DarkScheme.copy(
    background = Color.Black, onBackground = Color.White,
    surface = Color(0xFF0E0E0E), onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E), onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF141414), surfaceContainerHigh = Color(0xFF1B1B1B),
    surfaceContainerHighest = Color(0xFF242424),
    inverseSurface = Color(0xFF242424),
    outline = Color(0xFF555555), outlineVariant = Color(0xFF2A2A2A),
)

fun schemeFor(id: ThemeId): ColorScheme = when (id) {
    ThemeId.DARK, ThemeId.GALLERY -> DarkScheme
    ThemeId.LIGHT -> LightScheme
    ThemeId.MINIMAL -> MinimalScheme
}

fun designFor(id: ThemeId): VeilDesign = when (id) {
    // Gallery shares Dark's charcoal & turquoise; only the home layout differs.
    ThemeId.GALLERY -> designFor(ThemeId.DARK).copy(id = id, homeStyle = HomeStyle.GALLERY)
    // Minimal: flat black, white focus, no glow.
    ThemeId.MINIMAL -> designFor(ThemeId.DARK).copy(
        id = id, homeStyle = HomeStyle.MINIMAL,
        background = Brush.verticalGradient(listOf(Color.Black, Color.Black)),
        focusRing = Color.White, focusScale = 1f,
        glow = Color.Transparent, sidebarScrim = Color(0xCC000000),
        badge = Color(0xE6FFFFFF), onBadge = Color.Black,
        accentText = Color.White,
        accentBrush = Brush.horizontalGradient(listOf(Color(0xFF2A2A2A), Color(0xFF141414))),
    )
    ThemeId.DARK -> VeilDesign(
        id = id, isDark = true, signatureView = ViewMode.GRID_LARGE,
        // Charcoal canvas with a faint turquoise glow at the top.
        background = Brush.verticalGradient(
            0f to Color(0xFF1D3332), 0.35f to Color(0xFF1C1D21), 1f to Color(0xFF1C1D21),
        ),
        // Bright turquoise so the focus ring pops on charcoal.
        focusRing = Color(0xFF4FD8CB), focusRingWidth = 3.dp, focusScale = 1.06f,
        glow = Color(0x99118C84), sidebarScrim = Color(0xB3000000),
        badge = Color(0xE6118C84), onBadge = Color.White,
        accentText = VeilTurquoiseLight,
        accentBrush = Brush.horizontalGradient(listOf(VeilTurquoise, Color(0xFF0B3B38))),
    )
    ThemeId.LIGHT -> VeilDesign(
        id = id, isDark = false, signatureView = ViewMode.GRID_LARGE,
        background = Brush.verticalGradient(listOf(Color(0xFFFAFBFE), Color(0xFFEEF0F6))),
        focusRing = Color(0xFF4652D8), focusRingWidth = 3.dp, focusScale = 1.06f,
        glow = Color(0x444652D8), sidebarScrim = Color(0x55000000),
        badge = Color(0xE6FFFFFF), onBadge = Color(0xFF16181F),
        accentText = Color(0xFF4652D8),
        accentBrush = Brush.horizontalGradient(listOf(Color(0xFFDFE1FF), Color(0xFFEEF0FB))),
    )
}

@Suppress("UNUSED_PARAMETER")
private fun typographyFor(id: ThemeId) = typography(FontWeight.Bold, FontWeight.SemiBold, 0f)

@Suppress("UNUSED_PARAMETER")
private fun shapesFor(id: ThemeId) = shapes(8, 12, 18)

@Composable
fun VeilTheme(themeId: ThemeId = ThemeId.DARK, content: @Composable () -> Unit) {
    val target = schemeFor(themeId)
    // Animate the key colors so theme switches cross-fade instead of snapping.
    val spec = tween<Color>(400)
    val primary by animateColorAsState(target.primary, spec, label = "primary")
    val background by animateColorAsState(target.background, spec, label = "bg")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "onSurface")
    val scheme = target.copy(primary = primary, background = background, surface = surface, onSurface = onSurface)

    CompositionLocalProvider(LocalVeilDesign provides designFor(themeId)) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typographyFor(themeId),
            shapes = shapesFor(themeId),
        ) {
            // Most Veil screens draw on a gradient Box rather than a Material Surface, so without this
            // un-styled Text/Icon fall back to LocalContentColor's default: black. Use the theme's
            // on-background color instead (white in the dark themes).
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
