package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.FajrAlarmApplication
import com.example.alarm.AlarmNotifications
import com.example.alarm.AlarmScheduler
import com.example.alarm.PhoneStarter
import com.example.alarm.RingingProblem
import com.example.alarm.copyToPhoneClock
import com.example.alarm.fix
import com.example.alarm.isAutostartOff
import com.example.alarm.isBatteryRestricted
import com.example.alarm.openAutostartSettings
import com.example.alarm.openBatterySettings
import com.example.data.local.AlarmEntity
import com.example.data.local.ClockFace
import com.example.data.local.Look
import com.example.data.local.PrayerPlace
import com.example.data.local.ThemeMode
import com.example.data.local.UserPrefsState
import com.example.ui.AlarmViewModel
import com.example.ui.components.AnalogClock
import com.example.ui.components.ChoiceLine
import com.example.ui.components.CorrectionSheet
import com.example.ui.components.Dates
import com.example.ui.components.Group
import com.example.ui.components.Line
import com.example.ui.components.MainButton
import com.example.ui.components.MethodSheet
import com.example.ui.components.OpenLine
import com.example.ui.components.Page
import com.example.ui.components.PlaceSheet
import com.example.ui.components.QuietButton
import com.example.ui.components.Segmented
import com.example.ui.components.Sheet
import com.example.ui.components.SwitchLine
import com.example.ui.components.TickRing
import com.example.ui.components.appear
import com.example.ui.components.correctionText
import com.example.ui.components.fajrText
import com.example.ui.icons.Icons
import com.example.ui.theme.FajrAlarmTheme
import com.example.ui.theme.Give
import com.example.ui.theme.Ground
import com.example.ui.theme.Settle
import com.example.ui.theme.isDark
import com.example.ui.theme.positive
import com.example.ui.theme.unlit
import com.example.update.AppUpdater
import com.example.update.UpdateUiState
import com.example.widget.AlarmWidgets

private enum class Setting { PHONE_OFF, LOOK, FACE, WIDGETS, PLACE, METHOD, CORRECTION, WORDS }

private val WORD_LANGUAGES = mapOf("AR" to "عربية", "EN" to "إنجليزية")

