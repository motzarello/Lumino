package io.github.motzarello.lumino.led

/** Configurazione con la stessa struttura di quella letta dal tablet. */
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

    override fun get(key: String): String? {
        if (!readAllowed) throw SecurityException()
        return values[key]
    }

    override fun put(key: String, value: String): Boolean {
        if (!writeAllowed) throw SecurityException()
        if (key == rejectedKey) return false
        values[key] = value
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
