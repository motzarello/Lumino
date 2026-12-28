package io.github.motzarello.lumino.ui.led

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.ui.theme.Smooth
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val unlit = Color(0xFF2A3036)
private val unlitEdge = Color(0xFF4A535B)
private val unlitBubble = Color(0xFF6B757D)

/** Widths of the light around the trail, beyond its own, and around the letters. Each adds to the ones before it. */
private val trailGlow = listOf(30f to 0.03f, 24f to 0.031f, 18f to 0.053f, 13f to 0.079f, 8f to 0.122f, 4f to 0.194f)
private val letterGlow = listOf(12f to 0.05f, 8f to 0.074f, 4.5f to 0.114f, 2f to 0.167f)

/** The light of the trail changes only from left to right: it is known at this many points, and blends between them. */
private const val TRAIL_POINTS = 40
private const val TRAIL_LEFT = 313f
private const val TRAIL_RIGHT = 761f

/** Between the light of the letters and that of the trail. */
private const val LETTERS_END = 291f

private val trailPointLight = trailLight(TRAIL_POINTS)

/** Light covers the gray of the plastic quickly: a weak light is dark, but keeps its color. */
private fun lit(plastic: Color, light: Color, brightness: Float): Color {
    val rest = (1 - brightness) * (1 - brightness)
    return Color(
        light.red * brightness + plastic.red * rest,
        light.green * brightness + plastic.green * rest,
        light.blue * brightness + plastic.blue * rest,
    )
}

/** What the LEDs show at one moment: letters first, then the points of the trail. */
private class Lights(size: Int) {
    val colors = Array(size) { unlit }

    /** The same light seen through a bubble, where there is no liquid to change its color. */
    val clear = Array(size) { unlit }
    val brightness = FloatArray(size)

    fun copy() = Lights(colors.size).also {
        colors.copyInto(it.colors)
        clear.copyInto(it.clear)
        brightness.copyInto(it.brightness)
    }

    /** What an eye sees at [index]: the color of the LED, or the plastic when it is off. */
    fun seen(index: Int) = lit(unlit, colors[index], brightness[index])

    /** A bubble has no light of its own: it is as bright as the liquid around it. */
    fun bubble(index: Int) = lit(unlitBubble, clear[index], brightness[index])

    fun edge(index: Int) = lit(unlitEdge, lerp(colors[index], Color.White, 0.12f), brightness[index])

    fun glow(index: Int) = colors[index].copy(alpha = brightness[index])
}

/** Light of some LEDs added up at one place. */
private class Mix {
    private var total = 0f
    private var shares = 0f
    private var top = 0f
    private var red = 0f
    private var green = 0f
    private var blue = 0f

    val brightness get() = toSeen(total)

    /** As light adds up, not as paint does: two different colors do not turn gray. */
    val color: Color
        get() {
            val strongest = maxOf(red, green, blue)
            if (strongest <= 0f) return unlit
            val scale = top / shares
            return Color(sqrt(red / strongest) * scale, sqrt(green / strongest) * scale, sqrt(blue / strongest) * scale)
        }

    fun clear() {
        total = 0f
        shares = 0f
        top = 0f
        red = 0f
        green = 0f
        blue = 0f
    }

    fun add(color: Color, light: Float, share: Float = 1f) {
        val part = light * share
        total += light
        shares += part
        top += maxOf(color.red, color.green, color.blue) * part
        red += color.red * color.red * part
        green += color.green * color.green * part
        blue += color.blue * color.blue * part
    }
}

/** What the LEDs of a look show at one moment. */
private class Moment {
    private val levels = FloatArray(LOGO_LEDS + TRAIL_LEDS)
    private var glows = emptyList<Glow>()
    private val seen = Mix()
    private val clear = Mix()

    val brightness get() = seen.brightness
    val color get() = seen.color
    val clearColor get() = clear.color

    fun set(code: LedCode, now: Long) {
        val motion = code.effect.motion
        glows = code.color.glows(now)
        // Reduced to one cycle before it becomes a Float, which cannot hold a long time precisely.
        for (led in levels.indices) {
            val logo = led < LOGO_LEDS
            val lit = code.zone == LedZone.BOTH || code.zone == if (logo) LedZone.LOGO else LedZone.TRAIL
            val cycle = if (logo) motion.logo else motion.trail
            val time = (now.toDouble() + motion.still).mod(cycle.millis.toDouble()).toFloat()
            levels[led] = if (lit) toLight(cycle.level(if (logo) led else led - LOGO_LEDS, time)) else 0f
        }
    }

