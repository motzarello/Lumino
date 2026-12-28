package io.github.motzarello.lumino.prototype

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Science
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoApp
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.onboarding.OnboardingScreen
import io.github.motzarello.lumino.ui.settings.SettingsItem
import io.github.motzarello.lumino.ui.theme.LuminoTheme

/** The real screens with made-up data, kept in memory only. Texts used only here are not translated. */
class PrototypeActivity : ComponentActivity() {
    private val model: PrototypeModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        model.message = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
        setContent {
            LuminoTheme {
                Crossfade(model.onboarding, label = "start") { onboarding ->
                    if (onboarding) {
                        OnboardingScreen(model.state, model)
                    } else {
                        LuminoApp(model.state, model, model.extraSettings)
                    }
                }
            }
        }
    }
}

class PrototypeModel : ViewModel(), LuminoActions {
    var message: (String) -> Unit = {}
    var onboarding by mutableStateOf(true)
        private set
    var state by mutableStateOf(
        LuminoUiState(
            profiles = listOf(
                profile("Serata giochi", LedColor.RED, LedEffect.FLOW, LedScene.GAME, LedScene.SOUND),
                profile("Musica", LedColor.PURPLE, LedEffect.WAVE, LedScene.SOUND),
                profile("Lettura", LedColor.ORANGE, LedEffect.STEADY),
                profile("Ricarica notturna", LedColor.GREEN, LedEffect.BREATHE, LedScene.CHARGE, LedScene.COOL),
                Profile("off", "Tutto spento", LedState.Off),
            ),
            adbCommand = "adb shell pm grant io.github.motzarello.lumino android.permission.WRITE_SECURE_SETTINGS",
            version = "anteprima",
        ),
    )
        private set

    val extraSettings = listOf(
        SettingsItem(Icons.Rounded.Science, "Solo anteprima: simula Light Strip", "Mostra l'avviso delle luci cambiate") {
            if (state.activeId == null) message("Applica prima un profilo") else state = state.copy(replaced = true)
        },
        SettingsItem(Icons.Rounded.Science, "Solo anteprima: togli il permesso", "Mostra le schermate senza permesso") {
            state = state.copy(permissionGranted = false, activeId = null, replaced = false)
        },
    )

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
        message("Anteprima: qui tornerebbero le luci originali")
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

    override fun tryOnTablet(look: LedState) = message("Anteprima: qui si accenderebbero i LED per qualche secondo")

    override fun grantPermission() {
        state = state.copy(permissionGranted = true)
    }

    override fun finishOnboarding(firstProfile: Profile?) {
        firstProfile?.let {
            save(it)
            if (state.permissionGranted) apply(it.id)
        }
        onboarding = false
    }

    override fun showOnboarding() {
        onboarding = true
    }
}
