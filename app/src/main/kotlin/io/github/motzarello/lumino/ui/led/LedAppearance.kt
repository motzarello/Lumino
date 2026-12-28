package io.github.motzarello.lumino.ui.led

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow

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

private val plainColors = LedColor.entries.filter { it != LedColor.RANDOM && !it.isMulti }.associateWith { listOf(it.screenColor) }
private val randomColors =
    listOf(LedColor.AZURE, LedColor.GREEN, LedColor.CYAN, LedColor.BLUE, LedColor.PURPLE).map { it.screenColor }
private val multiColors =
    listOf(LedColor.RED, LedColor.ORANGE, LedColor.GREEN, LedColor.CYAN, LedColor.BLUE, LedColor.PURPLE, LedColor.PINK)
        .map { it.screenColor }
private val multiPalettes = LedColor.entries.filter { it.isMulti }.associateWith { color ->
    List(4) { multiColors[(color.ordinal * 3 + it * 2) % multiColors.size] }
}

/** Colors shown together or in turn. Those of the multicolor codes are invented until seen on the tablet. */
val LedColor.palette: List<Color>
    get() = if (this == LedColor.RANDOM) randomColors else multiPalettes[this] ?: plainColors.getValue(this)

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
        LedEffect.BREATHE -> 4000
        LedEffect.FLASH -> 1600
        LedEffect.FLOW -> 2800
        LedEffect.WAVE -> 3200
        LedEffect.ECHO -> 3000
        LedEffect.JUMP -> 2800
        LedEffect.STROBE -> 1000
        LedEffect.MECHA -> 3600
    }

private fun smoothStep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** From 0 to 1 and back, without corners. */
private fun swing(x: Float) = 0.5f + 0.5f * cos(2 * PI.toFloat() * x)

/** Distance between two moments of a cycle that repeats. */
private fun apart(a: Float, b: Float) = abs(a - b).mod(1f).let { minOf(it, 1 - it) }

/**
 * Brightness from 0 to 1. An imitation of the real effects, still to be compared with the tablet.
 * Every cycle ends as it starts, so that the repeat is not seen, and at time 0 every effect is lit: that is the still
 * image shown when animations are off.
 */
fun LedEffect.brightness(position: Float, time: Float): Float = when (this) {
    LedEffect.STEADY -> 1f
    LedEffect.BREATHE -> 0.08f + 0.92f * swing(time).pow(1.4f)
    LedEffect.FLASH -> 0.08f + 0.92f * (1 - smoothStep(0.2f, 0.32f, apart(time, 0f)))
    LedEffect.FLOW -> {
        // A bright head with a long tail behind.
        val behind = (time - position).mod(1f)
        0.14f + 0.86f * maxOf(exp(-behind * 4.5f), smoothStep(0.94f, 1f, behind))
    }
    LedEffect.WAVE -> 0.14f + 0.86f * swing(position - time)
    LedEffect.ECHO -> {
        // From the middle outwards, then again, weaker.
        val late = time - abs(position - 0.5f) * 0.5f
        val first = 1 - smoothStep(0f, 0.2f, apart(late, 0f))
        val second = 1 - smoothStep(0f, 0.2f, apart(late, 0.32f))
        0.12f + 0.88f * maxOf(first, 0.5f * second)
    }
    LedEffect.JUMP -> {
        val block = floor(position.coerceAtMost(0.999f) * 4) / 4
        0.12f + 0.88f * (1 - smoothStep(0.1f, 0.18f, apart(time, block)))
    }
    LedEffect.STROBE -> 0.06f + 0.94f * (1 - smoothStep(0.1f, 0.2f, apart(time * 2, 0f)))
    LedEffect.MECHA -> {
        // Fills from the start, stays lit, then goes out all together.
        val moment = (time + 0.6f).mod(1f)
        val filled = 1 - smoothStep(-0.12f, 0f, position - moment / 0.5f * 1.12f)
        0.1f + 0.9f * filled * (1 - smoothStep(0.76f, 0.98f, moment))
    }
}
