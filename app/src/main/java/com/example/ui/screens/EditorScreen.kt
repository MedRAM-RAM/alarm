package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmTonePlayer
import com.example.alarm.minutesAr
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.FAJR_OFFSETS
import com.example.data.local.PatternMode
import com.example.data.local.PrayerPlace
import com.example.data.local.RepeatDays
import com.example.data.local.SoundPreset
import com.example.data.local.WordDifficulty
import com.example.ui.components.ChoiceLine
import com.example.ui.components.Confirm
import com.example.ui.components.Dates
import com.example.ui.components.Group
import com.example.ui.components.IconAction
import com.example.ui.components.MainButton
import com.example.ui.components.MethodSheet
import com.example.ui.components.OpenLine
import com.example.ui.components.PatternGrid
import com.example.ui.components.PlaceSheet
import com.example.ui.components.QuietButton
import com.example.ui.components.RollingTime
import com.example.ui.components.Segmented
import com.example.ui.components.Sheet
import com.example.ui.components.SwitchLine
import com.example.ui.components.TextLine
import com.example.ui.components.TickRuler
import com.example.ui.components.TimeWheels
import com.example.ui.components.appear
import com.example.ui.components.icon
import com.example.ui.components.offsetText
import com.example.ui.components.pageWidth
import com.example.ui.components.scrollingPage
import com.example.ui.icons.Icons
import com.example.ui.theme.Give
import com.example.ui.theme.Settle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class Choosing { CHALLENGE, TONE, SNOOZE, PLACE, METHOD }