@Composable
fun SettingsPage(
    viewModel: AlarmViewModel,
    prefs: UserPrefsState,
    now: Long,
    place: PrayerPlace?,
    problems: List<RingingProblem>,
    onProblemsChanged: () -> Unit
) {
    val context = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf<Setting?>(null) }
    val starter = remember { (context.applicationContext as FajrAlarmApplication).container.phoneStarter }
    val startsPhone by starter.isOn.collectAsStateWithLifecycle()
    Page("الإعدادات") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Readiness(problems, onProblemsChanged)
            Group("الرنين", Modifier.appear(2)) {
                OpenLine(
                    Icons.PowerOff, "إذا كان الهاتف مطفأ",
                    if (startsPhone) "يشتغل وحده وقت المنبه" else "كيف يرن المنبه رغم ذلك"
                ) { choosing = Setting.PHONE_OFF }
                SwitchLine(
                    Icons.Watch, "تنبيه الساعة الذكية", "تهتز مع المنبه، ما لم تكن في وضع النوم أو عدم الإزعاج", prefs.watchAlertsEnabled
                ) {
                    viewModel.setWatchAlertsEnabled(it)
                    if (it) AlarmNotifications.tryWatch(context) else AlarmNotifications.calmWatch(context)
                }
            }
            Group("الشكل", Modifier.appear(3)) {
                OpenLine(Icons.Palette, "المظهر", "${prefs.look.titleAr} · ${prefs.themeMode.titleAr}") { choosing = Setting.LOOK }
                OpenLine(Icons.Clock, "شكل الساعة", prefs.clockFace.titleAr) { choosing = Setting.FACE }
                val widgets by AlarmWidgets.onScreen.collectAsStateWithLifecycle()
                OpenLine(
                    Icons.Widgets, "الويدجت",
                    if (widgets.isEmpty()) "أضفها إلى شاشتك واختر ألوانها" else "على شاشتك: " + widgets.joinToString("، ") { it.titleAr }
                ) { choosing = Setting.WIDGETS }
                SwitchLine(Icons.Wind, "الحركات", "انتقالات الصفحات وحركة الألوان والعقارب", prefs.animationsEnabled, onChange = viewModel::setAnimationsEnabled)
            }
            Group("مواقيت الفجر", Modifier.appear(4)) {
                OpenLine(Icons.Pin, "مكان الصلاة", place?.let { "${it.name} · الفجر ${fajrText(it, now)}" } ?: "حدده ليرن المنبه مع الفجر") { choosing = Setting.PLACE }
                if (place != null) OpenLine(Icons.Sunrise, "طريقة الحساب", place.method.titleAr) { choosing = Setting.METHOD }
                if (place != null) OpenLine(Icons.Tune, "ضبط وقت الأذان", correctionText(place.correction)) { choosing = Setting.CORRECTION }
            }
            Group("التحديات", Modifier.appear(5)) {
                OpenLine(Icons.Languages, "لغة الكلمات العشوائية", WORD_LANGUAGES[prefs.wordLanguage].orEmpty()) { choosing = Setting.WORDS }
            }
            Group("التحديثات", Modifier.appear(6)) {
                Updates()
                SwitchLine(
                    Icons.Refresh, "تحديث تلقائي", "فحص مرتين يومياً وتنزيل عبر شبكة Wi-Fi",
                    prefs.autoUpdatesEnabled, onChange = viewModel::setAutoUpdatesEnabled
                )
                SwitchLine(
                    Icons.Flask, "الإصدارات التجريبية", "ميزات أحدث قد لا تكون مستقرة",
                    prefs.betaUpdatesEnabled, enabled = prefs.autoUpdatesEnabled, onChange = viewModel::setBetaUpdatesEnabled
                )
            }
            Text(
                "النغمات أصلية للتطبيق. الخطان IBM Plex Sans Arabic وInter برخصة OFL، والأيقونات Lucide برخصة ISC، وبيانات المدن من GeoNames برخصة CC BY 4.0 وWikidata",
                Modifier.appear(7).padding(horizontal = 24.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline
            )
        }
    }
    when (choosing) {
        Setting.PHONE_OFF -> {
            val alarms by viewModel.alarms.collectAsStateWithLifecycle()
            PhoneOffSheet(starter, startsPhone, AlarmScheduler.nextRing(alarms.orEmpty(), now)?.first) { choosing = null }
        }
        Setting.LOOK -> Sheet("المظهر", { choosing = null }, done = true) {
            Segmented(ThemeMode.entries, prefs.themeMode, viewModel::setThemeMode, Modifier.padding(12.dp)) { it.titleAr }
            val dark = prefs.themeMode.isDark()
            Tiles(Look.entries, prefs.look, viewModel::setLook, { it.titleAr }) { look ->
                LookPicture(look, dark)
            }
        }
        Setting.FACE -> Sheet("شكل الساعة", { choosing = null }, done = true) {
            Tiles(ClockFace.entries, prefs.clockFace, viewModel::setClockFace, { it.titleAr }) { face ->
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
                val dial = Modifier.fillMaxSize(.74f)
                if (face == ClockFace.HANDS) AnalogClock(now, null, dial)
                else TickRing(36, .5f, .4f, dial, length = 7.dp, face = face)
            }
        }
        Setting.WIDGETS -> WidgetsSheet(viewModel, prefs, place, now, onPlace = { choosing = Setting.PLACE }) { choosing = null }
        Setting.PLACE -> PlaceSheet(place, viewModel::setPrayerPlace) { choosing = null }
        Setting.METHOD -> place?.let { MethodSheet(it, now, viewModel::setPrayerPlace) { choosing = null } }
        Setting.CORRECTION -> place?.let { CorrectionSheet(it, now, viewModel::setPrayerPlace) { choosing = null } }
        Setting.WORDS -> Sheet("لغة الكلمات العشوائية", { choosing = null }) { close ->
            WORD_LANGUAGES.forEach { (code, title) ->
                ChoiceLine(title, code == prefs.wordLanguage, { viewModel.setWordLanguage(code); close() })
            }
        }
        null -> Unit
    }
}

