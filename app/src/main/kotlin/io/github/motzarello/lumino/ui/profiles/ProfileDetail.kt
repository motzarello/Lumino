package io.github.motzarello.lumino.ui.profiles

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import io.github.motzarello.lumino.ui.common.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import io.github.motzarello.lumino.ui.common.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.CircleButton
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.HeroButton
import io.github.motzarello.lumino.ui.common.JoinedButton
import io.github.motzarello.lumino.ui.common.JoinedButtons
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.led.LedStrip
import io.github.motzarello.lumino.ui.theme.cardColor
import io.github.motzarello.lumino.ui.theme.slideAndFade

enum class ProfileSection { OVERVIEW, LIGHTS, WHEN }

private data class Place(val id: String, val index: Int, val section: ProfileSection)

/**
 * Header, LEDs, and below them the overview of a profile or one of its two sections. The LEDs never move: only what they
 * show changes, also from one profile to another.
 *
 * @param onBack goes back to the list, when the list is not next to the page.
 * @param onSaveNew saves a new profile, null for the others: their changes are saved at once.
 */
@Composable
fun ProfileDetail(
    profile: Profile,
    state: LuminoUiState,
    actions: LuminoActions,
    section: ProfileSection,
    onSection: (ProfileSection) -> Unit,
    onBack: (() -> Unit)?,
    onDelete: () -> Unit,
    onSaveNew: (() -> Unit)?,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = section != ProfileSection.OVERVIEW) { onSection(ProfileSection.OVERVIEW) }
    val place = Place(profile.id, state.profiles.indexOfFirst { it.id == profile.id }, section)
    val direction = LocalLayoutDirection.current

    Column(
        modifier.fillMaxSize().padding(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction),
        ),
    ) {
        Header(profile, place, actions, onSection, onBack, onDelete, isNew = onSaveNew != null)
        LedStrip(
            look = profile.look,
            description = stringResource(R.string.ui_strip_description, profile.look.summary()),
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
        )
        AnimatedContent(
            targetState = place,
            modifier = Modifier.weight(1f),
            transitionSpec = { move(initialState, targetState) using null },
            contentKey = { it.id to it.section },
            label = "section",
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
                when (shown.section) {
                    ProfileSection.OVERVIEW -> Overview(item, onSection)
                    ProfileSection.LIGHTS -> LightsSection(item.look) { actions.save(item.copy(look = it)) }
                    ProfileSection.WHEN -> WhenSection(item.scenes) { actions.save(item.copy(scenes = it)) }
                }
            }
        }
        Row(Modifier.padding(top = 12.dp, bottom = padding.calculateBottomPadding() + 16.dp)) {
            val motion = MaterialTheme.motionScheme
            AnimatedVisibility(
                visible = section == ProfileSection.LIGHTS,
                enter = expandHorizontally(motion.defaultSpatialSpec()) + fadeIn(motion.slowEffectsSpec()),
                exit = shrinkHorizontally(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                HeroButton(
                    text = stringResource(R.string.ui_try_on_tablet),
                    onClick = withTap { actions.tryOnTablet(profile.look) },
                    modifier = Modifier.padding(end = 8.dp),
                    icon = Icons.Rounded.PlayArrow,
                    container = cardColor,
                    content = MaterialTheme.colorScheme.onSurface,
                )
            }
            MainButton(profile, state, actions, onSaveNew, Modifier.weight(1f))
        }
    }
}

/** Another profile comes from its side of the list, a section from the end of the page. */
private fun move(from: Place, to: Place) =
    if (from.id != to.id) slideAndFade(to.index > from.index, vertical = true) else slideAndFade(to.section > from.section)

@Composable
private fun Header(
    profile: Profile,
    place: Place,
    actions: LuminoActions,
    onSection: (ProfileSection) -> Unit,
    onBack: (() -> Unit)?,
    onDelete: () -> Unit,
    isNew: Boolean,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    // Moves as one with what is below the LEDs: together they are the next page, and the LEDs are what the two share.
    AnimatedContent(
        targetState = place,
        transitionSpec = { move(initialState, targetState) using null },
        contentKey = { it.id to it.section },
        label = "header",
    ) { shown ->
        // The name of a profile that is leaving stays as it was.
        val last = remember { mutableStateOf(profile) }
        if (profile.id == shown.id) last.value = profile
        val overview = shown.section == ProfileSection.OVERVIEW
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null || !overview) {
                CircleButton(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    stringResource(R.string.ui_back),
                    onClick = { if (overview) onBack?.invoke() else onSection(ProfileSection.OVERVIEW) },
                )
            }
            val title = when (shown.section) {
                ProfileSection.OVERVIEW -> last.value.name
                ProfileSection.LIGHTS -> stringResource(R.string.ui_card_lights)
                ProfileSection.WHEN -> stringResource(R.string.ui_card_when)
            }
            Crossfade(title, Modifier.weight(1f).padding(start = 12.dp, end = 8.dp), label = "name") {
                Text(
                    it,
                    Modifier.fillMaxWidth().semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            if (overview) {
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
    }
    if (renaming) RenameDialog(profile.name, { renaming = false }) { actions.save(profile.copy(name = it)) }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.ui_delete_title, profile.name)) },
            text = { Text(stringResource(R.string.ui_delete_text)) },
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
private fun Overview(
    profile: Profile,
    onOpen: (ProfileSection) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionRow(0, R.string.ui_card_lights, profile.look.summary(), Icons.Rounded.Lightbulb) { onOpen(ProfileSection.LIGHTS) }
        SectionRow(1, R.string.ui_card_when, profile.whenSummary(), Icons.Rounded.Schedule) { onOpen(ProfileSection.WHEN) }
    }
}

@Composable
private fun SectionRow(index: Int, title: Int, summary: String, icon: ImageVector, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = withTap(onClick),
        shapes = rowShapes(index, 2),
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
        leadingContent = { RowIcon(icon) },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
        supportingContent = { Text(summary, Modifier.padding(top = 2.dp)) },
    ) { RowTitle(stringResource(title)) }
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
