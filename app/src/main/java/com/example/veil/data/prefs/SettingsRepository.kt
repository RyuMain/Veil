package com.example.veil.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.veil.BuildConfig
import com.example.veil.domain.model.AppSettings
import com.example.veil.domain.model.DisplaySettings
import com.example.veil.domain.model.ScraperCredentials
import com.example.veil.domain.model.DEFAULT_SCRAPER_ORDER
import com.example.veil.domain.model.ScraperId
import com.example.veil.domain.model.SidebarMode
import com.example.veil.domain.model.ThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "veil_settings")

class SettingsRepository(private val context: Context, private val json: Json) {

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_complete")
        val theme = stringPreferencesKey("theme")
        val display = stringPreferencesKey("display")
        val sidebar = stringPreferencesKey("sidebar_mode")
        val swapButtons = booleanPreferencesKey("swap_confirm")
        val sidebarPlatformsOpen = booleanPreferencesKey("sidebar_platforms_open")
        val ssUser = stringPreferencesKey("ss_user")
        val ssPassword = stringPreferencesKey("ss_password")
        val ssDevId = stringPreferencesKey("ss_dev_id")
        val ssDevPassword = stringPreferencesKey("ss_dev_password")
        val sgdbKey = stringPreferencesKey("sgdb_key")
        val tgdbKey = stringPreferencesKey("tgdb_key")
        val igdbId = stringPreferencesKey("igdb_client_id")
        val igdbSecret = stringPreferencesKey("igdb_client_secret")
        val scraperPriority = stringPreferencesKey("scraper_priority")
        val disabledScrapers = stringPreferencesKey("scraper_disabled")
        val autoScrape = booleanPreferencesKey("auto_scrape")
        val region = stringPreferencesKey("region")
        val language = stringPreferencesKey("language")
        val showHidden = booleanPreferencesKey("show_hidden")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings(): AppSettings {
        val display = this[Keys.display]?.let {
            runCatching { json.decodeFromString<DisplaySettings>(it) }.getOrNull()
        } ?: DisplaySettings()
        val priority = this[Keys.scraperPriority]?.split(",")
            ?.mapNotNull { name -> ScraperId.entries.firstOrNull { it.name == name } }
            ?.let { saved -> saved + DEFAULT_SCRAPER_ORDER.filterNot { it in saved } }
            ?: DEFAULT_SCRAPER_ORDER
        val disabled = this[Keys.disabledScrapers]?.split(",")
            ?.mapNotNull { name -> ScraperId.entries.firstOrNull { it.name == name } }?.toSet()
            ?: emptySet()
        return AppSettings(
            onboardingComplete = this[Keys.onboarding] ?: false,
            theme = this[Keys.theme]?.let { runCatching { ThemeId.valueOf(it) }.getOrNull() } ?: ThemeId.DARK,
            display = display,
            sidebarMode = this[Keys.sidebar]?.let { runCatching { SidebarMode.valueOf(it) }.getOrNull() }
                ?: SidebarMode.HIDDEN,
            swapConfirmButtons = this[Keys.swapButtons] ?: false,
            sidebarPlatformsOpen = this[Keys.sidebarPlatformsOpen] ?: true,
            credentials = ScraperCredentials(
                ssUser = this[Keys.ssUser].orEmpty(),
                ssPassword = this[Keys.ssPassword].orEmpty(),
                // Fall back to developer credentials injected at build time from local.properties.
                ssDevId = this[Keys.ssDevId].orEmpty().ifBlank { BuildConfig.SS_DEV_ID },
                ssDevPassword = this[Keys.ssDevPassword].orEmpty().ifBlank { BuildConfig.SS_DEV_PASSWORD },
                steamGridDbKey = this[Keys.sgdbKey].orEmpty(),
                tgdbKey = this[Keys.tgdbKey].orEmpty(),
                igdbClientId = this[Keys.igdbId].orEmpty(),
                igdbClientSecret = this[Keys.igdbSecret].orEmpty(),
            ),
            scraperPriority = priority,
            disabledScrapers = disabled,
            autoScrape = this[Keys.autoScrape] ?: true,
            preferredRegion = this[Keys.region] ?: "us",
            language = this[Keys.language] ?: "en",
            showHiddenGames = this[Keys.showHidden] ?: false,
        )
    }

