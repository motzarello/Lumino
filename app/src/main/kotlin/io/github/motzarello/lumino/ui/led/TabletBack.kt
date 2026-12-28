package io.github.motzarello.lumino.ui.led

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import io.github.motzarello.lumino.ui.theme.cardColor
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.tan

/*
 * The back of the REDMAGIC Astra 2 in landscape. Every point is measured on a photo of the tablet, 1000 units wide.
 */

/** Part of the back that is shown. */
internal class View(val left: Float, val top: Float, val width: Float, val height: Float)

/** The whole black band, with the same margin above and below. */
private val detailedView = View(2f, 2f, 996f, 176f)

/** The band is the drawing itself, 40 units larger than what is on it at the logo and all around the camera. */
private val simpleView = View(24.5f, 20.5f, 957f, 139f)

internal val view get() = if (backStyle == BackStyle.DETAILED) detailedView else simpleView

/** Quieter than on the tablet: here only the LEDs have to stand out. */
private val orange = Color(0xFF8A6546)
private val metal = Color(0xFF55585D)
private val fineMetal = Color(0xFF34373B)
internal val panelColor = Color(0xFF0A0B0C)

internal fun svgPath(data: String): Path = PathParser().parsePathString(data).toPath()

/** Lettering of the logo, letter by letter: the outlines of the shapes, with the ends cut as on the tablet. */
internal const val LETTER_TOP = 54.7f
internal const val LETTER_BOTTOM = 72.4f
internal val logoLetters = listOf(
    "M64.44,54.83 H82.17 A5.22,5.22 0 0 1 82.17,65.28 H81.89 L87.33,72.39 H83.94 L78.44,65.28 H67.61 V72.39 H64.44 V62.06 H82.17 A2.06,2.06 0 0 0 82.17,57.94 H64.44 Z",
    "M97.22,54.83 H118.72 V57.94 H97.22 Z M97.22,62.06 H118.72 V65.28 H100.56 V69.17 H118.72 V72.39 H97.22 Z",
    "M128.17,54.83 H140.78 A8.78,8.78 0 0 1 140.78,72.39 H128.17 Z M131.39,57.94 V69.17 H140.78 A5.61,5.61 0 0 0 140.78,57.94 Z",
    "M159.17,72.39 V54.83 H162.11 L171.78,68.89 L181.44,54.83 H184.39 V72.39 H181.28 V60.56 L171.78,73.89 L162.28,60.56 V72.39 Z",
    "M191.78,72.39 L200.89,55.61 Q201.33,54.83 202.22,54.83 H203.67 Q204.56,54.83 205,55.61 L214.11,72.39 H210.56 L202.94,58.44 L195.33,72.39 Z",
    "M239.44,54.83 H227.83 A8.78,8.78 0 0 0 227.83,72.39 H239.44 V63.33 H236.28 V69.17 H227.83 A5.61,5.61 0 0 1 227.83,57.94 H239.44 Z",
    "M247.72,54.83 H250.83 V72.39 H247.72 Z",
    "M278.72,54.83 H267.28 A8.78,8.78 0 0 0 267.28,72.39 H278.72 V69.17 H267.28 A5.61,5.61 0 0 1 267.28,57.94 H278.72 Z",
).map(::svgPath)

/** The trail: the line, the three rings of the coil and the short mark at the end. */
internal const val TRAIL_STROKE = 5.1f
private val coil = listOf(
    "M607.39,76.59 L646.99,115.33 A7.45,7.45 0 0 0 657.41,104.67 L617.81,65.94 A7.45,7.45 0 0 0 607.39,76.59 Z",
    "M654.06,76.59 L693.66,115.33 A7.45,7.45 0 0 0 704.08,104.67 L664.48,65.94 A7.45,7.45 0 0 0 654.06,76.59 Z",
    "M700.72,76.59 L740.32,115.33 A7.45,7.45 0 0 0 750.74,104.67 L711.14,65.94 A7.45,7.45 0 0 0 700.72,76.59 Z",
).map(::svgPath)
internal val trailLines = listOf(svgPath("M318,64.20 H554.37 A31.73,31.73 0 0 1 576.63,73.32 L621.47,117.47")) + coil + svgPath("M745.07,76.87 L757.73,64.40")

/** Where the trail cannot be seen: its start is cut at an angle, parallel to the edge of the glass. */
internal val trailCut = svgPath("M300,50 H313.5 L322.2,59 L332.5,69.3 H300 Z")

/** The glass over the trail: it cuts the start of the line at an angle. */
internal val panel by lazy { svgPath("M301.7,47.5 H796 V132.6 H393 Q384,132.6 377.5,126.2 Z") }
internal val panelInside by lazy { svgPath("M313,52.4 H793 V129.5 H394.5 Q386,129.5 380,123.5 Z") }

