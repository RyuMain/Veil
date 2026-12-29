package com.example.veil.ui.shell

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.veil.ui.detail.GameDetailScreen
import com.example.veil.ui.library.HomeScreen
import com.example.veil.ui.onboarding.OnboardingScreen
import com.example.veil.ui.platforms.AddPlatformScreen
import com.example.veil.ui.platforms.BulkImportScreen
import com.example.veil.ui.platforms.ManagePlatformsScreen
import com.example.veil.ui.platforms.PlatformEditScreen
import com.example.veil.ui.settings.DisplaySettingsScreen
import com.example.veil.ui.settings.PlayerEditScreen
import com.example.veil.ui.settings.SettingsHub
import com.example.veil.ui.tips.TipsScreen

@Composable
fun VeilNavHost(startOnboarding: Boolean) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }

    NavHost(
        navController = nav,
        startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
        enterTransition = { slideInHorizontally { it / 6 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 6 } + fadeOut() },
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onFinished = {
                nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.HOME) { HomeScreen(onNavigate = go) }
        composable("game/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            GameDetailScreen(gameId = entry.arguments?.getLong("id") ?: 0L, onBack = back)
        }

        composable(Routes.ADD_PLATFORM) {
            AddPlatformScreen(onBack = back, onCreated = { id ->
                nav.navigate(Routes.editPlatform(id)) { popUpTo(Routes.ADD_PLATFORM) { inclusive = true } }
            })
        }
        composable(Routes.MANAGE_PLATFORMS) {
            ManagePlatformsScreen(onBack = back, onEdit = { go(Routes.editPlatform(it)) },
                onAdd = { go(Routes.ADD_PLATFORM) }, onBulk = { go(Routes.BULK_IMPORT) })
        }
        composable(Routes.BULK_IMPORT) { BulkImportScreen(onBack = back) }
        composable(
            "platform/edit/{id}?pick={pick}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("pick") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            PlatformEditScreen(
                platformId = entry.arguments?.getString("id").orEmpty(),
                pickApps = entry.arguments?.getBoolean("pick") == true,
                onBack = back,
                onDisplay = { go(Routes.displayFor(it)) },
                onPlayers = { go(Routes.editPlayer("new")) },
            )
        }

        composable(
            "settings?section={section}",
            arguments = listOf(navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry -> SettingsHub(entry.arguments?.getString("section"), onBack = back, onNavigate = go) }
        composable(
            "settings/display?platform={platform}",
            arguments = listOf(navArgument("platform") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry -> DisplaySettingsScreen(entry.arguments?.getString("platform"), onBack = back) }
        composable(Routes.TIPS) { TipsScreen(onBack = back, onNavigate = go) }
        composable("settings/player/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            val id = entry.arguments?.getString("id")
            PlayerEditScreen(playerId = id.takeIf { it != "new" }, onBack = back)
        }
    }
}