    suspend fun setOnboardingComplete(done: Boolean) = context.dataStore.edit { it[Keys.onboarding] = done }
    suspend fun setTheme(theme: ThemeId) = context.dataStore.edit { it[Keys.theme] = theme.name }
    suspend fun setDisplay(display: DisplaySettings) =
        context.dataStore.edit { it[Keys.display] = json.encodeToString(display) }
    suspend fun setSidebarMode(mode: SidebarMode) = context.dataStore.edit { it[Keys.sidebar] = mode.name }
    suspend fun setSwapConfirm(swap: Boolean) = context.dataStore.edit { it[Keys.swapButtons] = swap }
    suspend fun setSidebarPlatformsOpen(open: Boolean) = context.dataStore.edit { it[Keys.sidebarPlatformsOpen] = open }
    suspend fun setAutoScrape(enabled: Boolean) = context.dataStore.edit { it[Keys.autoScrape] = enabled }
    suspend fun setShowHidden(show: Boolean) = context.dataStore.edit { it[Keys.showHidden] = show }
    suspend fun setRegion(region: String) = context.dataStore.edit { it[Keys.region] = region }
    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[Keys.language] = lang }

    suspend fun setScraperPriority(order: List<ScraperId>) =
        context.dataStore.edit { it[Keys.scraperPriority] = order.joinToString(",") { s -> s.name } }

    suspend fun setScraperEnabled(id: ScraperId, enabled: Boolean) = context.dataStore.edit { prefs ->
        val current = prefs[Keys.disabledScrapers]?.split(",")?.filter { it.isNotBlank() }?.toMutableSet()
            ?: mutableSetOf()
        if (enabled) current.remove(id.name) else current.add(id.name)
        prefs[Keys.disabledScrapers] = current.joinToString(",")
    }

    suspend fun setCredentials(c: ScraperCredentials) = context.dataStore.edit {
        it[Keys.ssUser] = c.ssUser.trim()
        it[Keys.ssPassword] = c.ssPassword
        // Don't persist the BuildConfig fallback back into prefs.
        it[Keys.ssDevId] = if (c.ssDevId == BuildConfig.SS_DEV_ID) "" else c.ssDevId.trim()
        it[Keys.ssDevPassword] = if (c.ssDevPassword == BuildConfig.SS_DEV_PASSWORD) "" else c.ssDevPassword
        it[Keys.sgdbKey] = c.steamGridDbKey.trim()
        it[Keys.tgdbKey] = c.tgdbKey.trim()
        it[Keys.igdbId] = c.igdbClientId.trim()
        it[Keys.igdbSecret] = c.igdbClientSecret.trim()
    }

    /** Raw snapshot for backup export (excludes secrets). */
    suspend fun exportable(): Map<String, String> {
        val prefs = context.dataStore.data.first()
        val secrets = setOf(Keys.ssPassword.name, Keys.ssDevPassword.name, Keys.igdbSecret.name)
        return prefs.asMap().filterKeys { it.name !in secrets }.map { (k, v) -> k.name to v.toString() }.toMap()
    }

    suspend fun importFrom(map: Map<String, String>) = context.dataStore.edit { prefs ->
        map[Keys.theme.name]?.let { prefs[Keys.theme] = it }
        map[Keys.display.name]?.let { prefs[Keys.display] = it }
        map[Keys.sidebar.name]?.let { prefs[Keys.sidebar] = it }
        map[Keys.region.name]?.let { prefs[Keys.region] = it }
        map[Keys.language.name]?.let { prefs[Keys.language] = it }
        map[Keys.scraperPriority.name]?.let { prefs[Keys.scraperPriority] = it }
        map[Keys.ssUser.name]?.let { prefs[Keys.ssUser] = it }
        map[Keys.sgdbKey.name]?.let { prefs[Keys.sgdbKey] = it }
        map[Keys.tgdbKey.name]?.let { prefs[Keys.tgdbKey] = it }
        map[Keys.igdbId.name]?.let { prefs[Keys.igdbId] = it }
        map[Keys.autoScrape.name]?.let { prefs[Keys.autoScrape] = it.toBoolean() }
        map[Keys.swapButtons.name]?.let { prefs[Keys.swapButtons] = it.toBoolean() }
    }
}
