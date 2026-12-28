package io.github.motzarello.lumino.ui.automation

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.AutoAwesome
import io.github.motzarello.lumino.ui.common.CheckSwitch
import io.github.motzarello.lumino.ui.common.CollapsingTitle
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.SectionLabel
import io.github.motzarello.lumino.ui.common.WideTitle
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.profiles.NoticeCard
import io.github.motzarello.lumino.ui.profiles.ProfileBadge
import io.github.motzarello.lumino.ui.profiles.ReplacedCard
import io.github.motzarello.lumino.ui.theme.HeaderTitleStyle
import io.github.motzarello.lumino.ui.theme.cardColor

/**
 * Which app shows which profile.
 *
 * @param automation null until phase 3 of the plan is ready: the page only says what it will do.
 * @param adding the button of the bar was pressed. [onAdded] is called when its sheet closes.
 */
@Composable
fun AutomationScreen(
    automation: Automation?,
    state: LuminoUiState,
    actions: LuminoActions,
    adding: Boolean,
    onAdded: () -> Unit,
    wide: Boolean,
    padding: PaddingValues,
) {
    val title = stringResource(R.string.ui_nav_automation)
    if (automation == null) return ComingSoonScreen(title, wide, padding)

    val listState = rememberLazyListState()
    val links = automation.state.links
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    // In a narrow window the profile of an app is in a sheet, not next to the list.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var explaining by rememberSaveable { mutableStateOf(false) }

    if (wide) {
        val direction = LocalLayoutDirection.current
        val bottom = padding.calculateBottomPadding()
        val shown = links.find { it.app.packageName == selected } ?: links.firstOrNull()
        Row(
            Modifier.padding(start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction)),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            AutomationList(
                automation, state, actions, shown?.app?.packageName, { selected = it }, { explaining = true },
                listState,
                PaddingValues(bottom = bottom + 16.dp),
                Modifier.width(360.dp).padding(top = padding.calculateTopPadding()).clip(ContentWindow(0.dp, 0.dp, RowsCorner)),
            ) { WideTitle(title) }
            if (shown == null) {
                Explanation(Modifier.weight(1f).padding(top = padding.calculateTopPadding(), bottom = bottom))
            } else {
                LinkPage(
                    link = shown,
                    index = links.indexOf(shown),
                    state = state,
                    actions = actions,
                    onChoose = { automation.actions.link(shown.app, it) },
                    onRemove = {
                        val index = links.indexOf(shown)
                        selected = (links.getOrNull(index + 1) ?: links.getOrNull(index - 1))?.app?.packageName
                        automation.actions.unlink(shown.app.packageName)
                    },
                    modifier = Modifier.weight(1f).padding(top = padding.calculateTopPadding() + 8.dp),
                    bottom = bottom + 16.dp,
                )
            }
        }
    } else {
        CollapsingTitle(
            title, HeaderTitleStyle, padding.calculateTopPadding(), listState, ContentWindow(ScreenMargin, ScreenMargin, RowsCorner),
        ) {
            AutomationList(
                automation, state, actions, null, { editing = it }, { explaining = true },
                listState,
                PaddingValues(ScreenMargin, 0.dp, ScreenMargin, padding.calculateBottomPadding()),
            )
        }
        links.find { it.app.packageName == editing }?.let { EditSheet(it, automation, state, actions) { editing = null } }
    }
    if (adding) NewLinkSheet(automation, state, actions, onAdded) { selected = it }
    if (explaining) BackgroundDialog({ explaining = false }, automation.actions::confirmBackground)
}

