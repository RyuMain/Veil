package com.example.veil.data.launch

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isGame: Boolean,
)

/**
 * Package-visibility aware lookup of installed apps. The manifest declares a `<queries>` element for
 * MAIN/LAUNCHER, which makes every launchable app (all emulators included) visible on API 30+
 * without requesting QUERY_ALL_PACKAGES.
 */
class InstalledApps(private val context: Context) {
    private val pm: PackageManager get() = context.packageManager

    @Volatile private var cache: Set<String>? = null

    suspend fun launchablePackages(refresh: Boolean = false): Set<String> = withContext(Dispatchers.IO) {
        cache?.takeIf { !refresh } ?: run {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet().also { cache = it }
        }
    }

    fun isInstalled(packageName: String): Boolean = try {
        pm.getPackageInfo(packageName, 0); true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** First installed package of [candidates], honoring their preference order. */
    fun firstInstalled(candidates: List<String>): String? = candidates.firstOrNull { isInstalled(it) }

    suspend fun launchableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .asSequence()
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { ai ->
                @Suppress("DEPRECATION")
                val isGame = ai.category == ApplicationInfo.CATEGORY_GAME ||
                    (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                InstalledApp(ai.packageName, pm.getApplicationLabel(ai).toString(), isGame)
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

}
