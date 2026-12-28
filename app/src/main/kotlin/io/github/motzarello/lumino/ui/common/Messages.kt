package io.github.motzarello.lumino.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Short messages in a pill as wide as their text. The host is the one of the Material snackbar, which
 * takes care of the time on screen and of screen readers. There is no room for an action.
 */
@Composable
fun Messages(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).wrapContentWidth(),
            // A pill with one line of text, still a rounded box with more.
            shape = RoundedCornerShape(24.dp),
            // Like the pill of the bar. The selected rows below already use secondaryContainer.
            color = MaterialTheme.colorScheme.secondary,
            shadowElevation = 3.dp,
        ) {
            Text(
                text = it.visuals.message,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                textAlign = TextAlign.Center,
                // Two lines of about the same width, not a last word on its own.
                style = MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading),
            )
        }
    }
}
