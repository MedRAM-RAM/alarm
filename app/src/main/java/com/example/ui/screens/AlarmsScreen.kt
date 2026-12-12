package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
import com.example.ui.components.TopWakeupHero
import com.example.ui.components.dismissMethodIcon
import com.example.ui.filteredBy
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SunriseCoral
import com.example.ui.theme.VioletAccent
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun AlarmsScreen(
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

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glowTransition = rememberInfiniteTransition(label = "dawn_glow")
    val glow by glowTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(tween(3600), RepeatMode.Reverse),
        label = "dawn_glow_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (isDark) {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color(0xFF070A18), Color(0xFF141136), Color(0xFF070B1A))
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(SunriseCoral.copy(alpha = glow), Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.15f),
                            radius = size.height * 0.55f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(SkyCyan.copy(alpha = glow * 0.72f), Color.Transparent),
                            center = Offset(size.width * 0.12f, size.height * 0.85f),
                            radius = size.height * 0.6f
                        )
                    )
                } else {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color(0xFFF7F8FF), Color(0xFFFFF3EC), Color(0xFFF2F6FF))
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(DawnAmber.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.08f),
                            radius = size.height * 0.5f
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Vibrant Header Bar with Enlarged Action Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(DawnAmber, SunriseCoral)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "استيقاظ حيوي بطاقة وإشراق",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(
                                1.5.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            )
                        ) {
                            IconButton(
                                onClick = onOpenNightstand,
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("open_nightstand_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NightsStay,
                                    contentDescription = "وضع الساعة الليلية",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                        ) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = "تبديل المظهر",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (nextAlarm != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "المنبه القادم",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = nextAlarm.timeText,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 80.sp,
                                    lineHeight = 84.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = nextAlarm.periodText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(bottom = 14.dp)
                            )
                        }
                        Text(
                            text = nextAlarm.remainingText,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Weather-free Vibrant Top Hero
            item {
                TopWakeupHero(
                    nextAlarm = nextAlarm,
                    activeAlarmCount = enabledAlarmCount,
                    onTestNextAlarm = { info -> onTestAlarm(info.alarm) },
                    onSkipNextAlarm = { info -> onSkipNextAlarm(info.alarm) },
                    onAddAlarmClick = onAddAlarm
                )
            }

            // Enlarged Vibrant Quick Power Nap Presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = VioletAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.quick_nap_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NapButton { showNap = true }
                        val napColors = listOf(
                            DawnAmber,
                            SkyCyan,
                            SunriseCoral,
                            VioletAccent,
                            SuccessMint
                        )
                        listOf(15, 20, 30, 45, 60).forEachIndexed { idx, mins ->
                            val accent = napColors[idx % napColors.size]
                            val targetCal = Calendar.getInstance().apply {
                                timeInMillis = AlarmScheduler.computeQuickNapTargetMillis(nowMillis, mins)
                            }
                            val (tStr, pStr) = AlarmScheduler.formatTime12Hour(
                                targetCal.get(Calendar.HOUR_OF_DAY),
                                targetCal.get(Calendar.MINUTE)
                            )
                            Surface(
                                onClick = { onQuickNap(mins, DismissMethod.WORD) },
                                shape = RoundedCornerShape(18.dp),
                                color = accent.copy(alpha = if (isDark) 0.16f else 0.14f),
                                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("quick_nap_$mins")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "$mins د ($tStr $pStr)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section Title & Big Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "منبهاتي (${alarms.size})",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (alarms.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val allEnabled = alarms.all { it.isEnabled }
                            TextButton(
                                onClick = { onToggleAllAlarms(!allEnabled) },
                                modifier = Modifier.testTag("toggle_all_alarms")
                            ) {
                                Text(
                                    text = if (allEnabled) "إيقاف الكل" else "تفعيل الكل",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            TextButton(onClick = onAddAlarm) {
                                Icon(
                                    imageVector = Icons.Filled.AddAlarm,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إضافة", style = MaterialTheme.typography.labelLarge)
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = alarmFilter == AlarmListFilter.ALL,
                            onClick = { alarmFilter = AlarmListFilter.ALL },
                            label = {
                                Text(
                                    text = "الكل (${alarms.size})",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("alarm_filter_all")
                        )
                        FilterChip(
                            selected = alarmFilter == AlarmListFilter.ENABLED,
                            onClick = { alarmFilter = AlarmListFilter.ENABLED },
                            label = {
                                Text(
                                    text = "مفعلة ($enabledAlarmCount)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SuccessMint.copy(alpha = 0.25f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("alarm_filter_enabled")
                        )
                        FilterChip(
                            selected = alarmFilter == AlarmListFilter.DISABLED,
                            onClick = { alarmFilter = AlarmListFilter.DISABLED },
                            label = {
                                Text(
                                    text = "متوقفة ($disabledAlarmCount)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SunriseCoral.copy(alpha = 0.25f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("alarm_filter_disabled")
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val methodTint: Color = when (method) {
        DismissMethod.DIGITS, DismissMethod.WORD -> DawnAmber
        DismissMethod.SHAPES, DismissMethod.PATTERN -> SkyCyan
        DismissMethod.MATH -> VioletAccent
        DismissMethod.TAP -> SunriseCoral
        DismissMethod.SLIDE -> SuccessMint
    }

    val cardAlpha by animateFloatAsState(if (alarm.isEnabled) 1f else 0.7f, tween(300), label = "card_alpha")
    val borderColor by animateColorAsState(
        if (alarm.isEnabled) methodTint.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        tween(300),
        label = "card_border"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .border(1.5.dp, borderColor, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("alarm_card_${alarm.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) {
                if (alarm.isEnabled) methodTint.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.05f)
            } else {
                if (alarm.isEnabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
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
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = methodTint.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(bottom = 7.dp)
                        ) {
                            Text(
                                text = periodStr,
                                style = MaterialTheme.typography.titleMedium,
                                color = methodTint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (alarm.label.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        IconButton(
                            onClick = onDuplicate,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("duplicate_alarm_${alarm.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "نسخ المنبه",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    ) {
                        IconButton(
                            onClick = onTest,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("test_alarm_${alarm.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.test_alarm),
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Switch(
                        checked = alarm.isEnabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = methodTint
                        ),
                        modifier = Modifier
                            .scale(1.1f)
                            .padding(start = 4.dp)
                            .testTag("switch_alarm_${alarm.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = methodTint.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, methodTint.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = dismissMethodIcon(method),
                            contentDescription = null,
                            tint = methodTint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = method.titleAr,
                            style = MaterialTheme.typography.labelMedium,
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
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = "إلغاء التخطي",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "تم تخطي القادم • تراجع",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .clickable(onClick = onSkipNext)
                                .testTag("skip_next_${alarm.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = "تخطي المرة القادمة",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تخطي القادم",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (alarm.gradualVolume) {
                    Surface(
                        color = SuccessMint.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VolumeUp,
                                contentDescription = "صوت متصاعد",
                                tint = SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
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
                colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange)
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
