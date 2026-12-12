package com.example.ui.components

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmTonePlayer
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.PatternMode
import com.example.data.local.RepeatDays
import com.example.data.local.SoundPreset
import com.example.data.local.WordDifficulty
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SunriseCoral
import com.example.ui.theme.VioletAccent
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorSheet(
    existingAlarm: AlarmEntity?,
    onSave: (AlarmEntity) -> Unit,
    onDelete: ((AlarmEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val tonePlayer = remember(context) { AlarmTonePlayer(context) }
    var isPreviewingTone by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { tonePlayer.stopPreview() }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hour by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.hour ?: 6) }
    var minute by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.minute ?: 30) }
    var label by remember(existingAlarm) { mutableStateOf(existingAlarm?.label ?: "") }
    var repeatMask by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.repeatDaysBitmask ?: 0)
    }
    var dismissMethod by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.getDismissMethodEnum() ?: DismissMethod.WORD)
    }
    var wordDifficulty by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.getWordDifficultyEnum() ?: WordDifficulty.MEDIUM)
    }
    var patternMode by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.getPatternModeEnum() ?: PatternMode.RANDOM_TRACE)
    }
    var customPattern by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.getCustomPatternList()?.takeIf { it.size >= 4 } ?: listOf(0, 1, 2, 4, 6))
    }
    var snoozeMinutes by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.snoozeMinutes ?: 10)
    }
    var maxSnoozes by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.maxSnoozes ?: 3)
    }
    var vibrate by remember(existingAlarm) { mutableStateOf(existingAlarm?.vibrate ?: true) }
    var gradualVolume by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.gradualVolume ?: true)
    }
    var soundPreset by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.getSoundPresetEnum() ?: SoundPreset.DEFAULT_ALARM)
    }

    ModalBottomSheet(
        onDismissRequest = {
            tonePlayer.stopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingAlarm == null) "إضافة منبه جديد" else "تعديل المنبه",
                    style = MaterialTheme.typography.headlineMedium
                )
                if (existingAlarm != null && onDelete != null) {
                    Surface(
                        shape = CircleShape,
                        color = DangerRed.copy(alpha = 0.16f)
                    ) {
                        IconButton(
                            onClick = {
                                onDelete(existingAlarm)
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_alarm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "حذف المنبه",
                                tint = DangerRed,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }

            // Enlarged Vibrant Time Selector Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.5.dp,
                        DawnAmber.copy(alpha = 0.45f),
                        MaterialTheme.shapes.large
                    ),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val (_, periodStr) = AlarmScheduler.formatTime12Hour(hour, minute)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TimeUnitStepper(
                            label = "الساعة",
                            valueText = String.format(
                                Locale.US,
                                "%02d",
                                when {
                                    hour == 0 -> 12
                                    hour > 12 -> hour - 12
                                    else -> hour
                                }
                            ),
                            accentColor = DawnAmber,
                            onIncrement = { hour = (hour + 1) % 24 },
                            onDecrement = { hour = (hour + 23) % 24 }
                        )

                        Text(
                            text = ":",
                            style = MaterialTheme.typography.displayLarge,
                            color = SunriseCoral
                        )

                        TimeUnitStepper(
                            label = "الدقيقة",
                            valueText = String.format(Locale.US, "%02d", minute),
                            accentColor = SkyCyan,
                            onIncrement = { minute = (minute + 1) % 60 },
                            onDecrement = { minute = (minute + 59) % 60 }
                        )

                        // Enlarged AM/PM Toggle
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.5.dp, SunriseCoral.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                                .clickable {
                                    hour = if (hour >= 12) hour - 12 else hour + 12
                                },
                            color = SunriseCoral.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text(
                                text = periodStr,
                                style = MaterialTheme.typography.headlineSmall,
                                color = SunriseCoral,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Quick Time Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            5 to 0,
                            5 to 30,
                            6 to 0,
                            6 to 30,
                            7 to 0,
                            8 to 0
                        ).forEach { (h, m) ->
                            val (t, p) = AlarmScheduler.formatTime12Hour(h, m)
                            FilterChip(
                                selected = hour == h && minute == m,
                                onClick = {
                                    hour = h
                                    minute = m
                                },
                                label = { Text("$t $p", style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.height(42.dp)
                            )
                        }
                    }
                }
            }

            // Label
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alarm_label_input"),
                label = { Text("تسمية المنبه (اختياري)") },
                placeholder = { Text("مثال: صلاة الفجر، الدوام، الجيم") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            // Repeat Days
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "التكرار (${RepeatDays.formatDaysSummary(repeatMask)})",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickMasks = listOf(
                        0 to "مرة واحدة",
                        0b1111111 to "يومياً",
                        ((1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4)) to "أيام العمل",
                        ((1 shl 5) or (1 shl 6)) to "نهاية الأسبوع"
                    )
                    quickMasks.forEach { (mask, title) ->
                        FilterChip(
                            selected = repeatMask == mask,
                            onClick = { repeatMask = mask },
                            label = { Text(title, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.height(42.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RepeatDays.dayNamesShortAr.forEach { (calDay, shortName) ->
                        val selected = RepeatDays.isDaySelected(repeatMask, calDay)
                        FilterChip(
                            selected = selected,
                            onClick = { repeatMask = RepeatDays.toggleDay(repeatMask, calDay) },
                            label = { Text(shortName, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.height(42.dp)
                        )
                    }
                }
            }

            // Dismissal Method
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "طريقة إغلاق المنبه",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DismissMethod.entries.forEach { method ->
                        val selected = dismissMethod == method
                        val methodTint = when (method) {
                            DismissMethod.STARS, DismissMethod.PAIRS -> VioletAccent
                            DismissMethod.DIGITS, DismissMethod.WORD -> DawnAmber
                            DismissMethod.SHAPES, DismissMethod.PATTERN -> SkyCyan
                            DismissMethod.MATH -> VioletAccent
                            DismissMethod.TAP -> SunriseCoral
                            DismissMethod.SLIDE -> SuccessMint
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { dismissMethod = method },
                            label = { Text(method.titleAr, style = MaterialTheme.typography.labelLarge) },
                            leadingIcon = {
                                Icon(
                                    imageVector = dismissMethodIcon(method),
                                    contentDescription = null,
                                    tint = if (selected) methodTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = methodTint.copy(alpha = 0.22f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                selectedBorderColor = methodTint,
                                selectedBorderWidth = 1.5.dp
                            ),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("method_chip_${method.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = dismissMethod.descriptionAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Extra configuration for WORD
            AnimatedVisibility(visible = dismissMethod == DismissMethod.WORD) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "صعوبة الكلمة العشوائية",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WordDifficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = wordDifficulty == diff,
                                    onClick = { wordDifficulty = diff },
                                    label = { Text(diff.titleAr, style = MaterialTheme.typography.labelLarge) },
                                    modifier = Modifier.height(42.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Extra configuration for PATTERN
            AnimatedVisibility(visible = dismissMethod == DismissMethod.PATTERN) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PatternMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = patternMode == mode,
                                    onClick = { patternMode = mode },
                                    label = { Text(mode.titleAr, style = MaterialTheme.typography.labelLarge) },
                                    modifier = Modifier.height(42.dp)
                                )
                            }
                        }

                        if (patternMode == PatternMode.CUSTOM_PATTERN) {
                            Text(
                                text = "ارسم نمطك الخاص هنا (${customPattern.size} نقاط محفوظة، الحد الأدنى 4):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(6.dp)
                            ) {
                                PatternLockCanvas(
                                    targetPattern = customPattern,
                                    showTargetHint = true,
                                    interactive = true,
                                    onPatternCompleted = { drawn ->
                                        if (drawn.size >= 4) {
                                            customPattern = drawn
                                        }
                                    }
                                )
                            }
                        } else {
                            Text(
                                text = "عند الرنين سيظهر نمط عشوائي جديد كل مرة لتتبّعه على الشبكة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Sound & Snooze options
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نغمة التنبيه والغفوة",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = {
                            if (isPreviewingTone) {
                                tonePlayer.stopPreview()
                                isPreviewingTone = false
                            } else {
                                isPreviewingTone = true
                                tonePlayer.playPreview(soundPreset, coroutineScope) {
                                    isPreviewingTone = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.5.dp, SkyCyan.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("preview_sound_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewingTone) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                            contentDescription = if (isPreviewingTone) "إيقاف المعاينة" else "معاينة النغمة",
                            tint = SkyCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPreviewingTone) "إيقاف المعاينة" else "معاينة النغمة",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoundPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = soundPreset == preset,
                            onClick = {
                                soundPreset = preset
                                if (isPreviewingTone) {
                                    tonePlayer.playPreview(preset, coroutineScope) {
                                        isPreviewingTone = false
                                    }
                                }
                            },
                            label = { Text(preset.titleAr, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.height(42.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مدة الغفوة:",
                        style = MaterialTheme.typography.titleSmall
                    )
                    listOf(5, 10, 15, 20, 30).forEach { mins ->
                        FilterChip(
                            selected = snoozeMinutes == mins,
                            onClick = { snoozeMinutes = mins },
                            label = { Text("$mins د", style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("snooze_preset_$mins")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "حد الغفوات:",
                        style = MaterialTheme.typography.titleSmall
                    )
                    listOf(1, 2, 3, 5, 0).forEach { limit ->
                        FilterChip(
                            selected = maxSnoozes == limit,
                            onClick = { maxSnoozes = limit },
                            label = {
                                Text(
                                    text = if (limit == 0) "بلا حد" else "$limit مرات",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("max_snoozes_$limit")
                        )
                    }
                }
            }

            // Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("صوت متصاعد تدريجياً", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "يبدأ المنبه بهدوء ثم يرتفع تدريجياً",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = gradualVolume,
                    onCheckedChange = { gradualVolume = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SuccessMint
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("الاهتزاز أثناء الرنين", style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = vibrate,
                    onCheckedChange = { vibrate = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = DawnAmber
                    )
                )
            }

            // Enlarged Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        tonePlayer.stopPreview()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text("إلغاء", style = MaterialTheme.typography.titleMedium)
                }

                Button(
                    onClick = {
                        tonePlayer.stopPreview()
                        val scheduleChanged = existingAlarm == null ||
                            existingAlarm.hour != hour ||
                            existingAlarm.minute != minute ||
                            existingAlarm.repeatDaysBitmask != repeatMask
                        val entity = (existingAlarm ?: AlarmEntity(hour = hour, minute = minute)).copy(
                            hour = hour,
                            minute = minute,
                            label = label.trim(),
                            isEnabled = true,
                            repeatDaysBitmask = repeatMask,
                            dismissMethod = dismissMethod.name,
                            wordDifficulty = wordDifficulty.name,
                            patternMode = patternMode.name,
                            customPattern = customPattern.joinToString(","),
                            snoozeMinutes = snoozeMinutes,
                            maxSnoozes = maxSnoozes,
                            skippedUntilMillis = if (scheduleChanged) 0L else existingAlarm.skippedUntilMillis,
                            vibrate = vibrate,
                            gradualVolume = gradualVolume,
                            soundPreset = soundPreset.name
                        )
                        onSave(entity)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(56.dp)
                        .testTag("save_alarm_button"),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("حفظ المنبه", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun TimeUnitStepper(
    label: String,
    valueText: String,
    accentColor: Color,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onIncrement,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.2f))
                .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "زيادة $label",
                tint = accentColor,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        IconButton(
            onClick = onDecrement,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.2f))
                .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = "إنقاص $label",
                tint = accentColor,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

fun dismissMethodIcon(method: DismissMethod): ImageVector = when (method) {
    DismissMethod.STARS -> Icons.Filled.Star
    DismissMethod.PAIRS -> Icons.Filled.ContentCopy
    DismissMethod.DIGITS -> Icons.Filled.Calculate
    DismissMethod.SHAPES -> Icons.Filled.Pattern
    DismissMethod.WORD -> Icons.Filled.Keyboard
    DismissMethod.PATTERN -> Icons.Filled.Pattern
    DismissMethod.MATH -> Icons.Filled.Calculate
    DismissMethod.TAP -> Icons.Filled.TouchApp
    DismissMethod.SLIDE -> Icons.Filled.SwipeRight
}
