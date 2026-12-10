package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.DismissMethod
import com.example.data.local.UserPrefsState
import com.example.data.local.WakeHistoryEntity
import com.example.update.AppUpdater
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsAndSettingsScreen(
    wakeHistory: List<WakeHistoryEntity>,
    userPrefs: UserPrefsState,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectWordLanguage: (String) -> Unit,
    onClearHistory: () -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onToggleBetaUpdates: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var downloadProgress by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var availableVersion by remember { mutableStateOf(AppUpdater.availableVersion(context)) }
    LaunchedEffect(userPrefs.autoUpdatesEnabled) {
        while (userPrefs.autoUpdatesEnabled) {
            downloadProgress = AppUpdater.downloadProgress(context)
            availableVersion = AppUpdater.availableVersion(context)
            delay(1000L)
        }
        downloadProgress = null
    }

    val totalWakeups = wakeHistory.size
    val avgSolveSeconds = if (wakeHistory.isEmpty()) 0 else {
        wakeHistory.map { it.challengeDurationSeconds }.average().toInt()
    }
    val zeroSnoozeCount = wakeHistory.count { it.snoozeCount == 0 }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "الإحصائيات والإعدادات",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // Summary metrics
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBox(
                        title = "سجلات معروضة",
                        value = totalWakeups.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        title = "متوسط حل التحدي",
                        value = "${avgSolveSeconds} ث",
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        title = "بدون غفوة",
                        value = zeroSnoozeCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Preferences Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "تخصيص التطبيق",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("التحديث الهوائي التلقائي", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "عند التفعيل يصبح مسار المستقر إلزامياً، ويتم فحص التحديثات تلقائياً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = userPrefs.autoUpdatesEnabled,
                                onCheckedChange = onToggleAutoUpdates
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("استقبال الإصدارات التجريبية", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "اختياري؛ عند إيقافه لن يتم تنزيل النسخ التجريبية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = userPrefs.betaUpdatesEnabled,
                                enabled = userPrefs.autoUpdatesEnabled,
                                onCheckedChange = onToggleBetaUpdates
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("الوضع الليلي الداكن", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "مريح للعين بجانب السرير ليلاً",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = userPrefs.isDarkTheme,
                                onCheckedChange = onToggleDarkTheme
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Translate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "لغة الكلمة العشوائية",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = userPrefs.wordLanguage == "AR",
                                    onClick = { onSelectWordLanguage("AR") },
                                    label = { Text("كلمات عربية") }
                                )
                                FilterChip(
                                    selected = userPrefs.wordLanguage == "EN",
                                    onClick = { onSelectWordLanguage("EN") },
                                    label = { Text("English Words") }
                                )
                            }
                        }
                    }
                }
            }

            if (userPrefs.autoUpdatesEnabled) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("حالة التحديثات", style = MaterialTheme.typography.titleMedium)
                            if (availableVersion != null) {
                                Text(
                                    "يتوفر تحديث للإصدار $availableVersion",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text(
                                    "يتم فحص الإصدارات تلقائياً عند فتح التطبيق وكل 15 دقيقة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            downloadProgress?.let { (percent, status) ->
                                Text(status, style = MaterialTheme.typography.bodySmall)
                                LinearProgressIndicator(
                                    progress = { percent / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("$percent%", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Wake History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "سجل الاستيقاظ (آخر 50)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (wakeHistory.isNotEmpty()) {
                        IconButton(onClick = onClearHistory) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "مسح السجل"
                            )
                        }
                    }
                }
            }

            if (wakeHistory.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "سيظهر هنا سجل تحديات الاستيقاظ التي أكملتها ووقت الحل لكل صباح.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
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
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(item.alarmLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "$methodTitle • $dateText • ${item.snoozeCount} غفوات",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = "${item.challengeDurationSeconds} ث",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
private fun StatBox(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
