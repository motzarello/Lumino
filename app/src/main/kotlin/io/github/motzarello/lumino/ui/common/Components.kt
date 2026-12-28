package io.github.motzarello.lumino.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

/** The main action of a screen: large, and changes shape when pressed. */
@Composable
fun HeroButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = ButtonDefaults.MediumContainerHeight,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(height),
        modifier = modifier.heightIn(min = height),
        colors = colors,
        contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = icon != null),
    ) {
        icon?.let {
            Icon(it, contentDescription = null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(text, style = ButtonDefaults.textStyleFor(height))
    }
}

data class GroupOption(val label: String, val selected: Boolean, val icon: ImageVector? = null, val onClick: () -> Unit)

/** Connected buttons, for one choice ([single]) or for several. */
@Composable
fun ConnectedGroup(options: List<GroupOption>, single: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option -> Item(option, index, options.lastIndex, single) }
    }
}

@Composable
private fun RowScope.Item(option: GroupOption, index: Int, last: Int, single: Boolean) {
    ToggleButton(
        checked = option.selected,
        onCheckedChange = { option.onClick() },
        modifier = Modifier
            .weight(1f)
            .heightIn(min = ButtonDefaults.MinHeight)
            .then(if (single) Modifier.semantics { role = Role.RadioButton } else Modifier),
        shapes = when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        },
    ) {
        option.icon?.let {
            Icon(it, contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        }
        Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmallEmphasized)
}
