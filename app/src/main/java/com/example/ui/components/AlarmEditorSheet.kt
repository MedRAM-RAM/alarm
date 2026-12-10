package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingAlarm == null) "إضافة منبه جديد" else "تعديل المنبه",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (existingAlarm != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onDelete(existingAlarm)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("delete_alarm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "حذف المنبه",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Sleek Time Selector Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val (_, periodStr) = AlarmScheduler.formatTime12Hour(hour, minute)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Hour stepper
                        TimeUnitStepper(
                            label = "الساعة",
                            valueText = String.format(Locale.US, "%02d", when {
                                hour == 0 -> 12
                                hour > 12 -> hour - 12
                                else -> hour
                            }),
                            onIncrement = { hour = (hour + 1) % 24 },
                            onDecrement = { hour = (hour + 23) % 24 }
                        )

                        Text(
                            text = ":",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Minute stepper
                        TimeUnitStepper(
                            label = "الدقيقة",
                            valueText = String.format(Locale.US, "%02d", minute),
                            onIncrement = { minute = (minute + 1) % 60 },
                            onDecrement = { minute = (minute + 59) % 60 }
                        )

                        // AM/PM Toggle
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    hour = if (hour >= 12) hour - 12 else hour + 12
                                },
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = periodStr,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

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
                                label = { Text("$t $p") }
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
                shape = RoundedCornerShape(14.dp)
            )

            // Repeat Days
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "التكرار (${RepeatDays.formatDaysSummary(repeatMask)})",
                    style = MaterialTheme.typography.titleSmall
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
                            label = { Text(title) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepeatDays.dayNamesShortAr.forEach { (calDay, shortName) ->
                        val selected = RepeatDays.isDaySelected(repeatMask, calDay)
                        FilterChip(
                            selected = selected,
                            onClick = { repeatMask = RepeatDays.toggleDay(repeatMask, calDay) },
                            label = { Text(shortName) }
                        )
                    }
                }
            }

            // Dismissal Method
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "طريقة إغلاق المنبه",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DismissMethod.entries.forEach { method ->
                        val selected = dismissMethod == method
                        FilterChip(
                            selected = selected,
                            onClick = { dismissMethod = method },
                            label = { Text(method.titleAr) },
                            leadingIcon = {
                                Icon(
                                    imageVector = dismissMethodIcon(method),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("method_chip_${method.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = dismissMethod.descriptionAr,
                    style = MaterialTheme.typography.bodySmall,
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
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WordDifficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = wordDifficulty == diff,
                                    onClick = { wordDifficulty = diff },
                                    label = { Text(diff.titleAr) }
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
                                    label = { Text(mode.titleAr) }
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
                                    .widthIn(max = 210.dp)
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نغمة التنبيه والغفوة",
                        style = MaterialTheme.typography.titleSmall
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
                        modifier = Modifier.testTag("preview_sound_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewingTone) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                            contentDescription = if (isPreviewingTone) "إيقاف المعاينة" else "معاينة النغمة",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPreviewingTone) "إيقاف المعاينة" else "معاينة النغمة",
                            style = MaterialTheme.typography.labelMedium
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
                            label = { Text(preset.titleAr) }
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
                        style = MaterialTheme.typography.bodyMedium
                    )
                    listOf(5, 10, 15, 20, 30).forEach { mins ->
                        FilterChip(
                            selected = snoozeMinutes == mins,
                            onClick = { snoozeMinutes = mins },
                            label = { Text("$mins د") },
                            modifier = Modifier.testTag("snooze_preset_$mins")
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
                        style = MaterialTheme.typography.bodyMedium
                    )
                    listOf(1, 2, 3, 5, 0).forEach { limit ->
                        FilterChip(
                            selected = maxSnoozes == limit,
                            onClick = { maxSnoozes = limit },
                            label = { Text(if (limit == 0) "بلا حد" else "$limit مرات") },
                            modifier = Modifier.testTag("max_snoozes_$limit")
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
                    Text("صوت متصاعد تدريجياً", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "يبدأ المنبه بهدوء ثم يرتفع تدريجياً",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = gradualVolume, onCheckedChange = { gradualVolume = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("الاهتزاز أثناء الرنين", style = MaterialTheme.typography.titleSmall)
                Switch(checked = vibrate, onCheckedChange = { vibrate = it })
            }

            // Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        tonePlayer.stopPreview()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("إلغاء")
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
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("save_alarm_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ المنبه")
                }
            }
        }
    }
}

@Composable
private fun TimeUnitStepper(
    label: String,
    valueText: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onIncrement,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "زيادة $label")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        IconButton(
            onClick = onDecrement,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "إنقاص $label")
        }
    }
}

fun dismissMethodIcon(method: DismissMethod): ImageVector = when (method) {
    DismissMethod.WORD -> Icons.Filled.Keyboard
    DismissMethod.PATTERN -> Icons.Filled.Pattern
    DismissMethod.MATH -> Icons.Filled.Calculate
    DismissMethod.TAP -> Icons.Filled.TouchApp
    DismissMethod.SLIDE -> Icons.Filled.SwipeRight
}
