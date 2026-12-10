@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.weather.WeatherUiModel
import com.example.data.weather.WmoWeatherMapper
import com.example.ui.NextAlarmInfo
import com.example.ui.WeatherLoadState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TopWeatherWakeupHero(
    weatherState: WeatherLoadState,
    cityName: String,
    nextAlarm: NextAlarmInfo?,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onTestNextAlarm: (NextAlarmInfo) -> Unit,
    onSkipNextAlarm: (NextAlarmInfo) -> Unit,
    onAddAlarmClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val activeWeather: WeatherUiModel? = when (weatherState) {
        is WeatherLoadState.Success -> weatherState.data
        is WeatherLoadState.Error -> weatherState.fallback
        WeatherLoadState.Loading -> null
    }

    val skyColors = remember(activeWeather?.weatherCode, activeWeather?.isDay) {
        val code = activeWeather?.weatherCode ?: 0
        val isDay = activeWeather?.isDay ?: false
        when {
            code >= 95 -> listOf(Color(0xD91A162B), Color(0xCC271B3D), Color(0xF0090E1A))
            code in 51..86 -> listOf(Color(0xD90E2238), Color(0xCC16334F), Color(0xF008111E))
            isDay -> listOf(Color(0xD4102542), Color(0xC91C3658), Color(0xEB0A1424))
            else -> listOf(Color(0xE0070D19), Color(0xD1111B33), Color(0xF2060A13))
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x55FFB547),
                        Color(0x335CE1E6),
                        Color(0x22FFFFFF)
                    )
                ),
                shape = RoundedCornerShape(30.dp)
            )
            .testTag("top_weather_wakeup_hero"),
        shape = RoundedCornerShape(30.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF070D19))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_dawn_horizon),
                contentDescription = stringResource(R.string.dawn_hero_cd),
                contentScale = ContentScale.Crop,
                alpha = 0.48f,
                modifier = Modifier.matchParentSize()
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(colors = skyColors))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // Header Row: City Pill + Live Date/Time + Refresh
                WeatherHeaderBar(
                    weatherState = weatherState,
                    activeWeather = activeWeather,
                    cityName = cityName,
                    nowMillis = nowMillis,
                    onRefreshWeather = onRefreshWeather,
                    onOpenCityPicker = onOpenCityPicker
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Current Weather Display
                WeatherHeroContent(
                    weatherState = weatherState,
                    activeWeather = activeWeather,
                    onRefreshWeather = onRefreshWeather
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.14f),
                    thickness = 1.dp
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Next Wake-up Gauge + Wake-up Forecast
                NextWakeupHeroSection(
                    nextAlarm = nextAlarm,
                    activeWeather = activeWeather,
                    nowMillis = nowMillis,
                    onTestNextAlarm = onTestNextAlarm,
                    onSkipNextAlarm = onSkipNextAlarm,
                    onAddAlarmClick = onAddAlarmClick
                )
            }
        }
    }
}

