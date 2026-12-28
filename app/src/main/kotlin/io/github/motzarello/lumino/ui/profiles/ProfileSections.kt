package io.github.motzarello.lumino.ui.profiles

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import io.github.motzarello.lumino.ui.common.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
                    ScrollingChoice(LedColor.entries.size, LedColor.entries.indexOf(code.color), spacing = 8.dp) { index ->
                        // Every color is always offered: a multicolor one switches to steady light, the only effect it works with.
                        val color = LedColor.entries[index]
                        Swatch(color, color == code.color) {
                            choose(code.copy(color = color, effect = if (color.isMulti) LedEffect.STEADY else code.effect))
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

@Composable
fun WhenSection(scenes: Set<LedScene>, onChange: (Set<LedScene>) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        optionalScenes.forEachIndexed { index, scene ->
            SegmentedListItem(
                checked = scene in scenes,
                onCheckedChange = {
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onChange(if (it) scenes + scene else scenes - scene)
                },
                shapes = rowShapes(index, optionalScenes.size),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                leadingContent = { RowIcon(scene.icon, active = scene in scenes) },
                trailingContent = { CheckSwitch(scene in scenes) },
                supportingContent = { Text(stringResource(scene.explanation), Modifier.padding(top = 2.dp)) },
            ) { RowTitle(stringResource(scene.label)) }
        }
        Text(
            stringResource(R.string.ui_when_text),
            Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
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

/** A circle that becomes a rounded square when chosen, like the expressive toggle buttons. */
@Composable
private fun Swatch(color: LedColor, selected: Boolean, onClick: () -> Unit) {
    val chosen by animateFloatAsState(if (selected) 1f else 0f, barSpring(), label = "chosen")
    val label = color.label()
    val shape = RoundedCornerShape((24 - 10 * chosen).dp)
    val colors = color.palette
    Box(
        Modifier
            .size(48.dp)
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
