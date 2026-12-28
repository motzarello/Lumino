package io.github.motzarello.lumino.led

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneConfigTest {
    @Test
    fun `every code matches the format the system can parse`() {
        for (zone in LedZone.entries) for (effect in LedEffect.entries) for (color in effect.colors) {
            val config = LedCode(zone, effect, color).toConfig()
            assertTrue(config, Regex("^(01|02|01_02)[0-9a-f]{6}$").matches(config))
        }
    }

    @Test
    fun `only flow lacks some of the multicolor codes`() {
        val missing = LedColor.entries.filter { it >= LedColor.MULTI_3 }
        for (effect in LedEffect.entries - LedEffect.FLOW) assertEquals(LedColor.entries, effect.colors)
        assertEquals(LedColor.entries - missing.toSet(), LedEffect.FLOW.colors)
        for (color in missing) {
            assertThrows(IllegalArgumentException::class.java) { LedCode(LedZone.BOTH, LedEffect.FLOW, color) }
        }
    }

    @Test
    fun `red on both zones uses the code tested on the device`() {
        assertEquals("01_02002001", LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED).toConfig())
    }

    @Test
    fun `reads the requested scenes`() {
        assertEquals(
            mapOf(LedScene.COLOR to SceneValue("01_02002008", true), LedScene.GAME to SceneValue("01_02004007", true)),
            SceneConfig.read(SAMPLE_JSON, setOf(LedScene.COLOR, LedScene.GAME)),
        )
    }

    @Test
    fun `changes only the requested scenes`() {
        val updated = JSONObject(SceneConfig.update(SAMPLE_JSON, mapOf(LedScene.COLOR to SceneValue("01_02002001", false))))
        val expected = JSONObject(SAMPLE_JSON)
        expected.getJSONArray("scenes").getJSONObject(1).put("config", "01_02002001").put("enable", false)
        assertEquals(expected.toPlain(), updated.toPlain())
    }

    @Test
    fun `keeps unknown fields`() {
        val json = JSONObject(SAMPLE_JSON).put("driver_color", "0xFF0000").toString()
        val updated = SceneConfig.update(json, mapOf(LedScene.COLOR to SceneValue("01_02002001", true)))
        assertEquals("0xFF0000", JSONObject(updated).getString("driver_color"))
    }

    @Test
    fun `rejects a malformed code`() {
        for (config in listOf("", "red", "01_0200200", "01_02002zzz", "1_02002001")) {
            val error = assertThrows(ConfigException::class.java) {
                SceneConfig.update(SAMPLE_JSON, mapOf(LedScene.SOUND to SceneValue(config, true)))
            }
            assertEquals(ConfigProblem.MALFORMED, error.problem)
        }
    }

    @Test
    fun `reports why a configuration is unusable`() {
        val noScene = JSONObject(SAMPLE_JSON).also { it.getJSONArray("scenes").remove(1) }.toString()
        val cases = mapOf(
            null to ConfigProblem.MISSING,
            "" to ConfigProblem.MISSING,
            "{" to ConfigProblem.MALFORMED,
            """{"version": 6}""" to ConfigProblem.MALFORMED,
            SAMPLE_JSON.replace("\"version\": 6", "\"version\": 7") to ConfigProblem.UNSUPPORTED_VERSION,
            noScene to ConfigProblem.SCENE_NOT_FOUND,
        )
        for ((json, problem) in cases) {
            val error = assertThrows(ConfigException::class.java) { SceneConfig.read(json, setOf(LedScene.COLOR)) }
            assertEquals(problem, error.problem)
        }
    }
}
