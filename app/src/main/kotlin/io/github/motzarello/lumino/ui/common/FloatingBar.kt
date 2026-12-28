package io.github.motzarello.lumino.ui.common

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalFloatingToolbar
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.github.motzarello.lumino.ui.profiles.label
import io.github.motzarello.lumino.ui.theme.barSpring
import io.github.motzarello.lumino.ui.theme.cardColor
import kotlin.math.abs
import kotlin.math.tanh

private val Margin = 16.dp
private val BarPadding = 8.dp
private val ItemHeight = 48.dp
private val ItemPadding = 16.dp
private val ItemGap = 4.dp
private val IconSize = 24.dp
private val LabelGap = 8.dp
private val CollapsedWidth = ItemPadding * 2 + IconSize

// The button and its distance from the bar are the ones of Material.
private val ButtonSize = 56.dp
private val ButtonSpace = 64.dp

/** An item of the bar: an icon, with its name when it is selected. */
interface BarTab {
    @get:StringRes
    val label: Int
    val icon: ImageVector
    val selectedIcon: ImageVector
}

/** Space that scrolling content leaves at the bottom, so that the bar never covers the last item. */
val FloatingBarSpace = FloatingToolbarDefaults.ContainerSize + Margin

/** The same at the left, when the bar is vertical. */
val SideBarSpace = Margin + FloatingToolbarDefaults.ContainerSize

/** Fades the scrolling content into the background, from just above the bar to the edge of the screen. */
@Composable
fun FloatingBarFade(bottomInset: Dp, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    Spacer(
        modifier
            .fillMaxWidth()
            .height(bottomInset + FloatingBarSpace + 40.dp)
            .background(
                Brush.verticalGradient(
                    0f to background.copy(alpha = 0f),
                    0.5f to background.copy(alpha = 0.6f),
                    1f to background,
                ),
            ),
    )
}

/**
 * Navigation between the main screens, as in Tirada, with the main action of the current one in the button next to it.
 * Without an [action] the button leaves and the bar moves to the middle.
 */
@Composable
fun <T : BarTab> FloatingBar(
    tabs: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    action: Boolean,
    actionButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.padding(horizontal = Margin)) {
        val labelWidths = labelWidths(tabs)
        // Wide enough for the longest label, so that the bar has the same width on every screen.
        val expandedWidth = CollapsedWidth + LabelGap + labelWidths.max()
        val showLabels =
            BarPadding * 2 + expandedWidth + (ItemGap + CollapsedWidth) * tabs.lastIndex + ButtonSpace <= maxWidth
        val alone by aloneness(action)
        Row(
            modifier = Modifier.offset(x = ButtonSpace / 2 * alone),
            horizontalArrangement = Arrangement.spacedBy(ButtonSpace - ButtonSize),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier.border(1.dp, barEdge, CircleShape),
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(toolbarContainerColor = cardColor),
                // The toolbar cuts its content here: the side padding is inside, or it would cut the bounce of the pill.
                contentPadding = PaddingValues(vertical = BarPadding),
                expandedShadowElevation = 0.dp,
            ) {
                BarItems(
                    tabs = tabs,
                    selected = selected,
                    onSelect = onSelect,
                    pillWidth = if (showLabels) expandedWidth else CollapsedWidth,
                    labelWidths = if (showLabels) labelWidths else null,
                )
            }
            ActionSlot(action, actionButton)
        }
    }
}

/**
 * The same bar, vertical, for the left side of a wide window. Only icons: a label would make it too wide, and the title
 * of the screen already has the name.
 */
@Composable
fun <T : BarTab> SideBar(
    tabs: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    action: Boolean,
    actionButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val alone by aloneness(action)
    Column(
        modifier = modifier.padding(start = Margin).offset(y = ButtonSpace / 2 * alone),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ButtonSpace - ButtonSize),
    ) {
        VerticalFloatingToolbar(
            expanded = true,
            modifier = Modifier.border(1.dp, barEdge, CircleShape),
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(toolbarContainerColor = cardColor),
            contentPadding = PaddingValues(horizontal = BarPadding),
            expandedShadowElevation = 0.dp,
        ) {
            SideBarItems(tabs, selected, onSelect)
        }
        ActionSlot(action, actionButton)
    }
}

/** The bar has a thin edge in place of a shadow. */
private val barEdge @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)

/** 1 when the screen has no main action. */
@Composable
private fun aloneness(action: Boolean) =
    animateFloatAsState(if (action) 0f else 1f, barSpring(), label = "bar without button")

@Composable
private fun ActionSlot(visible: Boolean, button: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    Box(Modifier.size(ButtonSize)) {
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(barSpring()) + fadeIn(motion.defaultEffectsSpec()),
            exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) { button() }
    }
}

/** The main action of a screen. */
@Composable
fun ActionButton(icon: ImageVector, label: String, onClick: () -> Unit, vertical: Boolean, modifier: Modifier = Modifier) {
    WithTooltip(label, if (vertical) TooltipAnchorPosition.Right else TooltipAnchorPosition.Above) {
        val colors = FloatingToolbarDefaults.standardFloatingToolbarColors()
        FloatingActionButton(
            onClick = withTap(onClick),
            modifier = modifier,
            containerColor = colors.fabContainerColor,
            contentColor = colors.fabContentColor,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        ) { Icon(icon, contentDescription = label) }
    }
}

