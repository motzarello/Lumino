package io.github.motzarello.lumino.ui.profiles

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.HeroButton
import io.github.motzarello.lumino.ui.led.LedStrip

enum class ProfileSection { OVERVIEW, LIGHTS, WHEN }

/** The LEDs stay in view while the content below moves between the overview and its two sections. */
@Composable
fun ProfileDetail(
    profile: Profile,
    state: LuminoUiState,
    actions: LuminoActions,
    startSection: ProfileSection,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) {
    var section by rememberSaveable(profile.id) { mutableStateOf(startSection) }
    BackHandler(enabled = section != ProfileSection.OVERVIEW) { section = ProfileSection.OVERVIEW }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (onBack != null && section == ProfileSection.OVERVIEW) BackButton(onBack)
            LedStrip(
                look = profile.look,
                description = stringResource(R.string.ui_strip_description, profile.look.summary()),
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
            )
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = section,
                transitionSpec = {
                    val direction = if (targetState == ProfileSection.OVERVIEW) -1 else 1
                    (slideInHorizontally(motion.defaultSpatialSpec()) { it / 5 * direction } + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(
                            slideOutHorizontally(motion.defaultSpatialSpec()) { -it / 5 * direction } +
                                fadeOut(motion.fastEffectsSpec()),
                        )
                },
                label = "section",
            ) { shown ->
                // The header stays put, so that the way back is always in view.
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (shown) {
                        ProfileSection.OVERVIEW -> Unit
                        ProfileSection.LIGHTS -> SectionHeader(R.string.ui_card_lights, { section = ProfileSection.OVERVIEW }) {
                            TextButton({ actions.tryOnTablet(profile.look) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Text(stringResource(R.string.ui_try_on_tablet), Modifier.padding(start = 8.dp))
                            }
                        }
                        ProfileSection.WHEN -> SectionHeader(R.string.ui_card_when, { section = ProfileSection.OVERVIEW })
                    }
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (shown) {
                            ProfileSection.OVERVIEW -> Overview(profile, state, actions, onDeleted) { section = it }
                            ProfileSection.LIGHTS -> LightsSection(profile.look) { actions.save(profile.copy(look = it)) }
                            ProfileSection.WHEN -> WhenSection(profile.scenes) { actions.save(profile.copy(scenes = it)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Overview(
    profile: Profile,
    state: LuminoUiState,
    actions: LuminoActions,
    onDeleted: () -> Unit,
    onOpen: (ProfileSection) -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val active = profile.id == state.activeId

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            profile.name,
            Modifier.weight(1f).semantics { heading() },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineMediumEmphasized,
        )
        IconButton({ renaming = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Edit, stringResource(R.string.ui_rename))
        }
        IconButton({ deleting = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Delete, stringResource(R.string.ui_delete))
        }
    }

    when {
        !state.permissionGranted -> HeroButton(
            stringResource(R.string.ui_grant), actions::grantPermission, Modifier.fillMaxWidth(), Icons.Rounded.Lock,
        )
        active && !state.replaced -> HeroButton(
            stringResource(R.string.ui_applied_now),
            onClick = { actions.apply(profile.id) },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Check,
            colors = ButtonDefaults.filledTonalButtonColors(),
        )
        else -> HeroButton(
            stringResource(R.string.ui_apply), { actions.apply(profile.id) }, Modifier.fillMaxWidth(), Icons.Rounded.Lightbulb,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        val sections = listOf(
            Triple(ProfileSection.LIGHTS, R.string.ui_card_lights, profile.look.summary()),
            Triple(ProfileSection.WHEN, R.string.ui_card_when, profile.whenSummary()),
        )
        sections.forEachIndexed { index, (section, title, summary) ->
            SegmentedListItem(
                onClick = { onOpen(section) },
                shapes = ListItemDefaults.segmentedShapes(index, sections.size),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                leadingContent = {
                    Icon(
                        if (section == ProfileSection.LIGHTS) Icons.Rounded.Lightbulb else Icons.Rounded.Schedule,
                        contentDescription = null,
                    )
                },
                trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                supportingContent = { Text(summary) },
            ) { Text(stringResource(title), style = MaterialTheme.typography.titleMediumEmphasized) }
        }
    }

    if (renaming) RenameDialog(profile.name, { renaming = false }) { actions.save(profile.copy(name = it)) }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.ui_delete_title, profile.name)) },
            text = { Text(stringResource(R.string.ui_delete_text)) },
            confirmButton = {
                Button({
                    deleting = false
                    onDeleted()
                    actions.delete(profile.id)
                }) { Text(stringResource(R.string.ui_delete)) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

@Composable
private fun SectionHeader(title: Int, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BackButton(onBack)
        Text(
            stringResource(title),
            Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        action()
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    FilledTonalIconButton(onBack, shapes = IconButtonDefaults.shapes()) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back))
    }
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
                onClick = {
                    onSave(text.trim())
                    onDismiss()
                },
                enabled = Profile.isValidName(text.trim()),
            ) { Text(stringResource(R.string.ui_save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}
