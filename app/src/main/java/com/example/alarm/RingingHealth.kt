package com.example.alarm

import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/** What on this phone could keep an alarm from being heard or seen, most serious first. */
enum class RingingProblem(val title: String, val detail: String, val action: String) {
    NOTIFICATIONS("الإشعارات متوقفة", "بدونها لا تظهر شاشة المنبه والهاتف مقفل", "تفعيل"),
    FULL_SCREEN("الظهور فوق القفل متوقف", "اسمح به لتظهر شاشة المنبه فور الرنين", "سماح"),
    EXACT_TIME("المنبهات الدقيقة متوقفة", "قد يتأخر الرنين عن موعده", "سماح"),
    VOLUME("صوت المنبه مكتوم", "لن تسمع الرنين بمستوى الصوت الحالي", "رفع الصوت")
}

fun ringingProblems(context: Context): List<RingingProblem> = RingingProblem.entries.filter {
    when (it) {
        RingingProblem.NOTIFICATIONS -> !NotificationManagerCompat.from(context).areNotificationsEnabled()
        RingingProblem.FULL_SCREEN -> deniedByXiaomi(context, XIAOMI_SHOW_WHEN_LOCKED) ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        RingingProblem.EXACT_TIME -> !AlarmScheduler.canScheduleExact(context)
        RingingProblem.VOLUME ->
            context.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) == 0
    }
}

/** Fixes the problem on the spot, or opens the one settings page that does. */
fun RingingProblem.fix(context: Context) {
    val self = Uri.parse("package:${context.packageName}")
    when (this) {
        RingingProblem.NOTIFICATIONS -> context.openSettings(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self)
            }
        )
        RingingProblem.FULL_SCREEN -> if (deniedByXiaomi(context, XIAOMI_SHOW_WHEN_LOCKED)) {
            context.openSettings(
                Intent("miui.intent.action.APP_PERM_EDITOR")
                    .putExtra("extra_package_uid", Process.myUid())
                    .putExtra("extra_pkgname", context.packageName)
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.openSettings(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, self))
        }
        RingingProblem.EXACT_TIME -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, self))
        }
        RingingProblem.VOLUME -> context.getSystemService(AudioManager::class.java).run {
            val comfortable = (getStreamMaxVolume(AudioManager.STREAM_ALARM) * .7f).toInt().coerceAtLeast(1)
            // Refused while some "do not disturb" modes are on; the slider then opens nothing to fix.
            runCatching { setStreamVolume(AudioManager.STREAM_ALARM, comfortable, AudioManager.FLAG_SHOW_UI) }
        }
    }
}

/** Some makers stop background apps; an exempt one keeps its alarms. */
fun isBatteryRestricted(context: Context): Boolean =
    !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

fun openBatterySettings(context: Context) =
    context.openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

/** Off, a Xiaomi phone starts the app neither after a reboot nor after a swipe from the recent ones. */
fun isAutostartOff(context: Context): Boolean = deniedByXiaomi(context, XIAOMI_AUTOSTART)

fun openAutostartSettings(context: Context) = context.openSettings(
    Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
)

// Switches Xiaomi adds to Android's, both off for a new app. Reading them this way is all there is.
private const val XIAOMI_AUTOSTART = 10008
private const val XIAOMI_SHOW_WHEN_LOCKED = 10020

private fun deniedByXiaomi(context: Context, op: Int): Boolean =
    Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) && runCatching {
        AppOpsManager::class.java
            .getMethod("checkOpNoThrow", Int::class.java, Int::class.java, String::class.java)
            .invoke(context.getSystemService(AppOpsManager::class.java), op, Process.myUid(), context.packageName) !=
            AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

private fun Context.openSettings(intent: Intent) {
    // A few phones ship without some of these pages; everything can be reached from the app's own.
    runCatching { startActivity(intent) }.onFailure {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }
}
