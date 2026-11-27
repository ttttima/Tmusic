package com.ttttima.tmusic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.components.LocalBottomChromeHeight
import com.ttttima.tmusic.ui.components.LocalHazeState
import com.ttttima.tmusic.ui.components.frostedGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ttttima.tmusic.appContainer
import com.ttttima.tmusic.ui.components.EaseOut
import com.ttttima.tmusic.ui.components.NavItem
import com.ttttima.tmusic.ui.components.TmusicBottomBar
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.library.LibraryScreen
import com.ttttima.tmusic.ui.player.MiniPlayer
import com.ttttima.tmusic.ui.player.NowPlayingScreen
import com.ttttima.tmusic.ui.playlists.PlaylistDetailScreen
import com.ttttima.tmusic.ui.playlists.PlaylistsScreen
import com.ttttima.tmusic.ui.settings.SettingsScreen
import com.ttttima.tmusic.ui.theme.TmusicColors

object Routes {
    const val Library = "library"
    const val Playlists = "playlists"
    const val PlaylistDetail = "playlist/{id}"
    const val Settings = "settings"
    const val NowPlaying = "now-playing"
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
    val playback = LocalContext.current.appContainer.playback
    val player by playback.state.collectAsStateWithLifecycle()
    // Connect early so the mini player reflects playback that was already running.
    LaunchedEffect(Unit) { runCatching { playback.connect() } }
    // Spec 6.4: check GitHub on every launch. Skipped in debug builds, which are always "older"
    // than any release and can't be updated by a release-signed APK anyway.
    val updates = LocalContext.current.appContainer.updates
    LaunchedEffect(Unit) { if (!com.ttttima.tmusic.BuildConfig.DEBUG) updates.check(userInitiated = false) }
    com.ttttima.tmusic.ui.update.UpdateDialogHost(updates)
    val onNowPlaying = route == Routes.NowPlaying

    // Frosted glass: the screens are the blur source; the mini player and bottom bar float over
    // them, and lists pad their bottom by the chrome's height so they can scroll underneath.
    val hazeState = rememberHazeState()
    val density = LocalDensity.current
    var measuredChrome by remember { mutableStateOf(0.dp) }
    val chromeHeight = if (onNowPlaying) 0.dp else measuredChrome

    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalBottomChromeHeight provides chromeHeight,
    ) {
    Box(Modifier.fillMaxSize().background(TmusicColors.Background)) {
      // Backdrop + screens are the blur source for the floating chrome.
      Box(Modifier.fillMaxSize().hazeSource(hazeState)) {
        com.ttttima.tmusic.ui.components.AmbientBackdrop(player.current?.coverPath)
        // Screens animate their own entry (Reveal), so the host doesn't cross-fade. Now Playing
        // slides up from the mini player with a plain ease-out.
        NavHost(
            navController = nav,
            startDestination = Routes.Library,
            modifier = Modifier.fillMaxSize(),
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
            composable(
                Routes.NowPlaying,
                enterTransition = { slideInVertically(tween(300, easing = EaseOut)) { it / 6 } + fadeIn(tween(300)) },
                popExitTransition = { slideOutVertically(tween(250, easing = EaseOut)) { it / 6 } + fadeOut(tween(250)) },
            ) {
                NowPlayingScreen(
                    controller = playback,
                    onClose = { nav.popBackStack() },
                    extraControls = { com.ttttima.tmusic.ui.tracks.NowPlayingAudioControls() },
                )
            }
        }
      } // end blur source

        if (!onNowPlaying) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { measuredChrome = with(density) { it.height.toDp() } },
            ) {
                AnimatedVisibility(visible = player.current != null) {
                    MiniPlayer(
                        state = player,
                        controller = playback,
                        onOpen = { nav.navigate(Routes.NowPlaying) { launchSingleTop = true } },
                    )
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
                    modifier = Modifier.frostedGlass(RectangleShape),
                )
            }
        }
    }
    }
}
