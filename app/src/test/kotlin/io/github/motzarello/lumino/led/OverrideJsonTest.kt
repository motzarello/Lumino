package io.github.motzarello.lumino.led

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OverrideJsonTest {
    private val sample = mapOf(
        LedScene.COLOR to Override(
            original = SceneState(SceneValue("01_02002008", false), mapOf(LedKey.COLOR_SWITCH to null)),
            written = SceneState(SceneValue("01_02002001", true), mapOf(LedKey.COLOR_SWITCH to "1")),
        ),
        LedScene.SOUND to Override(
            original = SceneState(SceneValue("01_02004007", true)),
            written = SceneState(SceneValue("01_02002001", true)),
        ),
    )

    @Test
    fun `reads back what it wrote, including keys never set`() {
        assertEquals(sample, OverrideJson.decode(OverrideJson.encode(sample)))
    }

    @Test
    fun `refuses damaged or unknown data instead of losing it`() {
        val text = OverrideJson.encode(sample)
        val damaged = listOf(
            "",
            "{",
            "{}",
            text.replace("\"version\":1", "\"version\":2"),
            text.replace("SOUND", "OTHER"),
            text.replace("\"COLOR_SWITCH\":null", ""),
            text.replace("\"COLOR_SWITCH\":null", "\"COLOR_SWITCH\":5"),
        )
        for (item in damaged) {
            val error = assertThrows(item, ConfigException::class.java) { OverrideJson.decode(item) }
            assertEquals(ConfigProblem.BACKUP_UNREADABLE, error.problem)
        }
    }
}