@Composable
fun EditorScreen(
    initial: AlarmEntity,
    now: Long,
    place: PrayerPlace?,
    actions: AlarmActions,
    onPlace: (PrayerPlace) -> Unit,
    onSave: (AlarmEntity) -> Unit,
    onClose: () -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<Choosing?>(null) }
    var menu by remember { mutableStateOf(false) }

    val leave = { if (draft == initial) onClose() else confirmLeave = true }
    BackHandler(draft != initial, leave)

    val ringsAt = remember(draft, place, now) { AlarmScheduler.computeNextTriggerMillis(draft.copy(skippedUntilMillis = 0L), now, place) }

    fun followFajr() {
        draft = draft.copy(
            fajrOffset = initial.fajrOffset ?: 0,
            label = draft.label.ifBlank { "صلاة الفجر" },
            // A new one starts out as what a prayer is: daily.
            repeatDaysBitmask = if (initial.id == 0L && draft.repeatDaysBitmask == 0) RepeatDays.EVERY_DAY else draft.repeatDaysBitmask
        )
    }

    fun save() {
        val rescheduled = draft.hour != initial.hour || draft.minute != initial.minute || draft.fajrOffset != initial.fajrOffset ||
            draft.repeatDaysBitmask != initial.repeatDaysBitmask
        onSave(
            draft.copy(
                isEnabled = true,
                deleteAfterUse = false,
                snoozedUntilMillis = 0L,
                snoozeCount = 0,
                skippedUntilMillis = if (rescheduled) 0L else draft.skippedUntilMillis
            )
        )
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.Close, "إغلاق", leave)
            Text(
                if (initial.id == 0L) "منبه جديد" else "تعديل المنبه", Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center
            )
            Box(Modifier.size(48.dp)) {
                if (initial.id != 0L) {
                    IconAction(Icons.More, "خيارات المنبه", { menu = true })
                    AlarmMenu(initial, menu, { menu = false }, actions, onLeave = onClose) { actions.test(draft) }
                }
            }
        }
        Column(Modifier.weight(1f).scrollingPage(), horizontalAlignment = Alignment.CenterHorizontally) {
            Segmented(
                listOf(false, true), draft.fajrOffset != null,
                { fajr ->
                    if (!fajr) {
                        // The wheels start from the time that was shown.
                        val time = Calendar.getInstance().apply { timeInMillis = ringsAt }
                        draft = draft.copy(fajrOffset = null, hour = time.get(Calendar.HOUR_OF_DAY), minute = time.get(Calendar.MINUTE))
                    } else if (place == null) {
                        choosing = Choosing.PLACE
                    } else {
                        followFajr()
                    }
                },
                Modifier.appear().pageWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            ) { if (it) "مع الفجر" else "وقت محدد" }
            AnimatedContent(
                draft.fajrOffset != null,
                transitionSpec = {
                    (fadeIn(tween(300, 80)) + scaleIn(tween(420, easing = Settle), .94f)) togetherWith fadeOut(tween(140)) using SizeTransform { _, _ -> tween(420, easing = Settle) }
                },
                contentAlignment = Alignment.Center, label = "time"
            ) { fajr ->
                if (fajr) FajrTime(ringsAt, draft.fajrOffset ?: 0) { draft = draft.copy(fajrOffset = it) }
                else TimeWheels(draft.hour, draft.minute, { h, m -> draft = draft.copy(hour = h, minute = m) }, Modifier.appear())
            }
            RingsAt(ringsAt, now)
            Column(Modifier.pageWidth().padding(top = 24.dp, bottom = 16.dp), Arrangement.spacedBy(16.dp)) {
                AnimatedVisibility(
                    draft.fajrOffset != null && place != null,
                    enter = expandVertically(tween(420, easing = Settle)) + fadeIn(tween(260, 100)),
                    exit = shrinkVertically(tween(360, easing = Settle)) + fadeOut(tween(140))
                ) {
                    Group(null) {
                        OpenLine(Icons.Pin, "مكان الصلاة", place?.name.orEmpty()) { choosing = Choosing.PLACE }
                        OpenLine(Icons.Sunrise, "طريقة الحساب", place?.method?.titleAr.orEmpty()) { choosing = Choosing.METHOD }
                    }
                }
                Group(null, Modifier.appear(1)) { Repeat(draft) { draft = it } }
                Group(null, Modifier.appear(2)) {
                    TextLine(draft.label, "الاسم، مثل: موعد الطبيب", Icons.Tag, description = "اسم المنبه") { draft = draft.copy(label = it) }
                    val method = draft.getDismissMethodEnum()
                    val detail = when (method) {
                        DismissMethod.WORD -> " · " + draft.getWordDifficultyEnum().titleAr
                        DismissMethod.PATTERN -> " · " + draft.getPatternModeEnum().titleAr
                        else -> ""
                    }
                    OpenLine(method.icon, "تحدي الإيقاف", method.titleAr + detail) { choosing = Choosing.CHALLENGE }
                    OpenLine(Icons.Music, "النغمة", draft.getSoundPresetEnum().titleAr) { choosing = Choosing.TONE }
                    OpenLine(Icons.Snooze, "الغفوة", snoozeText(draft)) { choosing = Choosing.SNOOZE }
                }
                Group(null, Modifier.appear(3)) {
                    SwitchLine(Icons.Rising, "صوت متصاعد", "يبدأ هادئاً ويعلو خلال دقيقة تقريباً", draft.gradualVolume) { draft = draft.copy(gradualVolume = it) }
                    SwitchLine(Icons.Vibrate, "اهتزاز", null, draft.vibrate) { draft = draft.copy(vibrate = it) }
                }
            }
        }
        Row(
            Modifier.navigationBarsPadding().pageWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically
        ) {
            QuietButton("تجربة", { actions.test(draft) }, height = 52.dp)
            MainButton("حفظ المنبه", ::save, Modifier.weight(1f))
        }
    }

    when (choosing) {
        Choosing.CHALLENGE -> ChallengeSheet(draft, { draft = it }) { choosing = null }
        Choosing.TONE -> ToneSheet(draft.getSoundPresetEnum(), { draft = draft.copy(soundPreset = it.name) }) { choosing = null }
        Choosing.SNOOZE -> SnoozeSheet(draft, { draft = it }) { choosing = null }
        Choosing.PLACE -> PlaceSheet(place, { onPlace(it); if (draft.fajrOffset == null) followFajr() }) { choosing = null }
        Choosing.METHOD -> place?.let { MethodSheet(it, now, onPlace) { choosing = null } }
        null -> Unit
    }
    if (confirmLeave) {
        Confirm(
            "تجاهل التعديلات؟", "لم تحفظ ما غيّرته في هذا المنبه بعد.",
            stay = "متابعة التعديل", go = "تجاهل", onGo = onClose
        ) { confirmLeave = false }
    }
}

