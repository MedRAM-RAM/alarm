package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.ui.WeatherLoadState
import com.example.ui.components.TopWeatherWakeupHero
import com.example.ui.components.dismissMethodIcon
import com.example.ui.filteredBy
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunriseCoral
import com.example.ui.theme.VioletAccent
import java.util.Calendar

@Composable
fun AlarmsScreen(
    alarms: List<AlarmEntity>,
    nextAlarm: NextAlarmInfo?,
    weatherState: WeatherLoadState,
    cityName: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenNightstand: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onAddAlarm: () -> Unit,
    onEditAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onToggleAllAlarms: (Boolean) -> Unit,
    onDuplicateAlarm: (AlarmEntity) -> Unit,
    onSkipNextAlarm: (AlarmEntity) -> Unit,
    onClearSkipNext: (AlarmEntity) -> Unit,
    onTestAlarm: (AlarmEntity) -> Unit,
    onQuickNap: (Int) -> Unit,
    onQuickCreateTemplate: (Int, Int, String, DismissMethod) -> Unit,
    modifier: Modifier = Modifier
) {
    var alarmFilter by rememberSaveable { mutableStateOf(AlarmListFilter.ALL) }
    val enabledAlarmCount = alarms.count { it.isEnabled }
    val disabledAlarmCount = alarms.size - enabledAlarmCount
    val visibleAlarms = alarms.filteredBy(alarmFilter)
    val nowMillis = System.currentTimeMillis()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glowTransition = rememberInfiniteTransition(label = "dawn_glow")
    val glow by glowTransition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(tween(4200), RepeatMode.Reverse),
        label = "dawn_glow_alpha"
    )
    val hourNow = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val dawnBoost = if (hourNow in 4..8) 0.14f else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (isDark) {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0B1026), Color(0xFF1B1440), Color(0xFF060A13))
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFF7A59).copy(alpha = glow + dawnBoost), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 1.02f),
                            radius = size.height * 0.7f
                        )
                    )
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "صباحك منظم بطاقة وذكاء",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ) {
                            IconButton(
                                onClick = onOpenNightstand,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("open_nightstand_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NightsStay,
                                    contentDescription = "وضع الساعة الليلية",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = "تبديل المظهر",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (nextAlarm != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Text(
                            text = "المنبه القادم",
                            style = MaterialTheme.typography.titleSmall,
                            color = DawnAmber
                        )
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = nextAlarm.timeText,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 76.sp,
                                    lineHeight = 80.sp,
                                    fontWeight = FontWeight.Light
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = nextAlarm.periodText,
                                style = MaterialTheme.typography.titleLarge,
                                color = DawnAmber,
                                modifier = Modifier.padding(bottom = 14.dp)
                            )
                        }
                        Text(
                            text = nextAlarm.remainingText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // MANDATORY TOP SECTION: Current Weather & Next Wake-up Time
            item {
                TopWeatherWakeupHero(
                    weatherState = weatherState,
                    cityName = cityName,
                    nextAlarm = nextAlarm,
                    onRefreshWeather = onRefreshWeather,
                    onOpenCityPicker = onOpenCityPicker,
                    onTestNextAlarm = { info -> onTestAlarm(info.alarm) },
                    onSkipNextAlarm = { info -> onSkipNextAlarm(info.alarm) },
                    onAddAlarmClick = onAddAlarm
                )
            }

            // Quick Power Nap Presets with exact target wake-up time
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.quick_nap_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 20, 30, 45, 60).forEach { mins ->
                            val targetCal = Calendar.getInstance().apply {
                                timeInMillis = AlarmScheduler.computeQuickNapTargetMillis(nowMillis, mins)
                            }
                            val (tStr, pStr) = AlarmScheduler.formatTime12Hour(
                                targetCal.get(Calendar.HOUR_OF_DAY),
                                targetCal.get(Calendar.MINUTE)
                            )
                            AssistChip(
                                onClick = { onQuickNap(mins) },
                                label = { Text("$mins د ($tStr $pStr)") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                modifier = Modifier.testTag("quick_nap_$mins")
                            )
                        }
                    }
                }
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "منبهاتي (${alarms.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (alarms.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val allEnabled = alarms.all { it.isEnabled }
                            TextButton(
                                onClick = { onToggleAllAlarms(!allEnabled) },
                                modifier = Modifier.testTag("toggle_all_alarms")
                            ) {
                                Text(if (allEnabled) "إيقاف الكل" else "تفعيل الكل")
                            }
                            TextButton(onClick = onAddAlarm) {
                                Icon(Icons.Filled.AddAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إضافة")
                            }
                        }
                    }
                }
            }

            if (alarms.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = alarmFilter == AlarmListFilter.ALL,
                            onClick = { alarmFilter = AlarmListFilter.ALL },
                            label = { Text("الكل (${alarms.size})") },
                            modifier = Modifier.testTag("alarm_filter_all")
                        )
                        FilterChip(
                            selected = alarmFilter == AlarmListFilter.ENABLED,
                            onClick = { alarmFilter = AlarmListFilter.ENABLED },
                            label = { Text("مفعلة ($enabledAlarmCount)") },
                            modifier = Modifier.testTag("alarm_filter_enabled")
                        )
                        FilterChip(
                            selected = alarmFilter == AlarmListFilter.DISABLED,
                            onClick = { alarmFilter = AlarmListFilter.DISABLED },
                            label = { Text("متوقفة ($disabledAlarmCount)") },
                            modifier = Modifier.testTag("alarm_filter_disabled")
                        )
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
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (alarmFilter == AlarmListFilter.ENABLED) "لا توجد منبهات مفعلة" else "لا توجد منبهات متوقفة",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { alarmFilter = AlarmListFilter.ALL }) {
                            Text("عرض جميع المنبهات")
                        }
                    }
                }
            } else {
                itemsIndexed(visibleAlarms, key = { _, a -> a.id }) { index, alarm ->
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        delay(60L * index.coerceAtMost(8))
                        shown = true
                    }
                    val appear by animateFloatAsState(
                        targetValue = if (shown) 1f else 0f,
                        animationSpec = tween(420),
                        label = "card_appear"
                    )
                    AlarmCard(
                        modifier = Modifier
                            .animateItem()
                            .graphicsLayer {
                                alpha = appear
                                translationY = (1f - appear) * 48f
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
    val cardAlpha by animateFloatAsState(if (alarm.isEnabled) 1f else 0.65f, tween(300), label = "card_alpha")
    val borderColor by animateColorAsState(
        if (alarm.isEnabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
        },
        tween(300),
        label = "card_border"
    )

    val methodTint: Color = when (method) {
        DismissMethod.WORD -> DawnAmber
        DismissMethod.PATTERN -> SkyCyan
        DismissMethod.MATH -> VioletAccent
        DismissMethod.TAP -> SunriseCoral
        DismissMethod.SLIDE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .border(1.dp, borderColor, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("alarm_card_${alarm.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                Color.White.copy(alpha = if (alarm.isEnabled) 0.09f else 0.04f)
            } else if (alarm.isEnabled) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = periodStr,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    if (alarm.label.isNotBlank()) {
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier.testTag("duplicate_alarm_${alarm.id}")
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "نسخ المنبه",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onTest,
                        modifier = Modifier.testTag("test_alarm_${alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.test_alarm),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Switch(
                        checked = alarm.isEnabled,
                        onCheckedChange = onToggle,
                        modifier = Modifier.testTag("switch_alarm_${alarm.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = methodTint.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, methodTint.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = dismissMethodIcon(method),
                            contentDescription = null,
                            tint = methodTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = method.titleAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = RepeatDays.formatDaysSummary(alarm.repeatDaysBitmask),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (alarm.isEnabled && alarm.repeatDaysBitmask != 0) {
                    if (isSkippedNext) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .clickable(onClick = onClearSkipNext)
                                .testTag("clear_skip_${alarm.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = "إلغاء التخطي",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تم تخطي القادم • تراجع",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .clickable(onClick = onSkipNext)
                                .testTag("skip_next_${alarm.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = "تخطي المرة القادمة",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "تخطي القادم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (alarm.gradualVolume) {
                    Icon(
                        imageVector = Icons.Filled.VolumeUp,
                        contentDescription = "صوت متصاعد",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AlarmOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(46.dp)
            )
            Text(
                text = "ابدأ بضبط أول منبه ذكي لك",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = "اختر طريقة الإغلاق التي تضمن استيقاظك بنشاط مثل كتابة كلمة عشوائية أو رسم النمط.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickTemplateRow(
                    title = "منبه الفجر (05:00 ص)",
                    subtitle = "تحدي: كلمة عشوائية",
                    onClick = { onQuickCreateTemplate(5, 0, "صلاة الفجر", DismissMethod.WORD) }
                )
                QuickTemplateRow(
                    title = "منبه العمل (07:00 ص)",
                    subtitle = "تحدي: رسم النمط",
                    onClick = { onQuickCreateTemplate(7, 0, "الاستيقاظ للعمل", DismissMethod.PATTERN) }
                )
                QuickTemplateRow(
                    title = "نشاط الصباح (08:30 ص)",
                    subtitle = "تحدي: مسألة حسابية",
                    onClick = { onQuickCreateTemplate(8, 30, "بداية نشيطة", DismissMethod.MATH) }
                )
            }

            TextButton(onClick = onAddAlarm) {
                Text("أو خصّص وقتاً آخر")
            }
        }
    }
}

@Composable
private fun QuickTemplateRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                imageVector = Icons.Filled.AddAlarm,
                contentDescription = "إضافة",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
