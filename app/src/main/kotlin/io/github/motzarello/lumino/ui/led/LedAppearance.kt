package io.github.motzarello.lumino.ui.led

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor

/** Screen colors close to those of the LEDs. Still to be compared with the tablet. */
val LedColor.screenColor: Color
    get() = when (this) {
        LedColor.RED -> Color(0xFFFF3B30)
        LedColor.PINK -> Color(0xFFFF7AB8)
        LedColor.ORANGE -> Color(0xFFFF8A5C)
        LedColor.AZURE -> Color(0xFF5CC8FF)
        LedColor.GREEN -> Color(0xFF22C983)
        LedColor.CYAN -> Color(0xFF22DBE8)
        LedColor.BLUE -> Color(0xFF2F6BFF)
        LedColor.PURPLE -> Color(0xFF8F5BFF)
        else -> palette.first()
    }

/** Colors shown together or in turn. Those of the multicolor codes are invented until seen on the tablet. */
val LedColor.palette: List<Color>
    get() = when {
        this == LedColor.RANDOM -> randomColors
        isMulti -> List(4) { multiColors[(ordinal * 3 + it * 2) % multiColors.size] }
        else -> listOf(screenColor)
    }

private val randomColors =
    listOf(LedColor.AZURE, LedColor.GREEN, LedColor.CYAN, LedColor.BLUE, LedColor.PURPLE).map { it.screenColor }
private val multiColors =
    listOf(LedColor.RED, LedColor.ORANGE, LedColor.GREEN, LedColor.CYAN, LedColor.BLUE, LedColor.PURPLE, LedColor.PINK)
        .map { it.screenColor }

/** @param position 0 at the start of the zone, 1 at the end. @param time from 0 to 1, for Random. */
fun LedColor.colorAt(position: Float, time: Float): Color {
    val colors = palette
    if (colors.size == 1) return colors.first()
    val point = if (this == LedColor.RANDOM) time * colors.size else position * (colors.size - 1)
    val index = floor(point).toInt()
    return lerp(colors[index % colors.size], colors[(index + 1) % colors.size], point - index)
}

/** Length of one cycle of the preview. Flashes stay below 3 per second, for safety. */
val LedEffect.cycleMillis: Int
    get() = when (this) {
        LedEffect.STEADY -> 1000
        LedEffect.BREATHE -> 3200
        LedEffect.FLASH -> 1400
        LedEffect.FLOW -> 2200
        LedEffect.WAVE -> 2600
        LedEffect.ECHO -> 2400
        LedEffect.JUMP -> 2400
        LedEffect.STROBE -> 1600
        LedEffect.MECHA -> 2800
    }

/**
 * Brightness from 0 to 1. An imitation of the real effects, still to be compared with the tablet.
 * At time 1 every effect is clearly lit: it is the still image shown when animations are off.
 */
fun LedEffect.brightness(position: Float, time: Float): Float {
    fun wave(x: Float) = 0.5f + 0.5f * cos(2 * PI.toFloat() * x)
    fun distance(a: Float, b: Float) = abs(a - b).let { minOf(it, 1 - it) }
    return when (this) {
        LedEffect.STEADY -> 1f
        LedEffect.BREATHE -> 0.12f + 0.88f * wave(time)
        LedEffect.FLASH -> if (time in 0.08f..0.5f) 0.1f else 1f
        LedEffect.FLOW -> 0.35f + 0.65f * (1 - distance(position, time % 1f) / 0.18f).coerceIn(0f, 1f)
        LedEffect.WAVE -> 0.15f + 0.85f * wave(position * 1.5f - time)
        LedEffect.ECHO -> maxOf(wave(time), 0.6f * wave((time - 0.3f)).let { if (time in 0.15f..0.55f) it else 0f }, 0.12f)
        LedEffect.JUMP -> if (floor(position * 4).toInt() % 4 == floor(time * 8).toInt() % 4 || time >= 1f) 1f else 0.18f
        LedEffect.STROBE -> if ((time * 4) % 1f < 0.4f) 1f else 0.08f
        LedEffect.MECHA -> if (position <= (time * 1.6f).coerceAtMost(1f)) 1f - 0.5f * wave(position * 6) * (1 - time) else 0.12f
    }
}
