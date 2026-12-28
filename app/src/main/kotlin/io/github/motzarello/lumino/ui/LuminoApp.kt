package io.github.motzarello.lumino.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.automation.Automation
import io.github.motzarello.lumino.ui.automation.AutomationScreen
import io.github.motzarello.lumino.ui.common.ActionButton
import io.github.motzarello.lumino.ui.common.AutoAwesome
import io.github.motzarello.lumino.ui.common.BarTab
import io.github.motzarello.lumino.ui.common.ContentWindow
import io.github.motzarello.lumino.ui.common.EmptyPage
import io.github.motzarello.lumino.ui.common.FloatingBar
import io.github.motzarello.lumino.ui.common.FloatingBarFade
import io.github.motzarello.lumino.ui.common.FloatingBarSpace
import io.github.motzarello.lumino.ui.common.MainTitle
import io.github.motzarello.lumino.ui.common.Messages
import io.github.motzarello.lumino.ui.common.Palette
import io.github.motzarello.lumino.ui.common.RowsCorner
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.SideBar
import io.github.motzarello.lumino.ui.common.SideBarSpace
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.profiles.ProfileDetail
import io.github.motzarello.lumino.ui.profiles.ProfileList
import io.github.motzarello.lumino.ui.profiles.defaultCode
import io.github.motzarello.lumino.ui.profiles.label
import io.github.motzarello.lumino.ui.settings.SettingsItem
import io.github.motzarello.lumino.ui.settings.SettingsScreen
import io.github.motzarello.lumino.ui.theme.slideAndFade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class Destination(
    override val label: Int,
    override val icon: ImageVector,
    override val selectedIcon: ImageVector,
) : BarTab {
    PROFILES(R.string.ui_nav_profiles, Icons.Outlined.Palette, Icons.Rounded.Palette),
    AUTOMATION(R.string.ui_nav_automation, Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome),
    SETTINGS(R.string.ui_nav_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
}

/** Where the user is. Shared by the two layouts, so that turning the tablet changes nothing else. */
@Stable
private class Navigation {
    var destination by mutableStateOf(Destination.PROFILES)
    var selected by mutableStateOf<String?>(null)

    /** In a narrow window, the profile covers the list. */
    var open by mutableStateOf(false)

    /** A new profile, which is not in the list until it is saved. */
    var draft by mutableStateOf<Profile?>(null)
    var draftEdited by mutableStateOf(false)

    /** What to do once the user agrees to lose an edited draft. */
    var afterDraft by mutableStateOf<(() -> Unit)?>(null)

    /** The last new profile that was saved. */
    var created by mutableStateOf<String?>(null)

    /** Deleted once its page has gone, so that its row can be seen leaving the list. */
    var leaving by mutableStateOf<String?>(null)

    /** The sheet that gives a profile to an app is open. */
    var linking by mutableStateOf(false)

    fun open(id: String) {
        selected = id
        created = null
        open = true
    }

    fun create(profile: Profile) {
        draft = profile
        draftEdited = false
        open(profile.id)
    }

    /** Asks before an edited draft is lost. [then] has to remove it, or leave it to the end of the animation. */
    fun leaveDraft(then: () -> Unit) {
        if (draft != null && draftEdited) afterDraft = then else then()
    }

    companion object {
        val Saver = listSaver<Navigation, Any?>(
            save = {
                val code = (it.draft?.look as? LedState.On)?.code
                listOf(
                    it.destination.name, it.selected, it.open, it.leaving, it.draftEdited,
                    it.draft?.id, it.draft?.name, code?.zone?.name, code?.effect?.name, code?.color?.name,
                    it.draft?.scenes?.joinToString(",") { scene -> scene.name },
                )
            },
            restore = {
                Navigation().apply {
                    destination = Destination.valueOf(it[0] as String)
                    selected = it[1] as String?
                    open = it[2] as Boolean
                    leaving = it[3] as String?
                    draftEdited = it[4] as Boolean
                    draft = (it[5] as String?)?.let { id ->
                        val look = (it[7] as String?)?.let { zone ->
                            LedState.On(
                                LedCode(
                                    LedZone.valueOf(zone),
                                    LedEffect.valueOf(it[8] as String),
                                    LedColor.valueOf(it[9] as String),
                                ),
                            )
                        }
                        val scenes = (it[10] as String).split(",").filter(String::isNotEmpty).map(LedScene::valueOf).toSet()
                        Profile(id, it[6] as String, look ?: LedState.Off, scenes)
                    }
                }
            },
        )
    }
}

/** Room for the list and the profile side by side, with the bar at the left. */
@Composable
private fun isWide(): Boolean = LocalWindowInfo.current.containerDpSize.let { it.width >= 840.dp && it.width > it.height }

@Composable
fun LuminoApp(
    state: LuminoUiState,
    actions: LuminoActions,
    messages: SnackbarHostState,
    extraSettings: List<SettingsItem> = emptyList(),
    automation: Automation,
) {
    val navigation = rememberSaveable(saver = Navigation.Saver) { Navigation() }
    val listState = rememberLazyListState()
    val newName = stringResource(R.string.ui_new_profile)
    val wide = isWide()
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val create = {
        navigation.leaveDraft {
            navigation.create(Profile(Profile.newId(), freeName(newName, state.profiles), LedState.On(defaultCode)))
        }
    }
    BackHandler(enabled = navigation.destination != Destination.PROFILES) { navigation.destination = Destination.PROFILES }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wide) {
            WideApp(state, actions, navigation, listState, insets, create, extraSettings, automation)
        } else {
            NarrowApp(state, actions, navigation, listState, insets, create, extraSettings, automation)
        }
        // Above the bar, or above the main button of a profile.
        val below = when {
            navigation.destination == Destination.PROFILES && (wide || navigation.open) -> 88.dp
            wide -> 0.dp
            else -> FloatingBarSpace
        }
        Messages(
            messages,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = insets.calculateBottomPadding() + below),
        )
    }
    navigation.afterDraft?.let { then -> DiscardDialog({ navigation.afterDraft = null }, then) }
}

