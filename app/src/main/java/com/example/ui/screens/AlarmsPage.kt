package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.ClockFace
import com.example.data.local.DismissMethod
import com.example.data.local.PrayerPlace
import com.example.data.local.RepeatDays
import com.example.data.local.SoundPreset
import com.example.ui.AlarmListFilter
import com.example.ui.components.AnalogClock
import com.example.ui.components.Choice
import com.example.ui.components.DAY_TICKS
import com.example.ui.components.Dates
import com.example.ui.components.Heading
import com.example.ui.components.IconAction
import com.example.ui.components.Menu
import com.example.ui.components.MenuItem
import com.example.ui.components.QuietButton
import com.example.ui.components.RollingText
import com.example.ui.components.Spot
import com.example.ui.components.SwipeToDelete
import com.example.ui.components.TickRing
import com.example.ui.components.Toggle
import com.example.ui.components.appear
import com.example.ui.components.dayTurn
import com.example.ui.components.fadeBelow
import com.example.ui.components.hourOfDay
import com.example.ui.components.offsetText
import com.example.ui.components.pageWidth
import com.example.ui.components.spot
import com.example.ui.components.tap
import com.example.ui.filteredBy
import com.example.ui.icons.Icons
import com.example.ui.theme.Give
import com.example.ui.theme.LocalClockFace
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle

/** What the page can ask for; the page itself holds no alarm logic. */
class AlarmActions(
    val open: (id: Long, from: Rect) -> Unit,
    val add: (AlarmEntity) -> Unit,
    val toggle: (AlarmEntity, Boolean) -> Unit,
    val toggleAll: (Boolean) -> Unit,
    val test: (AlarmEntity) -> Unit,
    val duplicate: (AlarmEntity) -> Unit,
    val skipNext: (AlarmEntity) -> Unit,
    val restoreNext: (AlarmEntity) -> Unit,
    val cancelSnooze: (AlarmEntity) -> Unit,
    val delete: (AlarmEntity) -> Unit,
    val nightstand: (from: Rect) -> Unit
)

/** One tap away from a first alarm. */
private val STARTERS = listOf(
    AlarmEntity(
        hour = 5, minute = 0, label = "صلاة الفجر", repeatDaysBitmask = RepeatDays.EVERY_DAY, fajrOffset = 0,
        dismissMethod = DismissMethod.WORD.name, soundPreset = SoundPreset.GENTLE_DAWN.name
    ),
    AlarmEntity(
        hour = 7, minute = 0, label = "الاستيقاظ للعمل", repeatDaysBitmask = RepeatDays.WORK_DAYS,
        dismissMethod = DismissMethod.PATTERN.name, soundPreset = SoundPreset.BIRDS.name
    ),
    AlarmEntity(
        hour = 8, minute = 30, label = "بداية نشيطة", repeatDaysBitmask = RepeatDays.WEEKEND,
        dismissMethod = DismissMethod.MATH.name, soundPreset = SoundPreset.BRIGHT_CHIME.name
    )
)

private const val DAY = 86_400_000L

@Composable
fun AlarmsPage(alarms: List<AlarmEntity>?, now: Long, place: PrayerPlace?, actions: AlarmActions, warning: @Composable () -> Unit = {}) {
    val list = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf(AlarmListFilter.ALL) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val ring = minOf(maxWidth - 64.dp, maxHeight * .46f, 340.dp)
        LazyColumn(
            Modifier.fillMaxSize().fadeBelow { if (list.canScrollForward) 1f else 0f },
            list, contentPadding = PaddingValues(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (alarms == null) return@LazyColumn
            item(key = "head", contentType = "head") { Head(alarms, now, ring, list, filter, { filter = it }, actions) }
            if (alarms.isNotEmpty()) item(key = "warning", contentType = "warning") { Box(Modifier.pageWidth()) { warning() } }
            if (filter != AlarmListFilter.ALL && alarms.isNotEmpty()) {
                item(key = "filter", contentType = "filter") {
                    Row(Modifier.animateItem().pageWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                        Choice(
                            if (filter == AlarmListFilter.ENABLED) "المفعّلة فقط" else "المتوقفة فقط",
                            selected = true, onClick = { filter = AlarmListFilter.ALL }, icon = Icons.Close
                        )
                    }
                }
            }
            if (alarms.isEmpty()) {
                itemsIndexed(STARTERS, key = { i, _ -> "starter$i" }, contentType = { _, _ -> "starter" }) { i, starter ->
                    Starter(starter, now, place, Modifier.animateItem().pageWidth().appear(i + 2)) { actions.add(starter) }
                }
            }
            itemsIndexed(alarms.filteredBy(filter), key = { _, it -> it.id }, contentType = { _, _ -> "alarm" }) { i, alarm ->
                SwipeToDelete(
                    { actions.delete(alarm) },
                    Modifier.animateItem(tween(260), tween(420, easing = Settle), tween(180)).pageWidth().padding(horizontal = 12.dp).appear(i.coerceAtMost(6) + 2)
                ) { AlarmRow(alarm, now, actions) }
            }
        }
    }
}

