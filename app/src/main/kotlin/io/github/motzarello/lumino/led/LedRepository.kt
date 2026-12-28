package io.github.motzarello.lumino.led

/** Access to Settings.Global, kept separate so tests can replace it. */
interface GlobalSettings {
    /** @throws SecurityException if the system denies reading. */
    fun get(key: String): String?

    /**
     * A null value leaves the key unset.
     *
     * @throws SecurityException if WRITE_SECURE_SETTINGS is missing.
     */
    fun put(key: String, value: String?): Boolean
}

/** Original values, saved once before the first change. A null switch was never set. */
data class Backup(val scene: ColorScene, val sceneSwitch: String?)

interface BackupStore {
    fun load(): Backup?
    fun save(backup: Backup)
    fun clear()
}

data class LedSnapshot(val scene: ColorScene, val lightsOn: Boolean, val hasBackup: Boolean)

sealed interface ApplyResult {
    data object Success : ApplyResult
    data object DeviceUnsupported : ApplyResult
    data object PermissionMissing : ApplyResult
    data object WriteFailed : ApplyResult
    data object NothingToRestore : ApplyResult
    data class Incompatible(val problem: ConfigProblem) : ApplyResult
}

/** Refuses every change when [deviceSupported] is false, whoever the caller is. */
class LedRepository(
    private val settings: GlobalSettings,
    private val backups: BackupStore,
    private val deviceSupported: Boolean,
) {

    /** @throws ConfigException if the configuration is not the expected one. */
    fun inspect(): LedSnapshot = LedSnapshot(
        scene = SceneConfig.readColorScene(read(KEY_SCENES)),
        lightsOn = read(KEY_MAIN_SWITCH) == ON,
        hasBackup = backups.load() != null,
    )

    fun apply(state: LedState): ApplyResult = guarded {
        val previous = read(KEY_SCENES)
        val current = SceneConfig.readColorScene(previous)
        val firstChange = backups.load() == null
        if (firstChange) backups.save(Backup(current, read(KEY_COLOR_SWITCH)))
        val target = when (state) {
            LedState.Off -> current.copy(enabled = false)
            is LedState.On -> ColorScene(state.code.toConfig(), enabled = true)
        }
        val result = write(previous, target, if (target.enabled) ON else OFF)
        // Nothing changed: a backup kept now would be out of date by the next attempt.
        if (firstChange && result != ApplyResult.Success && isUnchanged(previous)) backups.clear()
        result
    }

    /** Restores only the COLOR scene: other changes made in Light Strip in the meantime are kept. */
    fun restore(): ApplyResult = guarded {
        val backup = backups.load() ?: return@guarded ApplyResult.NothingToRestore
        val result = write(read(KEY_SCENES), backup.scene, backup.sceneSwitch)
        if (result == ApplyResult.Success) backups.clear()
        result
    }

    /**
     * JSON first, then the switch: when the service enters the scene, the color is already the new
     * one. If a step fails or throws, the previous JSON is put back.
     */
    private fun write(previous: String?, scene: ColorScene, sceneSwitch: String?): ApplyResult {
        val updated = SceneConfig.withColorScene(previous, scene)
        val result = guarded {
            val written = settings.put(KEY_SCENES, updated) &&
                SceneConfig.readColorScene(read(KEY_SCENES)) == scene &&
                settings.put(KEY_COLOR_SWITCH, sceneSwitch)
            if (written) ApplyResult.Success else ApplyResult.WriteFailed
        }
        if (result != ApplyResult.Success) rollBack(previous)
        return result
    }

    private fun rollBack(previous: String?) {
        try {
            settings.put(KEY_SCENES, previous)
        } catch (_: SecurityException) {
            // The caller already reports the error that led here.
        }
    }

    private fun isUnchanged(previous: String?): Boolean = try {
        settings.get(KEY_SCENES) == previous
    } catch (_: SecurityException) {
        false
    }

    private fun read(key: String): String? = try {
        settings.get(key)
    } catch (_: SecurityException) {
        throw ConfigException(ConfigProblem.READ_DENIED)
    }

    private inline fun guarded(block: () -> ApplyResult): ApplyResult = try {
        if (deviceSupported) block() else ApplyResult.DeviceUnsupported
    } catch (error: ConfigException) {
        ApplyResult.Incompatible(error.problem)
    } catch (_: SecurityException) {
        ApplyResult.PermissionMissing
    }

    companion object {
        const val KEY_SCENES = "lighting_scene_config_json"
        const val KEY_COLOR_SWITCH = "led_light_dazzling_enable"
        const val KEY_MAIN_SWITCH = "switch_main_lamp_enable"
        private const val ON = "1"
        private const val OFF = "0"
    }
}
