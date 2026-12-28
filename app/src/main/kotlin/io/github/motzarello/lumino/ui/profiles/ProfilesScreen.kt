package io.github.motzarello.lumino.ui.profiles

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import kotlinx.serialization.Serializable

@Serializable
data object ProfileListKey : NavKey

@Serializable
data class ProfileKey(val id: String, val isNew: Boolean = false) : NavKey

/** List and profile side by side on a wide window, one at a time otherwise. */
@Composable
fun ProfilesScreen(state: LuminoUiState, actions: LuminoActions, backStack: NavBackStack<NavKey>) {
    val window = currentWindowAdaptiveInfoV2()
    val directive = remember(window) { calculatePaneScaffoldDirective(window).copy(horizontalPartitionSpacerSize = 0.dp) }
    val twoPanes = directive.maxHorizontalPartitions > 1
    val newName = stringResource(R.string.ui_new_profile)

    fun open(key: ProfileKey) {
        backStack.removeAll { it is ProfileKey }
        backStack.add(key)
    }

    // On a wide window, start from the profile in use instead of an empty pane.
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(twoPanes) {
        if (!started && twoPanes && backStack.none { it is ProfileKey }) {
            (state.activeId ?: state.profiles.firstOrNull()?.id)?.let { open(ProfileKey(it)) }
        }
        started = true
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        sceneStrategies = listOf(rememberListDetailSceneStrategy<NavKey>(directive = directive)),
        entryProvider = entryProvider {
            entry<ProfileListKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { Placeholder() })) {
                ProfileList(
                    state = state,
                    actions = actions,
                    selectedId = if (twoPanes) backStack.filterIsInstance<ProfileKey>().lastOrNull()?.id else null,
                    onOpen = { open(ProfileKey(it)) },
                    onNew = {
                        val profile = Profile(Profile.newId(), newName, LedState.On(defaultCode))
                        actions.save(profile)
                        open(ProfileKey(profile.id, isNew = true))
                    },
                )
            }
            entry<ProfileKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                state.profiles.find { it.id == key.id }?.let { profile ->
                    ProfileDetail(
                        profile = profile,
                        state = state,
                        actions = actions,
                        startSection = if (key.isNew) ProfileSection.LIGHTS else ProfileSection.OVERVIEW,
                        onBack = if (twoPanes) null else ({ backStack.remove(key) }),
                        onDeleted = { backStack.remove(key) },
                    )
                }
            }
        },
    )
}

@Composable
private fun Placeholder() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.ui_choose_profile), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