    /** Looks at a letter, or at a point of the trail. */
    fun at(index: Int) {
        seen.clear()
        clear.clear()
        if (index < logoLetters.size) {
            for (led in 0 until LOGO_LEDS) if (levels[led] > 0f) seen.add(glows[led].logo, levels[led] * logoLight[led][index])
        } else {
            for (led in 0 until TRAIL_LEDS) {
                val light = levels[LOGO_LEDS + led] * trailPointLight[led][index - logoLetters.size]
                if (light == 0f) continue
                seen.add(glows[LOGO_LEDS + led].trail, light, glows[LOGO_LEDS + led].share)
                clear.add(glows[LOGO_LEDS + led].bubble, light)
            }
        }
    }
}

/**
 * The LED strip of the REDMAGIC Astra 2, seen from behind with the tablet in landscape.
 * The lettering is the "logo" zone, the line and its coil are the "trail". A new [look] blends in from whatever the
 * LEDs were showing, also halfway through an effect. The bubbles in the trail move while the tablet is [cooling].
 */
@Composable
fun LedStrip(look: LedState, description: String, modifier: Modifier = Modifier, cooling: Boolean = false) {
    val code = (look as? LedState.On)?.code
    val shown = remember { Lights(logoLetters.size + TRAIL_POINTS) }
    val shapes = remember { Shapes() }
    val bubbles = remember { BubblePaths() }
    val flow = rememberFlow(cooling)
    val clock = remember { mutableLongStateOf(0L) }
    val moment = remember { Moment() }
    // Not in an effect: the first frame of the new look would be drawn before the blend starts.
    val change = remember(code) { shown.copy() to Animatable(if (shown.brightness.all { it == 0f } && code == null) 1f else 0f) }
    LaunchedEffect(change) { change.second.animateTo(1f, tween(450, easing = Smooth)) }
    val moves = code != null && (code.effect != LedEffect.STEADY || code.color == LedColor.RANDOM)
    if (moves) {
        LaunchedEffect(Unit) {
            // With animations off in the settings of Android, the LEDs stay at the brightest part of the cycle.
            if (!ValueAnimator.areAnimatorsEnabled()) return@LaunchedEffect
            val before = clock.longValue
            val start = withInfiniteAnimationFrameMillis { it }
            while (true) withInfiniteAnimationFrameMillis { clock.longValue = before + it - start }
        }
    }
    Box(modifier.aspectRatio(view.width / view.height).semantics { contentDescription = description }) {
        TabletBack(Modifier.fillMaxSize())
        // On layers of their own: when only the bubbles move, the lights are not drawn again.
        val layer = Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        val mask = remember { GlowMask(shapes) }
        // The first layer also finds out what the LEDs show now, for the ones above it.
        Canvas(layer) {
            val (from, progress) = change
            val mix = progress.value
            val now = clock.longValue
            if (code != null) moment.set(code, now)
            for (index in shown.colors.indices) {
                if (code != null) moment.at(index)
                val target = if (code != null) moment.brightness else 0f
                val old = from.brightness[index] * (1 - mix)
                val new = target * mix
                // Each color counts as much as it shines: one that goes out does not turn gray on the way.
                if (old + new > 0.001f) {
                    val part = if (new == 0f) 0f else new / (old + new)
                    shown.colors[index] = if (part == 1f) moment.color else if (part == 0f) from.colors[index] else lerp(from.colors[index], moment.color, part)
                    shown.clear[index] = if (part == 1f) moment.clearColor else if (part == 0f) from.clear[index] else lerp(from.clear[index], moment.clearColor, part)
                }
                shown.brightness[index] = old + new
            }

            drawGlow(mask, shown)
        }
        Canvas(layer) {
            clock.longValue
            change.second.value
            inPhotoUnits { drawLights(shapes, shown) }
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            clock.longValue
            change.second.value
            inPhotoUnits { drawBubbles(bubbles, flow.floatValue, shown) }
        }
    }
}

/** The parts that shine, ready to be filled: outlines are much lighter to draw than lines with a width. */
private class Shapes {
    private val trail = Path().apply { trailLines.forEach(::addPath) }
    val edge = outline(trail, TRAIL_STROKE)
    val core = outline(trail, TRAIL_STROKE - 1.7f)
    // Around the trail as it is seen, with its slanted start.
    val glow = trailGlow.map { (width, alpha) -> outline(edge, width, filled = true) to alpha }

