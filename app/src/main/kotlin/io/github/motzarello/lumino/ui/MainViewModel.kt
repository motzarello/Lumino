package io.github.motzarello.lumino.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import io.github.motzarello.lumino.automation.AutomationRecord
import io.github.motzarello.lumino.automation.AutomationService
import io.github.motzarello.lumino.data.DeviceSupport
import io.github.motzarello.lumino.data.ForegroundApps
import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedStatus
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.profiles.ProfileBook
import io.github.motzarello.lumino.shizuku.GrantResult
import io.github.motzarello.lumino.shizuku.PermissionGranter
import io.github.motzarello.lumino.ui.automation.AppEntry
import io.github.motzarello.lumino.ui.automation.AppLink
import io.github.motzarello.lumino.ui.automation.AutomationActions
import io.github.motzarello.lumino.ui.automation.AutomationUi
import io.github.motzarello.lumino.ui.automation.installedApps
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application), LuminoActions, AutomationActions {
    private val manager = (application as LuminoApplication).profileManager
    private val granter = PermissionGranter(application)
    private val preferences = application.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val record = AutomationRecord(application)
    private val foreground = ForegroundApps(application)
    private var granting = false

    val messages = SnackbarHostState()

    /** The profiles as last read. Null until then, and if they cannot be read. */
    private var book: ProfileBook? = null
    private var unreadable = false

    /** Changes the screens show at once, while the tablet and the disk follow. */
    private val saving = mutableMapOf<String, Profile>()
    private val deleting = mutableSetOf<String>()

    /** By package. A null profile removes the link. */
    private val linking = mutableMapOf<String, String?>()
    private var turning: Boolean? = null
    private var apps: List<AppEntry>? = null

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

    var automation by mutableStateOf(AutomationUi())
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
            if (!AutomationService.isRunning) record.checkInterruption()
            manager.refresh()
            readBook()
            show()
            AutomationService.startIfNeeded(getApplication())
        }
    }

    /** Apps can be installed and removed while Lumino is not in front. */
    fun loadApps() {
        viewModelScope.launch {
            apps = withContext(Dispatchers.IO) { installedApps(getApplication()) }
            show()
        }
    }

    /** Nobody is looking at the trial anymore. */
    fun leave() {
        viewModelScope.launch { manager.endTrial() }
    }

    override fun apply(id: String) = change { manager.apply(id) }

    /** From the list of the tile, above another app. */
    fun applyHere(id: String) = change { manager.applyHere(id) }

    override fun applyAgain() = change { manager.applyAgain() }

    override fun keepCurrentLights() = change { manager.keepCurrent() }

    override fun restore() = change(done = if (automation.on) R.string.restored_automation else R.string.restored) { manager.restore() }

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

    override fun setOn(on: Boolean) {
        if (on && !granter.isGranted) return message(R.string.error_permission)
        record.interrupted = false
        turning = on
        show()
        viewModelScope.launch {
            report(null) { manager.setAutomation(on) }
            turning = null
            show()
            AutomationService.startIfNeeded(getApplication())
        }
    }

    /** With Shizuku there is nothing else to do. Without it, the user grants it in the settings. */
    override fun grantUsageAccess() {
        if (granting) return
        granting = true
        viewModelScope.launch {
            val result = granter.grantUsageAccess()
            granting = false
            show()
            if (result != GrantResult.GRANTED) openUsageAccess()
        }
    }

    private fun openUsageAccess() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        getApplication<Application>().startActivity(intent)
    }

    override fun confirmBackground() {
        record.backgroundConfirmed = true
        record.interrupted = false
        show()
    }

    override fun link(app: AppEntry, profileId: String) = setLink(app.packageName, profileId)

    override fun unlink(packageName: String) = setLink(packageName, null)

    private fun setLink(packageName: String, profileId: String?) {
        linking[packageName] = profileId
        show()
        viewModelScope.launch {
            report(null) {
                manager.setLink(packageName, profileId)
                ApplyResult.Success
            }
            if (linking[packageName] == profileId) linking -= packageName
            show()
            AutomationService.startIfNeeded(getApplication())
        }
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
        showAutomation()
    }

    private fun showAutomation() {
        val links = book?.links.orEmpty().toMutableMap()
        for ((app, profile) in linking) if (profile == null) links -= app else links[app] = profile
        val known = apps.orEmpty().associateBy { it.packageName }
        automation = AutomationUi(
            on = turning ?: (book?.automationOn == true),
            usageAccess = foreground.allowed,
            backgroundConfirmed = record.backgroundConfirmed,
            interrupted = record.interrupted,
            mainId = book?.mainId,
            // Until the apps are read, none of them is missing.
            links = links.filterValues { it !in deleting }.map { (app, profile) ->
                AppLink(known[app] ?: AppEntry(app, app, icon = null, game = false, missing = apps != null), profile)
            },
            apps = apps.orEmpty(),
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
