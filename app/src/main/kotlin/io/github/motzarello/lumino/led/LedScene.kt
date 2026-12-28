package io.github.motzarello.lumino.led

/**
 * System scenes a profile can cover. The configuration also holds MISS, ALARM and TALKING: they are
 * alerts, so Lumino leaves them alone.
 */
enum class LedScene(val id: String) {
    /** "Lighting mode" in Light Strip, "Light Play" in the quick settings. Every profile covers it. */
    COLOR("COLOR"),
    GAME("GAME"),
    SOUND("SOUND"),
    CHARGE("CHARGE"),
    COOL("COOL");

    val keys: List<LedKey> get() = LedKey.entries.filter { it.scene == this }
}

/** Settings that some scenes need in addition to the JSON. */
enum class LedKey(val key: String, val scene: LedScene) {
    COLOR_SWITCH("led_light_dazzling_enable", LedScene.COLOR),

    /** At boot the system takes the game code from here and ignores the one in the JSON. */
    GAME_CONFIG("lighting_config_game", LedScene.GAME),
    GAME_SWITCH("nubia_db_game_keys", LedScene.GAME),
}

/** Values of a scene in the JSON. */
data class SceneValue(val config: String, val enabled: Boolean)

/** Everything that defines a scene. A null key was never set. */
data class SceneState(val value: SceneValue, val keys: Map<LedKey, String?> = emptyMap())

/** A scene Lumino is changing: what it was before, and what Lumino wrote. */
data class Override(val original: SceneState, val written: SceneState)
