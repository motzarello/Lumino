package io.github.motzarello.lumino.led

import org.json.JSONArray
import org.json.JSONObject

/** Configuration with the same structure and scenes as the one read from the tablet. */
val SAMPLE_JSON = """
{
    "version": 6,
    "enable": true,
    "low": true,
    "scenes": [
        { "id": "GAME", "config": "01_02004007", "enable": true, "second": false },
        { "id": "COLOR", "config": "01_02002008", "enable": true, "second": false },
        { "id": "CHARGE", "config": "01_02002005", "enable": true, "second": true },
        { "id": "COOL", "config": "01_02002007", "enable": true, "second": false },
        { "id": "ALARM", "config": "01_02004007", "enable": true, "second": false },
        { "id": "MISS", "config": "01_02003007", "enable": true, "second": false },
        { "id": "SOUND", "config": "01_02004007", "enable": true, "second": false },
        { "id": "TALKING", "config": "01_02004007", "enable": true, "second": false }
    ]
}
""".trimIndent()

/** Turns JSON into plain maps and lists, because Android's JSONObject cannot be compared by content. */
fun Any?.toPlain(): Any? = when (this) {
    is JSONObject -> keys().asSequence().associateWith { get(it).toPlain() }
    is JSONArray -> (0 until length()).map { get(it).toPlain() }
    else -> this
}

class FakeSettings(
    val values: MutableMap<String, String> = mutableMapOf(
        LedRepository.KEY_SCENES to SAMPLE_JSON,
        LedRepository.KEY_MAIN_SWITCH to "1",
        LedKey.COLOR_SWITCH.key to "1",
        LedKey.GAME_CONFIG.key to "01_02004007",
        LedKey.GAME_SWITCH.key to "16",
    ),
) : GlobalSettings {
    var writeAllowed = true
    var readAllowed = true
    var rejectedKey: String? = null
    var deniedKey: String? = null
    var onPut: (String) -> Unit = {}

    override fun get(key: String): String? {
        if (!readAllowed) throw SecurityException()
        return values[key]
    }

    override fun put(key: String, value: String?): Boolean {
        onPut(key)
        if (!writeAllowed || key == deniedKey) throw SecurityException()
        if (key == rejectedKey) return false
        if (value == null) values.remove(key) else values[key] = value
        return true
    }

    /** Settings with the JSON turned into maps, so that spacing does not count. */
    fun content(): Map<String, Any?> =
        values.mapValues { (key, value) -> if (key == LedRepository.KEY_SCENES) JSONObject(value).toPlain() else value }
}

/** Goes through the text format, as the real store does. */
class FakeStore : OverrideStore {
    var text: String? = null
    var saveAllowed = true

    override fun load() = text?.let(OverrideJson::decode).orEmpty()

    override fun save(overrides: Map<LedScene, Override>): Boolean {
        if (!saveAllowed) return false
        text = if (overrides.isEmpty()) null else OverrideJson.encode(overrides)
        return true
    }
}
