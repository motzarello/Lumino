package io.github.motzarello.lumino.ui.automation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.CircleButton
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.HeroButton
import io.github.motzarello.lumino.ui.common.Lightbulb
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.SectionLabel
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.led.LedStrip
import io.github.motzarello.lumino.ui.profiles.NoticeCard
import io.github.motzarello.lumino.ui.profiles.ProfileBadge
import io.github.motzarello.lumino.ui.profiles.summary
import io.github.motzarello.lumino.ui.profiles.whenSummary
import io.github.motzarello.lumino.ui.theme.cardColor
import io.github.motzarello.lumino.ui.theme.slideAndFade
import kotlinx.coroutines.launch

@Composable
fun AppIcon(app: AppEntry, size: Dp = 40.dp) {
    if (app.icon == null) RowIcon(Icons.Rounded.Lightbulb) else Image(app.icon, contentDescription = null, Modifier.size(size))
}

/** The profile of one app, next to the list. */
@Composable
internal fun LinkPage(
    link: AppLink,
    index: Int,
    state: LuminoUiState,
    actions: LuminoActions,
    onChoose: (String) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier,
    bottom: Dp,
) = Column(modifier) {
    AnimatedContent(
        link.app to index,
        transitionSpec = { slideAndFade(targetState.second > initialState.second, vertical = true) using null },
        contentKey = { it.first.packageName },
        label = "app",
    ) { (app, _) ->
        LinkHeader(app) { CircleButton(Icons.Rounded.Delete, stringResource(R.string.ui_auto_remove), onRemove) }
    }
    ProfileChoice(link.app, link.profileId, state, actions, onChoose, bottom)
}

@Composable
private fun LinkHeader(app: AppEntry, start: @Composable () -> Unit = {}, end: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    start()
    AppIcon(app, 48.dp)
    Text(
        app.name,
        Modifier.weight(1f).semantics { heading() },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.headlineMedium,
    )
    end()
}

/** The LEDs of the chosen profile, and below them every profile. */
@Composable
private fun ColumnScope.ProfileChoice(
    app: AppEntry,
    chosen: String,
    state: LuminoUiState,
    actions: LuminoActions,
    onChoose: (String) -> Unit,
    bottom: Dp,
    fill: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val profile = state.profiles.find { it.id == chosen } ?: return
    LedStrip(
        look = profile.look,
        description = stringResource(R.string.ui_strip_description, profile.look.summary()),
        modifier = Modifier.padding(top = 8.dp, bottom = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
        cooling = LedScene.COOL in profile.scenes,
    )
    AnimatedVisibility(
        app.game && LedScene.GAME !in profile.scenes,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.slowEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) { GameNotice(profile, actions) }
    SectionLabel(stringResource(R.string.ui_auto_profile), Modifier.padding(start = 8.dp, bottom = 8.dp))
    LazyColumn(
        Modifier.weight(1f, fill).clip(ContentWindow(0.dp, 0.dp, RowsCorner)).selectableGroup(),
        contentPadding = PaddingValues(bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        itemsIndexed(state.profiles, key = { _, item -> item.id }) { index, item ->
            val selected = item.id == chosen
            SegmentedListItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onChoose(item.id)
                    }
                },
                shapes = rowShapes(index, state.profiles.size),
                modifier = Modifier.semantics { role = Role.RadioButton },
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                leadingContent = { ProfileBadge(item) },
                trailingContent = if (selected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                } else {
                    null
                },
                supportingContent = { Text(item.whenSummary(), Modifier.padding(top = 2.dp)) },
            ) { RowTitle(item.name) }
        }
    }
}

/**
 * In a game the system shows its own colors, unless the profile covers games. As low as possible: it appears above the
 * profile that was just chosen, and moves it.
 */
@Composable
private fun GameNotice(profile: Profile, actions: LuminoActions) = NoticeCard(Modifier) {
    val colors = MaterialTheme.colorScheme
    val off = profile.look == LedState.Off
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ui_auto_game), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (off) R.string.ui_auto_game_off_text else R.string.ui_auto_game_text),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Button(
            withTap { actions.save(profile.copy(scenes = profile.scenes + LedScene.GAME)) },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(colors.tertiary, colors.onTertiary),
        ) { Text(stringResource(R.string.ui_auto_game_add)) }
    }
}

