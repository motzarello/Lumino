package io.github.motzarello.lumino.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.SectionLabel

data class SettingsItem(val icon: ImageVector, val title: String, val text: String, val onClick: (() -> Unit)? = null)

/** @param extra rows added by the prototype. */
@Composable
fun SettingsScreen(state: LuminoUiState, actions: LuminoActions, extra: List<SettingsItem> = emptyList()) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(title = { Text(stringResource(R.string.ui_nav_settings)) }, scrollBehavior = scroll)
        },
    ) { insets ->
        Column(
            Modifier
                .padding(insets)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel(stringResource(R.string.ui_group_lights), Modifier.padding(start = 16.dp))
            Group(
                listOf(
                    SettingsItem(
                        Icons.Rounded.Lock,
                        stringResource(R.string.ui_settings_permission),
                        stringResource(
                            if (state.permissionGranted) R.string.ui_settings_permission_ok else R.string.ui_settings_permission_missing,
                        ),
                        if (state.permissionGranted) null else actions::grantPermission,
                    ),
                    SettingsItem(
                        Icons.Rounded.Restore,
                        stringResource(R.string.ui_settings_restore),
                        stringResource(R.string.ui_settings_restore_text),
                        actions::restore,
                    ),
                ),
            )
            SectionLabel(stringResource(R.string.ui_group_app), Modifier.padding(start = 16.dp, top = 16.dp))
            Group(
                listOf(
                    SettingsItem(
                        Icons.Rounded.School,
                        stringResource(R.string.ui_settings_intro),
                        stringResource(R.string.ui_settings_intro_text),
                        actions::showOnboarding,
                    ),
                    SettingsItem(
                        Icons.Rounded.Info,
                        stringResource(R.string.ui_settings_about),
                        stringResource(R.string.ui_settings_about_text, state.version),
                    ),
                ) + extra,
            )
        }
    }
}

@Composable
private fun Group(items: List<SettingsItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        items.forEachIndexed { index, item ->
            val shapes = ListItemDefaults.segmentedShapes(index, items.size)
            val colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            val icon = @Composable { Icon(item.icon, contentDescription = null) }
            val text = @Composable { Text(item.text) }
            val title = @Composable { Text(item.title, style = MaterialTheme.typography.titleMediumEmphasized) }
            if (item.onClick == null) {
                SegmentedListItem(shapes, colors = colors, leadingContent = icon, supportingContent = text, content = title)
            } else {
                SegmentedListItem(
                    item.onClick, shapes, colors = colors, leadingContent = icon, supportingContent = text, content = title,
                )
            }
        }
    }
}
