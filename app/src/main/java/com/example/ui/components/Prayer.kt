package com.example.ui.components

import android.Manifest
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.alarm.AlarmScheduler
import com.example.alarm.currentPosition
import com.example.data.local.AlarmEntity
import com.example.data.local.City
import com.example.data.local.PrayerMethod
import com.example.data.local.PrayerPlace
import com.example.ui.icons.Icons
import kotlinx.coroutines.launch

/** How many cities the sheet shows at once; typing finds the others. */
private const val SHOWN = 6

/** The next Fajr at a place, as "4:52 ص". */
fun fajrText(place: PrayerPlace, now: Long): String =
    AlarmScheduler.formatTime12Hour(AlarmScheduler.computeNextTriggerMillis(AlarmEntity(hour = 0, minute = 0, fajrOffset = 0), now, place))
        .let { (time, period) -> "$time $period" }

/** Where an alarm stands to the prayer: "مع أذان الفجر", "قبل الفجر بـ20 دقيقة". */
fun offsetText(offset: Int): String {
    if (offset == 0) return "مع أذان الفجر"
    val length = AlarmScheduler.formatDurationAr(kotlin.math.abs(offset))
    return (if (offset < 0) "قبل" else "بعد") + " الفجر ب" + (if (length.first().isDigit()) "ـ" else "") + length
}

/** Where Fajr is worked out for: the phone's own position, asked for once, or a city from the list. */
@Composable
fun PlaceSheet(chosen: PrayerPlace?, onChoose: (PrayerPlace) -> Unit, onDismiss: () -> Unit) = Sheet("مكان الصلاة", onDismiss) { close ->
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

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
            val found = currentPosition(context)
            locating = false
            if (found != null) choose(PrayerPlace.at(found.latitude, found.longitude))
            else problem = "تعذر تحديده، شغّل خدمة الموقع أو اختر مدينتك"
        }
    }
    OpenLine(
        Icons.Locate, "موقعي الحالي",
        if (locating) "يحدد موقعك" else problem ?: "موقع تقريبي يبقى على هاتفك"
    ) { if (!locating) ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
    TextLine(query, "ابحث عن مدينتك", Icons.Search) { query = it }
    val cities = remember(query) {
        if (query.isNotBlank()) return@remember City.search(query)
        // Before anything is typed: the first cities of the country the phone is in.
        val here = context.getSystemService(TelephonyManager::class.java)?.networkCountryIso.orEmpty().uppercase()
        City.all.filter { it.country == here }.ifEmpty { City.all }
    }
    // As tall with one result as with many, so the sheet stays put while typing.
    Column(Modifier.fillMaxWidth().height(60.dp * SHOWN)) {
        cities.take(SHOWN).forEach { city ->
            ChoiceLine(
                city.name, city.name == chosen?.name, { choose(city.place) },
                detail = if (query.isBlank()) null else city.countryName
            )
        }
        if (cities.isEmpty()) {
            Text(
                "ليست في القائمة. اختر أقرب مدينة كبيرة إليك أو استخدم موقعك", Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Each way of working Fajr out, with the time it gives, to compare with the mosque nearby. */
@Composable
fun MethodSheet(place: PrayerPlace, now: Long, onChoose: (PrayerPlace) -> Unit, onDismiss: () -> Unit) = Sheet("طريقة الحساب", onDismiss) { close ->
    PrayerMethod.entries.forEach {
        val with = place.copy(method = it)
        ChoiceLine(it.titleAr, it == place.method, { onChoose(with); close() }, detail = "الفجر ${fajrText(with, now)}")
    }
}
