package id.tsi.imip.workcalendar.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.tsi.imip.workcalendar.ui.screens.CalendarScreen
import id.tsi.imip.workcalendar.ui.screens.DaySheet
import id.tsi.imip.workcalendar.ui.screens.HistoryScreen
import id.tsi.imip.workcalendar.ui.screens.HolidaysScreen
import id.tsi.imip.workcalendar.ui.screens.HomeScreen
import id.tsi.imip.workcalendar.ui.screens.LeaveScreen
import id.tsi.imip.workcalendar.ui.screens.SearchScreen
import id.tsi.imip.workcalendar.ui.screens.SettingsScreen
import java.time.LocalDate

private enum class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("home", "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
    CALENDAR("calendar", "Kalender", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    LEAVE("leave", "Cuti", Icons.Outlined.BeachAccess, Icons.Filled.BeachAccess),
    HISTORY("history", "Riwayat", Icons.Outlined.History, Icons.Filled.History),
    SETTINGS("settings", "Pengaturan", Icons.Outlined.Settings, Icons.Filled.Settings),
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppRoot(vm: AppViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    var sheetDate by remember { mutableStateOf<LocalDate?>(null) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == route }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    NotificationPermissionRequest()

    val openDay: (LocalDate) -> Unit = { sheetDate = it }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Tab.entries.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.navigateTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(120)) },
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    vm,
                    onDayClick = openDay,
                    onSearch = { nav.navigate("search") },
                    onOpenSettings = { nav.navigateTab(Tab.SETTINGS.route) },
                    onOpenLeave = { nav.navigateTab(Tab.LEAVE.route) },
                    onOpenPayroll = { vm.historyTab.value = 1; nav.navigateTab(Tab.HISTORY.route) },
                )
            }
            composable(Tab.CALENDAR.route) {
                CalendarScreen(vm, onDayClick = openDay, onSearch = { nav.navigate("search") })
            }
            composable(Tab.LEAVE.route) {
                LeaveScreen(vm, onOpenSettings = { nav.navigateTab(Tab.SETTINGS.route) }, onDayClick = openDay)
            }
            composable(Tab.HISTORY.route) {
                HistoryScreen(vm, onDayClick = openDay)
            }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(vm, onOpenHolidays = { nav.navigate("holidays") })
            }
            composable("holidays") {
                HolidaysScreen(vm, onBack = { nav.popBackStack() })
            }
            composable("search") {
                SearchScreen(vm, onBack = { nav.popBackStack() }, onDayClick = openDay)
            }
        }
    }

    sheetDate?.let { d -> DaySheet(vm, d) { sheetDate = null } }
}

@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
