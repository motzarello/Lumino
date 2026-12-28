package io.github.motzarello.lumino.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.ui.profiles.label
import io.github.motzarello.lumino.ui.theme.HeaderTitleStyle
import io.github.motzarello.lumino.ui.theme.LuminoMotion

/** Adds the light vibration of a button. Selections and confirmations have their own, given where the result is known. */
@Composable
fun withTap(onClick: () -> Unit): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return {
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        onClick()
    }
}

/** The main action of a screen: large, and changes shape when pressed. A new text or color takes the place of the old one gradually. */
@Composable
fun HeroButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val height = ButtonDefaults.MediumContainerHeight
    val motion = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(container, motion.defaultEffectsSpec(), label = "container")
    val contentColor by animateColorAsState(content, motion.defaultEffectsSpec(), label = "content")
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(height),
        modifier = modifier.heightIn(min = height),
        colors = ButtonDefaults.buttonColors(containerColor, contentColor),
        contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = icon != null),
    ) {
        AnimatedContent(
            targetState = text to icon,
            transitionSpec = {
                (scaleIn(motion.fastSpatialSpec(), 0.8f) + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(scaleOut(motion.fastSpatialSpec(), 0.8f) + fadeOut(motion.fastEffectsSpec()))
                    .using(SizeTransform(clip = false) { _, _ -> motion.fastSpatialSpec() })
            },
            contentAlignment = Alignment.Center,
            label = "text",
        ) { (label, symbol) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                symbol?.let {
                    Icon(it, contentDescription = null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
                    Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
                }
                Text(label, maxLines = 1, style = ButtonDefaults.textStyleFor(height))
            }
        }
    }
}

data class GroupOption(
    val label: String,
    val selected: Boolean,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Connected buttons, to choose one.
 *
 * @param container background of the others. In a card it is the color of the page, on the page the one of the cards.
 */
@Composable
fun ConnectedGroup(
    options: List<GroupOption>,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.background,
) {
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            ConnectedButton(option, index, options.lastIndex, container, 8.dp, Modifier.weight(1f))
        }
    }
}

/** The same with more options than fit. */
@Composable
fun ScrollingConnectedGroup(options: List<GroupOption>, modifier: Modifier = Modifier) {
    val selected = options.indexOfFirst { it.selected }
    val label = rememberTextMeasurer().measure(options[selected].label, MaterialTheme.typography.labelLarge, maxLines = 1)
    val sidePadding = 20.dp
    ScrollingChoice(
        count = options.size,
        selected = selected,
        selectedWidth = with(LocalDensity.current) { label.size.width.toDp() } + sidePadding * 2,
        spacing = ButtonGroupDefaults.ConnectedSpaceBetween,
        modifier = modifier,
    ) { index ->
        ConnectedButton(options[index], index, options.lastIndex, MaterialTheme.colorScheme.background, sidePadding, Modifier)
    }
}

/**
 * Choices on one line, which scrolls up to the edges of its card. It opens with the chosen one in the middle, and only
 * a new choice moves there with an animation.
 *
 * @param selectedWidth width of the chosen one, needed before it is measured.
 */
@Composable
fun ScrollingChoice(
    count: Int,
    selected: Int,
    selectedWidth: Dp,
    spacing: Dp,
    modifier: Modifier = Modifier,
    item: @Composable (Int) -> Unit,
) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val side = 16.dp
    val density = LocalDensity.current
    // Also when the window changes width.
    val state = remember(maxWidth) {
        LazyListState(selected, with(density) { (side - (maxWidth - selectedWidth) / 2).roundToPx() })
    }
    var centered by remember(maxWidth) { mutableIntStateOf(selected) }
    LaunchedEffect(state, selected) {
        if (centered == selected) return@LaunchedEffect
        centered = selected
        val layout = state.layoutInfo
        val chosen = layout.visibleItemsInfo.find { it.index == selected } ?: return@LaunchedEffect
        val middle = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
        state.animateScrollBy((chosen.offset + chosen.size / 2 - middle).toFloat(), LuminoMotion.defaultSpatialSpec())
    }
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup(),
        state = state,
        contentPadding = PaddingValues(horizontal = side),
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) { items(count) { item(it) } }
}

