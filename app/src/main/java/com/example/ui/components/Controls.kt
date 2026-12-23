package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Give
import com.example.ui.theme.Settle
import kotlin.math.roundToInt

@Composable
fun Modifier.tap(
    shape: Shape = RectangleShape,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    label: String? = null,
    onClick: () -> Unit
): Modifier = clickable(null, Give(shape, MaterialTheme.colorScheme.primary), enabled, label, role, onClick = onClick)
    .clip(shape)

/** The main action of a screen, solid in the text colour. There is one per screen. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, height: Dp = 52.dp) =
    Plate(text, onClick, modifier, icon, true, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, height)

@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 44.dp
) = Plate(
    text, onClick, modifier, icon, enabled,
    MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface, height
)

@Composable
private fun Plate(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: ImageVector?,
    enabled: Boolean,
    container: Color,
    content: Color,
    height: Dp
) {
    Row(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else .45f }
            .tap(MaterialTheme.shapes.medium, enabled, onClick = onClick)
            .background(container)
            .defaultMinSize(minHeight = height)
            .padding(horizontal = if (height < 52.dp) 16.dp else 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = content)
        val style = if (height < 52.dp) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
        Text(text, style = style, color = content, textAlign = TextAlign.Center)
    }
}

@Composable
fun IconAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground
) {
    Box(modifier.size(48.dp).tap(MaterialTheme.shapes.medium, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(24.dp), tint = tint)
    }
}

/** On, it is a solid plate like every other chosen thing. Without [onChange] it only shows, for a line that switches as a whole. */
@Composable
fun Toggle(checked: Boolean, onChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, label: String? = null) {
    val colors = MaterialTheme.colorScheme
    val on by animateFloatAsState(if (checked) 1f else 0f, tween(280, easing = Settle), label = "toggle")
    val track by animateColorAsState(if (checked) colors.primary else colors.surfaceContainerHigh, tween(200), label = "track")
    val thumb by animateColorAsState(if (checked) colors.onPrimary else colors.outline, tween(200), label = "thumb")
    val ring = colors.outline
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier
            .then(if (onChange == null) Modifier else Modifier.toggleable(checked, null, Give(CircleShape, colors.primary), role = Role.Switch, onValueChange = onChange))
            .semantics { if (label != null) contentDescription = label }
            .size(width = 52.dp, height = 48.dp)
            .drawBehind {
                val tall = 30.dp.toPx()
                val top = (size.height - tall) / 2
                drawRoundRect(track, Offset(0f, top), Size(size.width, tall), CornerRadius(tall / 2))
                // Off, the track is close to the page's own colour; the ring keeps it visible.
                val line = 1.5f.dp.toPx()
                drawRoundRect(
                    ring, Offset(line / 2, top + line / 2), Size(size.width - line, tall - line), CornerRadius((tall - line) / 2),
                    Stroke(line), alpha = .6f * (1f - on)
                )
                val travel = size.width - tall
                val x = tall / 2 + travel * if (rtl) 1f - on else on
                drawCircle(thumb, (8 + 3 * on).dp.toPx(), Offset(x, size.height / 2))
            }
    )
}

/** One choice out of a few, with a plate that slides to the chosen one. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: (T) -> String
) {
    val colors = MaterialTheme.colorScheme
    val index = options.indexOf(selected)
    val at by animateFloatAsState(index.coerceAtLeast(0).toFloat(), tween(300, easing = Settle), label = "segment")
    // Nothing is marked while the value is none of the options.
    val marked by animateFloatAsState(if (index < 0) 0f else 1f, tween(180), label = "marked")
    BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh).padding(4.dp)
    ) {
        val width = maxWidth / options.size
        Box(
            Modifier
                .offset { IntOffset((width.toPx() * at).roundToInt(), 0) }
                .graphicsLayer { alpha = marked }
                .width(width)
                .fillMaxHeight()
                .clip(MaterialTheme.shapes.small)
                .background(colors.primary)
        )
        Row {
            options.forEach { option ->
                val chosen = option == selected
                val color by animateColorAsState(if (chosen) colors.onPrimary else colors.onSurfaceVariant, tween(180), label = "text")
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(chosen, null, Give(MaterialTheme.shapes.small, colors.primary), role = Role.RadioButton) { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(title(option), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
                }
            }
        }
    }
}

/** A choice among many: plain text until it is picked. */
@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val container by animateColorAsState(if (selected) colors.primary else colors.primary.copy(alpha = 0f), tween(180), label = "chip")
    val content by animateColorAsState(if (selected) colors.onPrimary else colors.onSurfaceVariant, tween(180), label = "chip_text")
    Row(
        modifier
            .selectable(selected, null, Give(shape, colors.primary), role = Role.RadioButton, onClick = onClick)
            .clip(shape)
            .background(container)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = content)
        Text(text, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Digits that roll when they change. Reads left to right, and to a screen reader as one value. */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, description: String = text) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.clearAndSetSemantics { contentDescription = description }) {
            text.forEachIndexed { i, char ->
                // Counted from the end, so 9:59 turning into 10:00 rolls the digits people expect.
                key(text.length - i) {
                    AnimatedContent(
                        char,
                        transitionSpec = {
                            (slideInVertically(tween(420, easing = Settle)) { it / 2 } + fadeIn(tween(260, 60))) togetherWith
                                (slideOutVertically(tween(420, easing = Settle)) { -it / 2 } + fadeOut(tween(160)))
                        },
                        label = "digit"
                    ) { Text(it.toString(), style = style, color = color, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}
