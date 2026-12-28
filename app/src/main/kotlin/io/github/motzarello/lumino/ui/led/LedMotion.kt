package io.github.motzarello.lumino.ui.led

import io.github.motzarello.lumino.led.LedEffect
import kotlin.math.abs
import kotlin.math.pow

/*
 * How the LEDs of the tablet move. The times and the levels come from a video of every effect. The logo has five LEDs
 * and the trail three, all near the start of the line: the liquid carries their light through the rings of the coil.
 */

internal const val LOGO_LEDS = 5
internal const val TRAIL_LEDS = 3

/** One LED: its level, from 0 to 1, at a time in milliseconds from the start of the cycle. */
private typealias Level = (Float) -> Float

/** One zone. The logo and the trail repeat on their own, often with different lengths. */
internal class Cycle(val millis: Float, private val leds: List<Level>) {
    fun level(led: Int, time: Float): Float = leds[led](time.mod(millis)).coerceIn(0f, 1f)
}

/** @param still a moment with a lot of light: the image shown when animations are off. */
internal class Motion(val logo: Cycle, val trail: Cycle, val still: Float)

/** Straight lines between points, given as time and level. Before the first and after the last the LED is off. */
private fun line(vararg points: Float): Level = { time ->
    var level = 0f
    for (i in 0 until points.size - 2 step 2) {
        val from = points[i]
        val to = points[i + 2]
        if (time >= from && time < to) level = points[i + 1] + (points[i + 3] - points[i + 1]) * (time - from) / (to - from)
    }
    level
}

/** A light that passes at each of the [peaks]: it fades in and out over [reach], and stays full for a while. */
private fun pass(reach: Float, full: Float, vararg peaks: Float): Level = { time ->
    peaks.maxOf { ((reach - abs(time - it)) / (reach - full)).coerceIn(0f, 1f) }
}

/** On only in the turn number [turn], with no fading. */
private fun step(turn: Int, length: Float): Level = { time -> if (time >= turn * length && time < (turn + 1) * length) 1f else 0f }

/** Groups of three quick flashes. */
private fun flashes(start: Float, groups: Int): Level = { time ->
    val inside = time - start
    val group = (inside / STROBE_GROUP).toInt()
    val flash = inside - group * STROBE_GROUP
    if (inside >= 0 && group < groups && flash < 3 * STROBE_FLASH && flash % STROBE_FLASH < STROBE_ON) 1f else 0f
}

private const val STROBE_GROUP = 579f
private const val STROBE_FLASH = 128f
private const val STROBE_ON = 88f

private fun both(a: Level, b: Level): Level = { maxOf(a(it), b(it)) }

private fun together(millis: Float, still: Float, level: Level) =
    Motion(Cycle(millis, List(LOGO_LEDS) { level }), Cycle(millis, List(TRAIL_LEDS) { level }), still)

private val steady = together(1000f, 0f) { 1f }

private val breathe = together(
    3180f, 1200f,
    line(
        0f, 0f, 80f, 0.08f, 200f, 0.34f, 300f, 0.5f, 440f, 0.7f, 600f, 0.87f, 720f, 0.95f, 900f, 0.98f, 1800f, 0.97f,
        1930f, 0.86f, 2070f, 0.76f, 2230f, 0.57f, 2350f, 0.4f, 2440f, 0.2f, 2510f, 0f,
    ),
)

private val flash = together(
    1053f, 560f,
    line(
        60f, 0f, 110f, 0.17f, 160f, 0.37f, 200f, 0.48f, 290f, 0.7f, 380f, 0.84f, 470f, 0.95f, 520f, 1f, 640f, 1f,
        700f, 0.95f, 780f, 0.84f, 870f, 0.73f, 940f, 0.62f, 990f, 0.5f, 1030f, 0.25f, 1053f, 0f,
    ),
)

