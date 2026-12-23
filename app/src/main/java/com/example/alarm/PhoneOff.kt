package com.example.alarm

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.provider.AlarmClock
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.pm.PermissionInfoCompat
import com.example.data.local.AlarmEntity
import com.example.data.local.RepeatDays
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * No app runs on a phone that is off. Some phones with a Snapdragon chip have a system service that starts them for an
 * alarm, for every app their owner allows, and this asks it the way Qualcomm's own clock does. Once the phone is up,
 * [BootReceiver] lets the alarm ring.
 */
class PhoneStarter(private val context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("phone_starter", Context.MODE_PRIVATE)
    // Taking the permission back ends the app, so it cannot change behind this.
    private val wanted = MutableStateFlow(isAllowed && prefs.getBoolean("on", false))
    val isOn: StateFlow<Boolean> = wanted.asStateFlow()

    val isAllowed: Boolean
        get() = ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Whether this phone has the service, and its maker left it open to other apps. */
    val isAvailable: Boolean
        get() = isAllowed || runCatching {
            PermissionInfoCompat.getProtection(context.packageManager.getPermissionInfo(PERMISSION, 0))
        }.getOrNull() == PermissionInfo.PROTECTION_DANGEROUS

    fun turn(on: Boolean) {
        prefs.edit { putBoolean("on", on) }
        wanted.value = on
    }

    /** Asks for the ring at [millis] in place of the one asked for before; null asks for none. */
    fun startFor(millis: Long?) {
        val before = prefs.getLong("time", 0L).takeIf { it != 0L }
        if (before != null && before != millis) send("CANCEL_ALARM", before)
        if (millis != null) send("SET_ALARM", millis)
        prefs.edit { putLong("time", millis ?: 0L) }
    }

    private fun send(action: String, millis: Long) = context.sendBroadcast(
        Intent("org.codeaurora.poweroffalarm.action.$action")
            .setPackage("com.qualcomm.qti.poweroffalarm")
            // In the background queue it could still be waiting when the phone goes off, and some phones keep a
            // service that nothing has started yet "stopped", deaf to broadcasts that do not ask for it.
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND or Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            .putExtra("time", millis)
    )

    companion object {
        const val PERMISSION = "org.codeaurora.permission.POWER_OFF_ALARM"
    }
}

/** Opens the phone's own clock with a copy of [alarm], because some makers let that one ring while the phone is off. */
fun copyToPhoneClock(context: Context, alarm: AlarmEntity): Boolean {
    val copy = Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR, alarm.hour)
        .putExtra(AlarmClock.EXTRA_MINUTES, alarm.minute)
        .putExtra(AlarmClock.EXTRA_MESSAGE, alarm.label)
    val days = (1..7).filter { RepeatDays.isDaySelected(alarm.repeatDaysBitmask, it) }
    // Fajr moves every day, so a copy of it is only good for the next ring.
    if (days.isNotEmpty() && alarm.fajrOffset == null) copy.putExtra(AlarmClock.EXTRA_DAYS, ArrayList(days))
    return runCatching { context.startActivity(copy) }.isSuccess
}
