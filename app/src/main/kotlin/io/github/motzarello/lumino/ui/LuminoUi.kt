package io.github.motzarello.lumino.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.ui.automation.Automation
import io.github.motzarello.lumino.ui.onboarding.OnboardingScreen
import io.github.motzarello.lumino.ui.settings.SettingsItem

/** Everything the screens show. */
data class LuminoUiState(
    /** The profiles are not known yet. */
    val loading: Boolean = false,
    val onboarding: Boolean = false,
    val profiles: List<Profile> = emptyList(),
    val activeId: String? = null,
    val permissionGranted: Boolean = false,
    /** Something else, such as Light Strip, changed the lights of the active profile. */
    val replaced: Boolean = false,
    /** Of what is [replaced], only this changed: the mode that shows the profile was turned off. */
    val lightPlayOff: Boolean = false,
    /** Why profiles cannot be seen on the tablet, if there is a reason. */
    @param:StringRes val notice: Int? = null,
    val adbCommand: String = "",
    val version: String = "",
)

/** Everything the screens can ask for. */
interface LuminoActions {
    fun apply(id: String)
    fun applyAgain()
    fun keepCurrentLights()
    fun restore()
    fun save(profile: Profile)
    fun delete(id: String)
    fun tryOnTablet(look: LedState)
    fun grantPermission()

    /** After the permission was granted from a computer. */
    fun checkPermission()
    fun finishOnboarding(firstProfile: Profile?)
    fun showOnboarding()
}

/** The introduction or the app. */
@Composable
fun LuminoRoot(
    state: LuminoUiState,
    actions: LuminoActions,
    messages: SnackbarHostState,
    extraSettings: List<SettingsItem> = emptyList(),
    automation: Automation? = null,
) {
    val motion = MaterialTheme.motionScheme
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (state.loading) return@Box
        AnimatedContent(
            state.onboarding,
            transitionSpec = {
                (fadeIn(motion.slowEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), 0.92f))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "start",
        ) { onboarding ->
            if (onboarding) OnboardingScreen(state, actions, messages) else LuminoApp(state, actions, messages, extraSettings, automation)
        }
    }
}

/** The [name], with a number when another profile has it already. */
fun freeName(name: String, profiles: List<Profile>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name $it" }.first { new -> profiles.none { it.name == new } }