@Composable
private fun WithTooltip(label: String, position: TooltipAnchorPosition, content: @Composable () -> Unit) = TooltipBox(
    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(position),
    tooltip = { PlainTooltip { Text(label) } },
    state = rememberTooltipState(),
    content = content,
)

@Composable
private fun <T : BarTab> SideBarItems(tabs: List<T>, selected: T, onSelect: (T) -> Unit) {
    val position by animateFloatAsState(tabs.indexOf(selected).toFloat(), barSpring(), label = "selected item")
    val step = CollapsedWidth + ItemGap
    Box(Modifier.padding(vertical = BarPadding).selectableGroup()) {
        Box(
            Modifier
                .offset(y = step * position)
                .size(width = ItemHeight, height = CollapsedWidth)
                .background(MaterialTheme.colorScheme.secondary, CircleShape),
        )
        Column(verticalArrangement = Arrangement.spacedBy(ItemGap)) {
            tabs.forEachIndexed { index, tab ->
                val label = stringResource(tab.label)
                val closeness = (1 - abs(position - index)).coerceIn(0f, 1f)
                WithTooltip(label, TooltipAnchorPosition.Right) {
                    Box(
                        modifier = Modifier
                            .size(width = ItemHeight, height = CollapsedWidth)
                            .clip(CircleShape)
                            .selectable(selected = tab == selected, role = Role.Tab, onClick = { onSelect(tab) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (tab == selected) tab.selectedIcon else tab.icon,
                            contentDescription = label,
                            tint = lerp(LocalContentColor.current, MaterialTheme.colorScheme.onSecondary, closeness),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun labelWidths(tabs: List<BarTab>): List<Dp> = with(LocalDensity.current) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    tabs.map { measurer.measure(stringResource(it.label), style, maxLines = 1).size.width.toDp() + 1.dp }
}

/**
 * One pill slides between the items. A single animation moves the pill, opens the selected item and closes the other
 * ones, so that they stay aligned.
 */
@Composable
private fun <T : BarTab> BarItems(
    tabs: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    pillWidth: Dp,
    labelWidths: List<Dp>?,
) {
    val position by animateFloatAsState(tabs.indexOf(selected).toFloat(), barSpring(), label = "selected item")
    // The spring moves the pill with its label past the selected item. Everything else stops there, or the next item
    // would start to open and show its label.
    val target = tabs.indexOf(selected).toFloat()
    val from = remember(selected) { position }
    val progress = position.coerceIn(minOf(from, target), maxOf(from, target))
    fun openness(index: Int) = (1 - abs(progress - index)).coerceAtLeast(0f)
    // Stronger after a long way, but never out of the bar.
    val bounce = BarPadding * tanh((CollapsedWidth + ItemGap) * (position - progress) / BarPadding)
    Box(
        Modifier
            .padding(horizontal = BarPadding)
            .size(width = pillWidth + (ItemGap + CollapsedWidth) * tabs.lastIndex, height = ItemHeight)
            .selectableGroup(),
    ) {
        // The usual secondaryContainer is too close to the bar color: the selected state needs 3:1.
        Box(
            Modifier
                .offset(x = (CollapsedWidth + ItemGap) * progress + bounce)
                .size(width = pillWidth, height = ItemHeight)
                .background(MaterialTheme.colorScheme.secondary, CircleShape),
        )
        tabs.forEachIndexed { index, tab ->
            // 1 when the item is open, 0 when it is closed.
            val openness = openness(index)
            var x = 0.dp
            for (before in 0 until index) x += lerp(CollapsedWidth, pillWidth, openness(before)) + ItemGap
            BarItem(
                tab = tab,
                selected = tab == selected,
                openness = openness,
                width = lerp(CollapsedWidth, pillWidth, openness),
                labelWidth = labelWidths?.get(index),
                onClick = { onSelect(tab) },
                modifier = Modifier.offset(x = if (openness == 1f) x + bounce else x),
            )
        }
    }
}

@Composable
private fun BarItem(
    tab: BarTab,
    selected: Boolean,
    openness: Float,
    width: Dp,
    labelWidth: Dp?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(tab.label)
    val color = lerp(LocalContentColor.current, MaterialTheme.colorScheme.onSecondary, openness)
    // Centers icon and label in the open pill, even when the label is not the longest one.
    val contentWidth = IconSize + if (labelWidth == null) 0.dp else LabelGap + labelWidth
    val start = lerp((CollapsedWidth - IconSize) / 2, (width - contentWidth) / 2, openness)
    Row(
        modifier = modifier
            .size(width = width, height = ItemHeight)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .padding(start = start),
        horizontalArrangement = Arrangement.spacedBy(LabelGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = label, tint = color)
        if (labelWidth != null && openness > 0f) {
            Text(
                text = label,
                // The icon already has the name, also when the label is hidden.
                modifier = Modifier.alpha(openness).clearAndSetSemantics {},
                color = color,
                style = MaterialTheme.typography.labelLarge,
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}
