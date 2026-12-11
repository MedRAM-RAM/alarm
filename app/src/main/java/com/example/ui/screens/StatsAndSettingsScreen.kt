package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.local.DismissMethod
import com.example.data.local.UserPrefsState
import com.example.data.local.WakeHistoryEntity
import com.example.ui.DailyWakeBar
import com.example.ui.WakeStatsUiModel
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SunriseCoral
import com.example.ui.theme.VioletAccent
import com.example.update.AppUpdater
import com.example.update.UpdateCheckStatus
import com.example.update.UpdateUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsAndSettingsScreen(
    wakeHistory: List<WakeHistoryEntity>,
    wakeStats: WakeStatsUiModel,
    userPrefs: UserPrefsState,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectWordLanguage: (String) -> Unit,
    onClearHistory: () -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onToggleBetaUpdates: (Boolean) -> Unit,
    onCheckUpdatesNow: (forceRedownload: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var updateState by remember { mutableStateOf(AppUpdater.getUiState(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateState = AppUpdater.getUiState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            updateState = AppUpdater.getUiState(context)
            delay(750L)
        }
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
                Text(
                    text = "الإحصائيات والإعدادات",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Colorful Lifetime Summary Metrics
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBox(
                        title = "إجمالي الاستيقاظ",
                        value = wakeStats.totalWakeups.toString(),
                        icon = Icons.Filled.AlarmOn,
                        accentColor = DawnAmber,
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        title = "متوسط التحدي",
                        value = "${wakeStats.avgSolveSeconds} ث",
                        icon = Icons.Filled.Speed,
                        accentColor = SkyCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        title = "بدون غفوة",
                        value = wakeStats.zeroSnoozeCount.toString(),
                        icon = Icons.Filled.Verified,
                        accentColor = SuccessMint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-Day Activity & Streak Card
            item {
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
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "نشاط آخر 7 أيام",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Surface(
                                color = DawnAmber.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, DawnAmber.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = BlazeOrange,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "سلسلة: ${wakeStats.currentStreakDays} أيام",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (wakeStats.last7Days.isNotEmpty()) {
                            WeeklyWakeBarChart(bars = wakeStats.last7Days)
                        }
                    }
                }
            }

            // Vibrant Preferences Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            VioletAccent.copy(alpha = 0.45f),
                            MaterialTheme.shapes.large
                        ),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "تخصيص التطبيق",
                            style = MaterialTheme.typography.titleLarge
                        )

                        SettingToggleRow(
                            icon = Icons.Filled.CloudDownload,
                            accentColor = SkyCyan,
                            title = "التحديث الهوائي التلقائي",
                            subtitle = "فحص الإصدارات المستقرة وتنزيلها تلقائياً.",
                            checked = userPrefs.autoUpdatesEnabled,
                            onCheckedChange = onToggleAutoUpdates
                        )

                        SettingToggleRow(
                            icon = Icons.Filled.BugReport,
                            accentColor = SunriseCoral,
                            title = "استقبال الإصدارات التجريبية",
                            subtitle = "اختياري؛ عند إيقافه تصلك الإصدارات المستقرة فقط.",
                            checked = userPrefs.betaUpdatesEnabled,
                            enabled = userPrefs.autoUpdatesEnabled,
                            onCheckedChange = onToggleBetaUpdates
                        )

                        SettingToggleRow(
                            icon = Icons.Filled.DarkMode,
                            accentColor = VioletAccent,
                            title = "الوضع الليلي الداكن",
                            subtitle = "مريح للعين بجانب السرير ليلاً",
                            checked = userPrefs.isDarkTheme,
                            onCheckedChange = onToggleDarkTheme
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DawnAmber.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Translate,
                                        contentDescription = null,
                                        tint = DawnAmber,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "لغة الكلمة العشوائية",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = userPrefs.wordLanguage == "AR",
                                    onClick = { onSelectWordLanguage("AR") },
                                    label = {
                                        Text(
                                            text = "كلمات عربية",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.height(44.dp)
                                )
                                FilterChip(
                                    selected = userPrefs.wordLanguage == "EN",
                                    onClick = { onSelectWordLanguage("EN") },
                                    label = {
                                        Text(
                                            text = "English Words",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.height(44.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Fixed & Enhanced OTA Updates Card
            item {
                OtaUpdatesCard(
                    updateState = updateState,
                    onCheckUpdatesNow = onCheckUpdatesNow,
                    onGrantInstallPermission = { AppUpdater.openInstallPermissionSettings(context) },
                    onInstallNow = {
                        val launched = AppUpdater.installDownloadedUpdate(context)
                        if (!launched) {
                            onCheckUpdatesNow(true)
                        }
                    }
                )
            }

            // Wake History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(DawnAmber.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = DawnAmber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "سجل الاستيقاظ (آخر 50)",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    if (wakeHistory.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = DangerRed.copy(alpha = 0.14f)
                        ) {
                            IconButton(
                                onClick = onClearHistory,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "مسح السجل",
                                    tint = DangerRed,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (wakeHistory.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                MaterialTheme.shapes.medium
                            ),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "سيظهر هنا سجل تحديات الاستيقاظ التي أكملتها ووقت الحل لكل صباح.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(wakeHistory, key = { it.id }) { item ->
                    val methodTitle = runCatching {
                        DismissMethod.valueOf(item.dismissMethod).titleAr
                    }.getOrDefault(item.dismissMethod)
                    val dateText = SimpleDateFormat("dd MMM • hh:mm a", Locale("ar"))
                        .format(Date(item.dismissedAtMillis))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                SuccessMint.copy(alpha = 0.35f),
                                MaterialTheme.shapes.medium
                            ),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(SuccessMint.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessMint,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = item.alarmLabel,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "$methodTitle • $dateText • ${item.snoozeCount} غفوات",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = SkyCyan.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${item.challengeDurationSeconds} ث",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun OtaUpdatesCard(
    updateState: UpdateUiState,
    onCheckUpdatesNow: (forceRedownload: Boolean) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onInstallNow: () -> Unit
) {
    val isChecking = updateState.status == UpdateCheckStatus.CHECKING
    val statusAccent = when {
        updateState.isDownloadComplete -> SuccessMint
        updateState.status == UpdateCheckStatus.ERROR || updateState.isDownloadFailed -> DangerRed
        updateState.availableVersion != null -> DawnAmber
        updateState.status == UpdateCheckStatus.UP_TO_DATE -> SuccessMint
        else -> SkyCyan
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.5.dp,
                statusAccent.copy(alpha = 0.55f),
                MaterialTheme.shapes.large
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(statusAccent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "إصدار التطبيق والتحديثات",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // Status Banner
            when {
                isChecking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = SkyCyan
                        )
                        Text(
                            text = "جارٍ التحقق من وجود تحديثات جديدة…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SkyCyan
                        )
                    }
                }
                updateState.status == UpdateCheckStatus.ERROR -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = updateState.errorMessage ?: "تعذر التحقق من التحديثات",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DangerRed
                        )
                    }
                }
                updateState.availableVersion != null -> {
                    Text(
                        text = "يتوفر تحديث جديد: v${updateState.availableVersion}",
                        style = MaterialTheme.typography.titleMedium,
                        color = DawnAmber
                    )
                }
                updateState.status == UpdateCheckStatus.UP_TO_DATE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = SuccessMint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "أنت تستخدم أحدث إصدار متاح من منبه فجر.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SuccessMint
                        )
                    }
                }
                else -> {
                    Text(
                        text = "اضغط على فحص التحديثات للتحقق من توفر إصدار أحدث.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (updateState.lastCheckedMillis != null && !isChecking) {
                val timeFmt = SimpleDateFormat("hh:mm a", Locale("ar"))
                    .format(Date(updateState.lastCheckedMillis))
                Text(
                    text = "آخر فحص: $timeFmt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (updateState.downloadPercent != null && updateState.downloadStatusLabel != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = updateState.downloadStatusLabel,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${updateState.downloadPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusAccent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { updateState.downloadPercent / 100f },
                        color = statusAccent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50.dp))
                    )
                }
            }

            if (!updateState.canInstallPackages) {
                Surface(
                    color = DangerRed.copy(alpha = 0.16f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = DangerRed,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "يلزم السماح بتثبيت التحديثات لتطبيق منبه فجر",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onGrantInstallPermission,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("grant_install_permission_button")
                        ) {
                            Text("منح الإذن", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (updateState.isDownloadComplete) {
                Button(
                    onClick = onInstallNow,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("install_update_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = Color(0xFF002418),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (updateState.canInstallPackages) {
                            "تثبيت التحديث الآن (v${updateState.availableVersion ?: ""})"
                        } else {
                            "منح الإذن وتثبيت التحديث"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF002418)
                    )
                }
            }

            if (updateState.isDownloadFailed) {
                Button(
                    onClick = { onCheckUpdatesNow(true) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("إعادة تنزيل التحديث", style = MaterialTheme.typography.titleSmall)
                }
            }

            OutlinedButton(
                onClick = { onCheckUpdatesNow(false) },
                enabled = !isChecking,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("check_updates_now_button"),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, SkyCyan.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = SkyCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isChecking) "جارٍ الفحص…" else "فحص التحديثات الآن",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun WeeklyWakeBarChart(bars: List<DailyWakeBar>) {
    val maxCount = (bars.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val barBrush = Brush.verticalGradient(colors = listOf(SunriseCoral, DawnAmber, SkyCyan))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val ratio = (bar.count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (bar.count > 0) bar.count.toString() else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = DawnAmber
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .height(72.dp)
                    ) {
                        val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = corner
                        )
                        if (bar.count > 0) {
                            val barHeight = (size.height * ratio).coerceAtLeast(12.dp.toPx())
                            drawRoundRect(
                                brush = barBrush,
                                topLeft = Offset(0f, size.height - barHeight),
                                size = Size(size.width, barHeight),
                                cornerRadius = corner
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            bars.forEach { bar ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBox(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(
            1.5.dp,
            accentColor.copy(alpha = 0.5f),
            MaterialTheme.shapes.medium
        ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
