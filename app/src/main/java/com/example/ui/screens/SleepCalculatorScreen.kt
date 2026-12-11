package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.data.local.DismissMethod
import com.example.ui.NextAlarmInfo
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SunriseCoral
import com.example.ui.theme.VioletAccent
import java.util.Calendar
import java.util.Locale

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(VioletAccent, SkyCyan)),
                            RoundedCornerShape(26.dp)
                        ),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF17133B))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1D154A), Color(0xFF132D4F))
                                )
                            )
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(VioletAccent, SkyCyan))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "حاسبة دورات النوم",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "تستغرق دورة النوم الكاملة 90 دقيقة — الاستيقاظ بين الدورات يمنحك نشاطاً أكبر بدون خمول.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { sleepNowMode = true },
                        shape = RoundedCornerShape(18.dp),
                        color = if (sleepNowMode) VioletAccent else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.5.dp,
                            if (sleepNowMode) VioletAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("sleep_now_tab")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NightsStay,
                                contentDescription = null,
                                tint = if (sleepNowMode) Color.White else VioletAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "سأنام الآن",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (sleepNowMode) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        onClick = { sleepNowMode = false },
                        shape = RoundedCornerShape(18.dp),
                        color = if (!sleepNowMode) BlazeOrange else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.5.dp,
                            if (!sleepNowMode) BlazeOrange else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("wake_at_tab")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WbTwilight,
                                contentDescription = null,
                                tint = if (!sleepNowMode) Color.White else BlazeOrange,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "أستيقظ الساعة...",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (!sleepNowMode) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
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
                val cycleAccents = listOf(SuccessMint, SkyCyan, DawnAmber)
                items(cycleCounts.size) { idx ->
                    val cycles = cycleCounts[idx]
                    val accent = cycleAccents[idx % cycleAccents.size]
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
                        durationLabel = String.format(Locale.US, "%.1f ساعات نوم", hoursSleep),
                        isOptimal = cycles >= 5,
                        accentColor = accent,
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
                                1.5.dp,
                                BlazeOrange.copy(alpha = 0.45f),
                                MaterialTheme.shapes.large
                            ),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val (tStr, pStr) = AlarmScheduler.formatTime12Hour(targetHour, targetMinute)
                            Text(
                                text = "وقت الاستيقاظ المستهدف: $tStr $pStr",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { targetHour = (targetHour + 23) % 24 },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                ) { Text("- ساعة", style = MaterialTheme.typography.labelLarge) }
                                OutlinedButton(
                                    onClick = { targetHour = (targetHour + 1) % 24 },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                ) { Text("+ ساعة", style = MaterialTheme.typography.labelLarge) }
                                OutlinedButton(
                                    onClick = { targetMinute = (targetMinute + 15) % 60 },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                ) { Text("+ 15 د", style = MaterialTheme.typography.labelLarge) }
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
                val cycleAccents = listOf(SuccessMint, SkyCyan, SunriseCoral)
                items(cycleCounts.size) { idx ->
                    val cycles = cycleCounts[idx]
                    val accent = cycleAccents[idx % cycleAccents.size]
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
                        durationLabel = String.format(Locale.US, "%.1f ساعات نوم", hoursSleep),
                        isOptimal = cycles >= 5,
                        accentColor = accent,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            SkyCyan.copy(alpha = 0.4f),
                            MaterialTheme.shapes.medium
                        ),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "نصيحة: تفعيل وضع «الصوت المتصاعد» مع تحدي الكلمة العشوائية يساعد دماغك على التحول السلس للوعي الكامل.",
                            style = MaterialTheme.typography.bodyMedium,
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
    accentColor: Color,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.5.dp,
                accentColor.copy(alpha = if (isOptimal) 0.65f else 0.35f),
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
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isOptimal) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = accentColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "موصى به",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$cycles دورات نوم • $durationLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onAction,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier.height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AddAlarm,
                    contentDescription = null,
                    tint = Color(0xFF0A101F),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF0A101F)
                )
            }
        }
    }
}
