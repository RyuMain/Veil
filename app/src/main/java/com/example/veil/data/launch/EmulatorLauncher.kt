package com.example.veil.data.launch

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.example.veil.data.db.GameEntity
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.repo.LibraryRepository
import com.example.veil.data.repo.PlayerRepository
import com.example.veil.data.scan.SafPaths
import com.example.veil.data.scan.TitleCleaner
import com.example.veil.domain.model.ExtraType
import com.example.veil.domain.model.LaunchTemplate
import com.example.veil.domain.model.PlayerDefinition

sealed interface LaunchResult {
    data object Success : LaunchResult
    data class Failure(val message: String) : LaunchResult
}

/**
 * Builds and fires the Intent that boots a game in an external emulator.
 *
 * Resolution order for the player: per-game override → platform default → best installed player
 * for the platform → generic "Open with…" chooser.
 *
 * Non-obvious details:
 *  - **URI permissions**: Veil holds a persisted grant on the ROM folder; the emulator doesn't. We add
 *    FLAG_GRANT_READ/WRITE_URI_PERMISSION, but Android only applies those flags to the Intent's `data`
 *    and `ClipData`, *not* to extras. Emulators like DuckStation and melonDS receive the ROM URI in an
 *    extra, so every content:// URI we put anywhere is also attached as ClipData so the grant covers it.
 *  - **Task flags**: NEW_TASK|CLEAR_TASK makes the emulator start fresh with the selected ROM instead of
 *    resuming whatever game it last had open.
 *  - **Package variants**: a player lists several application IDs (free/Gold/nightly/forks). Activity
 *    class names are stable across them, so the component is (installed package, class).
 */
