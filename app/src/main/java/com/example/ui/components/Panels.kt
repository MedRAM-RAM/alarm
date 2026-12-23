package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.icons.Icons
import com.example.ui.theme.Give
import com.example.ui.theme.Raised
import com.example.ui.theme.Settle
import kotlinx.coroutines.launch

/** Readable in width on tablets, 24 from the edges on phones. */
fun Modifier.pageWidth(): Modifier = widthIn(max = 600.dp).fillMaxWidth()

/** What goes on below the bottom edge fades out there instead of being cut off; [more] says from 0 to 1 how much there is. */
fun Modifier.fadeBelow(more: () -> Float): Modifier = drawWithContent {
    val left = 1f - more()
    if (left == 1f) return@drawWithContent drawContent()
    // Only the strip that fades goes through a layer of its own, so any ground can lie behind it.
    val top = size.height - 28.dp.toPx()
    val page = this
    clipRect(bottom = top) { page.drawContent() }
    drawContext.canvas.saveLayer(Rect(0f, top, size.width, size.height), Paint())
    clipRect(top = top) {
        page.drawContent()
        drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = left)), top, size.height), Offset(0f, top), blendMode = BlendMode.DstIn)
    }
    drawContext.canvas.restore()
}

@Composable
fun Modifier.scrollingPage(): Modifier {
    val scroll = rememberScrollState()
    val soon = with(LocalDensity.current) { 28.dp.toPx() }
    return fadeBelow { ((scroll.maxValue - scroll.value) / soon).coerceIn(0f, 1f) }.verticalScroll(scroll)
}

/** A scrolling tab page under a heading that says how things stand. */
@Composable
fun Page(title: String, hint: String? = null, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().scrollingPage(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.pageWidth().statusBarsPadding().padding(top = 16.dp, bottom = 32.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp)) {
                Heading(title, hint, Modifier.weight(1f).appear())
                trailing()
            }
            Spacer(Modifier.height(24.dp))
            content()
        }
    }
}

@Composable
fun Heading(title: String, hint: String?, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    val colors = MaterialTheme.colorScheme
    AnimatedContent(
        title,
        transitionSpec = {
            (fadeIn(tween(300, 80)) + slideInVertically(tween(420, easing = Settle)) { it / 4 }) togetherWith
                (fadeOut(tween(140)) + slideOutVertically(tween(300, easing = Settle)) { -it / 4 })
        },
        label = "title"
    ) { Text(it, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = colors.onBackground) }
    if (hint != null) Text(hint, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
}

/** Lines that belong together, on one card. */
@Composable
fun Group(title: String?, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (title != null) {
            Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                trailing()
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).padding(4.dp),
            content = content
        )
    }
}

/** A line in a group: icon column, text, and one control at the end. */
@Composable
fun Line(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    detail: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = color)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun rowTouch() = Give(MaterialTheme.shapes.medium, MaterialTheme.colorScheme.onSurface, row = true)

/** Leads somewhere else: a sheet with the choices for [value]. */
@Composable
fun OpenLine(icon: ImageVector, title: String, value: String, onClick: () -> Unit) =
    Line(title, Modifier.clickable(null, rowTouch(), role = Role.Button, onClick = onClick), icon, value) {
        Icon(Icons.Next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
    }

/** The whole line switches, not only the toggle at its end. */
@Composable
fun SwitchLine(icon: ImageVector, title: String, detail: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    Line(
        title,
        Modifier.toggleable(checked, null, rowTouch(), enabled, Role.Switch, onChange).graphicsLayer { alpha = if (enabled) 1f else .45f },
        icon, detail
    ) { Toggle(checked, null) }

/** A line to type in. */
@Composable
fun TextLine(text: String, hint: String, icon: ImageVector, description: String = hint, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    BasicTextField(
        text,
        { onChange(it.take(60)) },
        Modifier.fillMaxWidth().semantics { contentDescription = description },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        singleLine = true,
        cursorBrush = SolidColor(colors.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions { focus.clearFocus() },
        decorationBox = { field ->
            Row(
                Modifier.defaultMinSize(minHeight = 60.dp).padding(horizontal = 12.dp),
                Arrangement.spacedBy(16.dp), Alignment.CenterVertically
            ) {
                Icon(icon, null, Modifier.size(22.dp), tint = colors.onSurface)
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = colors.outline)
                    field()
                }
            }
        }
    )
}

/** One of the choices in a sheet, with a tick on the chosen one. */
@Composable
fun ChoiceLine(title: String, chosen: Boolean, onClick: () -> Unit, icon: ImageVector? = null, detail: String? = null) =
    Line(title, Modifier.selectable(chosen, null, rowTouch(), role = Role.RadioButton, onClick = onClick), icon, detail) {
        AnimatedContent(chosen, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "tick") {
            if (it) Icon(Icons.Check, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) else Spacer(Modifier.size(22.dp))
        }
    }

/**
 * Choices that come up from the bottom edge. A sheet for one choice closes itself through the argument of [content];
 * one with several has a [done] button instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, done: Boolean = false, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) = Raised {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }; Unit }
    ModalBottomSheet(
        onDismiss,
        Modifier.statusBarsPadding(),
        sheetMaxWidth = 560.dp,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color.Black.copy(alpha = .6f),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Text(
            title, Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface
        )
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().imePadding().scrollingPage().padding(horizontal = 12.dp)
        ) { content(close) }
        if (done) MainButton("تم", close, Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp))
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

/** Asks before something is lost: staying is the solid button. */
@Composable
fun Confirm(title: String, text: String, stay: String, go: String, onGo: () -> Unit, onDismiss: () -> Unit) = Dialog(onDismiss) {
    Raised {
        Column(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surfaceContainer).padding(24.dp)
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text, Modifier.padding(top = 8.dp, bottom = 24.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MainButton(stay, onDismiss, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            QuietButton(go, { onDismiss(); onGo() }, Modifier.fillMaxWidth(), height = 52.dp)
        }
    }
}

@Composable
fun Menu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = DropdownMenu(
    open, onDismiss, Modifier.padding(horizontal = 4.dp),
    shape = MaterialTheme.shapes.large, containerColor = MaterialTheme.colorScheme.surfaceBright, tonalElevation = 0.dp, content = content
)

@Composable
fun MenuItem(text: String, icon: ImageVector?, color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) = Row(
    Modifier.widthIn(min = 208.dp).clickable(null, rowTouch(), role = Role.Button, onClick = onClick).height(48.dp).padding(horizontal = 12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically
) {
    if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = color) else Spacer(Modifier.size(20.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
