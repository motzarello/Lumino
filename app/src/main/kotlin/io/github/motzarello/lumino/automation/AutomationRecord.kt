package io.github.motzarello.lumino.automation

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit

/** What has to be remembered about the service, to tell whether the system closed it. */
class AutomationRecord(private val context: Context) {
    private val preferences = context.getSharedPreferences("automation", Context.MODE_PRIVATE)

    /** The user said that the settings of the system are done: Lumino cannot read them. */
    var backgroundConfirmed: Boolean
        get() = preferences.getBoolean(CONFIRMED, false)
        set(value) = preferences.edit { putBoolean(CONFIRMED, value) }

    /** Stays until the user looks at the settings again. */
    var interrupted: Boolean
        get() = preferences.getBoolean(INTERRUPTED, false)
        set(value) = preferences.edit { putBoolean(INTERRUPTED, value) }

    fun started() = preferences.edit { putString(RUNNING, session()) }

    /** On request, not by the system. */
    fun stopped() = preferences.edit { remove(RUNNING) }

    /** Call it while the service is not running: if it did not stop on request, the system closed it. */
    fun checkInterruption() {
        val running = preferences.getString(RUNNING, null) ?: return
        // A reboot or an update of Lumino ends it too, and that is normal.
        if (running == session()) interrupted = true
        stopped()
    }

    private fun session(): String {
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        return "$boot/${context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime}"
    }

    private companion object {
        const val CONFIRMED = "background_confirmed"
        const val INTERRUPTED = "interrupted"
        const val RUNNING = "running"
    }
}