/** @param content gets what closes the sheet with its movement. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Below the status bar, so that the handle never goes under the clock.
        modifier = Modifier.statusBarsPadding().padding(top = 8.dp),
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        content {
            scope.launch {
                sheet.hide()
                onDismiss()
            }
        }
    }
}

/** In a narrow window: like [LinkPage], in a sheet. */
@Composable
internal fun EditSheet(link: AppLink, automation: Automation, state: LuminoUiState, actions: LuminoActions, onDismiss: () -> Unit) {
    var removed by remember { mutableStateOf(false) }
    LinkSheet({
        // Once the sheet is out of the way, so that the row can be seen leaving the list.
        if (removed) automation.actions.unlink(link.app.packageName)
        onDismiss()
    }) { close ->
        Column(Modifier.padding(horizontal = ScreenMargin)) {
            LinkHeader(link.app) {
                CircleButton(Icons.Rounded.Delete, stringResource(R.string.ui_auto_remove), {
                    removed = true
                    close()
                })
            }
            ProfileChoice(link.app, link.profileId, state, actions, { automation.actions.link(link.app, it) }, 16.dp, fill = false)
        }
    }
}

/** First the app, then its profile. */
@Composable
internal fun NewLinkSheet(
    automation: Automation,
    state: LuminoUiState,
    actions: LuminoActions,
    onDismiss: () -> Unit,
    onLinked: (String) -> Unit,
) {
    var packageName by rememberSaveable { mutableStateOf<String?>(null) }
    var profileId by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = LocalHapticFeedback.current
    // The row appears in the list behind only once the sheet has gone.
    var saved by remember { mutableStateOf(false) }
    val app = automation.state.apps.find { it.packageName == packageName }
    LinkSheet({
        if (saved && app != null) {
            profileId?.let { automation.actions.link(app, it) }
            onLinked(app.packageName)
        }
        onDismiss()
    }) { close ->
        BackHandler(enabled = app != null) { packageName = null }
        AnimatedContent(
            app,
            Modifier.fillMaxHeight(),
            transitionSpec = { slideAndFade(forward = targetState != null) using null },
            contentKey = { it?.packageName },
            label = "step",
        ) { shown ->
            if (shown == null) {
                AppPicker(automation.state) {
                    packageName = it.packageName
                    // The likely one: a profile that shows in games, for a game.
                    profileId = (state.profiles.find { profile -> it.game == (LedScene.GAME in profile.scenes) } ?: state.profiles.first()).id
                }
            } else {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    LinkHeader(
                        shown,
                        start = {
                            CircleButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), { packageName = null })
                        },
                    ) {}
                    ProfileChoice(shown, profileId.orEmpty(), state, actions, { profileId = it }, 8.dp)
                    HeroButton(
                        text = stringResource(R.string.ui_save),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            saved = true
                            close()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
                        icon = Icons.Rounded.Check,
                    )
                }
            }
        }
    }
}

/** The installed apps that have no profile yet, games first. */
@Composable
private fun AppPicker(ui: AutomationUi, onPick: (AppEntry) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val free = remember(ui.apps, ui.links) {
        val linked = ui.links.map { it.app.packageName }.toSet()
        ui.apps.filter { it.packageName !in linked }
    }
    val found = free.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val (games, others) = found.partition { it.game }
    Column(Modifier.padding(horizontal = ScreenMargin)) {
        Text(
            stringResource(R.string.ui_auto_pick),
            Modifier.padding(start = 8.dp, bottom = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        SearchField(query) { query = it }
        LazyColumn(
            Modifier.padding(top = 16.dp).weight(1f).clip(ContentWindow(0.dp, 0.dp, RowsCorner)),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            appRows(R.string.ui_scene_game, games, first = true, onPick)
            appRows(if (games.isEmpty()) R.string.ui_auto_apps else R.string.ui_auto_other_apps, others, first = games.isEmpty(), onPick)
            if (found.isEmpty()) item(key = "none") { Text(stringResource(R.string.ui_auto_not_found), Modifier.padding(8.dp)) }
        }
    }
}

private fun LazyListScope.appRows(title: Int, apps: List<AppEntry>, first: Boolean, onPick: (AppEntry) -> Unit) {
    if (apps.isEmpty()) return
    item(key = title) {
        SectionLabel(stringResource(title), Modifier.padding(start = 8.dp, top = if (first) 0.dp else 24.dp, bottom = 8.dp))
    }
    itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
        SegmentedListItem(
            withTap { onPick(app) },
            rowShapes(index, apps.size),
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
            leadingContent = { AppIcon(app) },
        ) { RowTitle(app.name) }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) = TextField(
    value = query,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth(),
    placeholder = { Text(stringResource(R.string.ui_auto_search)) },
    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
    trailingIcon = if (query.isEmpty()) {
        null
    } else {
        { IconButton({ onChange("") }) { Icon(Icons.Rounded.Close, stringResource(R.string.ui_auto_clear)) } }
    },
    singleLine = true,
    shape = CircleShape,
    colors = TextFieldDefaults.colors(
        focusedContainerColor = cardColor,
        unfocusedContainerColor = cardColor,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    ),
)
