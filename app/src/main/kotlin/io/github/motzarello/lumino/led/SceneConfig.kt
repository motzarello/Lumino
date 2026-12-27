package io.github.motzarello.lumino.led

import org.json.JSONException
import org.json.JSONObject

/** Valori dello scenario COLOR, chiamato "Modalità di illuminazione" in Light Strip. */
data class ColorScene(val config: String, val enabled: Boolean)

enum class ConfigProblem { MISSING, MALFORMED, UNSUPPORTED_VERSION, SCENE_NOT_FOUND, READ_DENIED }

class ConfigException(val problem: ConfigProblem) : Exception(problem.name)

/**
 * Legge e modifica il JSON degli scenari. Tocca solo lo scenario COLOR e conserva tutto il resto,
 * compresi i campi che non conosce.
 */
object SceneConfig {
    const val SUPPORTED_VERSION = 6
    private const val COLOR_ID = "COLOR"
    private const val INDENT = 4
    private val CONFIG_FORMAT = Regex("^[0-9a-f]{2}(_[0-9a-f]{2})*[0-9a-f]{6}$", RegexOption.IGNORE_CASE)

    fun readColorScene(json: String?): ColorScene {
        val scene = findColorScene(parse(json))
        return ColorScene(scene.getString("config"), scene.optBoolean("enable", false))
    }

    fun withColorScene(json: String?, value: ColorScene): String {
        requireValid(value.config)
        val root = parse(json)
        findColorScene(root).put("config", value.config).put("enable", value.enabled)
        return root.toString(INDENT)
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

    private fun findColorScene(root: JSONObject): JSONObject {
        val scenes = root.optJSONArray("scenes") ?: throw ConfigException(ConfigProblem.MALFORMED)
        for (index in 0 until scenes.length()) {
            val scene = scenes.optJSONObject(index) ?: continue
            if (scene.optString("id") == COLOR_ID) {
                requireValid(scene.optString("config"))
                return scene
            }
        }
        throw ConfigException(ConfigProblem.SCENE_NOT_FOUND)
    }

    private fun requireValid(config: String) {
        if (!CONFIG_FORMAT.matches(config)) throw ConfigException(ConfigProblem.MALFORMED)
    }
}
