package io.github.motzarello.lumino.ui.automation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import io.github.motzarello.lumino.ui.common.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.ui.common.CollapsingTitle
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.WideTitle
import io.github.motzarello.lumino.ui.theme.HeaderTitleStyle

/** Placeholder until phase 3 of the plan. */
@Composable
fun AutomationScreen(wide: Boolean, padding: PaddingValues) {
    val title = stringResource(R.string.ui_nav_automation)
    if (wide) {
        Column(Modifier.padding(padding)) {
            WideTitle(title)
            ComingSoon(Modifier.weight(1f))
        }
    } else {
        val scroll = rememberScrollState()
        CollapsingTitle(
            title, HeaderTitleStyle, padding.calculateTopPadding(), scroll, ContentWindow(ScreenMargin, ScreenMargin, RowsCorner),
        ) { ComingSoon(Modifier.verticalScroll(scroll).padding(horizontal = 24.dp).padding(bottom = padding.calculateBottomPadding())) }
    }
}

@Composable
private fun ComingSoon(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(144.dp).clip(MaterialShapes.SoftBurst.toShape()).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, Modifier.size(56.dp), colors.onPrimaryContainer) }
        Text(
            stringResource(R.string.ui_automation_title),
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.ui_automation_text),
            Modifier.widthIn(max = 480.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.ui_automation_soon),
            Modifier.background(colors.tertiaryContainer, CircleShape).padding(horizontal = 16.dp, vertical = 8.dp),
            color = colors.onTertiaryContainer,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
