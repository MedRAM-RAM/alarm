package com.example.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.AlarmRingingService
import com.example.alarm.AlarmScheduler
import com.example.alarm.RingingProblem
import com.example.alarm.fix
import com.example.alarm.ringingProblems
import com.example.data.local.AlarmEntity
import com.example.data.local.PrayerPlace
import com.example.data.local.SoundPreset
import com.example.data.local.UserPrefsState
import com.example.ui.components.Group
import com.example.ui.components.PlaceSheet
import com.example.ui.components.Reveal
import com.example.ui.components.Spot
import com.example.ui.components.rememberNow
import com.example.ui.components.rememberReveal
import com.example.ui.components.spot
import com.example.ui.components.tap
import com.example.ui.icons.Icons
import com.example.ui.screens.AlarmActions
import com.example.ui.screens.AlarmsPage
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.NightstandScreen
import com.example.ui.screens.ProblemLine
import com.example.ui.screens.SettingsPage
import com.example.ui.screens.SleepPage
import com.example.ui.screens.StatsPage
import com.example.ui.theme.Ground
import com.example.ui.theme.Settle
import com.example.ui.theme.isDark
import kotlinx.coroutines.launch

enum class Tab(val title: String, val icon: ImageVector) {
    ALARMS("المنبهات", Icons.Alarm),
    SLEEP("النوم", Icons.Moon),
    STATS("الإحصائيات", Icons.Chart),
    SETTINGS("الإعدادات", Icons.Settings)
}

/** What a shortcut or a widget asked the app to open. */
enum class AppRequest { NEW_ALARM, SLEEP, NIGHTSTAND, PLACE }

/** A full page above the tabs. */
private sealed interface Overlay {
    /** 0 is a new alarm. */
    data class Editor(val alarmId: Long) : Overlay
    data object Nightstand : Overlay
}

private val OverlaySaver = Saver<Overlay, Any>(
    save = { if (it is Overlay.Editor) it.alarmId else -1L },
    restore = { if (it == -1L) Overlay.Nightstand else Overlay.Editor(it as Long) }
)

private fun newAlarm() = AlarmEntity(hour = 6, minute = 30, soundPreset = SoundPreset.GENTLE_DAWN.name)

