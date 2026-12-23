package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.AlarmScheduler
import com.example.alarm.countedAr
import com.example.data.local.AlarmEntity
import com.example.data.local.WakeHistoryEntity
import com.example.ui.AlarmViewModel
import com.example.ui.DailyWakeBar
import com.example.ui.components.Confirm
import com.example.ui.components.Dates
import com.example.ui.components.Group
import com.example.ui.components.IconAction
import com.example.ui.components.Line
import com.example.ui.components.Page
import com.example.ui.components.QuietButton
import com.example.ui.components.appear
import com.example.ui.components.icon
import com.example.ui.computeWakeStats
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle
import com.example.ui.theme.hand
import com.example.ui.theme.unlit

private const val SHOWN_AT_FIRST = 6
private const val SHOWN_AT_MOST = 50

@Composable
fun StatsPage(viewModel: AlarmViewModel) {
    val history = viewModel.wakeHistory.collectAsStateWithLifecycle().value ?: return
    val stats = remember(history) {
        computeWakeStats(
            history, history.size, history.map { it.challengeDurationSeconds }.average().takeIf { history.isNotEmpty() } ?: 0.0,
            history.count { it.snoozeCount == 0 }
        )
    }
    val streak = stats.currentStreakDays
    Page(
        when {
            history.isEmpty() -> "لا استيقاظ مسجّل بعد"
            streak == 0 -> "لم تستيقظ مع التحدي اليوم أو أمس"
            streak == 1 -> "بدأت سلسلة استيقاظ جديدة"
            else -> "استيقظت ${countedAr(streak, "يوماً", "يومين", "أيام", "يوماً")} على التوالي"
        },
        if (history.isEmpty()) "تظهر هنا أوقات استيقاظك وسرعة حلك بعد أول منبه توقفه" else "وقت أول استيقاظ في آخر سبعة أيام"
    ) {
        WakeChart(stats.last7Days, Modifier.appear(1).padding(horizontal = 24.dp))
        if (history.isEmpty()) return@Page
        Row(Modifier.appear(2).fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp)) {
            Figure(stats.totalWakeups, null, "مرات الاستيقاظ", Modifier.weight(1f))
            Figure(stats.avgSolveSeconds, "ث", "متوسط الحل", Modifier.weight(1f))
            Figure(stats.zeroSnoozeCount, null, "دون غفوة", Modifier.weight(1f))
        }
        History(history) { viewModel.clearHistory() }
    }
}

