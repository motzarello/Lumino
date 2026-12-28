package io.github.motzarello.lumino.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.motzarello.lumino.ui.common.ConnectedGroup
import io.github.motzarello.lumino.ui.common.GroupOption
import io.github.motzarello.lumino.ui.common.HeroButton
import io.github.motzarello.lumino.ui.led.LedStrip
import io.github.motzarello.lumino.ui.profiles.label
import io.github.motzarello.lumino.ui.profiles.summary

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
    val look = LedState.On(looks.getOrNull(step) ?: LedCode(LedZone.BOTH, LedEffect.FLOW, color))
    val firstName = stringResource(R.string.ui_first_profile)
    BackHandler(enabled = step > 0) { step-- }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            LedStrip(
                look = look,
                description = stringResource(R.string.ui_strip_description, look.summary()),
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
            )
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(motion.slowSpatialSpec()) { it / 4 * direction } + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(
                            slideOutHorizontally(motion.slowSpatialSpec()) { -it / 4 * direction } + fadeOut(motion.fastEffectsSpec()),
                        )
                },
                label = "step",
            ) { shown ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(titles[shown]),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.displaySmallEmphasized,
                    )
                    Text(
                        stringResource(texts[shown]),
                        Modifier.widthIn(max = 640.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    when (shown) {
                        PERMISSION -> Computer(state)
                        FIRST_PROFILE -> ConnectedGroup(
                            firstColors.map { item -> GroupOption(item.label(), item == color) { color = item } },
                            single = true,
                            modifier = Modifier.widthIn(max = 720.dp),
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Progress(step)
                Spacer(Modifier.weight(1f))
                if (step > 0) TextButton({ step-- }) { Text(stringResource(R.string.ui_back)) }
                if (step == PERMISSION && !state.permissionGranted) {
                    TextButton({ step++ }) { Text(stringResource(R.string.ui_intro_later)) }
                }
                if (step == FIRST_PROFILE) {
                    TextButton({ actions.finishOnboarding(null) }) { Text(stringResource(R.string.ui_intro_skip)) }
                }
                HeroButton(
                    text = stringResource(
                        when {
                            step == 0 -> R.string.ui_intro_start
                            step == PERMISSION && !state.permissionGranted -> R.string.ui_intro_allow
                            step == FIRST_PROFILE && state.permissionGranted -> R.string.ui_apply
                            step == FIRST_PROFILE -> R.string.ui_save
                            else -> R.string.ui_intro_next
                        },
                    ),
                    onClick = {
                        when {
                            step == PERMISSION && !state.permissionGranted -> actions.grantPermission()
                            step == FIRST_PROFILE -> actions.finishOnboarding(Profile(Profile.newId(), firstName, look))
                            else -> step++
                        }
                    },
                    height = ButtonDefaults.MediumContainerHeight,
                )
            }
        }
    }
}

@Composable
private fun Progress(step: Int) {
    val progress by animateFloatAsState(
        (step + 1f) / STEPS, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "progress",
    )
    val description = stringResource(R.string.ui_intro_step, step + 1, STEPS)
    LinearWavyProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.widthIn(max = 200.dp).semantics { contentDescription = description },
    )
}

@Composable
private fun Computer(state: LuminoUiState) {
    var open by rememberSaveable { mutableStateOf(false) }
    when {
        state.permissionGranted -> Text(
            stringResource(R.string.ui_intro_granted),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        !open -> TextButton({ open = true }) { Text(stringResource(R.string.ui_intro_computer)) }
        else -> {
            Text(stringResource(R.string.ui_intro_computer_text), style = MaterialTheme.typography.bodyMedium)
            SelectionContainer {
                Text(state.adbCommand, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