/** Minutes before the prayer that are one tap away; the ruler has all the others. */
private val BEFORE_FAJR = listOf(0, 5, 10, 15, 20, 30, 45, 60)

/** The time of the prayer in the place of the wheels, and how long before or after it to ring. */
@Composable
private fun FajrTime(at: Long, offset: Int, onOffset: (Int) -> Unit) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    val colors = MaterialTheme.colorScheme
    RollingTime(at, 64.sp, Modifier.padding(top = 12.dp))
    Text(offsetText(offset), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
    if (offset != 0) {
        val (time, period) = AlarmScheduler.formatTime12Hour(at - offset * 60_000L)
        Text("الأذان $time $period", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
    Text(
        "قبل الأذان بالدقائق", Modifier.padding(top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant
    )
    Segmented(BEFORE_FAJR, -offset, { onOffset(-it) }, Modifier.pageWidth().padding(horizontal = 16.dp)) { if (it == 0) "معه" else it.toString() }
    TickRuler(offset, FAJR_OFFSETS, onOffset, "الدقائق قبل الفجر أو بعده", Modifier.padding(top = 8.dp))
}

@Composable
private fun RingsAt(at: Long, now: Long) {
    AnimatedContent(
        "يرن ${Dates.relativeDay(at, now)} ${AlarmScheduler.formatRemainingTimeAr(at, now)}",
        transitionSpec = { fadeIn(tween(220, 60)) togetherWith fadeOut(tween(100)) },
        contentAlignment = Alignment.Center,
        label = "rings"
    ) {
        Text(
            it, Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}

private val DAY_LETTERS = listOf(1 to "ح", 2 to "ن", 3 to "ث", 4 to "ر", 5 to "خ", 6 to "ج", 7 to "س")

@Composable
private fun ColumnScope.Repeat(draft: AlarmEntity, onChange: (AlarmEntity) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val days = draft.repeatDaysBitmask
    Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.spacedBy(4.dp)) {
        DAY_LETTERS.forEach { (day, letter) ->
            val on = RepeatDays.isDaySelected(days, day)
            val plate by animateColorAsState(if (on) colors.primary else colors.surfaceContainer, tween(180), label = "day")
            val ink by animateColorAsState(if (on) colors.onPrimary else colors.onSurfaceVariant, tween(180), label = "letter")
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f, matchHeightConstraintsFirst = false)
                    .toggleable(on, null, Give(MaterialTheme.shapes.small, colors.primary), role = Role.Checkbox) {
                        onChange(draft.copy(repeatDaysBitmask = RepeatDays.toggleDay(days, day)))
                    }
                    .clip(MaterialTheme.shapes.small)
                    .background(plate)
                    .semantics { contentDescription = RepeatDays.dayNamesShortAr.first { it.first == day }.second },
                contentAlignment = Alignment.Center
            ) { Text(letter, style = MaterialTheme.typography.titleSmall, color = ink) }
        }
    }
    Segmented(
        listOf(0, RepeatDays.EVERY_DAY, RepeatDays.WORK_DAYS, RepeatDays.WEEKEND), days,
        { onChange(draft.copy(repeatDaysBitmask = it)) }, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
    ) {
        when (it) {
            0 -> "مرة واحدة"
            RepeatDays.EVERY_DAY -> "يومياً"
            RepeatDays.WORK_DAYS -> "أيام العمل"
            else -> "العطلة"
        }
    }
}

@Composable
private fun ChallengeSheet(draft: AlarmEntity, onChange: (AlarmEntity) -> Unit, onDismiss: () -> Unit) = Sheet("تحدي الإيقاف", onDismiss, done = true) {
    val chosen = draft.getDismissMethodEnum()
    DismissMethod.entries.forEach { method ->
        ChoiceLine(method.titleAr, method == chosen, { onChange(draft.copy(dismissMethod = method.name)) }, method.icon, method.descriptionAr)
        // The two challenges with settings of their own open them right below.
        if (method == DismissMethod.WORD || method == DismissMethod.PATTERN) {
            AnimatedVisibility(
                method == chosen,
                enter = expandVertically(tween(300, easing = Settle)) + fadeIn(tween(220, 80)),
                exit = shrinkVertically(tween(260, easing = Settle)) + fadeOut(tween(120))
            ) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)) {
                    if (method == DismissMethod.WORD) {
                        Segmented(WordDifficulty.entries, draft.getWordDifficultyEnum(), { onChange(draft.copy(wordDifficulty = it.name)) }) { it.titleAr }
                    } else {
                        Segmented(PatternMode.entries, draft.getPatternModeEnum(), { onChange(draft.copy(patternMode = it.name)) }) { it.titleAr }
                        if (draft.getPatternModeEnum() == PatternMode.CUSTOM_PATTERN) OwnPattern(draft, onChange)
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnPattern(draft: AlarmEntity, onChange: (AlarmEntity) -> Unit) {
    var tooShort by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (tooShort) "صِل أربع نقاط على الأقل" else "هذا نمطك، ارسم فوقه لتغييره",
            style = MaterialTheme.typography.bodyMedium,
            color = if (tooShort) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        PatternGrid(
            draft.getCustomPatternList(),
            {
                tooShort = it.size < 4
                if (!tooShort) onChange(draft.copy(customPattern = it.joinToString(",")))
            },
            Modifier.width(240.dp)
        )
    }
}

@Composable
private fun ToneSheet(chosen: SoundPreset, onChoose: (SoundPreset) -> Unit, onDismiss: () -> Unit) = Sheet("النغمة", onDismiss, done = true) {
    val preview = rememberTonePreview()
    SoundPreset.entries.forEach { tone ->
        ChoiceLine(
            tone.titleAr, tone == chosen, { onChoose(tone); preview.toggle(tone) },
            if (preview.playing == tone) Icons.Stop else Icons.Play, tone.descriptionAr
        )
    }
}

private fun snoozeText(alarm: AlarmEntity) = minutesAr(alarm.snoozeMinutes) + " · " + when (alarm.maxSnoozes) {
    0 -> "بلا حد"
    1 -> "مرة واحدة"
    2 -> "مرتان"
    in 3..10 -> "${alarm.maxSnoozes} مرات"
    else -> "${alarm.maxSnoozes} مرة"
}

@Composable
private fun SnoozeSheet(draft: AlarmEntity, onChange: (AlarmEntity) -> Unit, onDismiss: () -> Unit) = Sheet("الغفوة", onDismiss, done = true) {
    @Composable
    fun caption(text: String) = Text(
        text, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    // Alarms from older versions can hold other lengths; those stay on offer.
    caption("المدة بالدقائق")
    Segmented(
        (listOf(5, 10, 15, 20, 30) + draft.snoozeMinutes).distinct().sorted(), draft.snoozeMinutes,
        { onChange(draft.copy(snoozeMinutes = it)) }, Modifier.padding(horizontal = 12.dp)
    ) { it.toString() }
    Spacer(Modifier.height(8.dp))
    caption("أقصى عدد للغفوات")
    Segmented(
        (listOf(1, 2, 3, 5) + draft.maxSnoozes).filter { it > 0 }.distinct().sorted() + 0, draft.maxSnoozes,
        { onChange(draft.copy(maxSnoozes = it)) }, Modifier.padding(horizontal = 12.dp)
    ) { if (it == 0) "بلا حد" else it.toString() }
}

/** Plays a tone for a few seconds; one at a time, and never after the sheet is gone. */
private class TonePreview(context: Context, private val scope: CoroutineScope) {
    private val player = AlarmTonePlayer(context)
    private var job: Job? = null
    var playing by mutableStateOf<SoundPreset?>(null)
        private set

    fun toggle(preset: SoundPreset) {
        val same = playing == preset
        stop()
        if (same) return
        playing = preset
        job = scope.launch {
            player.play(preset, .7f)
            delay(12_000)
            stop()
        }
    }

    fun stop() {
        job?.cancel()
        player.stop()
        playing = null
    }
}

@Composable
private fun rememberTonePreview(): TonePreview {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview = remember { TonePreview(context.applicationContext, scope) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { preview.stop() }
    DisposableEffect(preview) { onDispose { preview.stop() } }
    return preview
}
