package io.github.motzarello.lumino.ui.profiles

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.CircleButton
import io.github.motzarello.lumino.ui.automation.AppEntry
import io.github.motzarello.lumino.ui.automation.AppIcon
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.HeroButton
import io.github.motzarello.lumino.ui.common.JoinedButton
import io.github.motzarello.lumino.ui.common.JoinedButtons
import io.github.motzarello.lumino.ui.common.Lightbulb
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.SectionLabel
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.led.LedStrip
import io.github.motzarello.lumino.ui.theme.cardColor
import io.github.motzarello.lumino.ui.theme.slideAndFade

private data class Place(val id: String, val index: Int)

/**
 * A profile on one page: header, LEDs, everything that can be chosen, and the buttons that use it. Only the choices
 * scroll, so that the LEDs always show what they do.
 *
 * @param onBack goes back to the list, when the list is not next to the page.
 * @param linkedApps the apps that show this profile by themselves.
 * @param onSaveNew saves a new profile, null for the others: their changes are saved at once.
 */
@Composable
fun ProfileDetail(
    profile: Profile,
    state: LuminoUiState,
    actions: LuminoActions,
    onBack: (() -> Unit)?,
    onDelete: () -> Unit,
    onSaveNew: (() -> Unit)?,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    linkedApps: List<AppEntry> = emptyList(),
) {
    val place = Place(profile.id, state.profiles.indexOfFirst { it.id == profile.id })
    val direction = LocalLayoutDirection.current

    Column(
        modifier.fillMaxSize().padding(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction),
        ),
    ) {
        Header(profile, place, actions, onBack, onDelete, isNew = onSaveNew != null, linked = linkedApps.isNotEmpty())
        LedStrip(
            look = profile.look,
            description = stringResource(R.string.ui_strip_description, profile.look.summary()),
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
            cooling = LedScene.COOL in profile.scenes,
        )
        // Next to the page, the list says it already.
        val motion = MaterialTheme.motionScheme
        AnimatedVisibility(
            onBack != null && state.replaced && profile.id == state.activeId,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.slowEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) { ReplacedCard(state.lightPlayOff, actions, Modifier) }
        AnimatedContent(
            targetState = place,
            modifier = Modifier.weight(1f),
            transitionSpec = { move(initialState, targetState) using null },
            contentKey = { it.id },
            label = "choices",
        ) { shown ->
            // A profile that is leaving stays as it was.
            val last = remember { mutableStateOf(profile) }
            (state.profiles.find { it.id == shown.id })?.let { last.value = it }
            val item = last.value
            Column(
                Modifier
                    .fillMaxSize()
                    // What scrolls away leaves behind round corners, not a straight line. It moves with the page.
                    .clip(ContentWindow(0.dp, 0.dp, RowsCorner))
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
            ) {
                SectionLabel(stringResource(R.string.ui_card_lights), Modifier.padding(start = 8.dp, bottom = 8.dp))
                LightsSection(item.look) { actions.save(item.copy(look = it)) }
                SectionLabel(stringResource(R.string.ui_card_when), Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp))
                WhenSection(item.scenes) { actions.save(item.copy(scenes = it)) }
                if (shown.id == profile.id && linkedApps.isNotEmpty()) LinkedApps(linkedApps)
            }
        }
        Row(
            Modifier.padding(top = 12.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeroButton(
                text = stringResource(R.string.ui_try_on_tablet),
                onClick = withTap { actions.tryOnTablet(profile.look) },
                icon = Icons.Rounded.PlayArrow,
                container = cardColor,
                content = MaterialTheme.colorScheme.onSurface,
            )
            MainButton(profile, state, actions, onSaveNew, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LinkedApps(apps: List<AppEntry>) {
    SectionLabel(stringResource(R.string.ui_auto_apps), Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        apps.forEachIndexed { index, app ->
            SegmentedListItem(
                shapes = rowShapes(index, apps.size),
                verticalAlignment = Alignment.CenterVertically,
                colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                leadingContent = { AppIcon(app, 40.dp) },
            ) { RowTitle(app.name) }
        }
    }
}

/** Another profile comes from its side of the list. */
private fun move(from: Place, to: Place) = slideAndFade(to.index > from.index, vertical = true)

@Composable
private fun Header(
    profile: Profile,
    place: Place,
    actions: LuminoActions,
    onBack: (() -> Unit)?,
    onDelete: () -> Unit,
    isNew: Boolean,
    linked: Boolean,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(
        targetState = place,
        transitionSpec = { move(initialState, targetState) using null },
        contentKey = { it.id },
        label = "header",
    ) { shown ->
        // The name of a profile that is leaving stays as it was.
        val last = remember { mutableStateOf(profile) }
        if (profile.id == shown.id) last.value = profile
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) CircleButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack)
            Crossfade(last.value.name, Modifier.weight(1f).padding(start = 12.dp, end = 8.dp), label = "name") {
                Text(
                    it,
                    Modifier.fillMaxWidth().semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            JoinedButtons(
                listOf(
                    JoinedButton(Icons.Rounded.Edit, stringResource(R.string.ui_rename)) { renaming = true },
                    JoinedButton(Icons.Rounded.Delete, stringResource(R.string.ui_delete)) {
                        if (isNew) onDelete() else deleting = true
                    },
                ),
            )
        }
    }
    if (renaming) RenameDialog(profile.name, { renaming = false }) { actions.save(profile.copy(name = it)) }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.ui_delete_title, profile.name)) },
            text = {
                val text = stringResource(R.string.ui_delete_text)
                Text(if (linked) text + " " + stringResource(R.string.ui_auto_delete_links) else text)
            },
            confirmButton = {
                Button(
                    withTap {
                        deleting = false
                        onDelete()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.ui_delete)) }
            },
            dismissButton = {
                TextButton({ deleting = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.ui_cancel)) }
            },
        )
    }
}

/** Always in sight below the choices, as the last step: first a new profile is saved, then it can be applied. */
@Composable
private fun MainButton(
    profile: Profile,
    state: LuminoUiState,
    actions: LuminoActions,
    onSaveNew: (() -> Unit)?,
    modifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val inUse = state.permissionGranted && profile.id == state.activeId && !state.replaced
    val colors = MaterialTheme.colorScheme
    HeroButton(
        text = stringResource(
            when {
                onSaveNew != null -> R.string.ui_save
                !state.permissionGranted -> R.string.ui_grant
                inUse -> R.string.ui_applied_now
                else -> R.string.ui_apply
            },
        ),
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            when {
                onSaveNew != null -> onSaveNew()
                state.permissionGranted -> actions.apply(profile.id)
                else -> actions.grantPermission()
            }
        },
        modifier = modifier,
        icon = when {
            onSaveNew != null -> Icons.Rounded.Check
            !state.permissionGranted -> Icons.Rounded.Lock
            inUse -> Icons.Rounded.Check
            else -> Icons.Rounded.Lightbulb
        },
        container = if (inUse) colors.secondaryContainer else colors.primary,
        content = if (inUse) colors.onSecondaryContainer else colors.onPrimary,
    )
}

@Composable
private fun RenameDialog(name: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_rename)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(Profile.MAX_NAME_LENGTH) },
                modifier = Modifier.widthIn(max = 400.dp),
                label = { Text(stringResource(R.string.ui_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            Button(
                onClick = withTap {
                    onSave(text.trim())
                    onDismiss()
                },
                shapes = ButtonDefaults.shapes(),
                enabled = Profile.isValidName(text.trim()),
            ) { Text(stringResource(R.string.ui_save)) }
        },
        dismissButton = { TextButton(onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.ui_cancel)) } },
    )
}
