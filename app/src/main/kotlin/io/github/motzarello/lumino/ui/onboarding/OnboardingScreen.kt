package io.github.motzarello.lumino.ui.onboarding

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import io.github.motzarello.lumino.ui.common.ContentCopy
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.CircleButton
import io.github.motzarello.lumino.ui.common.ConnectedGroup
import io.github.motzarello.lumino.ui.common.GroupOption
import io.github.motzarello.lumino.ui.common.HeroButton
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.led.LedStrip
import io.github.motzarello.lumino.ui.profiles.label
import io.github.motzarello.lumino.ui.profiles.summary
import io.github.motzarello.lumino.ui.theme.LuminoMotion
import io.github.motzarello.lumino.ui.theme.cardColor
import io.github.motzarello.lumino.ui.theme.slideAndFade
import kotlinx.coroutines.launch

private const val STEPS = 4
private const val PERMISSION = 2
private const val FIRST_PROFILE = 3

private val titles =
    listOf(R.string.ui_intro_1_title, R.string.ui_intro_2_title, R.string.ui_intro_3_title, R.string.ui_intro_4_title)
private val texts =
    listOf(R.string.ui_intro_1_text, R.string.ui_intro_2_text, R.string.ui_intro_3_text, R.string.ui_intro_4_text)
private val looks = listOf(
    LedCode(LedZone.BOTH, LedEffect.FLOW, LedColor.BLUE),
    LedCode(LedZone.BOTH, LedEffect.BREATHE, LedColor.GREEN),
    LedCode(LedZone.LOGO, LedEffect.STEADY, LedColor.ORANGE),
)
private val firstColors = listOf(LedColor.RED, LedColor.PINK, LedColor.ORANGE, LedColor.AZURE, LedColor.PURPLE)

/** The LEDs stay on top and change with each step. */
@Composable
fun OnboardingScreen(state: LuminoUiState, actions: LuminoActions) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var color by rememberSaveable { mutableStateOf(LedColor.RED) }
    var computer by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val look = LedState.On(looks.getOrNull(step) ?: LedCode(LedZone.BOTH, LedEffect.FLOW, color))
    val firstName = stringResource(R.string.ui_first_profile)
    val asking = step == PERMISSION && !state.permissionGranted
    BackHandler(enabled = step > 0) { step-- }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.padding(WindowInsets.safeDrawing.asPaddingValues()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            LedStrip(
                look = look,
                description = stringResource(R.string.ui_strip_description, look.summary()),
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
            )
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = { slideAndFade(targetState > initialState) using null },
                label = "step",
            ) { shown ->
                Step(
                    title = stringResource(titles[shown]),
                    text = stringResource(texts[shown]),
                    choice = when (shown) {
                        PERMISSION -> { { Permission(state, computer) { computer = it } } }
                        FIRST_PROFILE -> {
                            {
                                ConnectedGroup(
                                    firstColors.map { item -> GroupOption(item.label(), item == color) { color = item } },
                                    container = cardColor,
                                )
                            }
                        }
                        else -> null
                    },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Progress(step, Modifier.weight(1f))
                Secondary(step > 0, R.string.ui_back) { step-- }
                Secondary(asking, R.string.ui_intro_later) { step++ }
                Secondary(step == FIRST_PROFILE, R.string.ui_intro_skip) { actions.finishOnboarding(null) }
                HeroButton(
                    text = stringResource(
                        when {
                            step == 0 -> R.string.ui_intro_start
                            asking && computer -> R.string.ui_intro_check
                            asking -> R.string.ui_intro_allow
                            step == FIRST_PROFILE && state.permissionGranted -> R.string.ui_apply
                            step == FIRST_PROFILE -> R.string.ui_save
                            else -> R.string.ui_intro_next
                        },
                    ),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        when {
                            asking -> actions.grantPermission()
                            step == FIRST_PROFILE -> actions.finishOnboarding(Profile(Profile.newId(), firstName, look))
                            else -> step++
                        }
                    },
                )
            }
        }
    }
}

/** What to choose is below the text or, where there is more width than height, next to it. */
@Composable
private fun Step(title: String, text: String, choice: (@Composable () -> Unit)?) {
    val words = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
            Text(
                text,
                Modifier.widthIn(max = 640.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
    BoxWithConstraints {
        val scroll = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        if (maxWidth >= 720.dp && choice != null) {
            Row(scroll, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                words(Modifier.weight(1f))
                Box(Modifier.weight(1f)) { choice() }
            }
        } else {
            Column(scroll, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                words(Modifier)
                choice?.invoke()
            }
        }
    }
}

/** A secondary button, that makes room for itself in the row and gives it back. */
@Composable
private fun RowScope.Secondary(visible: Boolean, text: Int, onClick: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        enter = expandHorizontally(motion.fastSpatialSpec(), clip = false) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkHorizontally(motion.fastSpatialSpec(), clip = false) + fadeOut(motion.fastEffectsSpec()),
    ) {
        TextButton(withTap(onClick), shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(text), maxLines = 1)
        }
    }
}

@Composable
private fun Progress(step: Int, modifier: Modifier) {
    val progress by animateFloatAsState(
        (step + 1f) / STEPS, MaterialTheme.motionScheme.slowSpatialSpec(), label = "progress",
    )
    val description = stringResource(R.string.ui_intro_step, step + 1, STEPS)
    Box(modifier) {
        LinearWavyProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.widthIn(max = 200.dp).semantics { contentDescription = description },
        )
    }
}

/** The two ways to grant the permission, side by side: below them, what to do for the chosen one. */
@Composable
private fun Permission(state: LuminoUiState, computer: Boolean, onComputer: (Boolean) -> Unit) {
    AnimatedContent(
        targetState = state.permissionGranted,
        transitionSpec = { slideAndFade(true, vertical = true) using null },
        label = "permission",
    ) { granted ->
        if (granted) {
            Row(
                Modifier,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RowIcon(Icons.Rounded.Check)
                Text(stringResource(R.string.ui_intro_granted), style = MaterialTheme.typography.titleLarge)
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(cardColor, RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ConnectedGroup(
                    listOf(
                        GroupOption(stringResource(R.string.ui_intro_shizuku), !computer) { onComputer(false) },
                        GroupOption(stringResource(R.string.ui_intro_computer), computer) { onComputer(true) },
                    ),
                )
                AnimatedContent(
                    targetState = computer,
                    transitionSpec = {
                        slideAndFade(targetState) using SizeTransform(clip = false) { _, _ -> LuminoMotion.defaultSpatialSpec() }
                    },
                    label = "way",
                ) { shown -> if (shown) Computer(state.adbCommand) else Instructions(R.string.ui_intro_shizuku_text) }
            }
        }
    }
}

@Composable
private fun Instructions(text: Int) = Text(
    stringResource(text),
    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    style = MaterialTheme.typography.bodyLarge,
)

@Composable
private fun Computer(command: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Instructions(R.string.ui_intro_computer_text)
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(16.dp))
                .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionContainer(Modifier.weight(1f)) {
                Text(command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
            }
            CircleButton(
                Icons.Rounded.ContentCopy,
                stringResource(R.string.ui_copy),
                onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, command))) } },
                modifier = Modifier.padding(start = 0.dp),
            )
        }
    }
}
