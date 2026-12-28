package io.github.motzarello.lumino.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.CollapsingTitle
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.Language
import io.github.motzarello.lumino.ui.common.Restore
import io.github.motzarello.lumino.ui.common.RowGroup
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.School
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.WideTitle
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.led.LedStrip
import io.github.motzarello.lumino.ui.profiles.summary
import io.github.motzarello.lumino.ui.theme.HeaderTitleStyle
import io.github.motzarello.lumino.ui.theme.cardColor

data class SettingsItem(val icon: ImageVector, val title: String, val text: String, val onClick: (() -> Unit)? = null)

/** @param extra rows added by the prototype. */
@Composable
fun SettingsScreen(
    state: LuminoUiState,
    actions: LuminoActions,
    wide: Boolean,
    padding: PaddingValues,
    extra: List<SettingsItem> = emptyList(),
) {
    val title = stringResource(R.string.ui_nav_settings)
    val scroll = rememberScrollState()
    val bottom = padding.calculateBottomPadding() + 16.dp
    if (wide) {
        val direction = LocalLayoutDirection.current
        Row(
            Modifier.padding(
                start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction),
                top = padding.calculateTopPadding(),
            ),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(
                Modifier.weight(1f).clip(ContentWindow(0.dp, 0.dp, RowsCorner)).verticalScroll(scroll).padding(bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Column {
                    WideTitle(title)
                    LightsRows(state, actions)
                }
                AppRows(actions, extra)
            }
            Identity(state, Modifier.weight(1f).align(Alignment.CenterVertically).padding(bottom = bottom))
        }
    } else {
        CollapsingTitle(
            title, HeaderTitleStyle, padding.calculateTopPadding(), scroll, ContentWindow(ScreenMargin, ScreenMargin, RowsCorner),
        ) {
            Column(
                Modifier.verticalScroll(scroll).padding(horizontal = ScreenMargin).padding(top = 8.dp, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                LightsRows(state, actions)
                AppRows(actions, extra)
                Identity(state, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun LightsRows(state: LuminoUiState, actions: LuminoActions) = RowGroup(stringResource(R.string.ui_group_lights)) {
    val permission = if (state.permissionGranted) R.string.ui_settings_permission_ok else R.string.ui_settings_permission_missing
    Item(
        SettingsItem(
            Icons.Rounded.Lock,
            stringResource(R.string.ui_settings_permission),
            stringResource(permission),
            if (state.permissionGranted) null else actions::grantPermission,
        ),
        0, 2,
    )
    Item(
        SettingsItem(
            Icons.Rounded.Restore,
            stringResource(R.string.ui_settings_restore),
            stringResource(R.string.ui_settings_restore_text),
            actions::restore,
        ),
        1, 2,
    )
}

@Composable
private fun AppRows(actions: LuminoActions, extra: List<SettingsItem>) = RowGroup(stringResource(R.string.ui_group_app)) {
    val intro = SettingsItem(
        Icons.Rounded.School,
        stringResource(R.string.ui_settings_intro),
        stringResource(R.string.ui_settings_intro_text),
        actions::showOnboarding,
    )
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val language = SettingsItem(
        Icons.Rounded.Language,
        stringResource(R.string.ui_settings_language),
        // The name of the language in that language, as in the list of the system.
        locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) },
    ) { context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, "package:${context.packageName}".toUri())) }
    val rows = listOf(language, intro) + extra
    rows.forEachIndexed { index, row -> Item(row, index, rows.size) }
}

/** The LEDs as they are now, with name and version of the app. */
@Composable
private fun Identity(state: LuminoUiState, modifier: Modifier) {
    val look = state.profiles.find { it.id == state.activeId && !state.replaced }?.look ?: LedState.Off
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LedStrip(
            look,
            stringResource(R.string.ui_strip_description, look.summary()),
            Modifier.widthIn(max = 480.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
        )
        Text("Lumino", Modifier.padding(top = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.ui_settings_about_text, state.version),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Item(item: SettingsItem, index: Int, count: Int) {
    val shapes = rowShapes(index, count)
    val colors = ListItemDefaults.segmentedColors(containerColor = cardColor)
    val icon = @Composable { RowIcon(item.icon) }
    val text = @Composable { Text(item.text, Modifier.padding(top = 2.dp)) }
    val title = @Composable { RowTitle(item.title) }
    val center = Alignment.CenterVertically
    if (item.onClick == null) {
        SegmentedListItem(
            shapes, verticalAlignment = center, colors = colors, leadingContent = icon, supportingContent = text, content = title,
        )
    } else {
        SegmentedListItem(
            withTap(item.onClick), shapes, verticalAlignment = center, colors = colors,
            leadingContent = icon, supportingContent = text, content = title,
        )
    }
}
