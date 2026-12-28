package io.github.motzarello.lumino.ui.common

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Distance of the content from the sides, and corners of the groups of rows. */
val ScreenMargin = 16.dp
val RowsCorner = 16.dp

/**
 * The part of the screen where a list scrolls. Its corners are round, and the same as those of the groups in it: a group
 * looks the same while it scrolls away.
 */
data class ContentWindow(
    private val start: Dp,
    private val end: Dp,
    private val corner: Dp,
    private val roundBottom: Boolean = false,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = with(density) {
        val leftToRight = layoutDirection == LayoutDirection.Ltr
        val top = CornerRadius(corner.toPx())
        val bottom = if (roundBottom) top else CornerRadius.Zero
        Outline.Rounded(
            RoundRect(
                left = (if (leftToRight) start else end).toPx(),
                top = 0f,
                right = size.width - (if (leftToRight) end else start).toPx(),
                bottom = size.height,
                topLeftCornerRadius = top,
                topRightCornerRadius = top,
                bottomRightCornerRadius = bottom,
                bottomLeftCornerRadius = bottom,
            ),
        )
    }
}

