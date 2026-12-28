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
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.ui.theme.Smooth
import kotlin.math.roundToInt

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

private const val RANDOM_CYCLE = 12_000

/** What the LEDs show at one moment: letters first, then the points of the trail. */
private class Lights(size: Int) {
    val colors = Array(size) { unlit }
    val brightness = FloatArray(size)

    fun copy() = Lights(colors.size).also {
        colors.copyInto(it.colors)
        brightness.copyInto(it.brightness)
    }

    /** What an eye sees at [index]: the color of the LED, or the plastic when it is off. */
    fun seen(index: Int) = lerp(unlit, colors[index], brightness[index])

    /** A bubble has no light of its own: it is as bright as the liquid around it. */
    fun bubble(index: Int) = lerp(unlitBubble, lerp(colors[index], Color.White, 0.8f), brightness[index])

    fun edge(index: Int) = lerp(unlitEdge, lerp(colors[index], Color.White, 0.45f), brightness[index])

    fun glow(index: Int) = colors[index].copy(alpha = brightness[index])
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
    Box(modifier.aspectRatio(VIEW_WIDTH / VIEW_HEIGHT).semantics { contentDescription = description }) {
        TabletBack(Modifier.fillMaxSize())
        // On layers of their own: when only the bubbles move, the lights are not drawn again.
        val layer = Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        val mask = remember { GlowMask(shapes) }
        // The first layer also finds out what the LEDs show now, for the ones above it.
        Canvas(layer) {
            val (from, progress) = change
            val mix = progress.value
            val now = clock.longValue
            val time = code?.effect?.cycleMillis?.let { (now % it) / it.toFloat() } ?: 0f
            val random = (now % RANDOM_CYCLE) / RANDOM_CYCLE.toFloat()
            for (index in shown.colors.indices) {
                val letter = index < logoLetters.size
                val position = if (letter) index / (logoLetters.size - 1f) else (index - logoLetters.size) / (TRAIL_POINTS - 1f)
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
    val glow = trailGlow.map { (width, alpha) -> outline(trail, TRAIL_STROKE + width) to alpha }

    private val letters = Path().apply { logoLetters.forEach(::addPath) }
    val letterGlow = io.github.motzarello.lumino.ui.led.letterGlow.map { (width, alpha) -> outline(letters, width) to alpha }

    private fun outline(path: Path, width: Float): Path {
        val paint = android.graphics.Paint().apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = width * PRECISION
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        // Android rounds the curves for the size it gets: a large one keeps them smooth.
        val large = Path().apply {
            addPath(path)
            transform(Matrix().apply { scale(PRECISION, PRECISION) })
        }
        val filled = Path()
        paint.getFillPath(large.asAndroidPath(), filled.asAndroidPath())
        filled.transform(Matrix().apply { scale(1 / PRECISION, 1 / PRECISION) })
        return if (path === trail && width <= TRAIL_STROKE) Path.combine(PathOperation.Difference, filled, trailCut) else filled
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
        drawRect(letters, Offset(VIEW_LEFT, VIEW_TOP), Size(LETTERS_END - VIEW_LEFT, VIEW_HEIGHT))
        drawRect(trailBrush(lights::glow), Offset(LETTERS_END, VIEW_TOP), Size(VIEW_LEFT + VIEW_WIDTH - LETTERS_END, VIEW_HEIGHT))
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
