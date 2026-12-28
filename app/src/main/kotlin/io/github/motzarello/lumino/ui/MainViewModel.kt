package io.github.motzarello.lumino.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.motzarello.lumino.data.AndroidGlobalSettings
import io.github.motzarello.lumino.data.DeviceSupport
import io.github.motzarello.lumino.data.PreferencesOverrideStore
import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.ConfigException
import io.github.motzarello.lumino.led.ConfigProblem
import io.github.motzarello.lumino.led.LedRepository
import io.github.motzarello.lumino.led.LedSnapshot
import io.github.motzarello.lumino.led.DemoProfile
import io.github.motzarello.lumino.shizuku.GrantResult
import io.github.motzarello.lumino.shizuku.PermissionGranter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val deviceSupported: Boolean = true,
    val permissionGranted: Boolean = false,
    val adbCommand: String = "",
    val snapshot: LedSnapshot? = null,
    val problem: ConfigProblem? = null,
    val message: Message? = null,
    val busy: Boolean = false,
) {
    val canChangeLights: Boolean
        get() = deviceSupported && permissionGranted && snapshot != null && !busy
}

sealed interface Message {
    data class Applied(val result: ApplyResult) : Message
    data class Restored(val result: ApplyResult) : Message
    data class Granted(val result: GrantResult) : Message
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LedRepository(
        settings = AndroidGlobalSettings(application.contentResolver),
        store = PreferencesOverrideStore(application),
        deviceSupported = DeviceSupport.isSupported,
    )
    private val granter = PermissionGranter(application)

    private val mutableState = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = mutableState.asStateFlow()

    fun refresh() {
        viewModelScope.launch { reload() }
    }

    fun apply(profile: DemoProfile) = run { Message.Applied(io { repository.apply(profile.state) }) }

    fun restore() = run { Message.Restored(io { repository.restore() }) }

    fun grantPermission() = run { Message.Granted(granter.grant()) }

    private fun run(action: suspend () -> Message) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = action()
            reload()
            mutableState.update { it.copy(busy = false, message = message) }
        }
    }

    private suspend fun reload() {
        var snapshot: LedSnapshot? = null
        var problem: ConfigProblem? = null
        if (DeviceSupport.isSupported) {
            try {
                snapshot = io { repository.inspect() }
            } catch (error: ConfigException) {
                problem = error.problem
            }
        }
        mutableState.update {
            it.copy(
                deviceSupported = DeviceSupport.isSupported,
                permissionGranted = granter.isGranted,
                adbCommand = granter.adbCommand,
                snapshot = snapshot,
                problem = problem,
            )
        }
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }
}