/** This app cannot ring on a phone that is off, but something else may start the phone or ring in its place. */
@Composable
private fun PhoneOffSheet(starter: PhoneStarter, on: Boolean, next: AlarmEntity?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), starter::turn)
    var noClock by remember { mutableStateOf(false) }
    Sheet("إذا كان الهاتف مطفأ", onDismiss, done = true) {
        Text(
            "لا يعمل أي تطبيق على هاتف مطفأ، لكن هاتفك قد يشتغل وحده أو ترن ساعته الأصلية", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (starter.isAvailable) {
            SwitchLine(
                Icons.Power, "تشغيل الهاتف وقت المنبه", "ثم يرن التطبيق دون فتح القفل. جرّبه أولاً، فبعض الهواتف لا تستجيب", on
            ) { if (it && !starter.isAllowed) ask.launch(PhoneStarter.PERMISSION) else starter.turn(it) }
        }
        if (next != null) {
            OpenLine(
                Icons.Copy, "نسخ المنبه القادم إلى ساعة الهاتف",
                when {
                    noClock -> "لا توجد ساعة تقبل النسخ"
                    next.fajrOffset != null -> "لرنة واحدة لأن وقت الفجر يتغير. ثم فعّل في إعداداتها الرنين والهاتف مطفأ، إن وجدته"
                    else -> "ثم فعّل في إعداداتها الرنين والهاتف مطفأ، إن وجدته"
                }
            ) { noClock = !copyToPhoneClock(context, next) }
        }
        Line(
            "التشغيل المجدول", icon = Icons.Clock,
            detail = "إن وجدته في إعدادات هاتفك فاضبطه قبل المنبه بدقائق، وسيرن التطبيق بعد التشغيل دون فتح القفل"
        )
    }
}

@Composable
internal fun LookPicture(look: Look, dark: Boolean) = FajrAlarmTheme(dark, look, ClockFace.TICKS) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Ground(Modifier.fillMaxSize())
        TickRing(24, .5f, .4f, Modifier.fillMaxSize(.6f), length = 7.dp)
    }
}

/** Choices that are easier seen than named, three in a row. One that is left over gets a row to itself. */
@Composable
private fun <T> Tiles(options: List<T>, chosen: T, onChoose: (T) -> Unit, title: (T) -> String, picture: @Composable BoxScope.(T) -> Unit) {
    options.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), Arrangement.spacedBy(4.dp)) {
            row.forEach { option ->
                Tile(title(option), option == chosen, { onChoose(option) }, Modifier.weight(1f), if (row.size == 1) 3.2f else 1f) { picture(option) }
            }
        }
    }
}

/** A choice by its picture, with a ring around the chosen one. */
@Composable
internal fun Tile(title: String, chosen: Boolean, onChoose: () -> Unit, modifier: Modifier, ratio: Float = 1f, picture: @Composable BoxScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (chosen) colors.primary else colors.primary.copy(alpha = 0f), tween(200), label = "ring")
    Column(
        modifier.selectable(chosen, null, Give(MaterialTheme.shapes.large, colors.primary), role = Role.RadioButton, onClick = onChoose).padding(4.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(ratio).border(2.dp, ring, MaterialTheme.shapes.large).padding(5.dp)
                .clip(MaterialTheme.shapes.medium).clearAndSetSemantics { },
            Alignment.Center, content = picture
        )
        Text(title, style = MaterialTheme.typography.labelMedium, color = if (chosen) colors.onSurface else colors.onSurfaceVariant, maxLines = 1)
    }
}