@Composable
private fun Figure(value: Int, unit: String?, title: String, modifier: Modifier) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(value) { shown.animateTo(value.toFloat(), tween(900, easing = Settle)) }
    Column(modifier.clearAndSetSemantics { contentDescription = "$title: $value ${unit.orEmpty()}" }) {
        Row {
            Text(shown.value.toInt().toString(), Modifier.alignByBaseline(), style = clockStyle(34.sp), color = MaterialTheme.colorScheme.onBackground)
            if (unit != null) {
                Text(
                    unit, Modifier.alignByBaseline().padding(start = 4.dp),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** When each of the last seven days began. Time runs downwards; a touched day tells its exact time. */
@Composable
private fun WakeChart(days: List<DailyWakeBar>, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val woken = days.mapNotNull { it.firstMinute }
    // At least four hours tall, so a steady sleeper sees a steady line and not magnified noise.
    val middle = if (woken.isEmpty()) 420 else (woken.min() + woken.max()) / 2
    val half = maxOf(120, if (woken.isEmpty()) 0 else (woken.max() - woken.min()) / 2 + 60)
    val from = (middle - half).coerceIn(0, 1440 - 2 * half)

    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(1_000, delayMillis = 160, easing = Settle)) }
    var picked by rememberSaveable(days) { mutableIntStateOf(days.indexOfLast { it.firstMinute != null }) }
    val at by animateFloatAsState(picked.toFloat(), tween(300, easing = Settle), label = "picked")

    val measurer = rememberTextMeasurer()
    val hourStyle = MaterialTheme.typography.labelSmall.copy(color = colors.outline)
    val timeStyle = MaterialTheme.typography.titleSmall.copy(color = colors.onBackground)
    val summary = days.joinToString("، ") { day -> day.dayLabel + " " + (day.firstMinute?.let(::clock) ?: "لا يوجد") }

    Spacer(
        modifier.fillMaxWidth().height(248.dp)
            .clearAndSetSemantics { contentDescription = "وقت أول استيقاظ في آخر سبعة أيام: $summary" }
            .pointerInput(days) {
                detectTapGestures { touch ->
                    val column = (size.width - AXIS.toPx()) / days.size
                    val day = ((size.width - touch.x) / column).toInt()
                    if (days.getOrNull(day)?.firstMinute != null) picked = day
                }
            }
            .drawWithCache {
                val top = 32.dp.toPx()
                val bottom = size.height - 40.dp.toPx()
                val column = (size.width - AXIS.toPx()) / days.size
                fun x(day: Float) = size.width - column * (day + .5f) // right to left, today on the left
                fun y(minute: Int) = top + (bottom - top) * (minute - from) / (2f * half)
                val step = if (half > 240) 3 else if (half > 130) 2 else 1
                val hours = (from / 60 + 1..(from + 2 * half - 1) / 60).filter { it % step == 0 }.map { it * 60 to measurer.measure(clock(it * 60), hourStyle) }
                val names = days.mapIndexed { i, day ->
                    measurer.measure(day.dayLabel, hourStyle.copy(color = if (i == days.lastIndex) colors.onBackground else colors.outline))
                }
                val times = days.map { day -> day.firstMinute?.let { measurer.measure(clock(it), timeStyle) } }
                val dots = days.mapIndexedNotNull { i, day -> day.firstMinute?.let { i to Offset(x(i.toFloat()), y(it)) } }
                onDrawBehind {
                    hours.forEach { (minute, label) ->
                        val line = y(minute)
                        drawLine(colors.outlineVariant, Offset(AXIS.toPx(), line), Offset(size.width, line), 1.dp.toPx())
                        drawText(label, topLeft = Offset(0f, line - label.size.height / 2))
                    }
                    names.forEachIndexed { i, name ->
                        val place = x(i.toFloat())
                        drawText(name, topLeft = Offset(place - name.size.width / 2, bottom + 14.dp.toPx()))
                        if (days[i].firstMinute == null) drawLine(colors.unlit, Offset(place, bottom - 8.dp.toPx()), Offset(place, bottom), 2.dp.toPx())
                    }
                    if (picked >= 0) drawLine(colors.unlit, Offset(x(at), top - 4.dp.toPx()), Offset(x(at), bottom), 1.dp.toPx())
                    // Drawn from the oldest day on; a day without an alarm leaves a gap in the line.
                    val reach = drawn.value * days.size
                    dots.zipWithNext { (i, a), (j, b) ->
                        if (j == i + 1) {
                            val part = (reach - j).coerceIn(0f, 1f)
                            if (part > 0f) drawLine(colors.onBackground, a, a + (b - a) * part, 2.dp.toPx(), StrokeCap.Round)
                        }
                    }
                    dots.forEach { (i, dot) ->
                        val shown = (reach - i).coerceIn(0f, 1f)
                        drawCircle(colors.background, 7.dp.toPx() * shown, dot)
                        drawCircle(if (i == picked) colors.hand else colors.onBackground, (if (i == picked) 5.5f else 4f).dp.toPx() * shown, dot)
                    }
                    times.getOrNull(picked)?.let {
                        val left = (x(picked.toFloat()) - it.size.width / 2).coerceIn(AXIS.toPx(), size.width - it.size.width)
                        drawText(it, topLeft = Offset(left, 0f), alpha = drawn.value)
                    }
                }
            }
    )
}

private val AXIS = 56.dp

private fun clock(minuteOfDay: Int) = AlarmScheduler.formatTime12Hour(minuteOfDay / 60, minuteOfDay % 60).run { "$first $second" }

@Composable
private fun History(history: List<WakeHistoryEntity>, onClear: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Group("السجل", Modifier.appear(3), trailing = { IconAction(Icons.Trash, "مسح السجل", { confirm = true }, tint = MaterialTheme.colorScheme.onSurfaceVariant) }) {
        Column(Modifier.animateContentSize(tween(360, easing = Settle))) {
            history.take(if (all) SHOWN_AT_MOST else SHOWN_AT_FIRST).forEach { Entry(it) }
            if (!all && history.size > SHOWN_AT_FIRST) {
                QuietButton("عرض المزيد", { all = true }, Modifier.fillMaxWidth().padding(8.dp))
            }
        }
    }
    if (confirm) {
        Confirm(
            "مسح سجل الاستيقاظ؟", "تُحذف كل الأيام المسجلة وتبدأ الإحصائيات من الصفر.",
            stay = "إبقاء السجل", go = "مسح", onGo = onClear
        ) { confirm = false }
    }
}

@Composable
private fun Entry(entry: WakeHistoryEntity) {
    val colors = MaterialTheme.colorScheme
    val method = AlarmEntity(hour = 0, minute = 0, dismissMethod = entry.dismissMethod).getDismissMethodEnum()
    val (time, period) = AlarmScheduler.formatTime12Hour(entry.dismissedAtMillis)
    Line(entry.alarmLabel.ifBlank { method.titleAr }, icon = method.icon, detail = "${Dates.full(entry.dismissedAtMillis)} · $time $period") {
        Column(horizontalAlignment = Alignment.End) {
            Text("${entry.challengeDurationSeconds} ث", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            if (entry.snoozeCount > 0) {
                Text(countedAr(entry.snoozeCount, "غفوة", "غفوتان", "غفوات"), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
