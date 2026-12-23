package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.Look
import com.example.data.local.PrayerPlace
import com.example.data.local.ThemeMode
import com.example.data.local.UserPrefsState
import com.example.data.local.WidgetGround
import com.example.ui.AlarmViewModel
import com.example.ui.components.MainButton
import com.example.ui.components.OpenLine
import com.example.ui.components.Segmented
import com.example.ui.components.Sheet
import com.example.ui.icons.Icons
import com.example.ui.theme.isDark
import com.example.widget.AlarmWidgets
import com.example.widget.WidgetContent
import com.example.widget.WidgetKind

/** Shows each widget as it will look, puts it on the home screen, and sets the colours they all share. */
@Composable
internal fun WidgetsSheet(
    viewModel: AlarmViewModel,
    prefs: UserPrefsState,
    place: PrayerPlace?,
    now: Long,
    onPlace: () -> Unit,
    onDismiss: () -> Unit
) = Sheet("الويدجت", onDismiss, done = true) {
    val context = LocalContext.current
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val onScreen by AlarmWidgets.onScreen.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(WidgetKind.DIAL) }
    /** What to do where the launcher shows no question of its own. */
    var asked by rememberSaveable { mutableStateOf(false) }
    // One may have been added or taken away meanwhile.
    LifecycleResumeEffect(Unit) {
        AlarmWidgets.update(context)
        onPauseOrDispose { }
    }

    Segmented(WidgetKind.entries, kind, { kind = it }, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { it.titleAr }
    Box(
        // Stands for a wallpaper, half light and half dark, as widgets may lie on either.
        Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth().height(204.dp).clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Color(0xFF9BA7AD), Color(0xFF4A5963), Color(0xFF26313A)))),
        Alignment.Center
    ) {
        val night = LocalConfiguration.current.uiMode
        val content = remember(alarms, place, prefs, now / 60_000, night) { WidgetContent(context, alarms.orEmpty(), place, prefs) }
        AndroidView(
            { Preview(it) }, Modifier.padding(horizontal = 12.dp).size(kind.width.dp, kind.height.dp).clearAndSetSemantics { contentDescription = "معاينة ${kind.titleAr}" }
        ) { it.show(content, kind) }
    }
    if (kind == WidgetKind.FAJR && place == null) OpenLine(Icons.Pin, "مكان الصلاة", "حدده ليظهر وقت الفجر", onPlace)
    MainButton("إضافة إلى الشاشة الرئيسية", { asked = !pin(context, kind) || asked }, Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth())
    Text(
        when {
            asked && kind !in onScreen -> "شاشة هاتفك لا تقبل الإضافة من هنا. اضغط عليها مطولاً ثم اختر الويدجت ثم فجر"
            kind in onScreen -> "موجود على شاشتك، ويتبع الألوان التي تختارها هنا"
            else -> "أو اضغط مطولاً على الشاشة الرئيسية ثم اختر الويدجت ثم فجر"
        },
        Modifier.fillMaxWidth().padding(horizontal = 12.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Caption("الألوان")
    val dark = prefs.widgetTheme.isDark()
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        (listOf(null) + Look.entries).forEach { look ->
            Tile(look?.titleAr ?: "كالتطبيق", prefs.widgetLook == look, { viewModel.setWidgetLook(look) }, Modifier.width(76.dp)) {
                LookPicture(look ?: prefs.look, dark)
            }
        }
    }
    Caption("الوضع")
    Segmented(ThemeMode.entries, prefs.widgetTheme, viewModel::setWidgetTheme, Modifier.padding(horizontal = 12.dp)) { it.titleAr }
    Caption("الخلفية")
    Segmented(WidgetGround.entries, prefs.widgetGround, viewModel::setWidgetGround, Modifier.padding(horizontal = 12.dp)) { it.titleAr }
}

@Composable
private fun Caption(text: String) = Text(
    text, Modifier.padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Asks the launcher to add the widget; false where it takes no such request. */
private fun pin(context: Context, kind: WidgetKind): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
    return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(ComponentName(context, kind.provider), null, null)
}

/** The widget itself, only not to be touched. */
private class Preview(context: Context) : FrameLayout(context) {
    private var shown: Any? = null

    fun show(content: WidgetContent, kind: WidgetKind) {
        if (shown == content to kind) return
        shown = content to kind
        removeAllViews()
        addView(content.views(kind, Bundle.EMPTY).apply(context, this))
    }

    override fun onInterceptTouchEvent(event: MotionEvent) = true
}