@Composable
fun MainScreen(
    viewModel: AlarmViewModel,
    prefs: UserPrefsState,
    request: AppRequest? = null,
    onRequestHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val now by rememberNow()
    var tab by rememberSaveable { mutableStateOf(Tab.ALARMS) }
    val overlay = rememberReveal(OverlaySaver)
    val snackbar = remember { SnackbarHostState() }
    var problems by remember { mutableStateOf(emptyList<RingingProblem>()) }
    val place by viewModel.prayerPlace.collectAsStateWithLifecycle()
    var choosesPlace by rememberSaveable { mutableStateOf(false) }
    /** An alarm that follows Fajr, added before the app knows where that is. */
    var waitsForPlace by rememberSaveable { mutableStateOf<AlarmEntity?>(null) }

    LifecycleResumeEffect(Unit) {
        problems = ringingProblems(context)
        onPauseOrDispose { }
    }
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        problems = ringingProblems(context)
    }
    // Asked once there is an alarm to show, when the reason is plain.
    val hasAlarms = !alarms.isNullOrEmpty()
    LaunchedEffect(hasAlarms) {
        if (hasAlarms && RingingProblem.NOTIFICATIONS in problems && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun say(message: String, action: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(message, action, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) onAction()
        }
    }

    fun sayWhen(alarm: AlarmEntity, at: PrayerPlace? = place) =
        say("يرن " + AlarmScheduler.formatRemainingTimeAr(AlarmScheduler.computeNextTriggerMillis(alarm, place = at)))

    fun save(alarm: AlarmEntity) {
        if (alarm.fajrOffset != null && place == null) {
            waitsForPlace = alarm
            return
        }
        viewModel.saveAlarm(alarm)
        sayWhen(alarm)
    }

    fun delete(alarm: AlarmEntity) {
        viewModel.deleteAlarm(alarm.id)
        val (time, period) = AlarmScheduler.formatTime12Hour(alarm.hour, alarm.minute)
        say("حُذف منبه $time $period", "تراجع") { viewModel.saveAlarm(alarm) }
    }

    LaunchedEffect(request) {
        when (request) {
            AppRequest.NEW_ALARM -> overlay.open(Overlay.Editor(0L), Rect.Zero)
            AppRequest.NIGHTSTAND -> overlay.open(Overlay.Nightstand, Rect.Zero)
            AppRequest.PLACE -> choosesPlace = true
            AppRequest.SLEEP -> { overlay.close(); tab = Tab.SLEEP }
            null -> return@LaunchedEffect
        }
        onRequestHandled()
    }

    val darkIcons = !MaterialTheme.colorScheme.isDark && overlay.shown != Overlay.Nightstand
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).run {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkIcons
            }
        }
    }

    val actions = remember(viewModel, overlay) {
        AlarmActions(
            open = { id, from -> overlay.open(Overlay.Editor(id), from) },
            add = ::save,
            toggle = { alarm, on -> viewModel.toggleAlarm(alarm.id, on); if (on) sayWhen(alarm.copy(skippedUntilMillis = 0L)) },
            toggleAll = viewModel::setAllAlarmsEnabled,
            test = { AlarmRingingService.test(context, it) },
            duplicate = { viewModel.duplicateAlarm(it); say("أُضيفت نسخة متوقفة") },
            skipNext = { viewModel.skipNextAlarm(it.id) },
            restoreNext = { viewModel.clearSkipNext(it.id) },
            cancelSnooze = viewModel::cancelSnooze,
            delete = ::delete,
            nightstand = { overlay.open(Overlay.Nightstand, it) }
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Ground(Modifier.fillMaxSize(), covered = { overlay.amount == 1f })
        val wide = maxWidth >= 600.dp
        Row(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).graphicsLayer {
                // The tabs step back while a page opens over them, and cost nothing once it covers them.
                val open = overlay.amount
                scaleX = 1f - .06f * open
                scaleY = scaleX
                alpha = if (open == 1f) 0f else 1f - .5f * open
            }
        ) {
            if (wide) TabRail(tab, { tab = it }) { overlay.open(Overlay.Editor(0L), it) }
            Column(Modifier.weight(1f).then(if (wide) Modifier.navigationBarsPadding() else Modifier)) {
                Box(Modifier.weight(1f)) {
                    val pages = rememberSaveableStateHolder()
                    AnimatedContent(
                        tab,
                        transitionSpec = {
                            val towards = if (targetState > initialState) SlideDirection.Start else SlideDirection.End
                            (fadeIn(tween(280, 60)) + slideIntoContainer(towards, tween(420, easing = Settle)) { it / 6 }) togetherWith
                                (fadeOut(tween(140)) + slideOutOfContainer(towards, tween(420, easing = Settle)) { it / 6 })
                        },
                        label = "tab"
                    ) { page ->
                        pages.SaveableStateProvider(page) {
                            when (page) {
                                Tab.ALARMS -> AlarmsPage(alarms, now, place, actions) {
                                    problems.firstOrNull()?.let { problem ->
                                        Group(null, Modifier.padding(bottom = 16.dp)) {
                                            ProblemLine(problem) {
                                                problem.fix(context)
                                                problems = ringingProblems(context)
                                            }
                                        }
                                    }
                                }
                                Tab.SLEEP -> SleepPage(
                                    alarms.orEmpty(), now,
                                    onAdd = ::save,
                                    onNap = { minutes, method ->
                                        viewModel.startNap(minutes, method)
                                        say("قيلولة هانئة، يرن المنبه بعد ${AlarmScheduler.formatDurationAr(minutes)}")
                                    },
                                    onCancelNap = { viewModel.deleteAlarm(it.id) },
                                    onNightstand = actions.nightstand
                                )
                                Tab.STATS -> StatsPage(viewModel)
                                Tab.SETTINGS -> SettingsPage(viewModel, prefs, now, place, problems) { problems = ringingProblems(context) }
                            }
                        }
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)) {
                        Snackbar(
                            it, Modifier.widthIn(max = 480.dp).padding(horizontal = 4.dp), shape = MaterialTheme.shapes.medium,
                            containerColor = MaterialTheme.colorScheme.inverseSurface
                        )
                    }
                }
                if (!wide) TabBar(tab, { tab = it }) { overlay.open(Overlay.Editor(0L), it) }
            }
        }

        Reveal(overlay, onBack = overlay::close) { page ->
            when (page) {
                is Overlay.Editor -> {
                    // After a restart the alarms may still be loading.
                    val initial = remember(page, alarms != null) {
                        if (page.alarmId == 0L) newAlarm() else alarms?.firstOrNull { it.id == page.alarmId }
                    }
                    Ground(Modifier.fillMaxSize())
                    if (initial != null) {
                        EditorScreen(
                            initial, now, place, actions,
                            onPlace = viewModel::setPrayerPlace, onSave = { save(it); overlay.close() }, onClose = overlay::close
                        )
                    }
                }
                Overlay.Nightstand -> NightstandScreen(alarms.orEmpty(), overlay::close)
            }
        }
    }

    if (choosesPlace) PlaceSheet(place, viewModel::setPrayerPlace) { choosesPlace = false }
    waitsForPlace?.let { alarm ->
        PlaceSheet(place, {
            viewModel.setPrayerPlace(it)
            viewModel.saveAlarm(alarm)
            sayWhen(alarm, it)
        }) { waitsForPlace = null }
    }
}

/** Four quiet icons on the page's own ground, around the one solid plate. */
@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit, onAdd: (Rect) -> Unit) = Row(
    Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp).padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Tab.entries.forEach { tab ->
        if (tab == Tab.STATS) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { AddButton(onAdd) }
        TabItem(tab, tab == selected, Modifier.weight(1f).fillMaxHeight()) { onSelect(tab) }
    }
}

@Composable
private fun TabRail(selected: Tab, onSelect: (Tab) -> Unit, onAdd: (Rect) -> Unit) = Column(
    Modifier.fillMaxHeight().systemBarsPadding().padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
) {
    AddButton(onAdd)
    Spacer(Modifier.height(8.dp))
    Tab.entries.forEach { tab -> TabItem(tab, tab == selected, Modifier.size(56.dp)) { onSelect(tab) } }
}

@Composable
private fun AddButton(onAdd: (Rect) -> Unit) {
    val spot = remember { Spot() }
    Box(
        Modifier
            .spot(spot)
            .size(width = 56.dp, height = 44.dp)
            .tap(MaterialTheme.shapes.medium) { onAdd(spot.bounds) }
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Plus, "منبه جديد", Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onPrimary) }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (selected) colors.onBackground else colors.outline, tween(220), label = "tab")
    Box(modifier.selectable(selected, role = Role.Tab, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(tab.icon, tab.title, Modifier.size(25.dp), tint = color)
    }
}
