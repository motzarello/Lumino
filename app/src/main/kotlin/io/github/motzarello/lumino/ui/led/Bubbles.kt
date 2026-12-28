package io.github.motzarello.lumino.ui.led

import android.animation.ValueAnimator
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure

/** A bubble in the liquid of the trail: on which of the [trailLines], how far along it, and how long. */
private class Bubble(val line: Int, val start: Float, val length: Float)

/** Where they are in the photo. */
private val bubbles = listOf(
    Bubble(line = 0, start = 35.7f, length = 10.3f),
    Bubble(line = 0, start = 273.5f, length = 20.3f),
    Bubble(line = 1, start = 20.4f, length = 14f),
    Bubble(line = 2, start = 115.7f, length = 18f),
    Bubble(line = 3, start = 33.8f, length = 17.9f),
    Bubble(line = 4, start = 11.8f, length = 9f),
)

/** Speed of the liquid when it moves, in units of the drawing per second, and how much it gains in a second. */
private const val FLOW_SPEED = 46f
private const val FLOW_GAIN = 40f

/** How far the liquid has gone. It starts and stops gradually, and stays where it is while it does not [move]. */
@Composable
internal fun rememberFlow(move: Boolean): FloatState {
    val flow = remember { mutableFloatStateOf(0f) }
    val speed = remember { floatArrayOf(0f) }
    LaunchedEffect(move) {
        if (!ValueAnimator.areAnimatorsEnabled()) return@LaunchedEffect
        var last = withInfiniteAnimationFrameMillis { it }
        while (move || speed[0] > 0f) withInfiniteAnimationFrameMillis { now ->
            // After a pause of the app the bubbles go on from where they were.
            val seconds = (now - last).coerceAtMost(50) / 1000f
            last = now
            val gain = FLOW_GAIN * seconds
            speed[0] = if (move) (speed[0] + gain).coerceAtMost(FLOW_SPEED) else (speed[0] - gain).coerceAtLeast(0f)
            flow.floatValue += speed[0] * seconds
        }
    }
    return flow
}

/** The bubbles as lines to stroke, each on a path of its own. Reused in every frame. */
internal class BubblePaths {
    private val measures = trailLines.map { PathMeasure().apply { setPath(it, false) } }
    private val paths = bubbles.map { Path() }

    /** Calls [draw] with each bubble and with the point where its middle is. */
    fun forEach(flow: Float, draw: (Path, Offset) -> Unit) = bubbles.forEachIndexed { index, bubble ->
        val measure = measures[bubble.line]
        val length = measure.length
        val ring = bubble.line in 1..3
        // On a ring they go around; on a line they come out of one end and go into the other.
        val first = if (ring) (bubble.start + flow) % length else (bubble.start + bubble.length + flow) % (length + bubble.length) - bubble.length
        // The stroke has round ends, which go beyond the line.
        val from = first + TRAIL_STROKE / 2
        val to = first + bubble.length - TRAIL_STROKE / 2
        val path = paths[index].apply { reset() }
        if (from < length) measure.getSegment(from.coerceAtLeast(0f), to.coerceAtMost(length), path)
        if (ring && to > length) measure.getSegment((from - length).coerceAtLeast(0f), to - length, path)
        val middle = (from + to) / 2
        if (!path.isEmpty) draw(path, measure.getPosition(if (ring) middle % length else middle.coerceIn(0f, length)))
    }
}
