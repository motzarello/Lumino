package io.github.motzarello.lumino.ui

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.motzarello.lumino.BuildConfig
import io.github.motzarello.lumino.LuminoApplication
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.data.DeviceSupport
import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedStatus
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.profiles.ProfileBook
import io.github.motzarello.lumino.shizuku.GrantResult
import io.github.motzarello.lumino.shizuku.PermissionGranter
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application), LuminoActions {
    private val manager = (application as LuminoApplication).profileManager
    private val granter = PermissionGranter(application)
    private val preferences = application.getSharedPreferences("app", Context.MODE_PRIVATE)
    private var granting = false

    val messages = SnackbarHostState()

    /** The profiles as last read. Null until then, and if they cannot be read. */
    private var book: ProfileBook? = null
    private var unreadable = false

    /** Changes the screens show at once, while the tablet and the disk follow. */
    private val saving = mutableMapOf<String, Profile>()
    private val deleting = mutableSetOf<String>()

    /** Not a flow: a saved draft has to be among the profiles in the same frame in which it stops being a draft. */
    var state by mutableStateOf(
        LuminoUiState(
            loading = true,
            onboarding = !preferences.getBoolean(ONBOARDING_DONE, false),
            permissionGranted = granter.isGranted,
            adbCommand = granter.adbCommand,
            version = BuildConfig.VERSION_NAME,
        ),
    )
        private set

    init {
        viewModelScope.launch {
            manager.refresh()
            readBook()
            manager.lights.collect { show() }
        }
    }

    /** Permission, lights and, from the tile, the active profile can change while the app is not in front. */
    fun refresh() {
        viewModelScope.launch {
            manager.refresh()
            readBook()
            show()
        }
    }

    /** Nobody is looking at the trial anymore. */
    fun leave() {
        viewModelScope.launch { manager.endTrial() }
    }

    override fun apply(id: String) = change { manager.apply(id) }

    override fun applyAgain() {
        book?.activeId?.let(::apply)
    }

    override fun keepCurrentLights() = change { manager.keepCurrent() }

    override fun restore() = change(done = R.string.restored) { manager.restore() }

    override fun save(profile: Profile) {
        saving[profile.id] = profile
        show()
        viewModelScope.launch {
            report(null) { manager.save(profile) }
            if (saving[profile.id] == profile) saving -= profile.id
            show()
        }
    }

    override fun delete(id: String) {
        deleting += id
        show()
        viewModelScope.launch {
            report(null) { manager.delete(id) }
            deleting -= id
            show()
        }
    }

    override fun tryOnTablet(look: LedState) = change(done = R.string.trying) { manager.tryOut(look) }

    override fun grantPermission() {
        if (granting) return
        granting = true
        viewModelScope.launch {
            val result = granter.grant()
            granting = false
            show()
            // The introduction shows it by itself.
            if (result != GrantResult.GRANTED || !state.onboarding) message(result.text())
        }
    }

    override fun checkPermission() {
        show()
        if (!state.permissionGranted) message(R.string.grant_not_yet)
    }

    override fun finishOnboarding(firstProfile: Profile?) {
        preferences.edit { putBoolean(ONBOARDING_DONE, true) }
        state = state.copy(onboarding = false)
        firstProfile?.let {
            save(it)
            if (state.permissionGranted) apply(it.id)
        }
    }

    override fun showOnboarding() {
        state = state.copy(onboarding = true)
    }

    private fun change(@StringRes done: Int? = null, action: suspend () -> ApplyResult) {
        viewModelScope.launch {
            report(done, action)
            show()
        }
    }

    private suspend fun report(@StringRes done: Int?, action: suspend () -> ApplyResult) {
        val text = try {
            action().let { it.errorText() ?: if (manager.lights.value.on || done != R.string.trying) done else R.string.lights_off }
        } catch (_: IOException) {
            R.string.error_storage
        }
        readBook()
        text?.let(::message)
    }

    private suspend fun readBook() {
        unreadable = try {
            book = manager.book.first()
            false
        } catch (_: IOException) {
            true
        }
    }

    private fun show() {
        val lights = manager.lights.value
        val profiles = book?.profiles.orEmpty().map { saving[it.id] ?: it }
        val added = saving.values.filter { new -> profiles.none { it.id == new.id } }
        state = state.copy(
            loading = book == null && !unreadable,
            profiles = (profiles + added).filterNot { it.id in deleting },
            activeId = book?.activeId?.takeIf { lights.status == LedStatus.ACTIVE || lights.status == LedStatus.REPLACED },
            replaced = book?.activeId != null && lights.status == LedStatus.REPLACED,
            lightPlayOff = lights.lightPlayOff,
            permissionGranted = granter.isGranted,
            notice = when {
                !DeviceSupport.isSupported -> R.string.device_unsupported
                unreadable -> R.string.problem_profiles
                lights.problem != null -> lights.problem.text()
                !lights.on -> R.string.lights_off
                else -> null
            },
        )
    }

    private fun message(@StringRes text: Int) {
        messages.currentSnackbarData?.dismiss()
        viewModelScope.launch { messages.showSnackbar(getApplication<Application>().getString(text)) }
    }

    private companion object {
        const val ONBOARDING_DONE = "onboarding_done"
    }
}
