package com.example.veil.domain.model

import kotlinx.serialization.Serializable

enum class ThemeId(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    /** Dark colors with a console carousel → game list home instead of the shelf + sidebar. */
    GALLERY("Gallery"),
    /** Text-only lists on black: consoles, then games. Just a menu button in the corner. */
    MINIMAL("Minimal"),
}

/** Which home screen a theme uses. */
enum class HomeStyle { SHELF, GALLERY, MINIMAL }

@Serializable
enum class ViewMode(val label: String) {
    /** Use the active theme's default layout (large grid). */
    AUTO("Default"),
    GRID_COMPACT("Compact grid"),
    GRID_LARGE("Large grid"),
    LIST("List"),
    CAROUSEL("Hero carousel"),
    BUBBLES("Bubbles"),
}

@Serializable
enum class ArtType(val label: String) { BOX("Box art"), SCREENSHOT("Screenshot"), LOGO("Logo"), HERO("Hero / fan art") }

@Serializable
enum class AspectMode(val label: String) { PLATFORM("Match platform"), PORTRAIT("Portrait 2:3"), SQUARE("Square"), LANDSCAPE("Landscape 16:9") }

@Serializable
enum class SortOrder(val label: String) {
    TITLE("Title"), RECENT("Recently played"), ADDED("Recently added"), MOST_PLAYED("Most played"),
    YEAR("Release year"), RATING("Rating"), PLATFORM("Platform"),
}

/**
 * Everything that controls how game cards look. Stored globally in DataStore and optionally
 * overridden per platform (stored as JSON on the platform row).
 */
@Serializable
data class DisplaySettings(
    val viewMode: ViewMode = ViewMode.AUTO,
    val artType: ArtType = ArtType.BOX,
    val cardScale: Float = 1f,
    val aspect: AspectMode = AspectMode.PLATFORM,
    val cornerRadius: Int = 12,
    val shadow: Boolean = true,
    val showTitle: Boolean = true,
    val showPlatformBadge: Boolean = true,
    val showMetadata: Boolean = false,
    val sort: SortOrder = SortOrder.TITLE,
    val showPlatformBar: Boolean = true,
)

enum class SidebarMode { HIDDEN, RAIL }

/**
 * Provider order until the user reorders them: SteamGridDB first (a free API key, and the best box art), then the
 * others fill in what it doesn't supply (screenshots, descriptions…).
 */
val DEFAULT_SCRAPER_ORDER: List<ScraperId>
    get() = listOf(ScraperId.STEAMGRIDDB, ScraperId.SCREENSCRAPER, ScraperId.IGDB, ScraperId.THEGAMESDB)

enum class ScraperId(val label: String) {
    SCREENSCRAPER("ScreenScraper"),
    STEAMGRIDDB("SteamGridDB"),
    IGDB("IGDB"),
    THEGAMESDB("TheGamesDB"),
}

data class ScraperCredentials(
    val ssUser: String = "",
    val ssPassword: String = "",
    val ssDevId: String = "",
    val ssDevPassword: String = "",
    val steamGridDbKey: String = "",
    val tgdbKey: String = "",
    val igdbClientId: String = "",
    val igdbClientSecret: String = "",
)

data class AppSettings(
    val onboardingComplete: Boolean = false,
    val theme: ThemeId = ThemeId.DARK,
    val display: DisplaySettings = DisplaySettings(),
    val sidebarMode: SidebarMode = SidebarMode.HIDDEN,
    val swapConfirmButtons: Boolean = false,
    /** Whether the sidebar's Platforms section is expanded; remembered between openings and app restarts. */
    val sidebarPlatformsOpen: Boolean = true,
    val credentials: ScraperCredentials = ScraperCredentials(),
    val scraperPriority: List<ScraperId> = DEFAULT_SCRAPER_ORDER,
    val disabledScrapers: Set<ScraperId> = emptySet(),
    val autoScrape: Boolean = true,
    val preferredRegion: String = "us",
    val language: String = "en",
    val showHiddenGames: Boolean = false,
)
