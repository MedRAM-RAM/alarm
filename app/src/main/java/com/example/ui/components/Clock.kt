package com.example.ui.components

import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.util.Date
import java.util.TimeZone

/** The current time, refreshed on every full minute (or second) while the screen is visible. */
@Composable
fun rememberNow(everyMillis: Long = 60_000L): LongState {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(everyMillis, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now.longValue = System.currentTimeMillis()
                delay(everyMillis - now.longValue % everyMillis)
            }
        }
    }
    return now
}

/** 0..24, for the dial. */
fun hourOfDay(millis: Long): Float {
    val local = millis + TimeZone.getDefault().getOffset(millis)
    return local.mod(86_400_000L) / 3_600_000f
}

/** Dates in Arabic with the same Western digits as the clock. */
object Dates {
    private fun format(pattern: String, calendar: String = "gregorian") =
        SimpleDateFormat(pattern, ULocale("ar@calendar=$calendar;numbers=latn"))

    fun weekday(millis: Long): String = format("EEEE").format(Date(millis))
    fun hijri(millis: Long): String = format("d MMMM y", "islamic-umalqura").format(Date(millis))
    fun full(millis: Long): String = format("EEEE d MMMM").format(Date(millis))

    /** اليوم، غداً، or the weekday for a time within the coming week. */
    fun relativeDay(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        fun dayNumber(at: Long) = (at + TimeZone.getDefault().getOffset(at)).floorDiv(86_400_000L)
        return when (dayNumber(millis) - dayNumber(nowMillis)) {
            0L -> "اليوم"
            1L -> "غداً"
            else -> weekday(millis)
        }
    }

    /** صباح الغد، مساء اليوم: the day together with its half, so a time beside it needs no ص or م. */
    fun halfDay(millis: Long, nowMillis: Long = System.currentTimeMillis()): String =
        (if (hourOfDay(millis) < 12f) "صباح " else "مساء ") + relativeDay(millis, nowMillis).let { if (it == "غداً") "الغد" else it }
}
