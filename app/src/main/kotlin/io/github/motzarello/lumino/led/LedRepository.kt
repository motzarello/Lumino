package io.github.motzarello.lumino.led

/** Accesso a Settings.Global, separato per poterlo sostituire nei test. */
interface GlobalSettings {
    /** @throws SecurityException se il sistema nega la lettura. */
    fun get(key: String): String?

    /** @throws SecurityException se manca WRITE_SECURE_SETTINGS. */
    fun put(key: String, value: String): Boolean
}

/** Valori originali, salvati una sola volta prima della prima modifica. */
data class Backup(val scene: ColorScene, val sceneSwitch: String?)

interface BackupStore {
    fun load(): Backup?
    fun save(backup: Backup)
    fun clear()
}

data class LedSnapshot(val scene: ColorScene, val lightsOn: Boolean, val hasBackup: Boolean)

sealed interface ApplyResult {
    data object Success : ApplyResult
    data object PermissionMissing : ApplyResult
    data object WriteFailed : ApplyResult
    data object NothingToRestore : ApplyResult
    data class Incompatible(val problem: ConfigProblem) : ApplyResult
}

class LedRepository(private val settings: GlobalSettings, private val backups: BackupStore) {

    /** @throws ConfigException se la configurazione non è quella attesa. */
    fun inspect(): LedSnapshot = LedSnapshot(
        scene = SceneConfig.readColorScene(read(KEY_SCENES)),
        lightsOn = read(KEY_MAIN_SWITCH) == ON,
        hasBackup = backups.load() != null,
    )

    fun apply(state: LedState): ApplyResult = guarded {
        val current = SceneConfig.readColorScene(read(KEY_SCENES))
        if (backups.load() == null) backups.save(Backup(current, read(KEY_COLOR_SWITCH)))
        val target = when (state) {
            LedState.Off -> current.copy(enabled = false)
            is LedState.On -> ColorScene(state.code.toConfig(), enabled = true)
        }
        write(target, if (target.enabled) ON else OFF)
    }

    /** Ripristina solo lo scenario COLOR: le altre scelte fatte in Light Strip nel frattempo restano. */
    fun restore(): ApplyResult = guarded {
        val backup = backups.load() ?: return@guarded ApplyResult.NothingToRestore
        val result = write(backup.scene, backup.sceneSwitch ?: OFF)
        if (result == ApplyResult.Success) backups.clear()
        result
    }

    /**
     * Prima il JSON, poi l'interruttore: così quando il servizio entra nello scenario il colore è già
     * quello nuovo. Se un passaggio fallisce, rimette il JSON precedente.
     */
    private fun write(scene: ColorScene, sceneSwitch: String): ApplyResult {
        val previous = read(KEY_SCENES)
        val updated = SceneConfig.withColorScene(previous, scene)
        val written = settings.put(KEY_SCENES, updated) &&
            SceneConfig.readColorScene(read(KEY_SCENES)) == scene &&
            settings.put(KEY_COLOR_SWITCH, sceneSwitch)
        if (written) return ApplyResult.Success
        previous?.let { settings.put(KEY_SCENES, it) }
        return ApplyResult.WriteFailed
    }

    private fun read(key: String): String? = try {
        settings.get(key)
    } catch (_: SecurityException) {
        throw ConfigException(ConfigProblem.READ_DENIED)
    }

    private inline fun guarded(block: () -> ApplyResult): ApplyResult = try {
        block()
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