/** From the first LED to the last, and back. */
private val flow = Motion(
    logo = Cycle(2969f, List(LOGO_LEDS) { pass(240f, 45f, 440f + 230f * it, 2760f - 230f * it) }),
    trail = Cycle(2599f, List(TRAIL_LEDS) { pass(260f, 75f, 620f + 295f * it, 2400f - 300f * it) }),
    still = 900f,
)

/** From the middle outwards. At the end of the cycle everything goes out at once. */
private val wave: Motion = run {
    val middle = line(0f, 0f, 130f, 0.28f, 280f, 0.65f, 430f, 0.92f, 500f, 0.95f, 690f, 0.9f, 790f, 0.67f, 840f, 0.47f, 920f, 0f)
    val near = line(
        300f, 0f, 430f, 0.25f, 510f, 0.37f, 690f, 0.4f, 790f, 0.6f, 890f, 0.8f, 1000f, 0.88f, 1150f, 0.9f,
        1250f, 0.82f, 1350f, 0.6f, 1430f, 0.35f, 1510f, 0.1f, 1580f, 0f,
    )
    val far = line(880f, 0f, 950f, 0.3f, 1020f, 0.42f, 1200f, 0.46f, 1300f, 0.52f, 1400f, 0.72f, 1500f, 0.9f, 1610f, 1f, 1632f, 1f)
    val trailMiddle = line(0f, 0f, 110f, 0.17f, 200f, 0.43f, 290f, 0.69f, 390f, 0.92f, 500f, 0.98f, 720f, 0.98f, 800f, 0.82f, 850f, 0.5f, 910f, 0f)
    val trailSide = line(750f, 0f, 850f, 0.45f, 940f, 0.78f, 1020f, 0.9f, 1089f, 0.94f)
    Motion(Cycle(1632f, listOf(far, near, middle, near, far)), Cycle(1089f, listOf(trailSide, trailMiddle, trailSide)), still = 1000f)
}

/** Outwards from the middle, then back. */
private val echo: Motion = run {
    val middle = line(
        0f, 0.15f, 75f, 0.4f, 170f, 0.74f, 270f, 0.98f, 330f, 0.96f, 420f, 0.72f, 480f, 0.3f, 510f, 0f, 1570f, 0f,
        1640f, 0.6f, 1690f, 0.84f, 1764f, 0.97f,
    )
    val near = line(
        150f, 0f, 270f, 0.25f, 370f, 0.36f, 470f, 0.7f, 560f, 0.9f, 660f, 0.85f, 710f, 0.65f, 760f, 0.4f, 820f, 0f,
        1180f, 0f, 1290f, 0.3f, 1370f, 0.65f, 1470f, 0.84f, 1570f, 0.87f, 1620f, 0.78f, 1670f, 0.57f, 1764f, 0.3f,
    )
    val far = line(
        460f, 0f, 510f, 0.25f, 560f, 0.4f, 660f, 0.5f, 760f, 0.78f, 870f, 0.98f, 882f, 0.98f, 883f, 0.1f, 930f, 0.35f,
        1030f, 0.77f, 1130f, 0.97f, 1200f, 1f, 1270f, 0.92f, 1370f, 0.62f, 1470f, 0.5f, 1530f, 0.4f, 1600f, 0f,
    )
    val trailMiddle = line(
        0f, 0f, 110f, 0.2f, 200f, 0.67f, 290f, 0.98f, 430f, 0.95f, 480f, 0.65f, 520f, 0.15f, 550f, 0f,
        1010f, 0f, 1060f, 0.3f, 1110f, 0.75f, 1176f, 0.95f,
    )
    val trailSide = line(
        400f, 0f, 470f, 0.4f, 540f, 0.8f, 614f, 0.94f, 615f, 0.1f, 700f, 0.3f, 800f, 0.75f, 890f, 0.95f, 950f, 0.85f,
        1010f, 0.3f, 1050f, 0f,
    )
    Motion(Cycle(1764f, listOf(far, near, middle, near, far)), Cycle(1176f, listOf(trailSide, trailMiddle, trailSide)), still = 540f)
}

