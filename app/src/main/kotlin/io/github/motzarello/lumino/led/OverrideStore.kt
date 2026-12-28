package io.github.motzarello.lumino.led

import org.json.JSONException
import org.json.JSONObject

/** Keeps the scenes Lumino is changing at the moment, and only those. */
interface OverrideStore {
    /** @throws ConfigException if the saved data cannot be read. */
    fun load(): Map<LedScene, Override>

    /** Returns true only once the data is on disk: the system is changed right after. */
    fun save(overrides: Map<LedScene, Override>): Boolean
}

/** Text format of the saved overrides. */
object OverrideJson {
    private const val VERSION = 1

    fun encode(overrides: Map<LedScene, Override>): String {
        val scenes = JSONObject()
        for ((scene, override) in overrides) {
            scenes.put(
                scene.name,
                JSONObject()
                    .put("original", encode(override.original))
                    .put("written", encode(override.written)),
            )
        }
        return JSONObject().put("version", VERSION).put("scenes", scenes).toString()
    }

    /** Never treats unreadable data as empty: the original values would be lost without a word. */
    fun decode(text: String): Map<LedScene, Override> = try {
        val root = JSONObject(text)
        if (root.getInt("version") != VERSION) throw ConfigException(ConfigProblem.BACKUP_UNREADABLE)
        val scenes = root.getJSONObject("scenes")
        scenes.keys().asSequence().associate { name ->
            val scene = LedScene.valueOf(name)
            val item = scenes.getJSONObject(name)
            scene to Override(
                original = decode(scene, item.getJSONObject("original")),
                written = decode(scene, item.getJSONObject("written")),
            )
        }
    } catch (_: JSONException) {
        throw ConfigException(ConfigProblem.BACKUP_UNREADABLE)
    } catch (_: ClassCastException) {
        throw ConfigException(ConfigProblem.BACKUP_UNREADABLE)
    } catch (_: IllegalArgumentException) {
        throw ConfigException(ConfigProblem.BACKUP_UNREADABLE)
    }

    private fun encode(state: SceneState): JSONObject {
        val keys = JSONObject()
        for ((key, value) in state.keys) keys.put(key.name, value ?: JSONObject.NULL)
        return JSONObject()
            .put("config", state.value.config)
            .put("enabled", state.value.enabled)
            .put("keys", keys)
    }

    private fun decode(scene: LedScene, json: JSONObject): SceneState {
        val keys = json.getJSONObject("keys")
        return SceneState(
            value = SceneValue(json.getString("config"), json.getBoolean("enabled")),
            // get() throws if the key is missing, which is not the same as a key that was never set.
            keys = scene.keys.associateWith { key ->
                keys.get(key.name).takeUnless { it == JSONObject.NULL } as String?
            },
        )
    }
}
