package io.github.motzarello.lumino.ui.led

import androidx.compose.ui.graphics.Color
import io.github.motzarello.lumino.led.LedColor

/** Colors for the lists and the buttons of the app: the ones a person expects from the name. */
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

/** Colors shown together or in turn. */
val LedColor.palette: List<Color>
    get() = palettes.getValue(this)

/**
 * What one LED looks like in each place. The trail is behind a light blue liquid, which hides most of the red: only its
 * bubbles let the real color through. Close to the tablet, but not exact: a screen cannot show these lights.
 *
 * @param share how much of the light gets through the liquid, when it meets that of other LEDs.
 */
internal class Glow(val logo: Color, val trail: Color, val bubble: Color, val share: Float = 1f)

private val red = Glow(Color(0xFFEB2418), Color(0xFF9A1008), Color(0xFFFF2A14), 0.12f)
private val pink = Glow(Color(0xFF9364FA), Color(0xFF4C45EB), Color(0xFFFF2C9C), 0.6f)
private val orange = Glow(Color(0xFFC07A2C), Color(0xFF735E16), Color(0xFFFF5030), 0.15f)
private val azure = Glow(Color(0xFF86E8FF), Color(0xFF1FD0FF), Color(0xFFEFFAFF))
private val green = Glow(Color(0xFF0CDC98), Color(0xFF06DA68), Color(0xFF2AF0B8))
private val cyan = Glow(Color(0xFF34DAFF), Color(0xFF08C6FF), Color(0xFF6CEBFF))
private val blue = Glow(Color(0xFF1496FF), Color(0xFF1080FF), Color(0xFF3CC4FF))
private val purple = Glow(Color(0xFF8A8EFF), Color(0xFF5C80FF), Color(0xFFFF9CFF))
private val teal = Glow(Color(0xFF14CFC4), Color(0xFF06AEB0), Color(0xFF50E8D8))

/** The five LEDs of the logo, then the three of the trail. */
private val multi = mapOf(
    LedColor.MULTI_1 to listOf(red, red, teal, blue, blue, red, teal, blue),
    LedColor.MULTI_2 to listOf(pink, purple, azure, cyan, cyan, red, teal, blue),
    LedColor.MULTI_3 to listOf(orange, purple, azure, teal, green, red, blue, teal),
    LedColor.MULTI_4 to listOf(teal, azure, azure, azure, azure, orange, blue, cyan),
    LedColor.MULTI_5 to listOf(cyan, cyan, purple, orange, orange, azure, red, blue),
    LedColor.MULTI_6 to listOf(purple, azure, teal, green, green, purple, green, blue),
    LedColor.MULTI_7 to listOf(pink, purple, azure, azure, purple, red, purple, blue),
    LedColor.MULTI_8 to listOf(blue, blue, orange, green, green, azure, green, cyan),
)

private val plain = mapOf(
    LedColor.RED to red,
    LedColor.PINK to pink,
    LedColor.ORANGE to orange,
    LedColor.AZURE to azure,
    LedColor.GREEN to green,
    LedColor.CYAN to cyan,
    LedColor.BLUE to blue,
    LedColor.PURPLE to purple,
).mapValues { (_, glow) -> List(LOGO_LEDS + TRAIL_LEDS) { glow } }

/** The system shows these one at a time, each for ten seconds. */
private val randomColors = listOf(LedColor.AZURE, LedColor.GREEN, LedColor.CYAN, LedColor.BLUE, LedColor.PURPLE)
private const val RANDOM_MILLIS = 10_000L

/** The colors of the LEDs, in the order of the logo and then of the trail, at a [time] in milliseconds. */
internal fun LedColor.glows(time: Long): List<Glow> {
    val now = if (this == LedColor.RANDOM) randomColors[(time / RANDOM_MILLIS % randomColors.size).toInt()] else this
    return plain[now] ?: multi.getValue(now)
}

private val palettes: Map<LedColor, List<Color>> = LedColor.entries.associateWith { color ->
    when {
        color == LedColor.RANDOM -> randomColors.map { it.screenColor }
        color.isMulti -> multi.getValue(color).distinct().map { it.logo }
        else -> listOf(color.screenColor)
    }
}
