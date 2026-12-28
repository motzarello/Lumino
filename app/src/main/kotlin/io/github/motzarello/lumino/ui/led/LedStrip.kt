package io.github.motzarello.lumino.ui.led

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone

/** Part of the back of the tablet shown, in the units of the drawing. */
private const val VIEW_LEFT = 6f
private const val VIEW_WIDTH = 800f
private const val VIEW_TOP = 6f
private const val VIEW_HEIGHT = 170f

private const val LETTERS = "REDMAGIC"
private val unlit = Color(0xFF34424C)
private val panelColor = Color(0xFF17191C)

/** Widths of the light around the trail, from the outside in, and how much of its color each has. */
private val glow = listOf(30f to 0.10f, 23f to 0.20f, 16f to 0.34f)

/**
 * The LED strip of the REDMAGIC Astra 2, seen from behind with the tablet in landscape.
 * The lettering is the "logo" zone, the line and its coil are the "trail".
 */
@Composable
fun LedStrip(look: LedState, description: String, modifier: Modifier = Modifier) {
    val code = (look as? LedState.On)?.code
    val effect = code?.effect ?: LedEffect.STEADY
    val transition = rememberInfiniteTransition(label = "leds")
    val time by key(effect) {
        transition.animateFloat(
            0f, 1f, infiniteRepeatable(tween(effect.cycleMillis, easing = LinearEasing)), label = "effect",
        )
    }
    val slowTime by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "random",
    )
    val plain by animateColorAsState(
        code?.color?.screenColor ?: unlit, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "color",
    )
    val measurer = rememberTextMeasurer()
    val trail = remember { trailPoints() }

    Canvas(
        modifier
            .aspectRatio(VIEW_WIDTH / VIEW_HEIGHT)
            .clipToBounds()
            .semantics { contentDescription = description },
    ) {
        val scale = size.width / VIEW_WIDTH
        withTransform({
            scale(scale, scale, Offset.Zero)
            translate(-VIEW_LEFT, -VIEW_TOP)
        }) {
            drawTablet()
            fun light(position: Float, zone: LedZone): Light {
                if (code == null || (code.zone != LedZone.BOTH && code.zone != zone)) return Light(unlit, 0f)
                val full = if (code.color.palette.size == 1) plain else code.color.colorAt(position, slowTime)
                return Light(full, effect.brightness(position, time))
            }
            drawTrail(trail) { light(it, LedZone.TRAIL) }
            drawLetters(measurer, scale) { light(it, LedZone.LOGO).seen }
        }
    }
}

private class Light(val color: Color, val brightness: Float) {
    val seen get() = lerp(unlit, color, brightness)
}

/** Points measured on a photo of the tablet in portrait, turned to landscape. */
private fun portrait(x: Float, y: Float) = Offset(1000f - y, x)

private fun portraitPath(vararg points: Float) = Path().apply {
    points.toList().chunked(2).forEachIndexed { index, (x, y) ->
        val point = portrait(x, y)
        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
}

/** Short pieces from the lettering to the camera, so that each can have its own brightness. */
private fun trailPoints(): List<List<Offset>> = listOf(
    portraitPath(66f, 672f, 66f, 434f, 118f, 382f),
    portraitPath(
        118f, 358f, 110f, 346f, 74f, 382f, 66f, 362f, 118f, 312f, 108f, 298f,
        72f, 334f, 66f, 316f, 118f, 266f, 108f, 252f, 68f, 292f,
    ),
    portraitPath(77f, 251f, 66f, 238f),
).map { path ->
    val measure = PathMeasure().apply { setPath(path, false) }
    val steps = (measure.length / 5f).toInt().coerceAtLeast(2)
    List(steps + 1) { measure.getPosition(measure.length * it / steps) }
}

private fun DrawScope.drawTrail(lines: List<List<Offset>>, lightAt: (Float) -> Light) {
    val total = lines.sumOf { it.size - 1 }
    val lights = List(total) { lightAt(it / total.toFloat()) }
    // Opaque colors: the pieces overlap, and transparent ones would show every joint.
    fun draw(width: Float, color: (Light) -> Color?) {
        var done = 0
        for (line in lines) for (index in 0 until line.size - 1) {
            val seen = color(lights[done++]) ?: continue
            drawLine(seen, line[index], line[index + 1], width, StrokeCap.Round)
        }
    }
    for ((width, strength) in glow) {
        draw(width) { if (it.brightness < 0.02f) null else lerp(panelColor, it.color, strength * it.brightness) }
    }
    draw(9f) { it.seen }
}

private fun DrawScope.drawLetters(measurer: TextMeasurer, scale: Float, colorAt: (Float) -> Color) {
    // The canvas is already scaled: undo density and font size settings, so the drawing stays the same.
    val style = TextStyle(fontSize = (33f / density / fontScale).sp(), fontWeight = FontWeight.Medium)
    LETTERS.forEachIndexed { index, letter ->
        val layout = measurer.measure(letter.toString(), style)
        val center = 74f + index * 28f
        drawText(
            layout,
            color = colorAt(index / (LETTERS.length - 1f)),
            topLeft = Offset(center - layout.size.width / 2f, 64f - layout.size.height / 2f),
        )
    }
}

private fun Float.sp() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Sp)

private fun DrawScope.drawTablet() {
    fun box(color: Color, x: Float, y: Float, width: Float, height: Float, radius: Float) =
        drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(radius))
    // The corners of the tablet are those of the shape the drawing is clipped to.
    drawRect(Color(0xFF2B2C2E), Offset(6f, 6f), Size(988f, 640f))
    box(Color(0xFF121315), 30f, 34f, 940f, 114f, 26f)
    val panel = portraitPath(50f, 206f, 136f, 206f, 136f, 600f, 48f, 696f).apply { close() }
    drawPath(panel, Color(0xFF1B1D20))
    drawPath(panel, Color(0xFF3B3E42), style = Stroke(3f))
    val chip = portraitPath(84f, 446f, 124f, 408f, 124f, 584f, 84f, 628f).apply { close() }
    drawPath(chip, Color(0xFF26282C))
    box(Color(0xFF3A3D42), 446f, 92f, 76f, 24f, 4f)
    box(Color(0xFFD9D4C8), 830f, 73f, 16f, 36f, 8f)
}
