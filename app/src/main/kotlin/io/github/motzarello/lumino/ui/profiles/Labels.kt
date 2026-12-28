package io.github.motzarello.lumino.ui.profiles

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.profiles.Profile

/** Scenes a profile can add to COLOR, in the order shown. */
val optionalScenes = LedScene.entries - LedScene.COLOR

@get:StringRes
val LedScene.label: Int
    get() = when (this) {
        LedScene.COLOR -> R.string.ui_card_lights
        LedScene.GAME -> R.string.ui_scene_game
        LedScene.SOUND -> R.string.ui_scene_sound
        LedScene.CHARGE -> R.string.ui_scene_charge
        LedScene.COOL -> R.string.ui_scene_cool
    }

@get:StringRes
val LedScene.explanation: Int
    get() = when (this) {
        LedScene.COLOR -> R.string.ui_only_lighting_mode
        LedScene.GAME -> R.string.ui_scene_game_text
        LedScene.SOUND -> R.string.ui_scene_sound_text
        LedScene.CHARGE -> R.string.ui_scene_charge_text
        LedScene.COOL -> R.string.ui_scene_cool_text
    }

val LedScene.icon: ImageVector
    get() = when (this) {
        LedScene.COLOR -> Icons.Rounded.Lightbulb
        LedScene.GAME -> Icons.Rounded.SportsEsports
        LedScene.SOUND -> Icons.Rounded.MusicNote
        LedScene.CHARGE -> Icons.Rounded.BatteryChargingFull
        LedScene.COOL -> Icons.Rounded.WindPower
    }

@get:StringRes
val LedZone.label: Int
    get() = when (this) {
        LedZone.BOTH -> R.string.ui_zone_both
        LedZone.LOGO -> R.string.ui_zone_logo
        LedZone.TRAIL -> R.string.ui_zone_trail
    }

@get:StringRes
val LedEffect.label: Int
    get() = when (this) {
        LedEffect.STEADY -> R.string.ui_effect_steady
        LedEffect.BREATHE -> R.string.ui_effect_breathe
        LedEffect.FLASH -> R.string.ui_effect_flash
        LedEffect.FLOW -> R.string.ui_effect_flow
        LedEffect.WAVE -> R.string.ui_effect_wave
        LedEffect.ECHO -> R.string.ui_effect_echo
        LedEffect.JUMP -> R.string.ui_effect_jump
        LedEffect.STROBE -> R.string.ui_effect_strobe
        LedEffect.MECHA -> R.string.ui_effect_mecha
    }

@Composable
fun LedColor.label(): String = when (this) {
    LedColor.RED -> stringResource(R.string.ui_color_red)
    LedColor.PINK -> stringResource(R.string.ui_color_pink)
    LedColor.ORANGE -> stringResource(R.string.ui_color_orange)
    LedColor.AZURE -> stringResource(R.string.ui_color_azure)
    LedColor.GREEN -> stringResource(R.string.ui_color_green)
    LedColor.CYAN -> stringResource(R.string.ui_color_cyan)
    LedColor.BLUE -> stringResource(R.string.ui_color_blue)
    LedColor.PURPLE -> stringResource(R.string.ui_color_purple)
    LedColor.RANDOM -> stringResource(R.string.ui_color_random)
    else -> stringResource(R.string.ui_color_multi, ordinal - LedColor.MULTI_1.ordinal + 1)
}

/** For example "Red · Flow · Logo and trail". */
@Composable
fun LedState.summary(): String = when (this) {
    LedState.Off -> stringResource(R.string.ui_light_off)
    is LedState.On -> listOf(code.color.label(), stringResource(code.effect.label), stringResource(code.zone.label))
        .joinToString(" · ")
}

@Composable
fun Profile.whenSummary(): String =
    if (scenes.isEmpty()) {
        stringResource(R.string.ui_only_lighting_mode)
    } else {
        optionalScenes.filter { it in scenes }.map { stringResource(it.label) }.joinToString(", ")
    }