/** One LED at a time, skipping the next one: 1, 3, 5, 2, 4 on the logo and 1, 3, 2 on the trail. */
private val jump = Motion(
    logo = Cycle(5 * 271.5f, listOf(0, 3, 1, 4, 2).map { step(it, 271.5f) }),
    trail = Cycle(3 * 272f, listOf(0, 2, 1).map { step(it, 272f) }),
    still = 0f,
)

private val strobe = together(STROBE_GROUP, 0f, flashes(0f, 1))

/** Flow once, then three groups of flashes. */
private val mecha = Motion(
    logo = Cycle(4712f, List(LOGO_LEDS) { both(pass(240f, 60f, 500f + 225f * it, 2755f - 225f * it), flashes(2990f, 3)) }),
    trail = Cycle(4712f, List(TRAIL_LEDS) { both(pass(280f, 90f, 800f + 325f * it, 2800f - 355f * it), flashes(3060f, 3)) }),
    still = 1050f,
)

internal val LedEffect.motion: Motion
    get() = when (this) {
        LedEffect.STEADY -> steady
        LedEffect.BREATHE -> breathe
        LedEffect.FLASH -> flash
        LedEffect.FLOW -> flow
        LedEffect.WAVE -> wave
        LedEffect.ECHO -> echo
        LedEffect.JUMP -> jump
        LedEffect.STROBE -> strobe
        LedEffect.MECHA -> mecha
    }

/** How much of each LED reaches each letter: the first list is the first LED. */
private val logoReach = listOf(
    floatArrayOf(0.94f, 0.93f, 0.65f, 0.41f, 0.24f, 0.24f, 0.2f, 0.19f),
    floatArrayOf(0.61f, 0.91f, 0.91f, 0.75f, 0.37f, 0.29f, 0.26f, 0.23f),
    floatArrayOf(0.28f, 0.48f, 0.75f, 0.95f, 0.77f, 0.57f, 0.47f, 0.32f),
    floatArrayOf(0.17f, 0.23f, 0.33f, 0.74f, 0.89f, 0.9f, 0.82f, 0.58f),
    floatArrayOf(0.14f, 0.19f, 0.22f, 0.4f, 0.6f, 0.9f, 0.96f, 0.97f),
)

/** The same for the trail, from its start. After these points each LED lights the whole coil alike. */
private const val COIL_REACH = 0.83f
private val trailReach = listOf(
    floatArrayOf(0.84f, 0.86f, 0.86f, 0.87f, 0.88f, 0.89f, 0.87f, 0.68f, 0.62f, 0.62f, 0.6f, 0.58f, 0.58f, 0.7f, 0.78f, 0.81f),
    floatArrayOf(0.8f, 0.74f, 0.64f, 0.66f, 0.71f, 0.84f, 0.89f, 0.85f, 0.83f, 0.82f, 0.79f, 0.68f, 0.62f, 0.7f, 0.79f, 0.82f),
    floatArrayOf(0.6f, 0.5f, 0.43f, 0.42f, 0.42f, 0.44f, 0.49f, 0.56f, 0.67f, 0.8f, 0.9f, 0.93f, 0.92f, 0.9f, 0.87f, 0.84f),
)

/** The short mark at the end is lit mostly by the last LED. */
private val markReach = floatArrayOf(0.5f, 0.78f, 0.91f)

private const val GAMMA = 2.2f

/** From what an eye sees to the amount of light, which can be added up. */
internal fun toLight(seen: Float) = seen.pow(GAMMA)
internal fun toSeen(light: Float) = light.coerceIn(0f, 1f).pow(1 / GAMMA)

internal val logoLight = logoReach.map { reach -> FloatArray(reach.size) { toLight(reach[it]) } }
internal fun trailLight(points: Int) = trailReach.mapIndexed { led, reach ->
    FloatArray(points) { toLight(if (it == points - 1) markReach[led] else reach.getOrElse(it) { COIL_REACH }) }
}
