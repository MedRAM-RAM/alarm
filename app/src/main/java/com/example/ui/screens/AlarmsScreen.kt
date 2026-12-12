package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.RepeatDays
import com.example.ui.AlarmListFilter
import com.example.ui.NextAlarmInfo
import com.example.ui.components.dismissMethodIcon
import com.example.ui.filteredBy
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunriseCoral
import com.example.ui.theme.VioletAccent
import kotlinx.coroutines.delay

import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import com.example.ui.theme.FajrAlarmTheme

@Composable
fun AlarmsScreen(
    onSleep: () -> Unit,
    onSettings: () -> Unit,
    alarms: List<AlarmEntity>,
    nextAlarm: NextAlarmInfo?,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenNightstand: () -> Unit,
    onAddAlarm: () -> Unit,
    onEditAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onToggleAllAlarms: (Boolean) -> Unit,
    onDuplicateAlarm: (AlarmEntity) -> Unit,
    onSkipNextAlarm: (AlarmEntity) -> Unit,
    onClearSkipNext: (AlarmEntity) -> Unit,
    onTestAlarm: (AlarmEntity) -> Unit,
    onQuickNap: (Int, DismissMethod) -> Unit,
    onQuickCreateTemplate: (Int, Int, String, DismissMethod) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNap by rememberSaveable { mutableStateOf(false) }
    if (showNap) NapDialog({ showNap = false }, onQuickNap)
    var alarmFilter by rememberSaveable { mutableStateOf(AlarmListFilter.ALL) }
    val enabledAlarmCount = alarms.count { it.isEnabled }
    val disabledAlarmCount = alarms.size - enabledAlarmCount
    val visibleAlarms = alarms.filteredBy(alarmFilter)
    val nowMillis = System.currentTimeMillis()

    var menu by remember { mutableStateOf(false) }
    FajrAlarmTheme(darkTheme = true) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Image(painterResource(R.drawable.twilight), null, Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds)
            Stars()
            LazyColumn(
                modifier = Modifier.widthIn(max = 620.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenNightstand) {
                            Icon(Icons.Filled.NightsStay, "الساعة الليلية", tint = Color.White)
                        }
                        Text("المنبهات", Modifier.weight(1f), textAlign = TextAlign.Center,
                            color = Color.White, style = MaterialTheme.typography.headlineMedium)
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.MoreVert, "خيارات المنبهات", tint = Color.White)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                fun choose(action: () -> Unit) { menu = false; action() }
                                DropdownMenuItem({ Text("حاسبة النوم") }, { choose(onSleep) })
                                DropdownMenuItem({ Text(if (isDarkTheme) "مظهر فاتح للقوائم" else "مظهر داكن للقوائم") }, { choose(onToggleTheme) })
                                DropdownMenuItem({ Text("الكل (${alarms.size})") }, { choose { alarmFilter = AlarmListFilter.ALL } })
                                DropdownMenuItem({ Text("مفعّلة ($enabledAlarmCount)") }, { choose { alarmFilter = AlarmListFilter.ENABLED } })
                                DropdownMenuItem({ Text("متوقفة ($disabledAlarmCount)") }, { choose { alarmFilter = AlarmListFilter.DISABLED } })
                                if (alarms.isNotEmpty()) {
                                    val all = disabledAlarmCount == 0
                                    DropdownMenuItem({ Text(if (all) "إيقاف الكل" else "تفعيل الكل") }, { choose { onToggleAllAlarms(!all) } })
                                }
                            }
                        }
                    }
                    TwilightClock(nextAlarm)
                }
                if (alarmFilter != AlarmListFilter.ALL) {
                    item {
                        FilledTonalButton(onClick = { alarmFilter = AlarmListFilter.ALL }) {
                            Text(if (alarmFilter == AlarmListFilter.ENABLED) "المفعّلة فقط ×" else "المتوقفة فقط ×")
                        }
                    }
                }
                if (alarms.isEmpty()) {
                    item {
                        EmptyAlarmsCard(
                            onAddAlarm = onAddAlarm,
                            onQuickCreateTemplate = onQuickCreateTemplate
                        )
                    }
                } else if (visibleAlarms.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (alarmFilter == AlarmListFilter.ENABLED) "لا توجد منبهات مفعلة" else "لا توجد منبهات متوقفة",
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Button(
                                onClick = { alarmFilter = AlarmListFilter.ALL },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("عرض جميع المنبهات", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else {
                    itemsIndexed(visibleAlarms, key = { _, a -> a.id }) { index, alarm ->
                        var shown by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            delay(50L * index.coerceAtMost(8))
                            shown = true
                        }
                        val appear by animateFloatAsState(
                            targetValue = if (shown) 1f else 0f,
                            animationSpec = tween(380),
                            label = "card_appear"
                        )
                        AlarmCard(
                            modifier = Modifier
                                .animateItem()
                                .graphicsLayer {
                                    alpha = appear
                                    translationY = (1f - appear) * 44f
                                },
                            alarm = alarm,
                            isSkippedNext = alarm.isEnabled && alarm.isNextOccurrenceSkipped(nowMillis),
                            onClick = { onEditAlarm(alarm) },
                            onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                            onTest = { onTestAlarm(alarm) },
                            onDuplicate = { onDuplicateAlarm(alarm) },
                            onSkipNext = { onSkipNextAlarm(alarm) },
                            onClearSkipNext = { onClearSkipNext(alarm) }
                        )
                    }
                }
            }

            TwilightDock(Modifier.align(Alignment.BottomCenter), { showNap = true }, onAddAlarm, onSettings)
        }
    }
}

