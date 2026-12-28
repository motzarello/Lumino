package io.github.motzarello.lumino.ui.profiles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.ui.common.CheckSwitch
import io.github.motzarello.lumino.ui.common.ConnectedGroup
import io.github.motzarello.lumino.ui.common.GroupOption
import io.github.motzarello.lumino.ui.common.Lightbulb
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.ScrollingChoice
import io.github.motzarello.lumino.ui.common.ScrollingConnectedGroup
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.led.palette
import io.github.motzarello.lumino.ui.theme.barSpring
import io.github.motzarello.lumino.ui.theme.cardColor

val defaultCode = LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED)

@Composable
fun LightsSection(look: LedState, onChange: (LedState) -> Unit) {
    // Turning the LEDs off and on again brings back the last choice.
    var last by remember { mutableStateOf((look as? LedState.On)?.code ?: defaultCode) }
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val on = look is LedState.On
    val code = (look as? LedState.On)?.code ?: last
    fun choose(new: LedCode) {
        if (new == code) return
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        last = new
        onChange(LedState.On(new))
    }
    Column {
        SegmentedListItem(
            checked = on,
            onCheckedChange = {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(if (it) LedState.On(last) else LedState.Off)
            },
            shapes = rowShapes(0, if (on) 2 else 1),
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
            leadingContent = { RowIcon(Icons.Rounded.Lightbulb, active = on) },
            trailingContent = { CheckSwitch(on) },
            supportingContent = { Text(stringResource(R.string.ui_lights_on_text), Modifier.padding(top = 2.dp)) },
        ) { RowTitle(stringResource(R.string.ui_lights_on)) }
        AnimatedVisibility(
            on,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.slowEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            Column(
                Modifier.padding(top = ListItemDefaults.SegmentedGap),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                CardSection(R.string.ui_color, wholeWidth = true) {
                    ScrollingChoice(LedColor.entries.size, LedColor.entries.indexOf(code.color), SwatchSize, spacing = 8.dp) { index ->
                        // Every color is always offered: one that does not work with the effect switches to steady light.
                        val color = LedColor.entries[index]
                        Swatch(color, color == code.color) {
                            choose(code.copy(color = color, effect = if (color in code.effect.colors) code.effect else LedEffect.STEADY))
                        }
                    }
                }
                CardSection(R.string.ui_effect, wholeWidth = true) {
                    ScrollingConnectedGroup(
                        LedEffect.entries.map { effect ->
                            GroupOption(stringResource(effect.label), effect == code.effect, code.color in effect.colors) {
                                choose(code.copy(effect = effect))
                            }
                        },
                    )
                }
                CardSection(R.string.ui_zone, last = true) {
                    ConnectedGroup(
                        listOf(LedZone.BOTH, LedZone.LOGO, LedZone.TRAIL).map { zone ->
                            GroupOption(stringResource(zone.label), zone == code.zone) { choose(code.copy(zone = zone)) }
                        },
                    )
                }
            }
        }
    }
}

/** Situations as tiles, like the quick settings of Android: two columns, or one when the text is very large. */
@Composable
fun WhenSection(scenes: Set<LedScene>, onChange: (Set<LedScene>) -> Unit) {
    val columns = if (LocalDensity.current.fontScale > 1.5f) 1 else 2
    val rows = optionalScenes.chunked(columns)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        rows.forEachIndexed { row, tiles ->
            Row(
                Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                tiles.forEachIndexed { column, scene ->
                    val top = row == 0
                    val bottom = row == rows.lastIndex
                    val start = column == 0
                    val end = column == tiles.lastIndex
                    SceneTile(
                        scene = scene,
                        checked = scene in scenes,
                        onCheckedChange = { onChange(if (it) scenes + scene else scenes - scene) },
                        outer = listOf(top && start, top && end, bottom && end, bottom && start),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.ui_when_text),
            Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** The whole tile is the switch: it takes color, and its corners become round. [outer] are the corners of the group. */
@Composable
private fun SceneTile(
    scene: LedScene,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    outer: List<Boolean>,
    modifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(
        if (checked) colors.secondaryContainer else cardColor, motion.defaultEffectsSpec(), label = "tile",
    )
    val content by animateColorAsState(
        if (checked) colors.onSecondaryContainer else colors.onSurface, motion.defaultEffectsSpec(), label = "tile text",
    )
    val inner by animateDpAsState(if (checked) RowsCorner else 4.dp, motion.defaultSpatialSpec(), label = "tile corner")
    val (topStart, topEnd, bottomEnd, bottomStart) = outer.map { if (it) RowsCorner else inner.coerceAtLeast(0.dp) }
    Surface(
        checked = checked,
        onCheckedChange = {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onCheckedChange(it)
        },
        modifier = modifier.semantics { role = Role.Switch },
        shape = RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart),
        color = container,
        contentColor = content,
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(scene.icon, active = checked)
            Column {
                RowTitle(stringResource(scene.label))
                Text(
                    stringResource(scene.explanation),
                    color = if (checked) content else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/**
 * One more row of the group, with a choice that needs the whole width.
 *
 * @param wholeWidth for content that scrolls sideways: it goes up to the edges of the card.
 */
@Composable
private fun CardSection(title: Int, last: Boolean = false, wholeWidth: Boolean = false, content: @Composable () -> Unit) {
    val bottom = if (last) RowsCorner else 4.dp
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp, 4.dp, bottom, bottom))
            .background(cardColor)
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) { RowTitle(stringResource(title)) }
        Box(Modifier.padding(horizontal = if (wholeWidth) 0.dp else 16.dp)) { content() }
    }
}

private val SwatchSize = 48.dp

/** A circle that becomes a rounded square when chosen, like the expressive toggle buttons. */
@Composable
private fun Swatch(color: LedColor, selected: Boolean, onClick: () -> Unit) {
    val chosen by animateFloatAsState(if (selected) 1f else 0f, barSpring(), label = "chosen")
    val label = color.label()
    val shape = RoundedCornerShape((24 - 10 * chosen).dp)
    val colors = color.palette
    Box(
        Modifier
            .size(SwatchSize)
            .clip(shape)
            .background(if (colors.size == 1) Brush.linearGradient(colors + colors) else Brush.sweepGradient(colors + colors.first()))
            .border((3 * chosen.coerceIn(0f, 1f)).dp, MaterialTheme.colorScheme.onSurface.copy(alpha = chosen.coerceIn(0f, 1f)), shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Check,
            contentDescription = null,
            Modifier.graphicsLayer {
                scaleX = chosen.coerceAtLeast(0f)
                scaleY = scaleX
                alpha = chosen.coerceIn(0f, 1f)
            },
            tint = Color.Black.copy(alpha = 0.8f),
        )
    }
}
