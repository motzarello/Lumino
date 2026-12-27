package io.github.motzarello.lumino.data

import android.content.Context
import androidx.core.content.edit
import io.github.motzarello.lumino.led.Backup
import io.github.motzarello.lumino.led.BackupStore
import io.github.motzarello.lumino.led.ColorScene

class PreferencesBackupStore(context: Context) : BackupStore {
    private val preferences = context.getSharedPreferences("backup", Context.MODE_PRIVATE)

    override fun load(): Backup? {
        val config = preferences.getString(CONFIG, null) ?: return null
        return Backup(
            scene = ColorScene(config, preferences.getBoolean(ENABLED, false)),
            sceneSwitch = preferences.getString(SWITCH, null),
        )
    }

    // commit = true: la copia deve essere su disco prima di modificare il sistema.
    override fun save(backup: Backup) = preferences.edit(commit = true) {
        putString(CONFIG, backup.scene.config)
        putBoolean(ENABLED, backup.scene.enabled)
        putString(SWITCH, backup.sceneSwitch)
    }

    override fun clear() = preferences.edit(commit = true) { clear() }

    private companion object {
        const val CONFIG = "color_config"
        const val ENABLED = "color_enabled"
        const val SWITCH = "color_switch"
    }
}