class EmulatorLauncher(
    private val context: Context,
    private val players: PlayerRepository,
    private val library: LibraryRepository,
) {
    data class Resolved(val player: PlayerDefinition, val packageName: String?)

    suspend fun resolvePlayer(game: GameEntity, platform: PlatformEntity): Resolved? {
        val candidates = buildList {
            game.playerOverrideId?.let { add(it) }
            platform.defaultPlayerId?.let { add(it) }
        }
        for (id in candidates) {
            val def = players.get(id) ?: continue
            val resolved = players.resolve(def)
            if (resolved.isAvailable) return Resolved(def, resolved.installedPackage)
        }
        val best = players.resolvedFor(platform.id).firstOrNull { it.isAvailable } ?: return null
        return Resolved(best.definition, best.installedPackage)
    }

    suspend fun launch(game: GameEntity, platform: PlatformEntity): LaunchResult {
        if (game.uri.startsWith(LibraryRepository.ANDROID_URI_PREFIX)) return launchAndroidApp(game)

        val resolved = resolvePlayer(game, platform)
            ?: return LaunchResult.Failure("No emulator installed for ${platform.name}. Pick one in platform settings.")
        val intent = try {
            buildIntent(game, platform, resolved.player, resolved.packageName)
        } catch (e: IllegalArgumentException) {
            return LaunchResult.Failure("Invalid launch configuration for ${resolved.player.name}: ${e.message}")
        }
        return start(intent, resolved.player.name).also {
            if (it is LaunchResult.Success) library.markPlayed(game.id)
        }
    }

    private suspend fun launchAndroidApp(game: GameEntity): LaunchResult {
        val pkg = game.uri.removePrefix(LibraryRepository.ANDROID_URI_PREFIX)
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return LaunchResult.Failure("${game.title} is no longer installed.")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(intent, game.title).also { if (it is LaunchResult.Success) library.markPlayed(game.id) }
    }

    private fun start(intent: Intent, name: String): LaunchResult = try {
        context.startActivity(intent)
        LaunchResult.Success
    } catch (_: ActivityNotFoundException) {
        LaunchResult.Failure("$name couldn't be started. It may not be installed, or its launch activity changed.")
    } catch (e: SecurityException) {
        LaunchResult.Failure("$name refused the launch request (${e.message}).")
    }

    fun buildIntent(game: GameEntity, platform: PlatformEntity, player: PlayerDefinition, pkg: String?): Intent {
        val vars = placeholders(game, platform, player, pkg)
        fun sub(s: String?): String? = s?.let { substitute(it, vars) }

        // A raw `am start` command takes precedence over the structured template.
        player.launch.amCommand?.takeIf { it.isNotBlank() }?.let { cmd ->
            val parsed = AmCommandParser.parse(substitute(cmd, vars))
            val template: LaunchTemplate = parsed.template.copy(chooser = player.launch.chooser)
            return buildFromTemplate(template, pkg ?: parsed.packageName, ::sub, alreadySubstituted = true)
        }
        return buildFromTemplate(player.launch, pkg, ::sub, alreadySubstituted = false)
    }

    private fun buildFromTemplate(
        t: LaunchTemplate,
        pkg: String?,
        sub: (String?) -> String?,
        alreadySubstituted: Boolean,
    ): Intent {
        fun v(s: String?) = if (alreadySubstituted) s else sub(s)
        val intent = Intent(v(t.action) ?: Intent.ACTION_VIEW)
        val contentUris = mutableListOf<Uri>()

        t.category?.let { intent.addCategory(v(it)) }

        val data = v(t.data)?.takeIf { it.isNotBlank() }?.toUri()
        val mime = v(t.mimeType)?.takeIf { it.isNotBlank() }
        when {
            data != null && mime != null -> intent.setDataAndType(data, mime)
            data != null -> intent.data = data
            mime != null -> intent.type = mime
        }
        if (data?.scheme == "content") contentUris += data

        for (extra in t.extras) {
            val key = v(extra.key) ?: continue
            val value = v(extra.value).orEmpty()
            when (extra.type) {
                ExtraType.STRING -> intent.putExtra(key, value)
                ExtraType.BOOL -> intent.putExtra(key, value.toBooleanStrictOrNull() ?: (value == "1"))
                ExtraType.INT -> intent.putExtra(key, value.toIntOrNull() ?: 0)
                ExtraType.LONG -> intent.putExtra(key, value.toLongOrNull() ?: 0L)
                ExtraType.FLOAT -> intent.putExtra(key, value.toFloatOrNull() ?: 0f)
                ExtraType.URI -> intent.putExtra(key, value.toUri())
                ExtraType.STRING_ARRAY -> intent.putExtra(key, value.split(',').map { it.trim() }.toTypedArray())
            }
            if (value.startsWith("content://")) contentUris += value.toUri()
        }

        val activity = v(t.activity)?.takeIf { it.isNotBlank() }
        when {
            activity != null && pkg != null ->
                intent.component = ComponentName(pkg, if (activity.startsWith(".")) pkg + activity else activity)
            activity != null && activity.contains('/') -> // "pkg/.Activity" form
                ComponentName.unflattenFromString(activity)?.let { intent.component = it }
            pkg != null -> intent.setPackage(pkg)
        }

        var flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        for (f in t.flags) flags = flags or (FLAG_MAP[f.uppercase()] ?: 0)
        if (flags and Intent.FLAG_ACTIVITY_NEW_TASK == 0) flags = flags or Intent.FLAG_ACTIVITY_NEW_TASK
        intent.addFlags(flags)

        if (contentUris.isNotEmpty()) {
            val clip = ClipData.newRawUri("rom", contentUris.first())
            contentUris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            intent.clipData = clip
        }

        if (t.chooser) {
            return Intent.createChooser(intent, "Open with").addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        return intent
    }

    private fun placeholders(
        game: GameEntity,
        platform: PlatformEntity,
        player: PlayerDefinition,
        pkg: String?,
    ): Map<String, String> {
        val path = SafPaths.toFilePath(game.uri)
        return mapOf(
            "rom_uri" to game.uri,
            "rom_path" to (path ?: game.uri),
            "rom_dir" to (SafPaths.parentPath(path) ?: ""),
            "rom_name" to game.fileName,
            "rom_stem" to TitleCleaner.stem(game.fileName),
            "title" to game.title,
            "package" to (pkg ?: player.packages.firstOrNull().orEmpty()),
            "core" to (platform.coreOverride ?: player.cores[platform.catalogId] ?: player.cores[platform.id] ?: ""),
            "platform" to platform.catalogId,
        )
    }

    companion object {
        private val PLACEHOLDER = Regex("""\{([a-z_]+)\}""")

        fun substitute(s: String, vars: Map<String, String>): String =
            PLACEHOLDER.replace(s) { m -> vars[m.groupValues[1]] ?: m.value }

        val FLAG_MAP = mapOf(
            "NEW_TASK" to Intent.FLAG_ACTIVITY_NEW_TASK,
            "CLEAR_TASK" to Intent.FLAG_ACTIVITY_CLEAR_TASK,
            "CLEAR_TOP" to Intent.FLAG_ACTIVITY_CLEAR_TOP,
            "SINGLE_TOP" to Intent.FLAG_ACTIVITY_SINGLE_TOP,
            "NO_HISTORY" to Intent.FLAG_ACTIVITY_NO_HISTORY,
            "NO_ANIMATION" to Intent.FLAG_ACTIVITY_NO_ANIMATION,
            "MULTIPLE_TASK" to Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
            "EXCLUDE_FROM_RECENTS" to Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )
    }
}
