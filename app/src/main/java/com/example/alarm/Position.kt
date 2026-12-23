package com.example.alarm

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Roughly where the phone is, or null when it cannot tell. The caller holds the permission for the coarse location.
 * shortcut: read once, when asked for; a traveller asks again. Following the phone would need the location in the background.
 */
@SuppressLint("MissingPermission")
suspend fun currentPosition(context: Context): Location? {
    val manager = context.getSystemService(LocationManager::class.java)
    val all = manager.allProviders.filter { manager.isProviderEnabled(it) }
    // Before Android 12 the satellites ask for the precise permission, which a prayer time does not need.
    val providers = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) listOf("fused", "network", "gps") else listOf("network")).filter { it in all }
    return withTimeoutOrNull(20_000) { providers.firstNotNullOfOrNull { manager.current(context, it) } }
        ?: providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
}

@SuppressLint("MissingPermission")
private suspend fun LocationManager.current(context: Context, provider: String): Location? = suspendCancellableCoroutine { waiting ->
    val signal = CancellationSignal()
    waiting.invokeOnCancellation { signal.cancel() }
    LocationManagerCompat.getCurrentLocation(this, provider, signal, ContextCompat.getMainExecutor(context)) { waiting.resume(it) }
}
