package com.ttttima.tmusic.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ttttima.tmusic.ui.components.NavItem
import com.ttttima.tmusic.ui.components.TmusicBottomBar
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.library.LibraryScreen
import com.ttttima.tmusic.ui.playlists.PlaylistDetailScreen
import com.ttttima.tmusic.ui.playlists.PlaylistsScreen
import com.ttttima.tmusic.ui.settings.SettingsScreen
import com.ttttima.tmusic.ui.theme.TmusicColors

object Routes {
    const val Library = "library"
    const val Playlists = "playlists"
    const val PlaylistDetail = "playlist/{id}"
    const val Settings = "settings"
    fun playlist(id: Long) = "playlist/$id"
}

private val Tabs = listOf(
    Routes.Library to NavItem("Library", TmusicIcons.Library),
    Routes.Playlists to NavItem("Playlists", TmusicIcons.Playlists),
    Routes.Settings to NavItem("Settings", TmusicIcons.Settings),
)

@Composable
fun TmusicNavHost() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val selectedTab = when {
        route == Routes.Settings -> 2
        route == Routes.Playlists || route == Routes.PlaylistDetail -> 1
        else -> 0
    }

    Column(Modifier.fillMaxSize().background(TmusicColors.Background)) {
        // Screens animate their own entry (Reveal), so the host doesn't cross-fade.
        NavHost(
            navController = nav,
            startDestination = Routes.Library,
            modifier = Modifier.weight(1f),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            composable(Routes.Library) { LibraryScreen() }
            composable(Routes.Playlists) {
                PlaylistsScreen(onOpen = { nav.navigate(Routes.playlist(it)) })
            }
            composable(
                Routes.PlaylistDetail,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) {
                PlaylistDetailScreen(onBack = { nav.popBackStack() })
            }
            composable(Routes.Settings) { SettingsScreen() }
        }

        TmusicBottomBar(
            items = Tabs.map { it.second },
            selectedIndex = selectedTab,
            onSelect = { index ->
                nav.navigate(Tabs[index].first) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
        )
    }
}
