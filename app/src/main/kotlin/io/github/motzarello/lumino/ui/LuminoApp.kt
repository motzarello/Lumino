package io.github.motzarello.lumino.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.window.core.layout.WindowSizeClass
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.ui.automation.AutomationScreen
import io.github.motzarello.lumino.ui.profiles.ProfileListKey
import io.github.motzarello.lumino.ui.profiles.ProfilesScreen
import io.github.motzarello.lumino.ui.settings.SettingsItem
import io.github.motzarello.lumino.ui.settings.SettingsScreen

private enum class Destination(val label: Int, val icon: ImageVector) {
    PROFILES(R.string.ui_nav_profiles, Icons.Rounded.Palette),
    AUTOMATION(R.string.ui_nav_automation, Icons.Rounded.AutoAwesome),
    SETTINGS(R.string.ui_nav_settings, Icons.Rounded.Settings),
}

@Composable
fun LuminoApp(state: LuminoUiState, actions: LuminoActions, extraSettings: List<SettingsItem> = emptyList()) {
    var destination by rememberSaveable { mutableStateOf(Destination.PROFILES) }
    val profiles = rememberNavBackStack(ProfileListKey)
    val screens = rememberSaveableStateHolder()
    val wide = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    BackHandler(enabled = destination != Destination.PROFILES) { destination = Destination.PROFILES }

    NavigationSuiteScaffold(
        navigationItems = {
            Destination.entries.forEach {
                NavigationSuiteItem(
                    selected = it == destination,
                    onClick = { destination = it },
                    icon = { Icon(it.icon, contentDescription = null) },
                    label = { Text(stringResource(it.label)) },
                )
            }
        },
        navigationSuiteType = if (wide) NavigationSuiteType.WideNavigationRailCollapsed else NavigationSuiteType.ShortNavigationBarCompact,
        navigationItemVerticalArrangement = Arrangement.Center,
    ) {
        // Each screen is found again as it was left.
        screens.SaveableStateProvider(destination) {
            when (destination) {
                Destination.PROFILES -> ProfilesScreen(state, actions, profiles)
                Destination.AUTOMATION -> AutomationScreen()
                Destination.SETTINGS -> SettingsScreen(state, actions, extraSettings)
            }
        }
    }
}
