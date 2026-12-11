package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.ui.NextAlarmInfo
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunriseCoral
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun NightstandScreen(
    nextAlarm: NextAlarmInfo?,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDimmed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val cal = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val (timeStr, periodStr) = AlarmScheduler.formatTime12Hour(
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE)
    )
    val dateLabel = remember(nowMillis / 60_000L) {
        SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(Date(nowMillis))
    }

    val contentAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.35f else 0.98f,
        label = "nightstand_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isDimmed = !isDimmed
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("nightstand_screen")
    ) {
        // Top bar with mode badge & enlarged close button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .alpha(contentAlpha),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Bedtime,
                    contentDescription = null,
                    tint = DawnAmber,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "وضع الساعة الليلية",
                    style = MaterialTheme.typography.titleMedium,
                    color = DawnAmber
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF171E30))
                    .border(1.5.dp, SunriseCoral.copy(alpha = 0.6f), CircleShape)
                    .testTag("close_nightstand_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "إغلاق الساعة الليلية",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Center Bedside Clock
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 96.sp,
                        lineHeight = 100.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DawnAmber
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = periodStr,
                    style = MaterialTheme.typography.headlineMedium,
                    color = SunriseCoral,
                    modifier = Modifier.padding(bottom = 18.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = dateLabel,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.8f)
            )

            Spacer(modifier = Modifier.height(26.dp))

            Surface(
                color = Color(0xFF11182C),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.border(
                    1.5.dp,
                    Brush.linearGradient(listOf(DawnAmber.copy(alpha = 0.6f), SkyCyan.copy(alpha = 0.6f))),
                    RoundedCornerShape(22.dp)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = DawnAmber,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    if (nextAlarm != null) {
                        Column {
                            Text(
                                text = "الاستيقاظ القادم: ${nextAlarm.timeText} ${nextAlarm.periodText}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = listOfNotNull(
                                    nextAlarm.alarm.label.takeIf { it.isNotBlank() },
                                    nextAlarm.remainingText
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SkyCyan
                            )
                        }
                    } else {
                        Text(
                            text = "لا يوجد منبه مفعّل حالياً",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        // Bottom hint
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .alpha(if (isDimmed) 0.25f else 0.68f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.BrightnessLow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isDimmed) "اضغط لرفع السطوع" else "اضغط في أي مكان لخفت الإضاءة",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
        }
    }
}