@Composable
private fun AutomationList(
    automation: Automation,
    state: LuminoUiState,
    actions: LuminoActions,
    selected: String?,
    onOpen: (String) -> Unit,
    onExplain: () -> Unit,
    listState: LazyListState,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
) {
    val motion = MaterialTheme.motionScheme
    val ui = automation.state

    @Composable
    fun LazyItemScope.moving() =
        Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())

    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (title != null) item(key = "title") { title() }
        if (ui.interrupted) item(key = "interrupted") { InterruptedCard(onExplain, moving()) }
        if (ui.on && state.replaced) item(key = "replaced") { ReplacedCard(state.lightPlayOff, actions, moving()) }
        item(key = "switch") { MainSwitch(ui, state.replaced, automation.actions::setOn, moving()) }
        if (!ui.ready) {
            item(key = "setup") { GroupLabel(R.string.ui_auto_setup, moving()) }
            item(key = "access") {
                SetupRow(
                    Icons.Rounded.Lock, R.string.ui_auto_access, R.string.ui_auto_access_text, ui.usageAccess, 0, 2,
                    automation.actions::grantUsageAccess, moving(),
                )
            }
            item(key = "background") {
                SetupRow(
                    Icons.Rounded.Refresh, R.string.ui_auto_background, R.string.ui_auto_background_text, ui.backgroundConfirmed, 1, 2,
                    onExplain, moving(),
                )
            }
        }
        item(key = "apps") { GroupLabel(R.string.ui_auto_apps, moving()) }
        itemsIndexed(ui.links, key = { _, link -> link.app.packageName }) { index, link ->
            val profile = state.profiles.find { it.id == link.profileId }
            SegmentedListItem(
                selected = link.app.packageName == selected,
                onClick = withTap { onOpen(link.app.packageName) },
                shapes = rowShapes(index, ui.links.size + 1),
                modifier = moving(),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                leadingContent = { AppIcon(link.app) },
                trailingContent = profile?.let { { ProfileBadge(it) } },
                supportingContent = profile?.let { { Text(it.name, Modifier.padding(top = 2.dp)) } },
            ) { RowTitle(link.app.name) }
        }
        item(key = "others") {
            val main = state.profiles.find { it.id == state.activeId }
            SegmentedListItem(
                shapes = rowShapes(ui.links.size, ui.links.size + 1),
                modifier = moving(),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                leadingContent = { RowIcon(Icons.Rounded.Home) },
                trailingContent = main?.let { { ProfileBadge(it) } },
                supportingContent = {
                    Text(main?.name ?: stringResource(R.string.ui_auto_original), Modifier.padding(top = 2.dp))
                },
            ) { RowTitle(stringResource(R.string.ui_auto_others)) }
        }
        item(key = "help") {
            Text(
                stringResource(R.string.ui_auto_others_text),
                moving().padding(start = 8.dp, top = 8.dp, end = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (ui.ready) {
            item(key = "background") {
                SegmentedListItem(
                    withTap(onExplain),
                    rowShapes(0, 1),
                    moving().padding(top = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                    leadingContent = { RowIcon(Icons.Rounded.Refresh) },
                    supportingContent = { Text(stringResource(R.string.ui_auto_background_done), Modifier.padding(top = 2.dp)) },
                ) { RowTitle(stringResource(R.string.ui_auto_background)) }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: Int, modifier: Modifier) =
    SectionLabel(stringResource(text), modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp))

/** The first thing on the page: takes the color of the theme when automation is on. */
@Composable
private fun MainSwitch(ui: AutomationUi, replaced: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(if (ui.on) colors.primaryContainer else cardColor, motion.defaultEffectsSpec(), label = "switch")
    val content by animateColorAsState(
        when {
            ui.on -> colors.onPrimaryContainer
            ui.ready -> colors.onSurface
            else -> colors.onSurfaceVariant
        },
        motion.defaultEffectsSpec(),
        label = "switch text",
    )
    val status = when {
        !ui.ready -> R.string.ui_auto_status_setup
        !ui.on -> R.string.ui_auto_status_off
        replaced -> R.string.ui_auto_status_paused
        ui.links.isEmpty() -> R.string.ui_auto_status_empty
        else -> R.string.ui_auto_status_on
    }
    Surface(
        checked = ui.on,
        onCheckedChange = {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChange(it)
        },
        modifier = modifier.fillMaxWidth().semantics { role = Role.Switch },
        enabled = ui.ready,
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content,
    ) {
        Row(
            Modifier.heightIn(min = 80.dp).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.ui_automation_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(status), style = MaterialTheme.typography.bodyMedium)
            }
            CheckSwitch(ui.on, enabled = ui.ready)
        }
    }
}

/** A step to do before automation can be turned on. Once done, it only says so. */
@Composable
private fun SetupRow(
    icon: ImageVector,
    title: Int,
    text: Int,
    done: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val doneText = stringResource(R.string.ui_auto_done)
    SegmentedListItem(
        withTap(onClick),
        rowShapes(index, count),
        modifier,
        enabled = !done,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = cardColor,
            disabledContainerColor = cardColor,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
            disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        leadingContent = { RowIcon(if (done) Icons.Rounded.Check else icon, active = done) },
        supportingContent = { Text(if (done) doneText else stringResource(text), Modifier.padding(top = 2.dp)) },
    ) { RowTitle(stringResource(title)) }
}

@Composable
private fun InterruptedCard(onExplain: () -> Unit, modifier: Modifier) = NoticeCard(modifier) {
    val colors = MaterialTheme.colorScheme
    Text(stringResource(R.string.ui_auto_interrupted), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.ui_auto_interrupted_text), style = MaterialTheme.typography.bodyMedium)
    Button(
        withTap(onExplain),
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.padding(top = 8.dp),
        colors = ButtonDefaults.buttonColors(colors.tertiary, colors.onTertiary),
    ) { Text(stringResource(R.string.ui_auto_check)) }
}

/** What to choose in the settings of the system, with the names they have there. */
@Composable
private fun BackgroundDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    var opened by rememberSaveable { mutableStateOf(false) }
    val open = {
        opened = true
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
    }
    val done = {
        onDone()
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
        title = { Text(stringResource(R.string.ui_auto_background)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.ui_auto_dialog_why))
                val steps = listOf(R.string.ui_auto_dialog_1, R.string.ui_auto_dialog_2, R.string.ui_auto_dialog_3)
                steps.forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${index + 1}",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text(stringResource(step), Modifier.weight(1f).padding(top = 4.dp))
                    }
                }
            }
        },
        // The next thing to do is the main button: first the settings, then the confirmation.
        confirmButton = {
            Button(withTap(if (opened) done else open), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(if (opened) R.string.ui_auto_dialog_done else R.string.ui_auto_dialog_open))
            }
        },
        dismissButton = {
            TextButton(withTap(if (opened) open else onDismiss), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(if (opened) R.string.ui_auto_dialog_open else R.string.ui_cancel))
            }
        },
    )
}

