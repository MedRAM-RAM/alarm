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
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.ui.NextAlarmInfo
import com.example.ui.WeatherLoadState
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.SkyCyan
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NightstandScreen(
    nextAlarm: NextAlarmInfo?,
    weatherState: WeatherLoadState,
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

    val activeWeather = when (weatherState) {
        is WeatherLoadState.Success -> weatherState.data
        is WeatherLoadState.Error -> weatherState.fallback
        WeatherLoadState.Loading -> null
    }

    val contentAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.35f else 0.96f,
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
        // Top bar with mode badge & close button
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
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "وضع الساعة الليلية",
                    style = MaterialTheme.typography.labelLarge,
                    color = DawnAmber
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141820))
                    .testTag("close_nightstand_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "إغلاق الساعة الليلية",
                    tint = Color.White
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
                        fontSize = 86.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DawnAmber
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = periodStr,
                    style = MaterialTheme.typography.headlineMedium,
                    color = DawnAmber.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = dateLabel,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.72f)
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (activeWeather != null) {
                Surface(
                    color = Color(0xFF111622),
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.border(1.dp, Color(0xFF243047), RoundedCornerShape(50.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = null,
                            tint = SkyCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${activeWeather.cityName} • ${activeWeather.temperatureC.roundToInt()}°C • ${activeWeather.conditionAr}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Surface(
                color = Color(0xFF121826),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.border(1.dp, Color(0xFF28344E), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = DawnAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    if (nextAlarm != null) {
                        Column {
                            Text(
                                text = "الاستيقاظ القادم: ${nextAlarm.timeText} ${nextAlarm.periodText}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = listOfNotNull(
                                    nextAlarm.alarm.label.takeIf { it.isNotBlank() },
                                    nextAlarm.remainingText
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = SkyCyan
                            )
                        }
                    } else {
                        Text(
                            text = "لا يوجد منبه مفعّل حالياً",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Bottom hint
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .alpha(if (isDimmed) 0.25f else 0.58f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.BrightnessLow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isDimmed) "اضغط لرفع السطوع" else "اضغط في أي مكان لخفت الإضاءة",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}