@Composable
private fun DiscardDialog(onDismiss: () -> Unit, onDiscard: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.ui_discard_title)) },
    text = { Text(stringResource(R.string.ui_discard_text)) },
    confirmButton = {
        Button(
            withTap {
                onDismiss()
                onDiscard()
            },
            shapes = ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.ui_discard)) }
    },
    dismissButton = { TextButton(onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.ui_keep_editing)) } },
)

/** For the page of a profile, a draft is like the others: only its changes are kept here, until it is saved. */
@Composable
private fun ProfilePage(
    profile: Profile,
    state: LuminoUiState,
    actions: LuminoActions,
    navigation: Navigation,
    onBack: (() -> Unit)?,
    onDelete: () -> Unit,
    padding: PaddingValues,
    automation: Automation,
    modifier: Modifier = Modifier,
) {
    val draft = navigation.draft
    ProfileDetail(
        profile = profile,
        state = if (draft == null) state else state.copy(profiles = state.profiles + draft),
        actions = if (draft == null) {
            actions
        } else {
            object : LuminoActions by actions {
                override fun save(profile: Profile) {
                    if (profile.id != draft.id) return actions.save(profile)
                    if (profile != draft) navigation.draftEdited = true
                    navigation.draft = profile
                }
            }
        },
        onBack = onBack,
        onDelete = onDelete,
        onSaveNew = if (draft?.id != profile.id) {
            null
        } else {
            {
                actions.save(draft)
                navigation.draft = null
                navigation.created = draft.id
            }
        },
        padding = padding,
        modifier = modifier,
        linkedApps = automation.state.links.filter { it.profileId == profile.id }.map { it.app },
    )
}

