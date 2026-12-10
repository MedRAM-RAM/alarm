package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.data.local.DismissMethod
import com.example.ui.NextAlarmInfo
import java.util.Calendar

@Composable
fun SleepCalculatorScreen(
    nextAlarm: NextAlarmInfo?,
    onScheduleAlarmAt: (hour: Int, minute: Int, label: String, method: DismissMethod) -> Unit,
    modifier: Modifier = Modifier
) {
    var sleepNowMode by remember { mutableStateOf(true) }
    var targetHour by remember(nextAlarm) {
        mutableIntStateOf(nextAlarm?.alarm?.hour ?: 6)
    }
    var targetMinute by remember(nextAlarm) {
        mutableIntStateOf(nextAlarm?.alarm?.minute ?: 30)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "حاسبة دورات النوم",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "تستغرق دورة النوم الكاملة 90 دقيقة — الاستيقاظ بين الدورات يمنحك نشاطاً أكبر بدون خمول.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = sleepNowMode,
                        onClick = { sleepNowMode = true },
                        label = { Text("سأنام الآن") },
                        leadingIcon = {
                            Icon(Icons.Filled.NightsStay, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_now_tab")
                    )
                    FilterChip(
                        selected = !sleepNowMode,
                        onClick = { sleepNowMode = false },
                        label = { Text("أستيقظ الساعة...") },
                        leadingIcon = {
                            Icon(Icons.Filled.WbTwilight, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wake_at_tab")
                    )
                }
            }

            if (sleepNowMode) {
                item {
                    Text(
                        text = "بإضافة 15 دقيقة للاستغراق في النوم، أفضل أوقات الاستيقاظ:",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val cycleCounts = listOf(6, 5, 4)
                items(cycleCounts.size) { idx ->
                    val cycles = cycleCounts[idx]
                    val totalMinutes = cycles * 90 + 15
                    val wakeCal = Calendar.getInstance().apply {
                        add(Calendar.MINUTE, totalMinutes)
                    }
                    val h = wakeCal.get(Calendar.HOUR_OF_DAY)
                    val m = wakeCal.get(Calendar.MINUTE)
                    val (tStr, pStr) = AlarmScheduler.formatTime12Hour(h, m)
                    val hoursSleep = (cycles * 90) / 60.0

                    SleepCycleOptionCard(
                        timeText = "$tStr $pStr",
                        cycles = cycles,
                        durationLabel = String.format("%.1f ساعات نوم", hoursSleep),
                        isOptimal = cycles >= 5,
                        actionLabel = "ضبط منبه",
                        onAction = {
                            onScheduleAlarmAt(
                                h,
                                m,
                                "دورة نوم ($cycles دورات)",
                                DismissMethod.WORD
                            )
                        }
                    )
                }
            } else {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                MaterialTheme.shapes.large
                            ),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val (tStr, pStr) = AlarmScheduler.formatTime12Hour(targetHour, targetMinute)
                            Text(
                                text = "وقت الاستيقاظ المستهدف: $tStr $pStr",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { targetHour = (targetHour + 23) % 24 },
                                    modifier = Modifier.weight(1f)
                                ) { Text("- ساعة") }
                                OutlinedButton(
                                    onClick = { targetHour = (targetHour + 1) % 24 },
                                    modifier = Modifier.weight(1f)
                                ) { Text("+ ساعة") }
                                OutlinedButton(
                                    onClick = { targetMinute = (targetMinute + 15) % 60 },
                                    modifier = Modifier.weight(1f)
                                ) { Text("+ 15 د") }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "أفضل الأوقات للذهاب إلى الفراش:",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val cycleCounts = listOf(6, 5, 4)
                items(cycleCounts.size) { idx ->
                    val cycles = cycleCounts[idx]
                    val bedCal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, targetHour)
                        set(Calendar.MINUTE, targetMinute)
                        add(Calendar.MINUTE, -(cycles * 90 + 15))
                    }
                    val h = bedCal.get(Calendar.HOUR_OF_DAY)
                    val m = bedCal.get(Calendar.MINUTE)
                    val (tStr, pStr) = AlarmScheduler.formatTime12Hour(h, m)
                    val hoursSleep = (cycles * 90) / 60.0

                    SleepCycleOptionCard(
                        timeText = "$tStr $pStr",
                        cycles = cycles,
                        durationLabel = String.format("%.1f ساعات نوم", hoursSleep),
                        isOptimal = cycles >= 5,
                        actionLabel = "تذكير للنوم",
                        onAction = {
                            onScheduleAlarmAt(
                                h,
                                m,
                                "موعد النوم المقترح",
                                DismissMethod.SLIDE
                            )
                        }
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "نصيحة: تفعيل وضع «الصوت المتصاعد» مع تحدي الكلمة العشوائية يساعد دماغك على التحول السلس للوعي الكامل.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepCycleOptionCard(
    timeText: String,
    cycles: Int,
    durationLabel: String,
    isOptimal: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isOptimal) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                },
                MaterialTheme.shapes.large
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (isOptimal) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "موصى به",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$cycles دورات نوم • $durationLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AddAlarm,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}