    private val letters = Path().apply { logoLetters.forEach(::addPath) }
    val letterGlow = io.github.motzarello.lumino.ui.led.letterGlow.map { (width, alpha) -> outline(letters, width) to alpha }

    private fun outline(path: Path, width: Float, filled: Boolean = false): Path {
        val paint = android.graphics.Paint().apply {
            style = if (filled) android.graphics.Paint.Style.FILL_AND_STROKE else android.graphics.Paint.Style.STROKE
            strokeWidth = width * PRECISION
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        // Android rounds the curves for the size it gets: a large one keeps them smooth.
        val large = Path().apply {
            addPath(path)
            transform(Matrix().apply { scale(PRECISION, PRECISION) })
        }
        val result = Path()
        paint.getFillPath(large.asAndroidPath(), result.asAndroidPath())
        result.transform(Matrix().apply { scale(1 / PRECISION, 1 / PRECISION) })
        return if (path === trail) Path.combine(PathOperation.Difference, result, trailCut) else result
    }

    private companion object {
        const val PRECISION = 16f
    }
}

/** The light around the LEDs, without its color. Drawn once for each size: at every frame it would be too slow. */
private class GlowMask(private val shapes: Shapes) {
    private var size = IntSize.Zero
    private var image: ImageBitmap? = null

    fun image(scope: DrawScope): ImageBitmap {
        // Half the size is enough for something so soft.
        val wanted = IntSize((scope.size.width / 2).toInt().coerceAtLeast(1), (scope.size.height / 2).toInt().coerceAtLeast(1))
        image?.takeIf { size == wanted }?.let { return it }
        return ImageBitmap(wanted.width, wanted.height).also {
            CanvasDrawScope().draw(scope, scope.layoutDirection, Canvas(it), wanted.toSize()) {
                inPhotoUnits { for ((shape, alpha) in shapes.glow + shapes.letterGlow) drawPath(shape, Color.Black, alpha) }
            }
            size = wanted
            image = it
        }
    }
}

private fun trailBrush(color: (Int) -> Color) =
    Brush.horizontalGradient(List(TRAIL_POINTS) { color(logoLetters.size + it) }, TRAIL_LEFT, TRAIL_RIGHT)

/** Fills the layer with the colors, and keeps them only where there is light. */
private fun DrawScope.drawGlow(mask: GlowMask, lights: Lights) {
    if (lights.brightness.all { it < 0.01f }) return
    inPhotoUnits {
        val letters = Brush.horizontalGradient(List(logoLetters.size, lights::glow), 76f, 270f)
        drawRect(letters, Offset(view.left, view.top), Size(LETTERS_END - view.left, view.height))
        drawRect(trailBrush(lights::glow), Offset(LETTERS_END, view.top), Size(view.left + view.width - LETTERS_END, view.height))
    }
    val size = IntSize(size.width.roundToInt(), size.height.roundToInt())
    drawImage(mask.image(this), dstSize = size, blendMode = BlendMode.DstIn)
}

private fun DrawScope.drawLights(shapes: Shapes, lights: Lights) {
    // Letters are lighter at the top, as in the photo.
    logoLetters.forEachIndexed { index, letter ->
        val seen = lights.seen(index)
        drawPath(letter, Brush.verticalGradient(listOf(lights.edge(index), seen, seen), LETTER_TOP, LETTER_BOTTOM))
    }
    // A tube of light: its edge is brighter, above all at the top.
    drawPath(shapes.edge, trailBrush(lights::edge))
    translate(-0.1f, 0.3f) { drawPath(shapes.core, trailBrush(lights::seen)) }
}

private fun DrawScope.drawBubbles(bubbles: BubblePaths, flow: Float, lights: Lights) = bubbles.forEach(flow) { path, middle ->
    val point = ((middle.x - TRAIL_LEFT) / (TRAIL_RIGHT - TRAIL_LEFT) * (TRAIL_POINTS - 1)).roundToInt().coerceIn(0, TRAIL_POINTS - 1)
    val color = lights.bubble(logoLetters.size + point)
    val style = Stroke(TRAIL_STROKE, cap = StrokeCap.Round)
    // Only a bubble that is coming in meets the slanted start of the line.
    if (middle.x < 345f) clipPath(trailCut, ClipOp.Difference) { drawPath(path, color, style = style) } else drawPath(path, color, style = style)
}