@Composable
private fun WeatherHeaderBar(
    weatherState: WeatherLoadState,
    activeWeather: WeatherUiModel?,
    cityName: String,
    nowMillis: Long,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit
) {
    val dateLabel = remember(nowMillis / 60_000L) {
        SimpleDateFormat("EEEE • d MMM", Locale("ar")).format(Date(nowMillis))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .clickable(onClick = onOpenCityPicker)
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50.dp))
                .testTag("city_picker_button"),
            color = Color.White.copy(alpha = 0.11f),
            shape = RoundedCornerShape(50.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = stringResource(R.string.change_city),
                    tint = Color(0xFFFFB547),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = activeWeather?.cityName ?: cityName,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onRefreshWeather,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("refresh_weather_button")
            ) {
                if (weatherState is WeatherLoadState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFFFB547)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.weather_refresh),
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherHeroContent(
    weatherState: WeatherLoadState,
    activeWeather: WeatherUiModel?,
    onRefreshWeather: () -> Unit
) {
    if (activeWeather != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = weatherCodeToIcon(activeWeather.weatherCode, activeWeather.isDay),
                        contentDescription = activeWeather.conditionAr,
                        tint = weatherCodeToTint(activeWeather.weatherCode),
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = activeWeather.conditionAr,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    val hiLo = if (activeWeather.highC != null && activeWeather.lowC != null) {
                        "العظمى ${activeWeather.highC.roundToInt()}°  •  الصغرى ${activeWeather.lowC.roundToInt()}°"
                    } else {
                        "المحسوسة ${activeWeather.feelsLikeC.roundToInt()}°"
                    }
                    Text(
                        text = hiLo,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.74f)
                    )
                }
            }

            Text(
                text = "${activeWeather.temperatureC.roundToInt()}°",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeatherMetricPill(
                icon = Icons.Filled.Thermostat,
                text = "المحسوسة ${activeWeather.feelsLikeC.roundToInt()}°"
            )
            activeWeather.humidityPercent?.let { hum ->
                WeatherMetricPill(
                    icon = Icons.Filled.WaterDrop,
                    text = "الرطوبة $hum%"
                )
            }
            activeWeather.windKmh?.let { wind ->
                WeatherMetricPill(
                    icon = Icons.Filled.Air,
                    text = "الرياح ${wind.roundToInt()} كم/س"
                )
            }
        }
    } else if (weatherState is WeatherLoadState.Error) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "تعذر جلب الطقس الحالي — تحقق من الاتصال",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRefreshWeather) {
                Text("إعادة المحاولة", color = Color(0xFFFFB547))
            }
        }
    } else {
        Text(
            text = stringResource(R.string.weather_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun WeatherMetricPill(icon: ImageVector, text: String) {
    Surface(
        color = Color.White.copy(alpha = 0.09f),
        shape = RoundedCornerShape(50.dp),
        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(50.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF5CE1E6),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun NextWakeupHeroSection(
    nextAlarm: NextAlarmInfo?,
    activeWeather: WeatherUiModel?,
    nowMillis: Long,
    onTestNextAlarm: (NextAlarmInfo) -> Unit,
    onSkipNextAlarm: (NextAlarmInfo) -> Unit,
    onAddAlarmClick: () -> Unit
) {
    if (nextAlarm != null) {
        val remainingMillis = (nextAlarm.triggerMillis - nowMillis).coerceAtLeast(0L)
        val totalWindowMillis = 24 * 60 * 60 * 1000L
        val progress = (1f - (remainingMillis.toFloat() / totalWindowMillis.toFloat())).coerceIn(0.08f, 1f)
        val wakeHourForecast = activeWeather?.forecastForTimestamp(nextAlarm.triggerMillis)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Chrono Arc Countdown Ring + Time
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.size(82.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(82.dp)) {
                        val stroke = 7.dp.toPx()
                        val pad = stroke / 2f
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(Color(0xFFFFB547), Color(0xFF5CE1E6), Color(0xFFFFB547))
                            ),
                            startAngle = 135f,
                            sweepAngle = 270f * progress,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = nextAlarm.timeText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = nextAlarm.periodText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFB547)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFFB547),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.next_wakeup_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFB547)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = nextAlarm.remainingText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (nextAlarm.alarm.label.isNotBlank()) {
                        Text(
                            text = nextAlarm.alarm.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0x335CE1E6),
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "تحدي: ${nextAlarm.alarm.getDismissMethodEnum().titleAr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBDF7FA),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }

                        if (wakeHourForecast != null) {
                            Surface(
                                color = Color(0x33FFB547),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WbTwilight,
                                        contentDescription = null,
                                        tint = Color(0xFFFFB547),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "وقت الاستيقاظ: ${wakeHourForecast.temperatureC.roundToInt()}° ${WmoWeatherMapper.toArabicCondition(wakeHourForecast.weatherCode)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFDDB3)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onTestNextAlarm(nextAlarm) }
                        .border(1.dp, Color(0x66FFB547), RoundedCornerShape(14.dp))
                        .testTag("hero_test_alarm_button"),
                    color = Color(0x2EFFB547),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.test_alarm),
                            tint = Color(0xFFFFB547),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "تجربة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                if (nextAlarm.alarm.repeatDaysBitmask != 0) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSkipNextAlarm(nextAlarm) }
                            .testTag("hero_skip_next_button"),
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "تخطي القادم",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "تخطي",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    } else {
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
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = Color(0xFFFFB547)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.next_wakeup_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFB547)
                    )
                    Text(
                        text = stringResource(R.string.no_active_alarm),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onAddAlarmClick)
                    .testTag("hero_add_alarm_button"),
                color = Color(0xFFFFB547),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddAlarm,
                        contentDescription = null,
                        tint = Color(0xFF2B1500),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "إضافة",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF2B1500)
                    )
                }
            }
        }
    }
}

private fun weatherCodeToIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Filled.WbSunny else Icons.Filled.NightsStay
    2 -> Icons.Filled.WbCloudy
    3, 45, 48 -> Icons.Filled.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Filled.Grain
    71, 73, 75, 77, 85, 86 -> Icons.Filled.AcUnit
    95, 96, 99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.WbSunny
}

private fun weatherCodeToTint(code: Int): Color = when (code) {
    0, 1 -> Color(0xFFFFCA28)
    2 -> Color(0xFFFFE082)
    3, 45, 48 -> Color(0xFFB0BEC5)
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Color(0xFF5CE1E6)
    71, 73, 75, 77, 85, 86 -> Color(0xFFE0F7FA)
    95, 96, 99 -> Color(0xFFFF7A6B)
    else -> Color(0xFFFFCA28)
}
