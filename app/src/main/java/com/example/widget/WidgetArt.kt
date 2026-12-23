package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.ClockFace
import com.example.data.local.Look
import com.example.ui.components.Dates
import com.example.ui.components.clearOf
import com.example.ui.components.dayTurn
import com.example.ui.components.hourOfDay
import com.example.ui.components.reach
import com.example.ui.theme.colors
import com.example.ui.theme.hand
import com.example.ui.theme.tint
import com.example.ui.theme.turned
import com.example.ui.theme.unlit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A look as a widget wears it, on the wallpaper itself if [bare]. One whose colours never rest goes round them once a day. */
class WidgetColors(look: Look, dark: Boolean, private val now: Long, bare: Boolean) {
    private val tint = look.tint(dark)
    private val scheme = look.colors(dark)
    private fun turned(color: androidx.compose.ui.graphics.Color) = (if (tint?.turning == true) color.turned(hourOfDay(now) * 15) else color).toArgb()

    val ground = turned(if (tint == null) scheme.surfaceContainerLow else scheme.background)
    val lights = tint?.lights.orEmpty().map(::turned)
    val ink = scheme.onBackground.toArgb()
    // Without a ground only the full colour of the text is sure to be seen.
    val muted = if (bare) ColorUtils.setAlphaComponent(ink, 225) else scheme.onSurfaceVariant.toArgb()
    val unlit = if (bare) ColorUtils.setAlphaComponent(ink, 110) else scheme.unlit.toArgb()
    val accent = scheme.hand.toArgb()
    val onPlate = scheme.onPrimary.toArgb()
}

/** What a widget cannot build from views of its own: it can load neither the app's fonts nor its canvas. */
internal object WidgetArt {
    /** Twenty minutes each: ten, as in the app, would run together at this size. */
    private const val TICKS = 72
    private const val DAY = 86_400_000f

    /** Where the lights of the pages stand still, in parts of the width and height. */
    private val SPOTS = listOf(.95f to .1f, .3f to 1f, .55f to -.1f, .02f to .5f)

    /** A ground with its lights. It is one soft blur, so few pixels do unless a [corner] is cut out of it. */
    fun ground(width: Int, height: Int, corner: Float, colors: WidgetColors): Bitmap {
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(colors.ground)
        colors.lights.zip(SPOTS).forEach { (light, spot) ->
            fun shade(alpha: Float) = ColorUtils.setAlphaComponent(light, (alpha * 255).toInt())
            // The same fall as on the pages.
            paint.shader = RadialGradient(
                spot.first * width, spot.second * height, maxOf(width, height) * .62f,
                intArrayOf(shade(1f), shade(.8f), shade(.33f), shade(.08f), shade(0f)), floatArrayOf(0f, .3f, .6f, .82f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawPaint(paint)
        }
        if (corner > 0f) {
            val shape = createBitmap(width, height)
            Canvas(shape).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.drawBitmap(shape, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        }
        return bitmap
    }

    private class Dial(val side: Int) {
        val bitmap = createBitmap(side, side)
        val canvas = Canvas(bitmap)
        val unit = side / 160f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun x(turn: Float, reach: Float) = side / 2f + cos((turn - .25f) * 2 * PI.toFloat()) * reach * unit
        fun y(turn: Float, reach: Float) = side / 2f + sin((turn - .25f) * 2 * PI.toFloat()) * reach * unit

        fun line(turn: Float, outer: Float, inner: Float, width: Float, color: Int, round: Boolean = true) {
            paint.color = color
            paint.strokeWidth = width * unit
            paint.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
            canvas.drawLine(x(turn, outer), y(turn, outer), x(turn, inner), y(turn, inner), paint)
        }

        fun dot(turn: Float, reach: Float, radius: Float, color: Int) {
            paint.color = color
            canvas.drawCircle(x(turn, reach), y(turn, reach), radius * unit, paint)
        }

        fun text(text: String, below: Float, size: Float, face: Typeface?, color: Int, spacing: Float = 0f) {
            paint.color = color
            paint.typeface = face
            paint.textSize = size * unit
            paint.textAlign = Paint.Align.CENTER
            paint.letterSpacing = spacing
            canvas.drawText(text, side / 2f, side / 2f + below * unit, paint)
        }
    }

    private fun faded(color: Int, by: Float) = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * by).toInt())

    /** The app's own ring and digits, in the [face] chosen for its clocks. */
    fun dial(context: Context, side: Int, now: Long, next: Long?, face: ClockFace, colors: WidgetColors): Bitmap = Dial(side).run {
        val start = dayTurn(hourOfDay(now))
        val span = if (next == null) 0f else ((next - now) / DAY).coerceAtMost(1f)
        val end = start + span
        if (face == ClockFace.ARC) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 7 * unit
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = colors.unlit
            canvas.drawCircle(side / 2f, side / 2f, 67 * unit, paint)
            paint.color = colors.ink
            val edge = side / 2f - 67 * unit
            if (next != null) canvas.drawArc(edge, edge, side - edge, side - edge, start * 360 - 90, span * 360, false, paint)
            paint.style = Paint.Style.FILL
            if (next != null) dot(end, 67f, 7.5f, colors.accent)
        } else {
            val marks = when (face) {
                ClockFace.DOTS -> 48
                ClockFace.RAYS -> TICKS / 2
                else -> TICKS
            }
            repeat(marks) { i ->
                val turn = i / marks.toFloat()
                val behind = (turn - start).mod(1f)
                val on = behind <= span
                val color = faded(if (on) colors.ink else colors.unlit, if (next == null) 1f else clearOf(behind - span, marks))
                val outer = 70f * if (face == ClockFace.SQUARE) .94f * face.reach(turn) else 1f
                when (face) {
                    ClockFace.DOTS -> dot(turn, 66f, if (on) 2.6f else 1.9f, color)
                    ClockFace.RAYS -> line(turn, 69f, if (i % 2 == 0) 57f else 62f, 3.4f, color)
                    else -> line(turn, outer, outer - 9f, 2f, color, round = false)
                }
            }
            val outer = 71f * if (face == ClockFace.SQUARE) .94f * face.reach(end) else 1f
            if (next != null) if (face == ClockFace.DOTS) dot(end, 66f, 6f, colors.accent) else line(end, outer, outer - 17f, 4f, colors.accent)
        }
        val words = ResourcesCompat.getFont(context, R.font.fajr_medium)
        if (next == null) {
            text("لا منبه", 6f, 16f, words, colors.ink)
        } else {
            text(AlarmScheduler.formatTime12Hour(next).first, 8f, 35f, ResourcesCompat.getFont(context, R.font.clock_semibold), colors.ink, -.03f)
            text((if (hourOfDay(next) < 12f) "صباح " else "مساء ") + Dates.weekday(next), 28f, 13f, words, colors.muted)
        }
        bitmap
    }

