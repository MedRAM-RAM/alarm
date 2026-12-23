package com.example.ui.theme

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer

/**
 * The switch for all motion. Every animation asks the window it runs in how long it may take, so this one answer
 * stops those of the app and of the library alike. The phone's own setting for animations still counts.
 */
object Motion : MotionDurationScale {
    var enabled by mutableStateOf(true)
    private var system by mutableFloatStateOf(1f)

    override val scaleFactor: Float get() = if (enabled) system else 0f

    /** What an activity hands to setContent as the parent of its composition. */
    @OptIn(ExperimentalComposeUiApi::class)
    fun recomposer(activity: ComponentActivity): Recomposer {
        system = Settings.Global.getFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        return activity.window.decorView.createLifecycleAwareWindowRecomposer(this, activity.lifecycle)
    }
}
