package com.collingstudio.netpulse.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.collingstudio.netpulse.AppContainer
import com.collingstudio.netpulse.R
import com.collingstudio.netpulse.ui.screens.AboutScreen
import com.collingstudio.netpulse.ui.screens.AnalyzerScreen
import com.collingstudio.netpulse.ui.screens.DnsScreen
import com.collingstudio.netpulse.ui.screens.HistoryDetailScreen
import com.collingstudio.netpulse.ui.screens.HistoryScreen
import com.collingstudio.netpulse.ui.screens.HomeScreen
import com.collingstudio.netpulse.ui.screens.MonitorScreen
import com.collingstudio.netpulse.ui.screens.PingScreen
import com.collingstudio.netpulse.ui.screens.SettingsScreen
import com.collingstudio.netpulse.ui.screens.SpeedTestScreen
import com.collingstudio.netpulse.ui.screens.TestsScreen
import com.collingstudio.netpulse.ui.screens.TracerouteScreen
import com.collingstudio.netpulse.ui.screens.WifiScreen

object Routes {
    const val HOME = "home"
    const val TESTS = "tests"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val SPEED = "speed"
    const val PING = "ping"
    const val DNS = "dns"
    const val TRACE = "trace"
    const val WIFI = "wifi"
    const val MONITOR = "monitor"
    const val ANALYZER = "analyzer"
    const val ABOUT = "about"
    const val DETAIL = "detail/{id}"
    fun detail(id: Long) = "detail/$id"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    Tab(Routes.TESTS, R.string.nav_tests, Icons.Filled.Speed),
    Tab(Routes.HISTORY, R.string.nav_history, Icons.Filled.History),
    Tab(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun NetPulseRoot(container: AppContainer) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(visible = showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { navigateTab(nav, tab.route) },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.label)) },
                            colors = NavigationBarItemDefaults.colors(),
                        )
                    }
                }
            }
        },
    ) { padding ->
        val back: () -> Unit = { nav.popBackStack() }
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding)) {
            composable(Routes.HOME) {
                HomeScreen(container,
                    onStartTest = { nav.navigate(Routes.SPEED) },
                    onOpenAnalyzer = { nav.navigate(Routes.ANALYZER) },
                    onOpenDetail = { nav.navigate(Routes.detail(it)) })
            }
            composable(Routes.TESTS) {
                TestsScreen(
                    onSpeed = { nav.navigate(Routes.SPEED) }, onPing = { nav.navigate(Routes.PING) },
                    onDns = { nav.navigate(Routes.DNS) }, onTrace = { nav.navigate(Routes.TRACE) },
                    onWifi = { nav.navigate(Routes.WIFI) }, onMonitor = { nav.navigate(Routes.MONITOR) },
                    onAnalyzer = { nav.navigate(Routes.ANALYZER) })
            }
            composable(Routes.HISTORY) { HistoryScreen(container) { nav.navigate(Routes.detail(it)) } }
            composable(Routes.SETTINGS) { SettingsScreen(container) { nav.navigate(Routes.ABOUT) } }
            composable(Routes.SPEED) { SpeedTestScreen(container, back) }
            composable(Routes.PING) { PingScreen(container, back) }
            composable(Routes.DNS) { DnsScreen(container, back) }
            composable(Routes.TRACE) { TracerouteScreen(container, back) }
            composable(Routes.WIFI) { WifiScreen(container, back) }
            composable(Routes.MONITOR) { MonitorScreen(container, back) }
            composable(Routes.ANALYZER) { AnalyzerScreen(container, back) }
            composable(Routes.ABOUT) { AboutScreen(back) }
            composable(Routes.DETAIL, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                HistoryDetailScreen(container, e.arguments?.getLong("id") ?: 0L, back)
            }
        }
    }
}

private fun navigateTab(nav: NavHostController, route: String) {
    nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
