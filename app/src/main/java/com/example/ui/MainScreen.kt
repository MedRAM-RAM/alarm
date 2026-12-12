package com.example.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.AlarmEntity
import com.example.ui.components.AlarmEditorSheet
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.NightstandScreen
import com.example.ui.screens.SleepCalculatorScreen
import com.example.ui.screens.StatsAndSettingsScreen
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SunriseCoral
import kotlinx.coroutines.launch

const val ROUTE_ALARMS = "alarms"
const val ROUTE_SLEEP_CALC = "sleep_calculator"
const val ROUTE_STATS = "stats_settings"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun MainScreen(viewModel: AlarmViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val nextAlarm by viewModel.nextAlarmInfo.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val wakeHistory by viewModel.wakeHistory.collectAsStateWithLifecycle()
    val wakeStats by viewModel.wakeStats.collectAsStateWithLifecycle()

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var showNightstand by remember { mutableStateOf(false) }
    var canScheduleExactAlarms by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        )
    }

    val exactAlarmPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        canScheduleExactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val tabs = remember {
        listOf(
            NavTab(ROUTE_ALARMS, R.string.nav_alarms, Icons.Filled.Alarm, Icons.Outlined.Alarm),
            NavTab(ROUTE_SLEEP_CALC, R.string.nav_sleep, Icons.Filled.Bedtime, Icons.Outlined.Bedtime),
            NavTab(ROUTE_STATS, R.string.nav_stats, Icons.Filled.BarChart, Icons.Outlined.BarChart)
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isAlarmsTab = currentDestination?.route == ROUTE_ALARMS

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (isAlarmsTab && !canScheduleExactAlarms) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .border(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                RoundedCornerShape(20.dp)
                            ),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "فعّل المنبهات الدقيقة لضمان دقة الرنين",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val settingsIntent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    exactAlarmPermissionLauncher.launch(settingsIntent)
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Text("تفعيل", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = isAlarmsTab,
                    enter = scaleIn(tween(350)) + fadeIn(tween(350)),
                    exit = scaleOut(tween(200)) + fadeOut(tween(200))
                ) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingAlarm = null
                            showEditorSheet = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.add_alarm),
                                style = MaterialTheme.typography.titleMedium
                            )
                        },
                        shape = RoundedCornerShape(22.dp),
                        containerColor = BlazeOrange,
                        contentColor = Color.White,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 10.dp),
                        modifier = Modifier
                            .height(62.dp)
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(DawnAmber, SunriseCoral)),
                                RoundedCornerShape(22.dp)
                            )
                            .testTag("add_alarm_fab")
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                        tonalElevation = 16.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                        modifier = Modifier.size(28.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                        modifier = Modifier.size(28.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_ALARMS,
                    enterTransition = { fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 16 } },
                    exitTransition = { fadeOut(tween(200)) },
                    popEnterTransition = { fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 16 } },
                    popExitTransition = { fadeOut(tween(200)) },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_ALARMS) {
                        AlarmsScreen(
                            alarms = alarms,
                            nextAlarm = nextAlarm,
                            isDarkTheme = userPrefs.isDarkTheme,
                            onToggleTheme = { viewModel.setDarkTheme(!userPrefs.isDarkTheme) },
                            onOpenNightstand = { showNightstand = true },
                            onAddAlarm = {
                                editingAlarm = null
                                showEditorSheet = true
                            },
                            onEditAlarm = { alarm ->
                                editingAlarm = alarm
                                showEditorSheet = true
                            },
                            onToggleAlarm = { alarm, enabled ->
                                viewModel.toggleAlarm(alarm, enabled)
                            },
                            onToggleAllAlarms = { enabled ->
                                viewModel.setAllAlarmsEnabled(enabled)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (enabled) "تم تفعيل جميع المنبهات" else "تم إيقاف جميع المنبهات"
                                    )
                                }
                            },
                            onDuplicateAlarm = { alarm ->
                                viewModel.duplicateAlarm(alarm)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تم نسخ المنبه كنسخة متوقفة")
                                }
                            },
                            onSkipNextAlarm = { alarm ->
                                viewModel.skipNextAlarm(alarm)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تم تخطي التنبيه القادم لهذا المنبه")
                                }
                            },
                            onClearSkipNext = { alarm ->
                                viewModel.clearSkipNext(alarm)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تم استرجاع موعد التنبيه القادم")
                                }
                            },
                            onTestAlarm = { alarm ->
                                viewModel.testAlarmNow(alarm)
                            },
                            onQuickNap = { mins, method ->
                                viewModel.scheduleQuickNap(mins, method)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تم ضبط منبه القيلولة بعد $mins دقيقة")
                                }
                            },
                            onQuickCreateTemplate = { h, m, label, method ->
                                viewModel.createAlarmAt(h, m, label, method)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تم إنشاء $label بنجاح")
                                }
                            }
                        )
                    }

                    composable(ROUTE_SLEEP_CALC) {
                        SleepCalculatorScreen(
                            nextAlarm = nextAlarm,
                            onScheduleAlarmAt = { h, m, label, method ->
                                viewModel.createAlarmAt(h, m, label, method)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تمت إضافة المنبه: $label")
                                }
                            }
                        )
                    }

                    composable(ROUTE_STATS) {
                        StatsAndSettingsScreen(
                            wakeHistory = wakeHistory,
                            wakeStats = wakeStats,
                            userPrefs = userPrefs,
                            onToggleDarkTheme = { viewModel.setDarkTheme(it) },
                            onSelectWordLanguage = { viewModel.setWordLanguage(it) },
                            onClearHistory = { viewModel.clearHistory() },
                            onToggleAutoUpdates = { viewModel.setAutoUpdatesEnabled(it) },
                            onToggleBetaUpdates = { viewModel.setBetaUpdatesEnabled(it) },
                            onCheckUpdatesNow = { forceRedownload ->
                                viewModel.checkForUpdatesNow(forceRedownload = forceRedownload)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("جارٍ فحص التحديثات المتاحة…")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        AlarmEditorSheet(
            existingAlarm = editingAlarm,
            onSave = { entity ->
                viewModel.saveAlarm(entity)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("تم حفظ وتفعيل المنبه")
                }
            },
            onDelete = { entity ->
                viewModel.deleteAlarm(entity)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("تم حذف المنبه")
                }
            },
            onDismiss = { showEditorSheet = false }
        )
    }

    if (showNightstand) {
        NightstandScreen(
            nextAlarm = nextAlarm,
            onClose = { showNightstand = false }
        )
    }
}
