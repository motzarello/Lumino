package io.github.motzarello.lumino.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.motzarello.lumino.R

/**
 * Google Sans Flex, a variable font. [size] is the text size the letters are drawn for, [round] how round the ends of
 * the strokes are, from 0 to 100.
 */
@OptIn(ExperimentalTextApi::class)
private fun googleSansFlex(size: Float, round: Float) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(
            resId = R.font.google_sans_flex,
            weight = it,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(it.weight),
                FontVariation.Setting("opsz", size),
                FontVariation.Setting("ROND", round),
            ),
        )
    },
)

private val TextFont = googleSansFlex(size = 16f, round = 0f)
private val TitleFont = googleSansFlex(size = 32f, round = 100f)

// The letter spacing of Material is meant for Roboto.
private fun TextStyle.text() = copy(fontFamily = TextFont, letterSpacing = 0.em)
private fun TextStyle.title() =
    copy(fontFamily = TitleFont, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)

// Google Sans Flex looks larger than Roboto: running text is one point smaller than in Material.
private fun TextStyle.smaller() = copy(fontSize = (fontSize.value - 1).sp, lineHeight = (lineHeight.value - 2).sp)

val LuminoTypography = with(Typography()) {
    copy(
        displayLarge = displayLarge.title(),
        displayMedium = displayMedium.title(),
        displaySmall = displaySmall.title(),
        headlineLarge = headlineLarge.title(),
        headlineMedium = headlineMedium.title(),
        headlineSmall = headlineSmall.title(),
        titleLarge = titleLarge.title(),
        titleMedium = titleMedium.text().smaller(),
        titleSmall = titleSmall.text(),
        bodyLarge = bodyLarge.text().smaller(),
        bodyMedium = bodyMedium.text().smaller(),
        bodySmall = bodySmall.text(),
        labelLarge = labelLarge.text(),
        labelMedium = labelMedium.text(),
        labelSmall = labelSmall.text(),
    )
}

/** Title of the main screens. The pages and sheets inside them use headlineSmall, one step smaller. */
val HeaderTitleStyle = LuminoTypography.headlineMedium