@Composable
private fun ComingSoonScreen(title: String, wide: Boolean, padding: PaddingValues) {
    if (wide) {
        Column(Modifier.padding(padding)) {
            WideTitle(title)
            Explanation(Modifier.weight(1f), soon = true)
        }
    } else {
        val scroll = rememberScrollState()
        CollapsingTitle(
            title, HeaderTitleStyle, padding.calculateTopPadding(), scroll, ContentWindow(ScreenMargin, ScreenMargin, RowsCorner),
        ) {
            Explanation(
                Modifier.verticalScroll(scroll).padding(horizontal = 24.dp).padding(bottom = padding.calculateBottomPadding()),
                soon = true,
            )
        }
    }
}

/** What the page is for, while there is nothing else to show. */
@Composable
private fun Explanation(modifier: Modifier, soon: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(144.dp).clip(MaterialShapes.SoftBurst.toShape()).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, Modifier.size(56.dp), colors.onPrimaryContainer) }
        Text(
            stringResource(R.string.ui_automation_title),
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (soon) R.string.ui_automation_text else R.string.ui_auto_explanation),
            Modifier.widthIn(max = 480.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (soon) {
            Text(
                stringResource(R.string.ui_automation_soon),
                Modifier.background(colors.tertiaryContainer, CircleShape).padding(horizontal = 16.dp, vertical = 8.dp),
                color = colors.onTertiaryContainer,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
