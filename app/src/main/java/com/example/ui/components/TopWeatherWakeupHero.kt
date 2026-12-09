package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.weather.WeatherUiModel
import com.example.ui.NextAlarmInfo
import com.example.ui.WeatherLoadState
import kotlin.math.roundToInt

@Composable
fun TopWeatherWakeupHero(
    weatherState: WeatherLoadState,
    cityName: String,
    nextAlarm: NextAlarmInfo?,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onTestNextAlarm: (NextAlarmInfo) -> Unit,
    onAddAlarmClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_weather_wakeup_hero"),
        shape = RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F172A)
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Atmospheric dawn artwork backdrop
            Image(
                painter = painterResource(id = R.drawable.img_dawn_horizon),
                contentDescription = stringResource(R.string.dawn_hero_cd),
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = Modifier.matchParentSize()
            )

            // Rich gradient overlay for sharp contrast
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC090E1A),
                                Color(0xAA111A2E),
                                Color(0xE6090E1A)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // SECTION 1: CURRENT WEATHER
                WeatherHeroSection(
                    weatherState = weatherState,
                    cityName = cityName,
                    onRefreshWeather = onRefreshWeather,
                    onOpenCityPicker = onOpenCityPicker
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.14f),
                    thickness = 1.dp
                )
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 2: NEXT WAKE-UP TIME
                NextWakeupHeroSection(
                    nextAlarm = nextAlarm,
                    onTestNextAlarm = onTestNextAlarm,
                    onAddAlarmClick = onAddAlarmClick
                )
            }
        }
    }
}

@Composable
private fun WeatherHeroSection(
    weatherState: WeatherLoadState,
    cityName: String,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit
) {
    val activeWeather: WeatherUiModel? = when (weatherState) {
        is WeatherLoadState.Success -> weatherState.data
        is WeatherLoadState.Error -> weatherState.fallback
        WeatherLoadState.Loading -> null
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // City Selector Pill
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .clickable(onClick = onOpenCityPicker)
                .testTag("city_picker_button"),
            color = Color.White.copy(alpha = 0.12f),
            shape = RoundedCornerShape(50.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = stringResource(R.string.change_city),
                    tint = Color(0xFFFFB74D),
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
                    color = Color(0xFFFFB74D)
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

    Spacer(modifier = Modifier.height(10.dp))

    if (activeWeather != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = weatherCodeToIcon(activeWeather.weatherCode),
                    contentDescription = activeWeather.conditionAr,
                    tint = weatherCodeToTint(activeWeather.weatherCode),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = activeWeather.conditionAr,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    val hiLo = if (activeWeather.highC != null && activeWeather.lowC != null) {
                        "العظمى ${activeWeather.highC.roundToInt()}° • الصغرى ${activeWeather.lowC.roundToInt()}°"
                    } else {
                        "المحسوسة ${activeWeather.feelsLikeC.roundToInt()}°"
                    }
                    Text(
                        text = hiLo,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            Text(
                text = "${activeWeather.temperatureC.roundToInt()}°",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    text = "${wind.roundToInt()} كم/س"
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
                Text("إعادة المحاولة", color = Color(0xFFFFB74D))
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
        color = Color.White.copy(alpha = 0.1f),
        shape = RoundedCornerShape(50.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF64D2FF),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun NextWakeupHeroSection(
    nextAlarm: NextAlarmInfo?,
    onTestNextAlarm: (NextAlarmInfo) -> Unit,
    onAddAlarmClick: () -> Unit
) {
    if (nextAlarm != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.next_wakeup_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFFB74D)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = nextAlarm.timeText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = nextAlarm.periodText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }

                Text(
                    text = buildString {
                        append(nextAlarm.remainingText)
                        if (nextAlarm.alarm.label.isNotBlank()) {
                            append(" • ")
                            append(nextAlarm.alarm.label)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = Color(0x3364D2FF),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = "الإغلاق: ${nextAlarm.alarm.getDismissMethodEnum().titleAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9CE0FF),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onTestNextAlarm(nextAlarm) }
                    .border(1.dp, Color(0x66FFB74D), RoundedCornerShape(16.dp))
                    .testTag("hero_test_alarm_button"),
                color = Color(0x2EFFB74D),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.test_alarm),
                        tint = Color(0xFFFFB74D),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تجربة",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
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
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.next_wakeup_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFB74D)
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
                color = Color(0xFFFFB74D),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddAlarm,
                        contentDescription = null,
                        tint = Color(0xFF2D1600),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "إضافة",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF2D1600)
                    )
                }
            }
        }
    }
}

private fun weatherCodeToIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Filled.WbSunny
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
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Color(0xFF64D2FF)
    71, 73, 75, 77, 85, 86 -> Color(0xFFE0F7FA)
    95, 96, 99 -> Color(0xFFFF8A65)
    else -> Color(0xFFFFCA28)
}