    /** The plate behind the two hands, with the third hand that points at the alarm. */
    fun clockPlate(context: Context, side: Int, next: Long?, colors: WidgetColors): Bitmap = Dial(side).run {
        repeat(60) { i ->
            val full = i % 5 == 0
            line(i / 60f, 75f, if (full) 64f else 69f, if (full) 3f else 2f, if (full) colors.ink else colors.unlit, round = false)
        }
        val digits = ResourcesCompat.getFont(context, R.font.clock_semibold)
        (1..12).forEach { n ->
            val middle = y(n / 12f, 53f) / unit - 80f
            canvas.save()
            canvas.translate(x(n / 12f, 53f) - side / 2f, 0f)
            text(n.toString(), middle + 4.6f, 13f, digits, colors.ink)
            canvas.restore()
        }
        if (next != null) {
            val turn = hourOfDay(next) / 12
            line(turn, 40f, -9f, 3f, colors.accent)
        }
        bitmap
    }

    fun hourHand(side: Int, colors: WidgetColors): Bitmap = Dial(side).run { line(0f, 34f, 0f, 7f, colors.ink); bitmap }

    fun minuteHand(side: Int, next: Long?, colors: WidgetColors): Bitmap = Dial(side).run {
        line(0f, 60f, -9f, 4f, colors.ink)
        dot(0f, 0f, 6f, colors.ink)
        dot(0f, 0f, 2.6f, if (next == null) colors.ground else colors.accent)
        bitmap
    }

    /** The ticks in a line, from right to left: how much of the time from one Fajr to the next is over. */
    fun line(width: Int, height: Int, tick: Float, passed: Float, colors: WidgetColors): Bitmap {
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = tick }
        val count = (width / (tick * 3.5f)).toInt()
        val here = (passed * count).toInt().coerceIn(0, count - 1)
        repeat(count) { i ->
            val x = width - (i + .5f) * width / count
            paint.color = if (i < here) colors.ink else if (i == here) colors.accent else colors.unlit
            val inset = if (i == here) tick / 2 else height * .2f
            paint.strokeWidth = if (i == here) tick * 1.8f else tick
            paint.strokeCap = if (i == here) Paint.Cap.ROUND else Paint.Cap.BUTT
            canvas.drawLine(x, inset + tick / 2, x, height - inset - tick / 2, paint)
        }
        return bitmap
    }
}
