package io.github.motzarello.lumino.ui.led

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.ui.theme.Smooth

/** Part of the back of the tablet shown, in the units of the drawing. */
private const val VIEW_LEFT = 6f
private const val VIEW_WIDTH = 800f
private const val VIEW_TOP = 6f
private const val VIEW_HEIGHT = 170f

private const val LETTERS = "REDMAGIC"
private val unlit = Color(0xFF34424C)
private val panelColor = Color(0xFF1B1D20)

/** Widths of the light around the trail, from the outside in, and how much of its color each has. */
private val glow = listOf(34f to 0.06f, 28f to 0.12f, 22f to 0.20f, 16f to 0.32f)

private const val RANDOM_CYCLE = 12_000

/** What the LEDs show at one moment: letters first, then the pieces of the trail. */
private class Lights(size: Int) {
    val colors = Array(size) { unlit }
    val brightness = FloatArray(size)

    fun copy() = Lights(colors.size).also {
        colors.copyInto(it.colors)
        brightness.copyInto(it.brightness)
    }

    /** What an eye sees at [index]: the color of the LED, or the plastic when it is off. */
    fun seen(index: Int) = lerp(unlit, colors[index], brightness[index])
}

/**
 * The LED strip of the REDMAGIC Astra 2, seen from behind with the tablet in landscape.
 * The lettering is the "logo" zone, the line and its coil are the "trail". A new [look] blends in from whatever the
 * LEDs were showing, also halfway through an effect.
 */
@Composable
fun LedStrip(look: LedState, description: String, modifier: Modifier = Modifier) {
    val code = (look as? LedState.On)?.code
    val trail = remember { trailPoints() }
    val pieces = remember { trail.sumOf { it.size - 1 } }
    val shown = remember { Lights(LETTERS.length + pieces) }
    val clock = remember { mutableLongStateOf(0L) }
    // Not in an effect: the first frame of the new look would be drawn before the blend starts.
    val change = remember(code) { shown.copy() to Animatable(if (shown.brightness.all { it == 0f } && code == null) 1f else 0f) }
    LaunchedEffect(change) { change.second.animateTo(1f, tween(450, easing = Smooth)) }
    val moves = code != null && (code.effect != LedEffect.STEADY || code.color == LedColor.RANDOM)
    if (moves) {
        LaunchedEffect(Unit) {
            // With animations off in the settings of Android, the LEDs stay as they are at the start of the cycle.
            if (!ValueAnimator.areAnimatorsEnabled()) return@LaunchedEffect
            val before = clock.longValue
            val start = withInfiniteAnimationFrameMillis { it }
            while (true) withInfiniteAnimationFrameMillis { clock.longValue = before + it - start }
        }
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // The canvas is scaled: undo density and font size settings, so that the drawing stays the same.
    val letters = remember(density) {
        val style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (33f / density.density / density.fontScale).sp,
            fontWeight = FontWeight.Medium,
        )
        LETTERS.map { measurer.measure(it.toString(), style) }
    }

    Canvas(
        modifier
            .aspectRatio(VIEW_WIDTH / VIEW_HEIGHT)
            .clipToBounds()
            .semantics { contentDescription = description },
    ) {
        val (from, progress) = change
        val mix = progress.value
        val now = clock.longValue
        val time = code?.effect?.cycleMillis?.let { (now % it) / it.toFloat() } ?: 0f
        val random = (now % RANDOM_CYCLE) / RANDOM_CYCLE.toFloat()
        for (index in shown.colors.indices) {
            val letter = index < LETTERS.length
            val position = if (letter) index / (LETTERS.length - 1f) else (index - LETTERS.length) / pieces.toFloat()
            val lit = code != null && (code.zone == LedZone.BOTH || code.zone == if (letter) LedZone.LOGO else LedZone.TRAIL)
            val target = if (lit) code.effect.brightness(position, time) else 0f
            val old = from.brightness[index] * (1 - mix)
            val new = target * mix
            // Each color counts as much as it shines: one that goes out does not turn gray on the way.
            if (old + new > 0.001f) {
                val color = if (lit) code.color.colorAt(position, random) else from.colors[index]
                shown.colors[index] = if (old == 0f) color else lerp(from.colors[index], color, new / (old + new))
            }
            shown.brightness[index] = old + new
        }

        val scale = size.width / VIEW_WIDTH
        withTransform({
            scale(scale, scale, Offset.Zero)
            translate(-VIEW_LEFT, -VIEW_TOP)
        }) {
            drawTablet()
            drawTrail(trail, shown)
            letters.forEachIndexed { index, letter ->
                val light = shown.brightness[index]
                drawText(
                    letter,
                    color = shown.seen(index),
                    topLeft = Offset(74f + index * 28f - letter.size.width / 2f, 64f - letter.size.height / 2f),
                    shadow = if (light < 0.02f) null else Shadow(shown.colors[index].copy(alpha = 0.7f * light), blurRadius = 14f),
                )
            }
        }
    }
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
    val steps = (measure.length / 7f).toInt().coerceAtLeast(2)
    List(steps + 1) { measure.getPosition(measure.length * it / steps) }
}

private fun DrawScope.drawTrail(lines: List<List<Offset>>, lights: Lights) {
    // Opaque colors: the pieces overlap, and transparent ones would show every joint.
    fun draw(width: Float, color: (Int) -> Color?) {
        var index = LETTERS.length
        for (line in lines) for (point in 0 until line.size - 1) {
            color(index++)?.let { drawLine(it, line[point], line[point + 1], width, StrokeCap.Round) }
        }
    }
    for ((width, strength) in glow) {
        draw(width) { lerp(panelColor, lights.colors[it], strength * lights.brightness[it]).takeIf { _ -> lights.brightness[it] >= 0.02f } }
    }
    draw(9f, lights::seen)
}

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
