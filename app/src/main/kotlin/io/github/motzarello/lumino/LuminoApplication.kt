package io.github.motzarello.lumino

import android.app.Application
import io.github.motzarello.lumino.data.AndroidGlobalSettings
import io.github.motzarello.lumino.data.DeviceSupport
import io.github.motzarello.lumino.data.PreferencesOverrideStore
import io.github.motzarello.lumino.data.createProfileRepository
import io.github.motzarello.lumino.led.LedRepository
import io.github.motzarello.lumino.profiles.ProfileManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LuminoApplication : Application() {
    /** One for the whole process: two could change the lights at the same time. */
    val profileManager: ProfileManager by lazy {
        val settings = AndroidGlobalSettings(contentResolver)
        ProfileManager(
            profiles = createProfileRepository(this),
            leds = LedRepository(settings, PreferencesOverrideStore(this, "overrides"), DeviceSupport.isSupported),
            trial = LedRepository(settings, PreferencesOverrideStore(this, "trial"), DeviceSupport.isSupported),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        )
    }
}
