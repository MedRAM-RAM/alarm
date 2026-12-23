package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.alarm.AlarmScheduler
import com.example.alarm.RingingProblem
import com.example.alarm.fix
import com.example.alarm.isAutostartOff
import com.example.alarm.isBatteryRestricted
import com.example.alarm.openAutostartSettings
import com.example.alarm.openBatterySettings
import com.example.data.local.ThemeMode
import com.example.data.local.UserPrefsState
import com.example.ui.AlarmViewModel
import com.example.ui.components.ChoiceLine
import com.example.ui.components.Dates
import com.example.ui.components.Group
import com.example.ui.components.Line
import com.example.ui.components.MainButton
import com.example.ui.components.OpenLine
import com.example.ui.components.Page
import com.example.ui.components.QuietButton
import com.example.ui.components.Sheet
import com.example.ui.components.SwitchLine
import com.example.ui.components.appear
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import com.example.ui.theme.positive
import com.example.ui.theme.unlit
import com.example.update.AppUpdater
import com.example.update.UpdateUiState

private enum class Setting { THEME, WORDS }

private val WORD_LANGUAGES = mapOf("AR" to "عربية", "EN" to "إنجليزية")

@Composable
fun SettingsPage(viewModel: AlarmViewModel, prefs: UserPrefsState, problems: List<RingingProblem>, onProblemsChanged: () -> Unit) {
    var choosing by rememberSaveable { mutableStateOf<Setting?>(null) }
    Page("الإعدادات") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Readiness(problems, onProblemsChanged)
            Group(null, Modifier.appear(2)) {
                OpenLine(Icons.SunMoon, "المظهر", prefs.themeMode.titleAr) { choosing = Setting.THEME }
                OpenLine(Icons.Languages, "لغة الكلمات العشوائية", WORD_LANGUAGES[prefs.wordLanguage].orEmpty()) { choosing = Setting.WORDS }
            }
            Group("التحديثات", Modifier.appear(3)) {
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
                "النغمات أصلية للتطبيق. الخطان IBM Plex Sans Arabic وInter برخصة OFL، والأيقونات Lucide برخصة ISC",
                Modifier.appear(4).padding(horizontal = 24.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline
            )
        }
    }
    when (choosing) {
        Setting.THEME -> Sheet("المظهر", { choosing = null }) { close ->
            ThemeMode.entries.forEach { ChoiceLine(it.titleAr, it == prefs.themeMode, { viewModel.setThemeMode(it); close() }) }
        }
        Setting.WORDS -> Sheet("لغة الكلمات العشوائية", { choosing = null }) { close ->
            WORD_LANGUAGES.forEach { (code, title) ->
                ChoiceLine(title, code == prefs.wordLanguage, { viewModel.setWordLanguage(code); close() })
            }
        }
        null -> Unit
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
