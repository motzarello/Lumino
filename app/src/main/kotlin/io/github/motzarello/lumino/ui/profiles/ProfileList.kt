package io.github.motzarello.lumino.ui.profiles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.EmptyPage
import io.github.motzarello.lumino.ui.common.Lightbulb
import io.github.motzarello.lumino.ui.common.Palette
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.led.screenColor
import io.github.motzarello.lumino.ui.theme.barSpring
import io.github.motzarello.lumino.ui.theme.cardColor
import io.github.motzarello.lumino.ui.theme.surfaceSpring
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * @param created the profile just made: its row comes in with a movement of its own, then [onShown] is called.
 * @param alone nothing else on the screen says what to do when there are no profiles.
 */
@Composable
fun ProfileList(
    state: LuminoUiState,
    actions: LuminoActions,
    selectedId: String?,
    created: String?,
    onShown: () -> Unit,
    onOpen: (String) -> Unit,
    listState: LazyListState,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    alone: Boolean = false,
) {
    val motion = MaterialTheme.motionScheme
    val before = (if (title != null) 1 else 0) + (if (state.notice != null) 1 else 0) + if (state.replaced) 1 else 0
    val appear = remember(created) { Animatable(if (created != null) 0f else 1f) }
    LaunchedEffect(created) {
        val index = state.profiles.indexOfFirst { it.id == created }
        if (index < 0) return@LaunchedEffect
        coroutineScope {
            launch { listState.animateScrollToItem(index + before) }
            launch { appear.animateTo(1f, surfaceSpring()) }
        }
        onShown()
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (title != null) item(key = "title") { title() }
        state.notice?.let {
            item(key = "notice") {
                NoticeCard(Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())) {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.replaced) {
            item(key = "replaced") {
                ReplacedCard(
                    state.lightPlayOff,
                    actions,
                    Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()),
                )
            }
        }
        if (alone && state.profiles.isEmpty()) {
            item(key = "empty") {
                EmptyPage(
                    icon = Icons.Rounded.Palette,
                    title = R.string.ui_no_profiles,
                    text = R.string.ui_no_profiles_text,
                    modifier = Modifier.fillParentMaxHeight(0.7f).animateItem(),
                )
            }
        }
        itemsIndexed(state.profiles, key = { _, profile -> profile.id }) { index, profile ->
            ProfileRow(
                profile = profile,
                selected = profile.id == selectedId,
                active = profile.id == state.activeId && !state.replaced,
                shapes = rowShapes(index, state.profiles.size),
                onClick = { onOpen(profile.id) },
                modifier = Modifier
                    .animateItem(null, motion.defaultSpatialSpec(), motion.fastEffectsSpec())
                    .graphicsLayer {
                        val shown = if (profile.id == created) appear.value else 1f
                        alpha = shown.coerceIn(0f, 1f)
                        translationY = (1 - shown) * 48.dp.toPx()
                        scaleX = 0.9f + 0.1f * shown
                        scaleY = scaleX
                    },
            )
        }
    }
}

@Composable
fun ProfileRow(
    profile: Profile,
    selected: Boolean,
    active: Boolean,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val motion = MaterialTheme.motionScheme
    SegmentedListItem(
        selected = selected,
        onClick = withTap(onClick),
        shapes = shapes,
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
        leadingContent = { ProfileBadge(profile) },
        trailingContent = {
            AnimatedVisibility(
                active,
                enter = scaleIn(barSpring(), 0.6f) + fadeIn(motion.defaultEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec(), 0.6f) + fadeOut(motion.fastEffectsSpec()),
            ) { ActiveLabel() }
        },
        supportingContent = { Text(profile.whenSummary(), Modifier.padding(top = 2.dp)) },
    ) { RowTitle(profile.name) }
}

/**
 * The color of the profile, as the icons in the settings of a Pixel: a soft background, and the icon in a stronger tone
 * of the same color. The shape sets it apart from buttons.
 */
@Composable
fun ProfileBadge(profile: Profile) {
    val look = profile.look
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val tone = (look as? LedState.On)?.code?.color?.screenColor
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(
        // On the page color, not on the row, so that it stays the same when the row is selected.
        tone?.copy(alpha = if (dark) 0.3f else 0.24f)?.compositeOver(colors.surface) ?: colors.surfaceContainerHighest,
        motion.defaultEffectsSpec(),
        label = "badge",
    )
    val content by animateColorAsState(
        tone?.let { if (dark) lerp(it, Color.White, 0.3f) else lerp(it, Color.Black, 0.4f) } ?: colors.onSurfaceVariant,
        motion.defaultEffectsSpec(),
        label = "badge icon",
    )
    Box(
        Modifier.size(44.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(container),
        contentAlignment = Alignment.Center,
    ) {
        val icon = optionalScenes.firstOrNull { it in profile.scenes }?.icon ?: Icons.Rounded.Lightbulb
        Icon(icon, contentDescription = null, Modifier.size(24.dp), tint = content)
    }
}

@Composable
private fun ActiveLabel() {
    // The strongest pair of the theme: this is what one looks for in the list.
    val color = MaterialTheme.colorScheme.onPrimary
    Box(
        Modifier.size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Check, stringResource(R.string.ui_active), Modifier.size(20.dp), tint = color) }
}

@Composable
fun NoticeCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) = Card(
    modifier.fillMaxWidth().padding(bottom = 16.dp),
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.tertiaryContainer),
) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content) }

@Composable
fun ReplacedCard(lightPlayOff: Boolean, actions: LuminoActions, modifier: Modifier) = NoticeCard(modifier) {
    val title = if (lightPlayOff) R.string.ui_light_play_off_title else R.string.ui_replaced_title
    val text = if (lightPlayOff) R.string.ui_light_play_off_text else R.string.ui_replaced_text
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            withTap(actions::applyAgain),
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(
                MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary,
            ),
        ) { Text(stringResource(if (lightPlayOff) R.string.ui_light_play_on else R.string.ui_apply_again)) }
        // Nothing else to keep: the profile is only waiting.
        if (!lightPlayOff) {
            TextButton(
                withTap(actions::keepCurrentLights),
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
            ) { Text(stringResource(R.string.ui_keep_current)) }
        }
    }
}
