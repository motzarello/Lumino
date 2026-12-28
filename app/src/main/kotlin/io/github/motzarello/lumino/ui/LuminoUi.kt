package io.github.motzarello.lumino.ui

import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.profiles.Profile

/** Everything the screens show. */
data class LuminoUiState(
    val profiles: List<Profile> = emptyList(),
    val activeId: String? = null,
    val permissionGranted: Boolean = false,
    /** Something else, such as Light Strip, changed the lights of the active profile. */
    val replaced: Boolean = false,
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
    fun finishOnboarding(firstProfile: Profile?)
    fun showOnboarding()
}