/** The state of things in one sentence, over the dial of the day with the way to the next alarm lit on it. */
@Composable
private fun Head(
    alarms: List<AlarmEntity>,
    now: Long,
    ring: Dp,
    list: LazyListState,
    filter: AlarmListFilter,
    onFilter: (AlarmListFilter) -> Unit,
    actions: AlarmActions
) {
    val next = remember(alarms, now) { AlarmScheduler.nextRing(alarms, now) }
    Column(
        Modifier.pageWidth().statusBarsPadding().graphicsLayer {
            // Recedes as the list slides over it.
            val away = if (list.firstVisibleItemIndex == 0) (list.firstVisibleItemScrollOffset / size.height).coerceIn(0f, 1f) else 1f
            translationY = away * size.height * .3f
            alpha = (1f - away * 1.3f).coerceAtLeast(0f)
        }
    ) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) {
            val title = when {
                alarms.isEmpty() -> "متى تريد أن تستيقظ؟"
                next == null -> "لا منبه مفعّل"
                next.first.snoozedUntilMillis == next.second -> "غفوة، يرن " + AlarmScheduler.formatRemainingTimeAr(next.second, now)
                else -> "يرن " + AlarmScheduler.formatRemainingTimeAr(next.second, now)
            }
            Heading(title, "${Dates.full(now)} · ${Dates.hijri(now)} هـ", Modifier.weight(1f).appear())
            if (alarms.isNotEmpty()) ListMenu(alarms, filter, onFilter, actions)
        }
        val hour = hourOfDay(now)
        // Hands need the middle for themselves, so the next alarm is written below them.
        val withHands = LocalClockFace.current == ClockFace.HANDS
        val labels = ring > 240.dp && !withHands
        val at = next?.second ?: now
        val (time, period) = AlarmScheduler.formatTime12Hour(at)
        val written = @Composable {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // On a small dial the digits make room for the names of the quarters beside them.
                val digits = with(LocalDensity.current) { (if (withHands) 40.dp else if (labels) (ring - 100.dp) * .315f else ring * .225f).toSp() }
                RollingText(time, clockStyle(digits), MaterialTheme.colorScheme.onBackground, description = "$time $period")
                AnimatedContent(
                    if (next == null) "الآن" else listOf(Dates.halfDay(at, now), if (labels || withHands) next.first.label else "").filter { it.isNotBlank() }.joinToString(" · "),
                    transitionSpec = { fadeIn(tween(260, 80)) togetherWith fadeOut(tween(120)) }, label = "when"
                ) {
                    Text(
                        it, Modifier.widthIn(max = ring * if (withHands) 1f else .58f), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        val middle = Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp, bottom = 20.dp)
        if (withHands) {
            Column(middle.appear(1), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                AnalogClock(now, next?.second, Modifier.size(ring * .82f))
                written()
            }
        } else TickRing(
            DAY_TICKS, dayTurn(hour), if (next == null) 0f else ((next.second - now) / DAY.toFloat()).coerceIn(0f, 1f),
            middle.size(ring).appear(1),
            dots = remember(alarms, next) {
                alarms.filter { it.isEnabled && it.id != next?.first?.id }.map { dayTurn(it.hour + it.minute / 60f) }
            },
            dayLabels = labels
        ) {
            written()
        }
    }
}

