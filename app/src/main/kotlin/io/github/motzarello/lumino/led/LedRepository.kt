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

enum class LedStatus {
    /** Lumino is not changing anything. */
    NONE,

    /** Every changed scene still holds what Lumino wrote. */
    ACTIVE,

    /** Something else, such as Light Strip, changed at least one of those scenes. */
    REPLACED,
}

/**
 * @param lightPlayOff the profile is [LedStatus.REPLACED] only because Light Play, the mode that shows it, was turned off.
 */
data class LedSnapshot(val lightsOn: Boolean, val status: LedStatus, val lightPlayOff: Boolean = false) {
    val hasBackup: Boolean get() = status != LedStatus.NONE
}

sealed interface ApplyResult {
    data object Success : ApplyResult
    data object DeviceUnsupported : ApplyResult
    data object PermissionMissing : ApplyResult
    data object WriteFailed : ApplyResult
    data object NothingToRestore : ApplyResult
    data class Incompatible(val problem: ConfigProblem) : ApplyResult
}

/**
 * Applies profiles and puts the original lights back. Runs one change at a time.
 * Refuses every change when [deviceSupported] is false, whoever the caller is.
 */
class LedRepository(
    private val settings: GlobalSettings,
    private val store: OverrideStore,
    private val deviceSupported: Boolean,
) {

    /** @throws ConfigException if the configuration is not the expected one. */
    @Synchronized
    fun inspect(): LedSnapshot {
        val overrides = store.load()
        val current = readStates(read(KEY_SCENES), overrides.keys + LedScene.COLOR)
        val status = when {
            overrides.isEmpty() -> LedStatus.NONE
            overrides.all { (scene, override) -> current[scene] == override.written } -> LedStatus.ACTIVE
            else -> LedStatus.REPLACED
        }
        return LedSnapshot(
            lightsOn = read(KEY_MAIN_SWITCH) == ON,
            status = status,
            lightPlayOff = status == LedStatus.REPLACED &&
                overrides.all { (scene, override) -> current[scene]?.withLightPlayOn(scene) == override.written },
        )
    }

    /** The tile of the system changes only the key, Light Strip the JSON too. */
    private fun SceneState.withLightPlayOn(scene: LedScene) =
        if (scene == LedScene.COLOR) SceneState(value.copy(enabled = true), keys + (LedKey.COLOR_SWITCH to ON)) else this

    /** Covers [scenes] and always COLOR. Scenes covered until now and no longer wanted get their original back. */
    @Synchronized
    fun apply(state: LedState, scenes: Set<LedScene> = emptySet()): ApplyResult = guarded {
        val covered = scenes + LedScene.COLOR
        val before = store.load()
        val json = read(KEY_SCENES)
        val current = readStates(json, covered + before.keys)
        if (LedScene.GAME in covered) requireKnownGameSwitch(current.getValue(LedScene.GAME))

        val wanted = covered.associateWith { scene ->
            val original = before[scene]?.original ?: current.getValue(scene)
            Override(original, written = target(scene, original, state))
        }
        val released = before - covered
        change(
            json = json,
            targets = wanted.mapValues { it.value.written } + released.mapValues { it.value.original },
            before = before,
            // Released scenes stay in the backup until their original is really back.
            during = released + wanted,
            after = wanted,
        )
    }

    /** Puts back every changed scene, whoever changed it last. Other scenes are not touched. */
    @Synchronized
    fun restore(): ApplyResult = guarded {
        val before = store.load()
        if (before.isEmpty()) return@guarded ApplyResult.NothingToRestore
        change(
            json = read(KEY_SCENES),
            targets = before.mapValues { it.value.original },
            before = before,
            during = before,
            after = emptyMap(),
        )
    }

    /**
     * Accepts the scenes changed outside Lumino as they are now and restores the others.
     * Does nothing if no scene was changed.
     */
    @Synchronized
    fun keepCurrent(): ApplyResult = guarded {
        val before = store.load()
        if (before.isEmpty()) return@guarded ApplyResult.NothingToRestore
        val json = read(KEY_SCENES)
        val current = readStates(json, before.keys)
        val replaced = current.filter { (scene, state) -> state != before.getValue(scene).written }
        if (replaced.isEmpty()) return@guarded ApplyResult.Success
        change(
            json = json,
            targets = (before - replaced.keys).mapValues { it.value.original } + replaced.mapValues { aligned(it.value) },
            before = before,
            during = before,
            after = emptyMap(),
        )
    }

    private fun target(scene: LedScene, original: SceneState, state: LedState): SceneState = when (state) {
        LedState.Off -> SceneState(
            value = original.value.copy(enabled = false),
            keys = scene.keys.associateWith {
                when (it) {
                    LedKey.COLOR_SWITCH -> OFF
                    LedKey.GAME_CONFIG -> original.keys[it]
                    LedKey.GAME_SWITCH -> OFF
                }
            },
        )
        is LedState.On -> {
            val config = state.code.toConfig()
            SceneState(
                value = SceneValue(config, enabled = true),
                keys = scene.keys.associateWith {
                    when (it) {
                        LedKey.COLOR_SWITCH -> ON
                        LedKey.GAME_CONFIG -> config
                        LedKey.GAME_SWITCH -> GAME_ON
                    }
                },
            )
        }
    }

    /** The game code is stored twice: without this, a code left by Lumino would come back at boot. */
    private fun aligned(state: SceneState): SceneState =
        if (LedKey.GAME_CONFIG in state.keys) {
            state.copy(keys = state.keys + (LedKey.GAME_CONFIG to state.value.config))
        } else {
            state
        }

    private fun requireKnownGameSwitch(game: SceneState) {
        if (game.keys[LedKey.GAME_SWITCH] !in setOf(OFF, GAME_ON)) {
            throw ConfigException(ConfigProblem.UNKNOWN_GAME_SWITCH)
        }
    }

    /**
     * Saves the backup, then writes the scenes in one go, then the keys: when the service enters a
     * scene, its color is already the new one. If a step fails or throws, everything is put back.
     *
     * @param during backup to keep if the outcome is uncertain, for example if the app is killed.
     */
    private fun change(
        json: String?,
        targets: Map<LedScene, SceneState>,
        before: Map<LedScene, Override>,
        during: Map<LedScene, Override>,
        after: Map<LedScene, Override>,
    ): ApplyResult {
        val values = targets.mapValues { it.value.value }
        val keys = targets.values.flatMap { it.keys.entries }.associate { (key, value) ->
            key.key to if (key == LedKey.GAME_SWITCH) withGameBit(read(key.key), value) else value
        }
        val updated = SceneConfig.update(json, values)
        val previousKeys = keys.mapValues { read(it.key) }

        if (!store.save(during)) {
            store.save(before)
            return ApplyResult.WriteFailed
        }
        val result = attempt {
            val written = settings.put(KEY_SCENES, updated) &&
                SceneConfig.read(read(KEY_SCENES), targets.keys) == values &&
                keys.all { (key, value) -> settings.put(key, value) }
            if (written) ApplyResult.Success else ApplyResult.WriteFailed
        }
        if (result == ApplyResult.Success) {
            store.save(after)
        } else if (putBack(previousKeys + (KEY_SCENES to json))) {
            // Nothing changed: values saved by this attempt would be out of date by the next one.
            store.save(before)
        }
        return result
    }

    /** Returns true only if every value is confirmed to be the previous one. */
    private fun putBack(previous: Map<String, String?>): Boolean {
        for ((key, value) in previous) {
            try {
                if (settings.get(key) != value) settings.put(key, value)
            } catch (_: SecurityException) {
                // The caller already reports the error that led here.
            }
        }
        return try {
            previous.all { (key, value) -> settings.get(key) == value }
        } catch (_: SecurityException) {
            false
        }
    }

    private fun readStates(json: String?, scenes: Set<LedScene>): Map<LedScene, SceneState> =
        SceneConfig.read(json, scenes).mapValues { (scene, value) ->
            SceneState(value, scene.keys.associateWith { if (it == LedKey.GAME_SWITCH) gameBit(read(it.key)) else read(it.key) })
        }

    /** The key holds one bit for each function of the games, and they change during a game: only this one is about the lights. For the system, a key that was never set means on. */
    private fun gameBit(value: String?): String {
        if (value == null) return GAME_ON
        return value.toIntOrNull()?.let { if (it and GAME_BIT != 0) GAME_ON else OFF } ?: value
    }

    /** [value] of the lights, with the other functions as they are now. */
    private fun withGameBit(current: String?, value: String?): String? {
        val others = current?.toIntOrNull()?.and(GAME_BIT.inv()) ?: 0
        return value?.toIntOrNull()?.let { "${others or (it and GAME_BIT)}" } ?: value
    }

    private fun read(key: String): String? = try {
        settings.get(key)
    } catch (_: SecurityException) {
        throw ConfigException(ConfigProblem.READ_DENIED)
    }

    private inline fun guarded(block: () -> ApplyResult): ApplyResult =
        if (deviceSupported) attempt(block) else ApplyResult.DeviceUnsupported

    private inline fun attempt(block: () -> ApplyResult): ApplyResult = try {
        block()
    } catch (error: ConfigException) {
        ApplyResult.Incompatible(error.problem)
    } catch (_: SecurityException) {
        ApplyResult.PermissionMissing
    }

    companion object {
        const val KEY_SCENES = "lighting_scene_config_json"
        const val KEY_MAIN_SWITCH = "switch_main_lamp_enable"
        private const val ON = "1"
        private const val OFF = "0"
        private const val GAME_BIT = 16
        private const val GAME_ON = "$GAME_BIT"
    }
}
