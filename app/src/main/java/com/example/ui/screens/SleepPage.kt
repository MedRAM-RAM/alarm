package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.alarm.countedAr
import com.example.alarm.minutesAr
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.SoundPreset
import com.example.ui.components.ChoiceLine
import com.example.ui.components.Group
import com.example.ui.components.IconAction
import com.example.ui.components.MainButton
import com.example.ui.components.OpenLine
import com.example.ui.components.Page
import com.example.ui.components.QuietButton
import com.example.ui.components.RollingText
import com.example.ui.components.Segmented
import com.example.ui.components.Sheet
import com.example.ui.components.Spot
import com.example.ui.components.TickRing
import com.example.ui.components.TickRuler
import com.example.ui.components.TimeWheels
import com.example.ui.components.appear
import com.example.ui.components.icon
import com.example.ui.components.spot
import com.example.ui.icons.Icons
import com.example.ui.theme.Give
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle
import com.example.ui.theme.hand
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos

private const val CYCLE_MINUTES = 90
private const val FALLING_ASLEEP_MINUTES = 15
private const val MINUTE = 60_000L
private val CYCLES = listOf(6, 5, 4, 3)

@Composable
fun SleepPage(
    alarms: List<AlarmEntity>,
    now: Long,
    onAdd: (AlarmEntity) -> Unit,
    onNap: (minutes: Int, method: DismissMethod) -> Unit,
    onCancelNap: (AlarmEntity) -> Unit,
    onNightstand: (from: Rect) -> Unit
) {
    var fromNow by rememberSaveable { mutableStateOf(true) }
    var wakeHour by rememberSaveable { mutableIntStateOf(6) }
    var wakeMinute by rememberSaveable { mutableIntStateOf(30) }
    var cycles by rememberSaveable { mutableIntStateOf(5) }

    /** Bedtime and wake-up time for a night of [n] whole cycles. */
    fun night(n: Int): Pair<Long, Long> {
        val asleep = (FALLING_ASLEEP_MINUTES + n * CYCLE_MINUTES) * MINUTE
        if (fromNow) return now to now + asleep
        val wake = AlarmScheduler.computeNextTriggerMillis(AlarmEntity(hour = wakeHour, minute = wakeMinute), now)
        return wake - asleep to wake
    }

    val (bed, wake) = night(cycles)
    val (time, period) = AlarmScheduler.formatTime12Hour(if (fromNow) wake else bed)
    Page(
        if (fromNow) "نم الآن واستيقظ $time $period" else "نم $time $period واستيقظ مرتاحاً",
        "الاستيقاظ أسهل عند نهاية دورة من 90 دقيقة",
        trailing = {
            val spot = remember { Spot() }
            IconAction(Icons.Lamp, "ساعة السرير", { onNightstand(spot.bounds) }, Modifier.spot(spot))
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Segmented(listOf(true, false), fromNow, { fromNow = it }, Modifier.appear(1)) { if (it) "أنام الآن" else "أستيقظ عند" }
            AnimatedVisibility(
                !fromNow,
                enter = expandVertically(tween(360, easing = Settle)) + fadeIn(tween(260, 80)),
                exit = shrinkVertically(tween(300, easing = Settle)) + fadeOut(tween(120))
            ) {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    TimeWheels(wakeHour, wakeMinute, { h, m -> wakeHour = h; wakeMinute = m })
                }
            }
            Night(cycles, bed, wake, Modifier.appear(2).padding(horizontal = 8.dp, vertical = 24.dp))
            Row(Modifier.appear(3), Arrangement.spacedBy(8.dp)) {
                CYCLES.forEach { n ->
                    val option = AlarmScheduler.formatTime12Hour(if (fromNow) night(n).second else night(n).first)
                    CycleOption(n, option.first, option.second, n == cycles, Modifier.weight(1f)) { cycles = n }
                }
            }
            MainButton(
                if (fromNow) "اضبط المنبه على $time $period" else "ذكّرني بالنوم $time $period",
                {
                    val at = Calendar.getInstance().apply { timeInMillis = if (fromNow) wake else bed }
                    onAdd(
                        AlarmEntity(
                            hour = at.get(Calendar.HOUR_OF_DAY),
                            minute = at.get(Calendar.MINUTE),
                            label = if (fromNow) "بعد ${countedAr(cycles, "دورة", "دورتين", "دورات")} نوم" else "موعد النوم",
                            // A bedtime reminder is no moment for a puzzle.
                            dismissMethod = (if (fromNow) DismissMethod.WORD else DismissMethod.SLIDE).name,
                            soundPreset = (if (fromNow) SoundPreset.GENTLE_DAWN else SoundPreset.NEY).name
                        )
                    )
                },
                Modifier.appear(4).fillMaxWidth().padding(top = 16.dp)
            )
        }
        Spacer(Modifier.height(32.dp))
        val running = alarms.firstOrNull { it.deleteAfterUse && it.isEnabled }
        Group("قيلولة", Modifier.appear(5)) {
            AnimatedContent(
                running?.id,
                transitionSpec = {
                    (fadeIn(tween(280, 80)) togetherWith fadeOut(tween(120))).using(SizeTransform { _, _ -> tween(360, easing = Settle) })
                },
                label = "nap"
            ) { id ->
                val nap = alarms.firstOrNull { it.id == id }
                if (nap == null) NapSetup(now, onNap) else NapRunning(nap, now) { onCancelNap(nap) }
            }
        }
    }
}