/** The prints, without the texts: they would be too small to read. */
private class Decoration {
    val arrow = svgPath("M64.55,109.27 H77.09 L79.82,112.73 H70.24 L79.64,122.12 L77.39,124.36 L68,114.97 V124.55 L64.55,121.82 Z")
    val circuit = svgPath(
        "M350.0,85.8 L353.3,86.7 L358.3,92.0 L373.0,92.0 M358.7,86.7 L374.7,86.7 M401.7,90.3 L408.3,96.7 " +
        "L441.3,96.7 M415.0,93.0 L441.3,93.0 M424.2,86.3 L428.3,88.7 L441.3,88.7 M359.7,96.7 L388.3,96.7 " +
        "M372.5,96.7 L376.7,101.2 L386.7,101.2 L390.0,98.3 L402.5,98.3 M373.3,111.3 L385.3,111.3 L392.0,104.7 " +
        "L404.7,104.7 M393.8,110.3 L409.2,110.3 L419.2,100.5 L441.3,100.5 M417.5,110.8 L423.0,108.3 " +
        "L441.3,108.3 M539.2,88.8 L550.8,88.8 L555.8,85.3 M539.2,97.0 L553.3,97.0 L558.3,90.3 L565.0,90.0 " +
        "M539.2,100.5 L575.0,100.5 L580.8,106.7 M539.2,104.7 L570.0,104.7 L576.7,111.7 L590.8,111.7 " +
        "M539.2,108.3 L553.3,108.3 L557.5,111.7 M376.3,84.2 L376.3,91.7 M379.7,84.2 L379.7,91.7 M383.0,84.2 " +
        "L383.0,91.7 M386.3,84.2 L386.3,91.7 M389.7,84.2 L389.7,91.7 M393.0,84.2 L393.0,91.7 M396.3,84.2 " +
        "L396.3,91.7",
    )
    val nodes = listOf(Offset(401.7f, 90.3f), Offset(404.7f, 104.7f), Offset(393.8f, 110.3f), Offset(417.5f, 110.8f), Offset(555.8f, 85.3f), Offset(552.5f, 92.5f), Offset(565.0f, 90.0f), Offset(580.8f, 106.7f))
    val cooler = svgPath("M336.5,78.3 H555 A26,26 0 0 1 573.4,85.9 L615,127.5 H388 Q382,127.5 378,123.2 Z")
    val grooves = listOf(
        "M317,55.8 H793", "M320,58.6 H600", "M333,71.8 H555 A28,28 0 0 1 574.8,80 L622,127.2",
        "M336,75 H555 A27,27 0 0 1 574.1,82.9 L618.5,127.3",
    ).map(::svgPath)
    // The part of the panel on the right of the cooler has fine lines at 45 degrees, like the coil on it.
    val ribbed = svgPath("M556,53.5 H792 V129 H626 L576,79 L566,70 Z")
    val bar = svgPath("M400,120.8 H443.5 L448.5,125.8 H404.5 Z")
    val dots = buildList {
        for (row in 0..26) for (column in 0..40) add(Offset(801f + column * 4f, 39f + row * 4f))
    }.filter { (it - Offset(907.8f, 90f)).getDistance() > 33f && it.x < 962f }
}

/** How the parts that do not shine are drawn. The LEDs are the same in all of them. */
enum class BackStyle { SIMPLE, DETAILED }

/** Lumino uses the simple one. The detailed drawing is kept, and only the prototype can show it. */
var backStyle by mutableStateOf(BackStyle.SIMPLE)

/** Everything that does not shine. It is drawn once: the LEDs move over it. */
@Composable
internal fun TabletBack(modifier: Modifier) {
    val decoration = remember { Decoration() }
    val body = cardColor
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    if (backStyle == BackStyle.SIMPLE) {
        // Dark in both themes: on a light color the glow looks like a stain.
        val base = if (dark) scheme.surfaceContainerLowest else scheme.inverseSurface
        val tint = if (dark) scheme.primary else scheme.inversePrimary
        Canvas(modifier) { inPhotoUnits { drawFlat(base, tint) } }
        return
    }
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        inPhotoUnits {
            drawBody(body)
            drawPrints(decoration)
            drawPanel(decoration)
            drawCamera(decoration)
        }
    }
}

internal fun DrawScope.inPhotoUnits(draw: DrawScope.() -> Unit) {
    val scale = size.width / view.width
    withTransform({
        scale(scale, scale, Offset.Zero)
        translate(-view.left, -view.top)
    }, draw)
}

private fun DrawScope.box(brush: Brush, left: Float, top: Float, right: Float, bottom: Float, radius: Float) =
    drawRoundRect(brush, Offset(left, top), Size(right - left, bottom - top), CornerRadius(radius))

