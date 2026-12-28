package io.github.motzarello.lumino.led

import org.json.JSONException
import org.json.JSONObject

enum class ConfigProblem {
    MISSING,
    MALFORMED,
    UNSUPPORTED_VERSION,
    SCENE_NOT_FOUND,
    READ_DENIED,
    UNKNOWN_GAME_SWITCH,
    BACKUP_UNREADABLE,
}

class ConfigException(val problem: ConfigProblem) : Exception(problem.name)

/**
 * Reads and edits the scenes JSON. Changes only the requested scenes and keeps everything else,
 * including fields it does not know.
 */
object SceneConfig {
    const val SUPPORTED_VERSION = 6
    private const val INDENT = 4
    private val CONFIG_FORMAT = Regex("^[0-9a-f]{2}(_[0-9a-f]{2})*[0-9a-f]{6}$", RegexOption.IGNORE_CASE)

    fun read(json: String?, scenes: Set<LedScene>): Map<LedScene, SceneValue> {
        val root = parse(json)
        return scenes.associateWith {
            val scene = find(root, it)
            SceneValue(scene.getString("config"), scene.optBoolean("enable", false))
        }
    }

    fun update(json: String?, values: Map<LedScene, SceneValue>): String {
        val root = parse(json)
        for ((scene, value) in values) {
            requireValid(value.config)
            find(root, scene).put("config", value.config).put("enable", value.enabled)
        }
        return root.toString(INDENT)
    }

    /** The system crashes on a malformed code, wherever it is written. */
    fun requireValid(config: String) {
        if (!CONFIG_FORMAT.matches(config)) throw ConfigException(ConfigProblem.MALFORMED)
    }

    private fun parse(json: String?): JSONObject {
        if (json.isNullOrBlank()) throw ConfigException(ConfigProblem.MISSING)
        val root = try {
            JSONObject(json)
        } catch (_: JSONException) {
            throw ConfigException(ConfigProblem.MALFORMED)
        }
        if (root.optInt("version", -1) != SUPPORTED_VERSION) {
            throw ConfigException(ConfigProblem.UNSUPPORTED_VERSION)
        }
        return root
    }

    private fun find(root: JSONObject, wanted: LedScene): JSONObject {
        val scenes = root.optJSONArray("scenes") ?: throw ConfigException(ConfigProblem.MALFORMED)
        for (index in 0 until scenes.length()) {
            val scene = scenes.optJSONObject(index) ?: continue
            if (scene.optString("id") == wanted.id) {
                requireValid(scene.optString("config"))
                return scene
            }
        }
        throw ConfigException(ConfigProblem.SCENE_NOT_FOUND)
    }
}