@Composable
private fun CycleOption(cycles: Int, time: String, period: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val plate by animateColorAsState(if (selected) colors.primary else colors.surfaceContainer, tween(200), label = "option")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, tween(200), label = "option_text")
    Column(
        modifier
            .selectable(selected, null, Give(MaterialTheme.shapes.medium, colors.primary), role = Role.RadioButton, onClick = onClick)
            .clip(MaterialTheme.shapes.medium)
            .background(plate)
            .padding(vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = "$time $period، ${countedAr(cycles, "دورة", "دورتان", "دورات")}" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(time, style = clockStyle(22.sp), color = ink)
        Text(
            countedAr(cycles, "دورة", "دورتان", "دورات"),
            style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = .72f), maxLines = 1
        )
    }
}

private const val NIGHT_TICKS = 72

/** The night in ticks: the longer one is, the deeper the sleep at that hour. The accent stands where the last cycle ends. */
@Composable
private fun Night(cycles: Int, bed: Long, wake: Long, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val count by animateFloatAsState(cycles.toFloat(), tween(700, easing = Settle), label = "cycles")
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(900, delayMillis = 120, easing = Settle)) }
    val length = AlarmScheduler.formatDurationAr(cycles * CYCLE_MINUTES)
    val (bedTime, bedPeriod) = AlarmScheduler.formatTime12Hour(bed)
    val (wakeTime, wakePeriod) = AlarmScheduler.formatTime12Hour(wake)
    Column(modifier.clearAndSetSemantics { contentDescription = "من $bedTime $bedPeriod إلى $wakeTime $wakePeriod، نوم $length" }) {
        Spacer(
            Modifier.fillMaxWidth().height(112.dp).drawBehind {
                val gap = (size.width - 4.dp.toPx()) / (NIGHT_TICKS - 1)
                repeat(NIGHT_TICKS) { i ->
                    val t = i * count / (NIGHT_TICKS - 1)
                    // Sleep is deepest early in the night and shallower towards morning.
                    val depth = (1f - .13f * t).coerceAtLeast(.3f) * (1f - cos(2 * PI.toFloat() * t)) / 2
                    val x = size.width - 2.dp.toPx() - gap * i // right to left
                    val last = i == NIGHT_TICKS - 1
                    val tall = (if (last) 40.dp.toPx() else 10.dp.toPx() + (size.height - 10.dp.toPx()) * depth * grown.value)
                    drawLine(
                        if (last) colors.hand else colors.onBackground, Offset(x, 2.dp.toPx()), Offset(x, tall - 2.dp.toPx()),
                        (if (last) 4 else 2).dp.toPx(), if (last) StrokeCap.Round else StrokeCap.Butt, alpha = if (last) 1f else .35f + .65f * depth
                    )
                }
            }
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.SpaceBetween) {
            Moment("تنام", "$bedTime $bedPeriod", Alignment.Start)
            Moment("مدة النوم", length, Alignment.CenterHorizontally)
            Moment("تصحو", "$wakeTime $wakePeriod", Alignment.End)
        }
    }
}

@Composable
private fun Moment(title: String, value: String, align: Alignment.Horizontal) = Column(horizontalAlignment = align) {
    Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
}

/** The word that goes under a number of minutes. */
private fun minuteWord(n: Int) = if (n == 2) "دقيقتان" else if (n % 100 in 3..10) "دقائق" else "دقيقة"

@Composable
private fun NapSetup(now: Long, onNap: (Int, DismissMethod) -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val colors = MaterialTheme.colorScheme
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var method by rememberSaveable { mutableStateOf(DismissMethod.SHAPES) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val (time, period) = AlarmScheduler.formatTime12Hour(AlarmScheduler.computeQuickNapTargetMillis(now, minutes))

    RollingText(minutes.toString(), clockStyle(56.sp), colors.onSurface, Modifier.padding(top = 16.dp), description = minutesAr(minutes))
    Text(
        "${minuteWord(minutes)}، تصحو $time $period",
        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    TickRuler(minutes, 1..120, { minutes = it }, "مدة القيلولة بالدقائق")
    Segmented(listOf(15, 20, 30, 45, 60), minutes, { minutes = it }, Modifier.padding(8.dp)) { it.toString() }
    OpenLine(method.icon, "تحدي الإيقاف", method.titleAr) { choosing = true }
    MainButton("ابدأ القيلولة", { onNap(minutes, method) }, Modifier.fillMaxWidth().padding(8.dp))
    if (choosing) {
        Sheet("تحدي الإيقاف", { choosing = false }) { close ->
            DismissMethod.entries.forEach { ChoiceLine(it.titleAr, it == method, { method = it; close() }, it.icon, it.descriptionAr) }
        }
    }
}

@Composable
private fun NapRunning(nap: AlarmEntity, now: Long, onCancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val at = nap.snoozedUntilMillis.takeIf { it > now } ?: nap.nextTriggerMillis
    val (time, period) = AlarmScheduler.formatTime12Hour(at)
    val left = ((at - now) / MINUTE).toInt().coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // An hour dial: one tick for every minute still to sleep.
        TickRing(60, 0f, left.coerceAtMost(60) / 60f, Modifier.padding(vertical = 16.dp).size(176.dp), length = 10.dp, hands = false) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RollingText(left.toString(), clockStyle(48.sp), colors.onSurface, description = minutesAr(left))
                Text(minuteWord(left), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        Text("يرن المنبه $time $period", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
        Spacer(Modifier.height(16.dp))
        QuietButton("إلغاء القيلولة", onCancel, Modifier.fillMaxWidth(), height = 52.dp)
    }
}