private fun DrawScope.box(color: Color, left: Float, top: Float, right: Float, bottom: Float, radius: Float) =
    drawRoundRect(color, Offset(left, top), Size(right - left, bottom - top), CornerRadius(radius))

/** The metal takes the color of the cards of the app, and its corners are those of the shape the drawing is clipped to. */
private fun DrawScope.drawBody(color: Color) {
    drawRect(color, Offset(0f, 0f), Size(1000f, 180f))
    val band = Brush.horizontalGradient(listOf(Color(0xFF121213), Color(0xFF101011), Color(0xFF1B1B1C)), 31f, 970f)
    box(band, 31f, 32.5f, 970f, 147.5f, 20f)
}

/** A corner of a shape, rounded by [radius]. */
private class Corner(val x: Float, val y: Float, val radius: Float)

private fun rounded(vararg corners: Corner) = Path().apply {
    corners.forEachIndexed { index, corner ->
        val point = Offset(corner.x, corner.y)
        val before = corners[(index + corners.size - 1) % corners.size].let { Offset(it.x, it.y) } - point
        val after = corners[(index + 1) % corners.size].let { Offset(it.x, it.y) } - point
        val from = before / before.getDistance()
        val to = after / after.getDistance()
        // Half of the angle between the two sides tells where an arc of that radius touches them.
        val half = acos((from.x * to.x + from.y * to.y).coerceIn(-1f, 1f)) / 2
        val reach = corner.radius / tan(half)
        val curve = 4f / 3f * tan((PI.toFloat() / 2 - half) / 2) * corner.radius
        val start = point + from * reach
        val end = point + to * reach
        if (index == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
        val first = start - from * curve
        val second = end - to * curve
        cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)
    }
    close()
}

/**
 * The simple shapes. Unlike those of the detailed drawing, they do not come from the photo: every slanted side is at
 * 45 degrees, like the coil, and the space around the cooler is the same on all sides.
 */
private object Flat {
    private const val TOP = 47.5f
    private const val BOTTOM = 132.5f
    private const val LEFT = 301.5f
    private const val GAP = 13f

    /** Distance between two parallel lines at 45 degrees, measured along a level one. */
    private const val SLANTED_GAP = GAP * 1.4142f

    private const val COOLER_TOP = 64.2f + TRAIL_STROKE / 2 + GAP
    private const val COOLER_BOTTOM = BOTTOM - GAP

    /** Where the slanted end of the line would meet the level of the logo, moved by half its width. */
    private const val LINE_END = 567.4f - TRAIL_STROKE / 2 * 1.4142f

    // The first corner is sharp, and the trail starts just below it: a larger radius would cut into it.
    val panel = rounded(
        Corner(LEFT, TOP, 4f),
        Corner(796f, TOP, 14f),
        Corner(796f, BOTTOM, 14f),
        Corner(LEFT + BOTTOM - TOP, BOTTOM, 18f),
    )
    val cooler = rounded(
        Corner(LEFT + COOLER_TOP - TOP + SLANTED_GAP, COOLER_TOP, 6f),
        Corner(LINE_END + COOLER_TOP - 64.2f - SLANTED_GAP, COOLER_TOP, 14f),
        Corner(LINE_END + COOLER_BOTTOM - 64.2f - SLANTED_GAP, COOLER_BOTTOM, 6f),
        Corner(LEFT + COOLER_BOTTOM - TOP + SLANTED_GAP, COOLER_BOTTOM, 14f),
    )
}

/** Only the shapes that make the tablet recognizable, in tones of one color. */
private fun DrawScope.drawFlat(base: Color, tint: Color) {
    fun tone(amount: Float) = lerp(base, tint, amount)
    drawRect(base, Offset(view.left, view.top), Size(view.width, view.height))
    drawPath(Flat.panel, tone(0.07f))
    drawPath(Flat.cooler, tone(0.14f))
    box(tone(0.45f), 832f, 73f, 848f, 107f, 8f)
    val center = Offset(912f, 90f)
    drawCircle(tone(0.2f), 29.5f, center)
    drawCircle(tone(0.07f), 21f, center)
    drawCircle(tone(0.34f), 7f, center)
}

private fun DrawScope.drawPrints(decoration: Decoration) {
    drawPath(decoration.arrow, orange)
    drawLine(orange, Offset(87.3f, 125.6f), Offset(237.5f, 125.6f), 1.6f)
    clipPath(svgPath("M246.3,117.6 H314 V126.8 H246.3 Z")) {
        repeat(14) { drawLine(orange, Offset(236f + it * 5.7f, 116f), Offset(248f + it * 5.7f, 128f), 2.1f) }
    }
    drawLine(orange, Offset(326.2f, 121.5f), Offset(335.8f, 121.5f), 1.5f)
    drawLine(orange, Offset(331f, 116.7f), Offset(331f, 126.3f), 1.5f)
}

