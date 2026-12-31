package io.github.davidbouyssel.gratitude.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.davidbouyssel.gratitude.AppServices
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.ui.backup.ExportRoute
import io.github.davidbouyssel.gratitude.ui.backup.ImportRoute
import io.github.davidbouyssel.gratitude.ui.calendar.CalendarRoute
import io.github.davidbouyssel.gratitude.ui.common.rememberToday
import io.github.davidbouyssel.gratitude.ui.day.DayRoute
import io.github.davidbouyssel.gratitude.ui.settings.LabelsRoute
import io.github.davidbouyssel.gratitude.ui.settings.ResetScreen
import io.github.davidbouyssel.gratitude.ui.settings.SettingsRoute
import io.github.davidbouyssel.gratitude.ui.stats.StatsRoute
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab(val route: String, @StringRes val label: Int) {
    TODAY("today", R.string.tab_today),
    CALENDAR("calendar", R.string.tab_calendar),
    STATS("stats", R.string.tab_stats),
    SETTINGS("settings", R.string.tab_settings),
}

@Composable
private fun Tab.icon(): ImageVector = when (this) {
    Tab.TODAY -> Icons.Default.Edit
    Tab.CALENDAR -> Icons.Default.DateRange
    Tab.STATS -> ImageVector.vectorResource(R.drawable.ic_stats)
    Tab.SETTINGS -> Icons.Default.Settings
}

@Composable
fun MainNavigation(services: AppServices, repository: JournalRepository) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val scope = rememberCoroutineScope()
    val onSaved: () -> Unit = { scope.launch { services.reminders.onJournalSaved() } }
    val currentTab = Tab.entries.find { it.route == entry?.destination?.route }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentTab != null) {
                TabBar(currentTab) { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController,
            startDestination = Tab.TODAY.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Tab.TODAY.route) {
                DayRoute(repository, rememberToday(services.today), isToday = true, onSaved)
            }
            composable(Tab.CALENDAR.route) {
                CalendarRoute(repository, rememberToday(services.today)) { navController.navigate("day/${it.toEpochDay()}") }
            }
            composable("day/{day}", listOf(navArgument("day") { type = NavType.LongType })) { backStackEntry ->
                val date = LocalDate.ofEpochDay(checkNotNull(backStackEntry.arguments).getLong("day"))
                DayRoute(
                    repository,
                    date,
                    isToday = date == rememberToday(services.today),
                    onSaved = onSaved,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Tab.STATS.route) { StatsRoute(repository, rememberToday(services.today)) }
            composable(Tab.SETTINGS.route) {
                SettingsRoute(
                    services,
                    onOpenLabels = { navController.navigate("labels/$it") },
                    onOpenExport = { navController.navigate("export") },
                    onOpenImport = { navController.navigate("import") },
                    onOpenReset = { navController.navigate("reset") },
                )
            }
            composable("export") {
                ExportRoute(repository, services.today, onBack = { navController.popBackStack() })
            }
            composable("import") {
                ImportRoute(repository, services.today, onImported = onSaved, onBack = { navController.popBackStack() })
            }
            composable("reset") {
                ResetScreen(services.eraseEverything, onBack = { navController.popBackStack() })
            }
            composable("labels/{kind}") { backStackEntry ->
                val kind = LabelKind.valueOf(checkNotNull(backStackEntry.arguments?.getString("kind")))
                LabelsRoute(repository, kind, onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon(), contentDescription = null) },
                label = { Text(stringResource(tab.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}
