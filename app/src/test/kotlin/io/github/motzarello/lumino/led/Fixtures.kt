package io.github.motzarello.lumino.led

import org.json.JSONArray
import org.json.JSONObject

/** Configuration with the same structure as the one read from the tablet. */
val SAMPLE_JSON = """
{
    "version": 6,
    "enable": true,
    "low": true,
    "scenes": [
        { "id": "GAME", "config": "01_02004007", "enable": true, "second": false },
        { "id": "COLOR", "config": "01_02002008", "enable": true, "second": false },
        { "id": "CHARGE", "config": "01_02002005", "enable": true, "second": true }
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
        LedRepository.KEY_COLOR_SWITCH to "1",
        LedRepository.KEY_MAIN_SWITCH to "1",
    ),
) : GlobalSettings {
    var writeAllowed = true
    var readAllowed = true
    var rejectedKey: String? = null
    var deniedKey: String? = null

    override fun get(key: String): String? {
        if (!readAllowed) throw SecurityException()
        return values[key]
    }

    override fun put(key: String, value: String?): Boolean {
        if (!writeAllowed || key == deniedKey) throw SecurityException()
        if (key == rejectedKey) return false
        if (value == null) values.remove(key) else values[key] = value
        return true
    }
}

class FakeBackups : BackupStore {
    var stored: Backup? = null
    override fun load() = stored
    override fun save(backup: Backup) {
        stored = backup
    }

    override fun clear() {
        stored = null
    }
}