private fun DrawScope.drawPanel(decoration: Decoration) {
    drawPath(panel, Color.Black, style = Stroke(9f))
    drawPath(panel, panelColor)
    clipPath(decoration.ribbed) {
        repeat(110) { drawLine(Color(0xFF1C1D1F), Offset(476f + it * 3f, 50f), Offset(558f + it * 3f, 132f), 1.1f) }
    }
    // The trail lies in a black groove, and nothing can be seen inside its rings.
    for (ring in coil) drawPath(ring, Color(0xFF050506))
    for (line in trailLines) drawPath(line, Color(0xFF050506), style = Stroke(TRAIL_STROKE + 2.4f, cap = StrokeCap.Round))
    drawPath(panel, Brush.verticalGradient(listOf(metal, fineMetal), 47f, 133f), style = Stroke(1.8f))
    drawPath(panelInside, fineMetal, style = Stroke(1.2f))
    drawLine(Color(0xFF85888D), Offset(560f, 52.4f), Offset(792f, 52.4f), 1f)
    for (groove in decoration.grooves) drawPath(groove, Color(0xFF292B2E), style = Stroke(1.1f))
    drawPath(decoration.cooler, Color(0xFF060607))
    drawPath(decoration.cooler, Color(0xFF45484C), style = Stroke(1.2f))
    drawLine(fineMetal, Offset(371.5f, 116.7f), Offset(600.4f, 116.7f), 1f)

    drawPath(decoration.circuit, Color(0xFF3C4044), style = Stroke(1f, join = StrokeJoin.Round))
    for (node in decoration.nodes) {
        drawCircle(Color(0xFF060607), 1.9f, node)
        drawCircle(Color(0xFF3C4044), 1.7f, node, style = Stroke(0.9f))
    }
    for (center in listOf(Offset(411.3f, 87.5f), Offset(565f, 110.4f))) {
        for (x in listOf(-1.8f, 1.8f)) for (y in listOf(-1.8f, 1.8f)) drawCircle(orange, 1.4f, center + Offset(x, y))
    }

    box(Brush.verticalGradient(listOf(Color(0xFF4A4E55), Color(0xFF1C1E21), Color(0xFF3C4046)), 82.5f, 114.2f), 440.8f, 82.5f, 539.2f, 114.2f, 1.5f)
    box(Color(0xFF0B0C0D), 443.5f, 85.3f, 536.5f, 111.4f, 1f)
    drawPath(decoration.bar, orange)
    clipPath(svgPath("M443.5,120.8 H474 L479,125.8 H448.5 Z")) {
        repeat(12) { drawLine(orange, Offset(444f + it * 3f, 119.8f), Offset(451f + it * 3f, 126.8f), 1.2f) }
    }
    for (screw in listOf(Offset(781.7f, 62f), Offset(780.8f, 119f))) {
        drawCircle(Color(0xFF0C0D0E), 4f, screw)
        drawCircle(Color(0xFF2B2D30), 4f, screw, style = Stroke(1f))
    }
}

private fun DrawScope.drawCamera(decoration: Decoration) {
    drawPoints(decoration.dots, PointMode.Points, Color(0xFF2A2A2C), 1.5f, StrokeCap.Round)
    box(Color(0xFF0D0D0E), 826.5f, 70.5f, 847.5f, 110f, 10.5f)
    box(Brush.verticalGradient(listOf(Color(0xFFB9B7B4), Color(0xFFDAD6CF), Color(0xFFA9A7A4)), 73f, 107.5f), 829f, 73f, 845f, 107.5f, 8f)
    box(Color(0xFFC9A64E), 832f, 88.5f, 842f, 92f, 1.5f)

    val center = Offset(907.8f, 90f)
    drawCircle(Color(0xFF070708), 31f, center)
    // Light on the edge of the ring, from two sides.
    val shine = Brush.sweepGradient(
        0.00f to Color(0xFF3A3B3D), 0.07f to Color(0xFF3A3B3D), 0.125f to Color(0xFFD8D8D8), 0.18f to Color(0xFF3A3B3D),
        0.57f to Color(0xFF3A3B3D), 0.625f to Color(0xFFE6E6E6), 0.68f to Color(0xFF3A3B3D), 1.00f to Color(0xFF3A3B3D),
        center = center,
    )
    drawCircle(shine, 27.2f, center, style = Stroke(4.6f))
    drawCircle(Color(0xFF111214), 23.5f, center)
    drawCircle(Color(0xFF2A2C2F), 10f, center)
    drawCircle(Color(0xFF0A0D12), 7f, center)
    drawCircle(Color(0xFF3E6E9E), 2.6f, center)
    drawCircle(Color(0xFFCFE4F5), 1f, center + Offset(1f, -1f))
}
