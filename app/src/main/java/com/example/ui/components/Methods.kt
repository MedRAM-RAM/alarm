package com.example.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.Modifier
import com.example.data.local.DismissMethod
import com.example.ui.icons.Icons

val DismissMethod.icon: ImageVector
    get() = when (this) {
        DismissMethod.WORD -> Icons.Keyboard
        DismissMethod.MATH -> Icons.Calculator
        DismissMethod.PATTERN -> Icons.Grid
        DismissMethod.STARS -> Icons.Star
        DismissMethod.PAIRS -> Icons.Pairs
        DismissMethod.DIGITS -> Icons.Hash
        DismissMethod.SHAPES -> Icons.Shapes
        DismissMethod.SHAKE -> Icons.Shake
        DismissMethod.TAP -> Icons.Tap
        DismissMethod.SLIDE -> Icons.Slide
    }

/** Knows where an element is on screen when it is tapped, so a page can open out of it. */
class Spot {
    internal var at: LayoutCoordinates? = null
    val bounds: Rect get() = at?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
}

fun Modifier.spot(spot: Spot): Modifier = onPlaced { spot.at = it }