@Composable
private fun ConnectedButton(
    option: GroupOption,
    index: Int,
    last: Int,
    container: Color,
    sidePadding: Dp,
    modifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    ToggleButton(
        checked = option.selected,
        onCheckedChange = {
            if (!option.selected) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                option.onClick()
            }
        },
        modifier = modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
        enabled = option.enabled,
        shapes = when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        },
        colors = ToggleButtonDefaults.colors(
            containerColor = container,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = sidePadding),
    ) { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** For the top of a page, where a plain icon would seem to float. */
@Composable
fun CircleButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledIconButton(
        onClick = withTap(onClick),
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.size(48.dp),
        colors = headerButtonColors(),
    ) { Icon(icon, contentDescription = label) }
}

@Composable
private fun headerButtonColors() = IconButtonDefaults.filledIconButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

class JoinedButton(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** Icon buttons joined in a group: round outside, almost straight where they meet. */
@Composable
fun JoinedButtons(buttons: List<JoinedButton>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        buttons.forEachIndexed { index, button ->
            fun shape(inner: Dp) = RoundedCornerShape(
                topStart = if (index == 0) 24.dp else inner,
                bottomStart = if (index == 0) 24.dp else inner,
                topEnd = if (index == buttons.lastIndex) 24.dp else inner,
                bottomEnd = if (index == buttons.lastIndex) 24.dp else inner,
            )
            FilledIconButton(
                onClick = withTap(button.onClick),
                shapes = IconButtonDefaults.shapes(shape(4.dp), shape(16.dp)),
                modifier = Modifier.size(width = 52.dp, height = 48.dp),
                colors = headerButtonColors(),
            ) { Icon(button.icon, contentDescription = button.label) }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** Large title of a main screen. It scrolls away with the content. */
@Composable
fun MainTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        // In line with the header and the LEDs of the profile next to the list.
        modifier.padding(start = 8.dp, top = 22.dp, bottom = 20.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = HeaderTitleStyle,
    )
}

/** What a row is about, in a circle with the colors of the wallpaper: stronger ones when the row is switched on. */
@Composable
fun RowIcon(icon: ImageVector, active: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val container by animateColorAsState(if (active) colors.primary else colors.primaryContainer, motion, label = "circle")
    val content by animateColorAsState(if (active) colors.onPrimary else colors.onPrimaryContainer, motion, label = "icon")
    Box(
        modifier = Modifier.size(40.dp).background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = content) }
}

/** Like [RowIcon], for the steps to follow in order. */
@Composable
fun RowNumber(number: Int) = Box(
    modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
    contentAlignment = Alignment.Center,
) { Text("$number", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleMedium) }

@Composable
fun RowTitle(text: String) =
    Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)

/** Every switch of the app: a check in the thumb when it is on. The row around it is the control. */
@Composable
fun CheckSwitch(checked: Boolean, enabled: Boolean = true) = Switch(
    checked = checked,
    onCheckedChange = null,
    enabled = enabled,
    thumbContent = if (checked) {
        { Icon(Icons.Rounded.Check, contentDescription = null, Modifier.size(SwitchDefaults.IconSize)) }
    } else {
        null
    },
)

/** Shapes of a row in a group. The corners follow when the group gets longer or shorter. */
@Composable
fun rowShapes(index: Int, count: Int): ListItemShapes {
    val motion = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
    val top by animateDpAsState(if (index == 0) RowsCorner else 4.dp, motion, label = "top corners")
    val bottom by animateDpAsState(if (index == count - 1) RowsCorner else 4.dp, motion, label = "bottom corners")
    return ListItemDefaults.shapes(shape = RoundedCornerShape(top, top, bottom, bottom))
}

/** Rows that belong together, below their name. */
@Composable
fun RowGroup(title: String, rows: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionLabel(title, Modifier.padding(start = 8.dp, bottom = 8.dp))
        rows()
    }
}
