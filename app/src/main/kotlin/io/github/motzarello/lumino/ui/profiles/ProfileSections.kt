package io.github.motzarello.lumino.ui.profiles

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.ui.common.ConnectedGroup
import io.github.motzarello.lumino.ui.common.GroupOption
import io.github.motzarello.lumino.ui.common.SectionLabel
import io.github.motzarello.lumino.ui.led.palette

val defaultCode = LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED)

@Composable
fun LightsSection(look: LedState, onChange: (LedState) -> Unit) {
    // Turning the light off and on again brings back the last choice.
    var last by remember { mutableStateOf((look as? LedState.On)?.code ?: defaultCode) }
    fun choose(code: LedCode) {
        last = code
        onChange(LedState.On(code))
    }
    ConnectedGroup(
        listOf(
            GroupOption(stringResource(R.string.ui_light_on), look is LedState.On) { onChange(LedState.On(last)) },
            GroupOption(stringResource(R.string.ui_light_off), look is LedState.Off) { onChange(LedState.Off) },
        ),
        single = true,
    )
    val code = (look as? LedState.On)?.code ?: return

    Section(R.string.ui_color) {
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Every color is always offered: a multicolor one switches to steady light, the only effect it works with.
            LedColor.entries.forEach { color ->
                Swatch(color, color == code.color) {
                    choose(code.copy(color = color, effect = if (color.isMulti) LedEffect.STEADY else code.effect))
                }
            }
        }
        Text(code.color.label(), style = MaterialTheme.typography.bodyMedium)
    }
    Section(R.string.ui_effect) {
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LedEffect.entries.forEach { effect ->
                FilterChip(
                    selected = effect == code.effect,
                    onClick = { choose(code.copy(effect = effect)) },
                    label = { Text(stringResource(effect.label)) },
                    enabled = code.color in effect.colors,
                )
            }
        }
    }
    Section(R.string.ui_zone) {
        ConnectedGroup(
            listOf(LedZone.BOTH, LedZone.LOGO, LedZone.TRAIL).map { zone ->
                GroupOption(stringResource(zone.label), zone == code.zone) { choose(code.copy(zone = zone)) }
            },
            single = true,
        )
    }
}

@Composable
fun WhenSection(scenes: Set<LedScene>, onChange: (Set<LedScene>) -> Unit) {
    Text(
        stringResource(R.string.ui_when_text),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        optionalScenes.forEachIndexed { index, scene ->
            SegmentedListItem(
                checked = scene in scenes,
                onCheckedChange = { onChange(if (it) scenes + scene else scenes - scene) },
                shapes = ListItemDefaults.segmentedShapes(index, optionalScenes.size),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                leadingContent = { Icon(scene.icon, contentDescription = null) },
                trailingContent = { Switch(checked = scene in scenes, onCheckedChange = null) },
                supportingContent = { Text(stringResource(scene.explanation)) },
            ) { Text(stringResource(scene.label), style = MaterialTheme.typography.titleMediumEmphasized) }
        }
    }
}

@Composable
private fun Section(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(stringResource(title))
        content()
    }
}

/** A circle that becomes a rounded square when chosen, like the expressive toggle buttons. */
@Composable
private fun Swatch(color: LedColor, selected: Boolean, onClick: () -> Unit) {
    val corner by animateDpAsState(
        if (selected) 14.dp else 24.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner",
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val label = color.label()
    val colors = color.palette
    Box(
        Modifier
            .size(48.dp)
            .clip(shape)
            .background(if (colors.size == 1) Brush.linearGradient(colors + colors) else Brush.sweepGradient(colors + colors.first()))
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black.copy(alpha = 0.8f))
    }
}