@Composable
private fun AlarmCard(
    modifier: Modifier = Modifier,
    alarm: AlarmEntity,
    isSkippedNext: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDuplicate: () -> Unit,
    onSkipNext: () -> Unit,
    onClearSkipNext: () -> Unit
) {
    val (timeStr, periodStr) = AlarmScheduler.formatTime12Hour(alarm.hour, alarm.minute)
    val method = alarm.getDismissMethodEnum()

    var open by remember { mutableStateOf(false) }
    val tint by animateColorAsState(if (alarm.isEnabled) Color.White else Color(0xFFC5B9CE), label = "status")
    val shape = RoundedCornerShape(23.dp)
    Row(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xDE58376F), Color(0xD82B153F))))
            .border(1.dp, Color.White.copy(.25f), shape)
            .clickable(onClick = onClick).testTag("alarm_card_${alarm.id}")
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            IconButton(onClick = { open = true }) {
                Icon(dismissMethodIcon(method), "خيارات المنبه", tint = tint)
            }
            DropdownMenu(open, { open = false }) {
                DropdownMenuItem({ Text("تجربة المنبه") }, { open = false; onTest() })
                DropdownMenuItem({ Text("تكرار المنبه") }, { open = false; onDuplicate() })
                if (alarm.isEnabled && alarm.repeatDaysBitmask != 0) {
                    DropdownMenuItem({ Text(if (isSkippedNext) "استرجاع الموعد" else "تخطّي الموعد القادم") }, {
                        open = false
                        if (isSkippedNext) onClearSkipNext() else onSkipNext()
                    })
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(timeStr, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = tint)
                Text("  $periodStr", color = tint)
            }
            Text(listOf(alarm.label, if (isSkippedNext) "تخطّي القادم" else RepeatDays.formatDaysSummary(alarm.repeatDaysBitmask),
                method.titleAr).filter { it.isNotBlank() }.joinToString(" · "), color = tint,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        }
        Switch(alarm.isEnabled, onToggle, Modifier.testTag("switch_alarm_${alarm.id}"),
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFAC73F5), checkedThumbColor = Color.White))
    }
}

@Composable
private fun EmptyAlarmsCard(
    onAddAlarm: () -> Unit,
    onQuickCreateTemplate: (Int, Int, String, DismissMethod) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.5.dp,
                Brush.linearGradient(
                    listOf(DawnAmber.copy(alpha = 0.55f), SkyCyan.copy(alpha = 0.55f))
                ),
                MaterialTheme.shapes.large
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(DawnAmber, SunriseCoral))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AlarmOff,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(42.dp)
                )
            }
            Text(
                text = "ابدأ بضبط أول منبه ذكي لك",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = "اختر طريقة الإغلاق التي تضمن استيقاظك بنشاط مثل كتابة كلمة عشوائية أو رسم النمط.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickTemplateRow(
                    title = "منبه الفجر (05:00 ص)",
                    subtitle = "تحدي: كلمة عشوائية",
                    accentColor = DawnAmber,
                    onClick = { onQuickCreateTemplate(5, 0, "صلاة الفجر", DismissMethod.WORD) }
                )
                QuickTemplateRow(
                    title = "منبه العمل (07:00 ص)",
                    subtitle = "تحدي: رسم النمط",
                    accentColor = SkyCyan,
                    onClick = { onQuickCreateTemplate(7, 0, "الاستيقاظ للعمل", DismissMethod.PATTERN) }
                )
                QuickTemplateRow(
                    title = "نشاط الصباح (08:30 ص)",
                    subtitle = "تحدي: مسألة حسابية",
                    accentColor = VioletAccent,
                    onClick = { onQuickCreateTemplate(8, 30, "بداية نشيطة", DismissMethod.MATH) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onAddAlarm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF743EAC))
            ) {
                Icon(Icons.Filled.AddAlarm, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("أو خصّص وقتاً آخر", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun QuickTemplateRow(
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = accentColor.copy(alpha = 0.12f),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accentColor
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AddAlarm,
                    contentDescription = "إضافة",
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
