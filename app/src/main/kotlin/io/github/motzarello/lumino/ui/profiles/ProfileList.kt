package io.github.motzarello.lumino.ui.profiles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.led.screenColor

@Composable
fun ProfileList(
    state: LuminoUiState,
    actions: LuminoActions,
    selectedId: String?,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
) {
    val listState = rememberLazyListState()
    // A new profile is added at the end: bring it into view.
    var count by remember { mutableIntStateOf(state.profiles.size) }
    LaunchedEffect(state.profiles.size) {
        if (state.profiles.size > count) listState.animateScrollToItem(state.profiles.lastIndex)
        count = state.profiles.size
    }
    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.ui_nav_profiles)) },
                actions = {
                    FilledTonalButton(onNew, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(end = 12.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
                        Text(stringResource(R.string.ui_new_profile), Modifier.padding(start = ButtonDefaults.IconSpacing))
                    }
                },
            )
        },
    ) { insets ->
        Column(Modifier.padding(insets).fillMaxSize()) {
            AnimatedVisibility(state.replaced) { ReplacedCard(actions) }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (state.profiles.isEmpty()) item { Text(stringResource(R.string.ui_no_profiles), Modifier.padding(16.dp)) }
                itemsIndexed(state.profiles, key = { _, profile -> profile.id }) { index, profile ->
                    SegmentedListItem(
                        selected = profile.id == selectedId,
                        onClick = { onOpen(profile.id) },
                        shapes = ListItemDefaults.segmentedShapes(index, state.profiles.size),
                        modifier = Modifier.animateItem(),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        leadingContent = { ProfileBadge(profile) },
                        trailingContent = if (profile.id == state.activeId && !state.replaced) {
                            { ActiveLabel() }
                        } else {
                            null
                        },
                        supportingContent = { Text(profile.whenSummary(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    ) {
                        Text(
                            profile.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                    }
                }
            }
        }
    }
}

/** The color of the profile, in a shape that sets it apart from buttons. */
@Composable
private fun ProfileBadge(profile: Profile) {
    val look = profile.look
    val color = if (look is LedState.On) look.code.color.screenColor else MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier.size(44.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(color),
        contentAlignment = Alignment.Center,
    ) {
        val icon = optionalScenes.firstOrNull { it in profile.scenes }?.icon ?: Icons.Rounded.Lightbulb
        Icon(icon, contentDescription = null, Modifier.size(22.dp), tint = Color.Black.copy(alpha = 0.75f))
    }
}

@Composable
fun ActiveLabel(modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = MaterialTheme.colorScheme.onTertiaryContainer
        Icon(Icons.Rounded.Check, contentDescription = null, Modifier.size(16.dp), tint = color)
        Text(stringResource(R.string.ui_active), color = color, style = MaterialTheme.typography.labelMediumEmphasized)
    }
}

@Composable
private fun ReplacedCard(actions: LuminoActions) {
    Card(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.ui_replaced_title), style = MaterialTheme.typography.titleMediumEmphasized)
            Text(stringResource(R.string.ui_replaced_text), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    actions::applyAgain,
                    colors = ButtonDefaults.buttonColors(
                        MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary,
                    ),
                ) { Text(stringResource(R.string.ui_apply_again)) }
                TextButton(
                    actions::keepCurrentLights,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
                ) { Text(stringResource(R.string.ui_keep_current)) }
            }
        }
    }
}
