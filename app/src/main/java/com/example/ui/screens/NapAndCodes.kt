package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.data.local.DismissMethod
import com.example.ui.theme.*
import java.util.Calendar
import kotlin.math.roundToInt

@Composable

internal fun NapDialog(close: () -> Unit, start: (Int, DismissMethod) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var method by rememberSaveable { mutableStateOf(DismissMethod.SHAPES) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("قيلولة مخصّصة") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedContent(minutes, label = "duration") {
                    Text("$it دقيقة", style = MaterialTheme.typography.headlineLarge)
                }
                val wake = Calendar.getInstance().apply {
                    timeInMillis = AlarmScheduler.computeQuickNapTargetMillis(minutes = minutes)
                }
                val (time, period) = AlarmScheduler.formatTime12Hour(
                    wake.get(Calendar.HOUR_OF_DAY), wake.get(Calendar.MINUTE)
                )
                Text("الاستيقاظ الساعة $time $period")
                Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = it.roundToInt() },
                    valueRange = 1f..120f
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 20, 30, 45, 60).forEach { duration ->
                        FilledTonalButton(onClick = { close(); start(duration, method) }) { Text("$duration د") }
                    }
                }
                Text("طريقة الإيقاف", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DismissMethod.entries.forEach { option ->
                        FilterChip(
                            selected = option == method,
                            onClick = { method = option },
                            label = { Text(option.titleAr) },
                            modifier = Modifier.height(52.dp)
                        )
                    }
                }
                Text(method.descriptionAr)
            }
        },
        confirmButton = {
            Button(onClick = { close(); start(minutes, method) }, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                Text("ابدأ القيلولة", fontSize = 18.sp)
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("إلغاء") } }
    )
}

@Composable
internal fun CodeChallenge(method: DismissMethod, solve: () -> Unit) {
    val shapes = method == DismissMethod.SHAPES
    val keys = if (shapes) "●▲◆★" else "123456789"
    val names = listOf("دائرة", "مثلث", "معيّن", "نجمة")
    val colors = listOf(SkyCyan, SunriseCoral, SuccessMint, DawnAmber)
    val target = rememberSaveable(method) { List(4) { keys.random() }.joinToString("") }
    var progress by rememberSaveable(target) { mutableIntStateOf(0) }
    var error by rememberSaveable(target) { mutableStateOf(false) }
    fun tint(key: Char) = if (shapes) colors[keys.indexOf(key)] else DawnAmber
    fun label(key: Char) = if (shapes) names[keys.indexOf(key)] else key.toString()

    Text(if (error) "حاول مجددًا من اليسار" else method.descriptionAr,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            target.forEachIndexed { index, key ->
                val zoom by animateFloatAsState(if (index == progress) 1.12f else 1f, label = "cursor")
                val fill by animateColorAsState(if (index < progress) SuccessMint else MidnightBackground, label = "match")
                Box(
                    Modifier.weight(1f).height(54.dp).scale(zoom)
                        .background(fill, RoundedCornerShape(14.dp))
                        .border(2.dp, if (index == progress) tint(key) else Color.Transparent, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(key.toString(), Modifier.semantics { contentDescription = label(key) },
                        color = if (index < progress) MidnightBackground else tint(key), fontSize = 26.sp)
                }
            }
        }
        keys.chunked(if (shapes) 2 else 3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Button(
                        onClick = {
                            if (progress < target.length) {
                                error = key != target[progress]
                                progress = if (error) 0 else progress + 1
                                if (progress == target.length) solve()
                            }
                        },
                        modifier = Modifier.weight(1f).height(64.dp),
                        colors = ButtonDefaults.buttonColors(tint(key), MidnightBackground),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(key.toString(), Modifier.semantics { contentDescription = label(key) }, fontSize = 28.sp)
                    }
                }
            }
        }
    }
}
