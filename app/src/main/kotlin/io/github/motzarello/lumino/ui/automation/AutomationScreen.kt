package io.github.motzarello.lumino.ui.automation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R

/** Placeholder until phase 3 of the plan. */
@Composable
fun AutomationScreen() {
    Scaffold(topBar = { LargeFlexibleTopAppBar(title = { Text(stringResource(R.string.ui_nav_automation)) }) }) { insets ->
        Column(
            Modifier.padding(insets).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier.size(144.dp).clip(MaterialShapes.SoftBurst.toShape()).background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, Modifier.size(56.dp), colors.onPrimaryContainer) }
            Text(
                stringResource(R.string.ui_automation_title),
                style = MaterialTheme.typography.headlineMediumEmphasized,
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
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.tertiaryContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = colors.onTertiaryContainer,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}
