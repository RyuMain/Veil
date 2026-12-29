package com.example.veil.domain.model

import kotlinx.serialization.Serializable

/**
 * A system that Veil knows how to organize (NES, PS2, Switch…). Shipped in
 * `assets/catalog/platforms.json` and importable by power users, so adding a new system
 * is a data change, not a code change.
 */
@Serializable
data class PlatformDefinition(
    val id: String,
    val name: String,
    val shortName: String,
    val manufacturer: String = "",
    val year: Int? = null,
    val category: String = "console",
    val extensions: List<String> = emptyList(),
    /** Folder names (normalized, alphanumeric) that auto-match this platform during bulk import. */
    val folderAliases: List<String> = emptyList(),
    val screenscraperId: Int? = null,
    val tgdbId: Int? = null,
    val igdbId: Int? = null,
    /** Width / height of the typical physical box art, used for the "platform" aspect mode. */
    val boxAspect: Float = 0.72f,
    val color: String = "#5B6CFF",
) {
    val isAndroid: Boolean get() = category == ANDROID_CATEGORY

    companion object {
        const val ANDROID_CATEGORY = "android"
    }
}

/**
 * An emulator ("player") profile. Describes how to build the launch Intent for a ROM.
 * Built-ins live in `assets/catalog/players.json`; user-created/edited players are stored in Room
 * as the same JSON shape and shadow built-ins that share the same [id].
 */
@Serializable
data class PlayerDefinition(
    val id: String,
    val name: String,
    /** Candidate application IDs, in preference order (e.g. Gold before free). Empty = no specific app. */
    val packages: List<String> = emptyList(),
    /** Platform ids this player supports. "*" means any platform. */
    val platforms: List<String> = emptyList(),
    val priority: Int = 0,
    val notes: String? = null,
    /** RetroArch-style per-platform core names, substituted into `{core}`. */
    val cores: Map<String, String> = emptyMap(),
    val launch: LaunchTemplate = LaunchTemplate(),
    val custom: Boolean = false,
) {
    fun supports(platformId: String) = "*" in platforms || platformId in platforms
}

/**
 * Declarative Intent description. Every string field may contain placeholders:
 *
 * | Placeholder    | Value                                                                 |
 * |----------------|-----------------------------------------------------------------------|
 * | `{rom_uri}`    | SAF document URI (`content://…`). Preferred — works with scoped storage. |
 * | `{rom_path}`   | Best-effort real file path (`/storage/…`) derived from the SAF URI.    |
 * | `{rom_name}`   | File name incl. extension                                               |
 * | `{rom_stem}`   | File name without extension                                             |
 * | `{rom_dir}`    | Best-effort parent directory path                                       |
 * | `{package}`    | The installed package that was resolved from [PlayerDefinition.packages] |
 * | `{core}`       | RetroArch core for the platform                                         |
 * | `{title}`      | Game title                                                              |
 *
 * Alternatively [amCommand] may hold an `adb shell am start`-style argument string
 * (e.g. `-n pkg/.Activity -a android.intent.action.VIEW -d {rom_uri} --ez boot true`), which is
 * handy for pasting configurations from other frontends.
 */
@Serializable
data class LaunchTemplate(
    val activity: String? = null,
    val action: String? = "android.intent.action.VIEW",
    val category: String? = null,
    val data: String? = null,
    val mimeType: String? = null,
    val extras: List<IntentExtra> = emptyList(),
    val flags: List<String> = listOf("NEW_TASK", "CLEAR_TASK"),
    val chooser: Boolean = false,
    val amCommand: String? = null,
)

@Serializable
data class IntentExtra(
    val key: String,
    val value: String,
    val type: ExtraType = ExtraType.STRING,
)

@Serializable
enum class ExtraType { STRING, BOOL, INT, LONG, FLOAT, URI, STRING_ARRAY }
