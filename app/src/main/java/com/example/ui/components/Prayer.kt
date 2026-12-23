package com.example.ui.components

import android.Manifest
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.alarm.currentPosition
import com.example.data.local.AlarmEntity
import com.example.data.local.Cities
import com.example.data.local.City
import com.example.data.local.FAJR_CORRECTIONS
import com.example.data.local.PrayerMethod
import com.example.data.local.PrayerPlace
import com.example.ui.icons.Icons
import com.example.ui.theme.clockStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** The next Fajr at a place, as "4:52 ص". */
fun fajrText(place: PrayerPlace, now: Long): String =
    AlarmScheduler.formatTime12Hour(nextFajr(place, now)).let { (time, period) -> "$time $period" }

fun nextFajr(place: PrayerPlace, now: Long): Long =
    AlarmScheduler.computeNextTriggerMillis(AlarmEntity(hour = 0, minute = 0, fajrOffset = 0), now, place)

/** A time in large digits that roll when it changes, with its half of the day beside it. */
@Composable
fun RollingTime(at: Long, size: TextUnit, modifier: Modifier = Modifier) = Row(modifier) {
    val (time, period) = AlarmScheduler.formatTime12Hour(at)
    RollingText(time, clockStyle(size), MaterialTheme.colorScheme.onSurface, Modifier.alignByBaseline(), description = "$time $period")
    Text(
        period, Modifier.alignByBaseline().padding(start = 8.dp).clearAndSetSemantics { },
        style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Where an alarm stands to the prayer: "مع أذان الفجر", "قبل الفجر بـ20 دقيقة". */
fun offsetText(offset: Int): String {
    if (offset == 0) return "مع أذان الفجر"
    val length = AlarmScheduler.formatDurationAr(kotlin.math.abs(offset))
    return (if (offset < 0) "قبل" else "بعد") + " الفجر ب" + (if (length.first().isDigit()) "ـ" else "") + length
}

/** Where Fajr is worked out for: the phone's own position, asked for once, or any city of the world. */
@Composable
fun PlaceSheet(chosen: PrayerPlace?, onChoose: (PrayerPlace) -> Unit, onDismiss: () -> Unit) = Sheet("مكان الصلاة", onDismiss) { close ->
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val loading = remember { scope.async { Cities.load(context) } }
    val here = remember {
        val phone = context.getSystemService(TelephonyManager::class.java)
        listOf(phone?.networkCountryIso, phone?.simCountryIso, Locale.getDefault().country).firstOrNull { !it.isNullOrBlank() }.orEmpty().uppercase()
    }
    // Null until the list is read. A search goes on beside the typing, and one that is overtaken is dropped.
    val found by produceState<Pair<Cities, List<City>>?>(null, query) {
        val cities = loading.await()
        value = withContext(Dispatchers.Default) { cities to cities.search(query, here) }
    }

    fun choose(place: PrayerPlace) {
        onChoose(place.keepingMethodOf(chosen))
        close()
    }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (!allowed) {
            problem = "لم يُسمح بالموقع، اختر مدينتك من القائمة"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            locating = true
            val at = currentPosition(context)
            val cities = loading.await()
            locating = false
            if (at != null) choose(cities.placeAt(at.latitude, at.longitude))
            else problem = "تعذر تحديده، شغّل خدمة الموقع أو اختر مدينتك"
        }
    }
    OpenLine(
        Icons.Locate, "موقعي الحالي",
        if (locating) "يحدد موقعك" else problem ?: "الأدق لأي مكان في العالم، ويبقى على هاتفك"
    ) { if (!locating) ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
    TextLine(query, "ابحث عن مدينة أو دولة", Icons.Search) { query = it }
    // As tall with one result as with many, so the sheet stays put while typing.
    val list = rememberLazyListState()
    LaunchedEffect(found) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxWidth().height(360.dp).fadeBelow { if (list.canScrollForward) 1f else 0f }, list) {
        val (cities, matches) = found ?: return@LazyColumn item { Note("يجهّز قائمة المدن") }
        items(matches) { city ->
            ChoiceLine(
                city.name, city.latitude == chosen?.latitude && city.longitude == chosen.longitude, { choose(city.place) },
                detail = listOfNotNull(cities.countryOf(city), city.region).joinToString(" · ")
            )
        }
        if (matches.isEmpty()) item { Note("ليست في القائمة. جرّب اسمها بالحروف اللاتينية أو استخدم موقعك") }
    }
}

@Composable
private fun Note(text: String) = Text(
    text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Each way of working Fajr out, with the time it gives, to compare with the mosque nearby. */
@Composable
fun MethodSheet(place: PrayerPlace, now: Long, onChoose: (PrayerPlace) -> Unit, onDismiss: () -> Unit) = Sheet("طريقة الحساب", onDismiss) { close ->
    PrayerMethod.entries.forEach {
        val with = place.copy(method = it)
        ChoiceLine(it.titleAr, it == place.method, { onChoose(with); close() }, detail = "الفجر ${fajrText(with, now)}")
    }
}

/** What was put right by hand: "بلا تعديل", "بعد الحساب بدقيقتين". */
fun correctionText(minutes: Int): String {
    if (minutes == 0) return "بلا تعديل"
    val length = AlarmScheduler.formatDurationAr(kotlin.math.abs(minutes))
    return (if (minutes < 0) "قبل" else "بعد") + " الحساب ب" + (if (length.first().isDigit()) "ـ" else "") + length
}

/** Moves the time by a few minutes to what the mosque nearby announces. */
@Composable
fun CorrectionSheet(place: PrayerPlace, now: Long, onChange: (PrayerPlace) -> Unit, onDismiss: () -> Unit) = Sheet("ضبط وقت الأذان", onDismiss, done = true) {
    val colors = MaterialTheme.colorScheme
    var minutes by remember { mutableStateOf(place.correction) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "إن خالف الوقت أذان مسجدك بدقائق فحرّك المسطرة حتى يطابقه", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center
        )
        RollingTime(nextFajr(place.copy(correction = minutes), now), 44.sp, Modifier.padding(top = 8.dp))
        Text(correctionText(minutes), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        TickRuler(minutes, FAJR_CORRECTIONS, { minutes = it; onChange(place.copy(correction = it)) }, "دقائق الضبط", Modifier.padding(top = 8.dp))
    }
}
