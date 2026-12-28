package io.github.motzarello.lumino.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext

@Composable
fun LuminoTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    MaterialExpressiveTheme(
        // The page has a tint, and the cards on it are brighter, like in the settings of Android.
        colorScheme = (if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context))
            .let { it.copy(background = it.surfaceContainer) },
        motionScheme = LuminoMotion,
        typography = LuminoTypography,
    ) {
        // Text that is not in a card lies straight on the background, without a surface that gives it its color.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content = content)
    }
}

/** For everything that lies on the background: rows, cards and the bar. */
val cardColor @Composable get() = MaterialTheme.colorScheme.surfaceBright