@Composable
private fun WideApp(
    state: LuminoUiState,
    actions: LuminoActions,
    navigation: Navigation,
    listState: LazyListState,
    insets: PaddingValues,
    create: () -> Unit,
    extraSettings: List<SettingsItem>,
    automation: Automation,
) {
    LaunchedEffect(navigation.leaving) {
        navigation.leaving?.let {
            navigation.leaving = null
            actions.delete(it)
        }
    }
    val direction = LocalLayoutDirection.current
    val start = insets.calculateStartPadding(direction)
    val end = insets.calculateEndPadding(direction) + ScreenMargin
    val padding = PaddingValues(
        start = start + SideBarSpace + 24.dp,
        top = insets.calculateTopPadding(),
        end = end,
        bottom = insets.calculateBottomPadding(),
    )
    Destinations(navigation.destination, vertical = true) { destination ->
        when (destination) {
            Destination.PROFILES -> Row(Modifier.padding(start = start + SideBarSpace + 24.dp, end = end)) {
                val profile = navigation.draft ?: state.profiles.find { it.id == navigation.selected }
                    ?: state.profiles.find { it.id == state.activeId } ?: state.profiles.firstOrNull()
                ProfileList(
                    state = state,
                    actions = actions,
                    selectedId = profile?.id,
                    created = navigation.created,
                    onShown = { navigation.created = null },
                    onOpen = {
                        navigation.leaveDraft {
                            navigation.draft = null
                            navigation.open(it)
                        }
                    },
                    listState = listState,
                    padding = PaddingValues(bottom = insets.calculateBottomPadding() + 16.dp),
                    modifier = Modifier
                        .width(360.dp)
                        .padding(top = insets.calculateTopPadding())
                        .clip(ContentWindow(0.dp, 0.dp, RowsCorner)),
                    title = { MainTitle(stringResource(R.string.ui_nav_profiles)) },
                )
                Spacer(Modifier.width(24.dp))
                if (profile != null) {
                    BackHandler(enabled = navigation.draft != null) { navigation.leaveDraft { navigation.draft = null } }
                    ProfilePage(
                        profile = profile,
                        state = state,
                        actions = actions,
                        navigation = navigation,
                        onBack = null,
                        onDelete = {
                            if (navigation.draft != null) {
                                navigation.leaveDraft { navigation.draft = null }
                                return@ProfilePage
                            }
                            val index = state.profiles.indexOf(profile)
                            navigation.selected = (state.profiles.getOrNull(index + 1) ?: state.profiles.getOrNull(index - 1))?.id
                            navigation.open = false
                            actions.delete(profile.id)
                        },
                        padding = PaddingValues(top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding()),
                        automation = automation,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    EmptyPage(
                        icon = Icons.Rounded.Palette,
                        title = R.string.ui_no_profiles,
                        text = R.string.ui_no_profiles_text,
                        modifier = Modifier.weight(1f).padding(top = insets.calculateTopPadding(), bottom = insets.calculateBottomPadding()),
                    )
                }
            }
            Destination.AUTOMATION -> Automations(automation, state, actions, navigation, create, wide = true, padding)
            Destination.SETTINGS -> SettingsScreen(state, actions, wide = true, padding, extraSettings)
        }
    }
    Box(Modifier.fillMaxHeight().padding(insets), contentAlignment = Alignment.CenterStart) {
        SideBar(
            tabs = Destination.entries,
            selected = navigation.destination,
            onSelect = select(navigation),
            // Not while a new profile is open: each press would only start another one.
            action = hasAction(navigation, state, automation) && navigation.draft == null,
            actionButton = { AddButton(navigation, create, vertical = true) },
        )
    }
}

/** One thing at a time: the main screens or, over them, a profile. */
@Composable
private fun NarrowApp(
    state: LuminoUiState,
    actions: LuminoActions,
    navigation: Navigation,
    listState: LazyListState,
    insets: PaddingValues,
    create: () -> Unit,
    extraSettings: List<SettingsItem>,
    automation: Automation,
) {
    val target = navigation.selected.takeIf { id -> navigation.open && (id == navigation.draft?.id || state.profiles.any { it.id == id }) }
    val seekable = remember { SeekableTransitionState(target) }
    val transition = rememberTransition(seekable, label = "profile")
    val scope = rememberCoroutineScope()
    LaunchedEffect(target) {
        if (seekable.currentState != target || seekable.targetState != target) seekable.animateTo(target)
        if (target == null) {
            navigation.leaving?.let {
                navigation.leaving = null
                if (it == navigation.draft?.id) navigation.draft = null else actions.delete(it)
            }
        }
    }
    val remove = {
        navigation.leaving = target
        navigation.open = false
    }
    val back = { if (navigation.draft != null) navigation.leaveDraft(remove) else navigation.open = false }
    val asks = navigation.draft != null && navigation.draftEdited
    BackHandler(enabled = target != null && asks, onBack = back)
    PredictiveBackHandler(enabled = target != null && !asks) { events ->
        try {
            // The curve starts fast: a small part of it is already a visible movement.
            events.collect { seekable.seekTo(it.progress * 0.12f, targetState = null) }
            back()
        } catch (e: CancellationException) {
            scope.launch {
                animate(seekable.fraction, 0f, animationSpec = tween(200)) { value, _ ->
                    launch { seekable.seekTo(value) }
                }
                seekable.snapTo(target)
            }
            throw e
        }
    }
    val saved = rememberSaveableStateHolder()

    // The profile comes from the end of the screen, and leaves the same way.
    transition.AnimatedContent(
        modifier = Modifier.fillMaxSize(),
        transitionSpec = { slideAndFade(forward = targetState != null) using null },
    ) { id ->
        val profile = navigation.draft?.takeIf { it.id == id } ?: state.profiles.find { it.id == id }
        if (id == null || profile == null) {
            saved.SaveableStateProvider("main") {
                MainScreen(state, actions, navigation, listState, insets, create, extraSettings, automation)
            }
        } else {
            ProfilePage(
                profile = profile,
                state = state,
                actions = actions,
                navigation = navigation,
                onBack = back,
                onDelete = { if (navigation.draft != null) navigation.leaveDraft(remove) else remove() },
                padding = PaddingValues(
                    start = ScreenMargin,
                    top = insets.calculateTopPadding() + 8.dp,
                    end = ScreenMargin,
                    bottom = insets.calculateBottomPadding(),
                ),
                automation = automation,
            )
        }
    }
}

@Composable
private fun MainScreen(
    state: LuminoUiState,
    actions: LuminoActions,
    navigation: Navigation,
    listState: LazyListState,
    insets: PaddingValues,
    create: () -> Unit,
    extraSettings: List<SettingsItem>,
    automation: Automation,
) {
    val padding = PaddingValues(
        top = insets.calculateTopPadding(),
        bottom = insets.calculateBottomPadding() + FloatingBarSpace + 16.dp,
    )
    Box(Modifier.fillMaxSize()) {
        Destinations(navigation.destination, vertical = false) { destination ->
            when (destination) {
                Destination.PROFILES -> ProfileList(
                    state = state,
                    actions = actions,
                    selectedId = null,
                    created = navigation.created,
                    onShown = { navigation.created = null },
                    onOpen = navigation::open,
                    listState = listState,
                    padding = PaddingValues(ScreenMargin, 0.dp, ScreenMargin, padding.calculateBottomPadding()),
                    modifier = Modifier
                        .padding(top = insets.calculateTopPadding())
                        .clip(ContentWindow(ScreenMargin, ScreenMargin, RowsCorner)),
                    title = { MainTitle(stringResource(R.string.ui_nav_profiles)) },
                    alone = true,
                )
                Destination.AUTOMATION -> Automations(automation, state, actions, navigation, create, wide = false, padding)
                Destination.SETTINGS -> SettingsScreen(state, actions, wide = false, padding, extraSettings)
            }
        }
        // Keeps the scrolling content from mixing with the clock and the battery.
        Spacer(Modifier.fillMaxWidth().height(insets.calculateTopPadding()).background(MaterialTheme.colorScheme.background))
        FloatingBarFade(insets.calculateBottomPadding(), Modifier.align(Alignment.BottomCenter))
        FloatingBar(
            tabs = Destination.entries,
            selected = navigation.destination,
            onSelect = select(navigation),
            action = hasAction(navigation, state, automation),
            actionButton = { AddButton(navigation, create, vertical = false) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = insets.calculateBottomPadding() + 8.dp),
        )
    }
}

@Composable
private fun Automations(
    automation: Automation,
    state: LuminoUiState,
    actions: LuminoActions,
    navigation: Navigation,
    create: () -> Unit,
    wide: Boolean,
    padding: PaddingValues,
) = AutomationScreen(
    automation = automation,
    state = state,
    actions = actions,
    adding = navigation.linking,
    onAdded = { navigation.linking = false },
    onNewProfile = {
        navigation.destination = Destination.PROFILES
        create()
    },
    wide = wide,
    padding = padding,
)

/** The button next to the bar adds a profile or, in the automation page, gives a profile to an app. */
private fun hasAction(navigation: Navigation, state: LuminoUiState, automation: Automation) = when (navigation.destination) {
    Destination.PROFILES -> true
    Destination.AUTOMATION -> state.profiles.isNotEmpty()
    Destination.SETTINGS -> false
}

@Composable
private fun AddButton(navigation: Navigation, create: () -> Unit, vertical: Boolean) {
    val links = navigation.destination == Destination.AUTOMATION
    ActionButton(
        Icons.Rounded.Add,
        stringResource(if (links) R.string.ui_auto_add else R.string.ui_new_profile),
        if (links) ({ navigation.linking = true }) else create,
        vertical,
    )
}

@Composable
private fun select(navigation: Navigation): (Destination) -> Unit {
    val haptics = LocalHapticFeedback.current
    return {
        if (it != navigation.destination) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            navigation.leaveDraft {
                navigation.draft = null
                navigation.destination = it
                // In a wide window the list stays next to the profile: turning the tablet from here must not bring its page back.
                navigation.open = false
            }
        }
    }
}

/** Slides and fades between the screens, in the same direction as the pill in the bar. Each one is found as it was left. */
@Composable
private fun Destinations(destination: Destination, vertical: Boolean, content: @Composable (Destination) -> Unit) {
    val saved = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = destination,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = { slideAndFade(targetState > initialState, vertical) using null },
        label = "destination",
    ) { saved.SaveableStateProvider(it) { content(it) } }
}
