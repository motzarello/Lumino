package io.github.motzarello.lumino.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MotionScheme

/** Starts at once and slows down for a long time, without bouncing. */
val Smooth = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * The motion of the app, Material components included: the same as in Tirada. Spatial specs move and resize things,
 * effects specs change colors and opacity.
 */
object LuminoMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = tween(550, easing = Smooth)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = tween(450, easing = Smooth)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = tween(700, easing = Smooth)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(300, easing = Smooth)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(200, easing = Smooth)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(500, easing = Smooth)
}

/** For what appears because the user made it: goes 1.5% too far and comes back. */
fun surfaceSpring(): FiniteAnimationSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 200f, 0.0005f)

/** For small things that move by a few millimeters, such as the pill of the bar. */
fun barSpring(): FiniteAnimationSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 250f, 0.0005f)

/**
 * From one content to another in the same place: a short slide in the direction of the change, with a fade. The old
 * content is gone before the new one is in full view, so the two never mix.
 */
fun slideAndFade(forward: Boolean, vertical: Boolean = false): ContentTransform {
    val sign = if (forward) 1 else -1
    val move = LuminoMotion.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val enter = if (vertical) slideInVertically(move) { sign * it / 8 } else slideInHorizontally(move) { sign * it / 8 }
    val exit = if (vertical) slideOutVertically(move) { -sign * it / 8 } else slideOutHorizontally(move) { -sign * it / 8 }
    return (enter + fadeIn(tween(300, delayMillis = 60, easing = Smooth)))
        .togetherWith(exit + fadeOut(tween(140, easing = Smooth)))
}