@Composable
private fun ListMenu(alarms: List<AlarmEntity>, filter: AlarmListFilter, onFilter: (AlarmListFilter) -> Unit, actions: AlarmActions) {
    var open by remember { mutableStateOf(false) }
    val spot = remember { Spot() }
    Box(Modifier.spot(spot)) {
        IconAction(Icons.More, "خيارات المنبهات", { open = true })
        Menu(open, { open = false }) {
            val on = alarms.count { it.isEnabled }
            listOf(
                AlarmListFilter.ALL to "كل المنبهات (${alarms.size})",
                AlarmListFilter.ENABLED to "المفعّلة ($on)",
                AlarmListFilter.DISABLED to "المتوقفة (${alarms.size - on})"
            ).forEach { (mode, title) ->
                MenuItem(title, if (mode == filter) Icons.Check else null) { open = false; onFilter(mode) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            if (on > 0) MenuItem("إيقاف الكل", Icons.Power) { open = false; actions.toggleAll(false) }
            if (on < alarms.size) MenuItem("تفعيل الكل", Icons.Bell) { open = false; actions.toggleAll(true) }
            MenuItem("ساعة السرير", Icons.Lamp) { open = false; actions.nightstand(spot.bounds) }
        }
    }
}

@Composable
private fun AlarmRow(alarm: AlarmEntity, now: Long, actions: AlarmActions) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val spot = remember { Spot() }
    var menu by remember { mutableStateOf(false) }
    val snoozed = alarm.snoozedUntilMillis > now
    val skipped = alarm.isEnabled && alarm.isNextOccurrenceSkipped(now)
    val live by animateFloatAsState(if (alarm.isEnabled || snoozed) 1f else .65f, tween(300), label = "live")
    val (time, period) = AlarmScheduler.formatTime12Hour(alarm.hour, alarm.minute)
    // Marks the alarm its open menu belongs to.
    val plate by animateColorAsState(if (menu) colors.surfaceContainer else colors.surfaceContainer.copy(alpha = 0f), tween(200), label = "plate")

    Box(Modifier.spot(spot)) {
        Column(
            Modifier
                .background(plate, MaterialTheme.shapes.large)
                .combinedClickable(
                    null, Give(MaterialTheme.shapes.large, colors.onSurface, row = true), role = Role.Button,
                    onClickLabel = "تعديل", onLongClickLabel = "خيارات المنبه",
                    onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
                    onClick = { actions.open(alarm.id, spot.bounds) }
                )
                .animateContentSize(tween(300, easing = Settle))
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).graphicsLayer { alpha = live }) {
                    TimeText(time, period)
                    Text(
                        listOfNotNull(
                            alarm.label.ifBlank { alarm.getDismissMethodEnum().titleAr }, alarm.fajrOffset?.let(::offsetText), daysOf(alarm, now)
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Toggle(alarm.isEnabled, { actions.toggle(alarm, it) }, label = "منبه $time $period")
            }
            if (snoozed) {
                val (at, half) = AlarmScheduler.formatTime12Hour(alarm.snoozedUntilMillis)
                Note("غفوة، يرن $at $half", "إلغاء الغفوة") { actions.cancelSnooze(alarm) }
            } else if (skipped) {
                Note("سيتخطى رنته القادمة", "استرجاع") { actions.restoreNext(alarm) }
            }
        }
        AlarmMenu(alarm, menu, { menu = false }, actions) { actions.test(alarm) }
    }
}

/** A time with its small ص or م after it. */
@Composable
private fun TimeText(time: String, period: String) = Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "$time $period" }) {
    Text(time, Modifier.alignByBaseline(), style = clockStyle(34.sp), color = MaterialTheme.colorScheme.onBackground)
    Spacer(Modifier.width(6.dp))
    Text(period, Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The days in few words: "أيام العمل", "غداً" for one that rings once, "مرة واحدة" for one that is off. */
private fun daysOf(alarm: AlarmEntity, now: Long): String = when {
    alarm.repeatDaysBitmask != 0 -> RepeatDays.formatDaysSummary(alarm.repeatDaysBitmask).substringBefore(" (")
    alarm.isEnabled -> Dates.relativeDay(AlarmScheduler.computeNextTriggerMillis(alarm, now), now)
    else -> "مرة واحدة"
}

@Composable
private fun Note(text: String, action: String, onAction: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically
) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    QuietButton(action, onAction)
}

/** Everything one alarm can do. Held open from its row, and in the editor's corner. */
@Composable
fun AlarmMenu(alarm: AlarmEntity, open: Boolean, onDismiss: () -> Unit, actions: AlarmActions, onLeave: () -> Unit = {}, onTest: () -> Unit) =
    Menu(open, onDismiss) {
        MenuItem("تجربة الآن", Icons.BellRing) { onDismiss(); onTest() }
        if (alarm.isEnabled && alarm.repeatDaysBitmask != 0) {
            if (alarm.isNextOccurrenceSkipped()) MenuItem("استرجاع الرنة القادمة", Icons.Undo) { onDismiss(); actions.restoreNext(alarm); onLeave() }
            else MenuItem("تخطي الرنة القادمة", Icons.Skip) { onDismiss(); actions.skipNext(alarm); onLeave() }
        }
        MenuItem("نسخ", Icons.Copy) { onDismiss(); actions.duplicate(alarm); onLeave() }
        MenuItem("حذف", Icons.Trash, MaterialTheme.colorScheme.error) { onDismiss(); actions.delete(alarm); onLeave() }
    }

@Composable
private fun Starter(alarm: AlarmEntity, now: Long, place: PrayerPlace?, modifier: Modifier, onAdd: () -> Unit) {
    val (time, period) = AlarmScheduler.formatTime12Hour(AlarmScheduler.computeNextTriggerMillis(alarm, now, place))
    Row(
        modifier.padding(horizontal = 12.dp).tap(MaterialTheme.shapes.large, label = "إضافة", onClick = onAdd).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            // Its time is known once the app knows the place.
            if (alarm.fajrOffset != null && place == null) {
                Text("صلاة الفجر", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            } else {
                TimeText(time, period)
            }
            Text(
                "${if (alarm.fajrOffset != null) "حسب مواقيت الصلاة" else alarm.label} · ${RepeatDays.formatDaysSummary(alarm.repeatDaysBitmask).substringBefore(" (")}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Plus, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.width(8.dp))
    }
}