/** What stands between this phone and a ring that is heard, each with the button that settles it. */
@Composable
private fun Readiness(problems: List<RingingProblem>, onProblemsChanged: () -> Unit) {
    val context = LocalContext.current
    var autostartOff by remember { mutableStateOf(false) }
    var batteryRestricted by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        autostartOff = isAutostartOff(context)
        batteryRestricted = isBatteryRestricted(context)
        onPauseOrDispose { }
    }
    Group(null, Modifier.appear(1)) {
        problems.forEach { ProblemLine(it) { it.fix(context); onProblemsChanged() } }
        if (problems.isEmpty()) {
            Line("هاتفك جاهز لإيقاظك", icon = Icons.Shield, detail = "الإشعارات والصوت والتوقيت الدقيق مسموح بها") {
                Icon(Icons.Check, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.positive)
            }
        }
        if (autostartOff) {
            Line("التشغيل التلقائي متوقف", icon = Icons.Power, detail = "فعّله ليرن المنبه بعد إعادة تشغيل الهاتف") {
                QuietButton("ضبط", { openAutostartSettings(context) })
            }
        }
        if (batteryRestricted) {
            Line("توفير البطارية", icon = Icons.Battery, detail = "قد يؤخر المنبه ليلاً على بعض الهواتف") {
                QuietButton("ضبط", { openBatterySettings(context) })
            }
        }
    }
}

@Composable
fun ProblemLine(problem: RingingProblem, onFix: () -> Unit) =
    Line(problem.title, icon = if (problem == RingingProblem.VOLUME) Icons.Muted else Icons.Bell, detail = problem.detail) {
        MainButton(problem.action, onFix, height = 44.dp)
    }

@Composable
private fun Updates() {
    val context = LocalContext.current
    val update by remember { AppUpdater.uiState(context.applicationContext) }.collectAsStateWithLifecycle(UpdateUiState())
    val (title, detail) = when {
        update.isReadyToInstall -> "التحديث ${update.availableVersion} جاهز" to "تبقى منبهاتك وإعداداتك كما هي"
        update.downloadPercent != null -> "ينزل التحديث ${update.availableVersion}" to "${update.downloadPercent}%"
        update.isChecking -> "يفحص التحديثات" to "الإصدار ${BuildConfig.VERSION_NAME}"
        update.availableVersion != null -> "يتوفر التحديث ${update.availableVersion}" to
            if (update.isWaitingForWifi) "ينزل عند الاتصال بشبكة Wi-Fi، أو نزّله الآن" else update.error ?: "لم ينزل بعد"
        update.error != null -> "تعذر الفحص" to update.error.orEmpty()
        else -> "الإصدار ${BuildConfig.VERSION_NAME}" to (update.lastCheckedMillis?.let {
            val (time, period) = AlarmScheduler.formatTime12Hour(it)
            "أحدث إصدار، فُحص ${Dates.full(it)} $time $period"
        } ?: "لم يُفحص بعد")
    }
    AnimatedContent(
        title to detail,
        // The percentage ticks in place; only a new situation fades in.
        contentKey = { it.first },
        transitionSpec = { fadeIn(tween(240, 60)) togetherWith fadeOut(tween(120)) },
        label = "update"
    ) { (shownTitle, shownDetail) ->
        Line(shownTitle, icon = Icons.Download, detail = shownDetail) {
            when {
                update.isReadyToInstall -> MainButton("تثبيت", { AppUpdater.install(context) }, height = 44.dp)
                update.isChecking || update.downloadPercent != null -> Unit
                update.availableVersion != null -> QuietButton("تنزيل", { AppUpdater.checkNow(context) })
                else -> QuietButton("فحص", { AppUpdater.checkNow(context) })
            }
        }
    }
    update.downloadPercent?.let { percent ->
        val width by animateFloatAsState(percent / 100f, tween(600, easing = Settle), label = "progress")
        val done = MaterialTheme.colorScheme.onSurface
        val rest = MaterialTheme.colorScheme.unlit
        Spacer(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).height(4.dp).drawBehind {
                val y = size.height / 2
                val start = size.width - y // right to left
                drawLine(rest, Offset(start, y), Offset(y, y), size.height, StrokeCap.Round)
                drawLine(done, Offset(start, y), Offset(start - (start - y) * width, y), size.height, StrokeCap.Round)
            }
        )
    }
}
