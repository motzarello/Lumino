package io.github.motzarello.lumino.prototype

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoRoot
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.common.Science
import io.github.motzarello.lumino.ui.led.BackStyle
import io.github.motzarello.lumino.ui.led.backStyle
import io.github.motzarello.lumino.ui.settings.SettingsItem
import io.github.motzarello.lumino.ui.theme.LuminoTheme
import kotlinx.coroutines.launch

/** The real screens with made-up data, kept in memory only. */
class PrototypeActivity : ComponentActivity() {
    private val model: PrototypeModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminoTheme { LuminoRoot(model.state, model, model.messages, model.extraSettings) }
        }
    }
}

class PrototypeModel(application: Application) : AndroidViewModel(application), LuminoActions {
    val messages = SnackbarHostState()
    var state by mutableStateOf(
        LuminoUiState(
            onboarding = true,
            profiles = listOf(
                profile(text(R.string.proto_sample_games), LedColor.RED, LedEffect.FLOW, LedScene.GAME, LedScene.SOUND),
                profile(text(R.string.proto_sample_music), LedColor.PURPLE, LedEffect.WAVE, LedScene.SOUND),
                profile(text(R.string.proto_sample_reading), LedColor.ORANGE, LedEffect.STEADY),
                profile(text(R.string.proto_sample_charging), LedColor.GREEN, LedEffect.BREATHE, LedScene.CHARGE, LedScene.COOL),
                Profile("off", text(R.string.proto_sample_off), LedState.Off),
            ),
            adbCommand = "adb shell pm grant io.github.motzarello.lumino android.permission.WRITE_SECURE_SETTINGS",
            version = text(R.string.proto_version),
        ),
    )
        private set

    /** Read again each time, in the current language. */
    val extraSettings get() = listOf(
        SettingsItem(
            Icons.Rounded.Science,
            text(R.string.proto_drawing),
            text(
                when (backStyle) {
                    BackStyle.DETAILED -> R.string.proto_drawing_detailed
                    BackStyle.THEME -> R.string.proto_drawing_theme
                    BackStyle.BLACK -> R.string.proto_drawing_black
                },
            ),
        ) { backStyle = BackStyle.entries[(backStyle.ordinal + 1) % BackStyle.entries.size] },
        SettingsItem(Icons.Rounded.Science, text(R.string.proto_light_strip), text(R.string.proto_light_strip_text)) {
            if (state.activeId == null) message(text(R.string.proto_apply_first)) else state = state.copy(replaced = true)
        },
        SettingsItem(Icons.Rounded.Science, text(R.string.proto_no_permission), text(R.string.proto_no_permission_text)) {
            state = state.copy(permissionGranted = false, activeId = null, replaced = false)
        },
    )

    private fun text(@StringRes id: Int) = getApplication<Application>().getString(id)

    private fun message(text: String) {
        messages.currentSnackbarData?.dismiss()
        viewModelScope.launch { messages.showSnackbar(text) }
    }

    private fun profile(name: String, color: LedColor, effect: LedEffect, vararg scenes: LedScene) =
        Profile(Profile.newId(), name, LedState.On(LedCode(LedZone.BOTH, effect, color)), scenes.toSet())

    override fun apply(id: String) {
        state = state.copy(activeId = id, replaced = false)
    }

    override fun applyAgain() {
        state = state.copy(replaced = false)
    }

    override fun keepCurrentLights() {
        state = state.copy(replaced = false, activeId = null)
    }

    override fun restore() {
        state = state.copy(activeId = null, replaced = false)
        message(text(R.string.proto_restore))
    }

    override fun save(profile: Profile) {
        val exists = state.profiles.any { it.id == profile.id }
        state = state.copy(
            profiles = if (exists) state.profiles.map { if (it.id == profile.id) profile else it } else state.profiles + profile,
        )
    }

    override fun delete(id: String) {
        state = state.copy(
            profiles = state.profiles.filterNot { it.id == id },
            activeId = state.activeId.takeUnless { it == id },
        )
    }

    override fun tryOnTablet(look: LedState) = message(text(R.string.proto_test))

    override fun grantPermission() {
        state = state.copy(permissionGranted = true)
    }

    override fun checkPermission() = grantPermission()

    override fun finishOnboarding(firstProfile: Profile?) {
        firstProfile?.let {
            save(it)
            if (state.permissionGranted) apply(it.id)
        }
        state = state.copy(onboarding = false)
    }

    override fun showOnboarding() {
        state = state.copy(onboarding = true)
    }
}
