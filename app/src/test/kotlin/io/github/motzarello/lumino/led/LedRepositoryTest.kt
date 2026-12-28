package io.github.motzarello.lumino.led

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedRepositoryTest {
    private val settings = FakeSettings()
    private val store = FakeStore()
    private val repository = LedRepository(settings, store, deviceSupported = true)
    private val original = settings.content()

    private val red = LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED))
    private val blue = LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.BLUE))
    private val redCode = "01_02002001"
    private val allScenes = LedScene.entries.toSet()

    private fun scene(scene: LedScene) =
        SceneConfig.read(settings.values[LedRepository.KEY_SCENES], setOf(scene)).getValue(scene)

    private fun value(key: LedKey) = settings.values[key.key]

    private fun status() = repository.inspect().status

    /** What Light Strip does when Lighting mode is opened, or when the user picks something there. */
    private fun changeOutside(scene: LedScene, value: SceneValue) {
        settings.values[LedRepository.KEY_SCENES] =
            SceneConfig.update(settings.values[LedRepository.KEY_SCENES], mapOf(scene to value))
    }

    @Test
    fun `Light Play turned off is told apart from another color`() {
        repository.apply(red, setOf(LedScene.COOL))
        assertFalse(repository.inspect().lightPlayOff)

        settings.values[LedKey.COLOR_SWITCH.key] = "0"
        assertEquals(LedStatus.REPLACED, status())
        assertTrue(repository.inspect().lightPlayOff)
        changeOutside(LedScene.COLOR, SceneValue(redCode, false))
        assertTrue(repository.inspect().lightPlayOff)

        changeOutside(LedScene.COOL, SceneValue("01_02002005", true))
        assertFalse(repository.inspect().lightPlayOff)

        repository.apply(red, setOf(LedScene.COOL))
        assertEquals("1", value(LedKey.COLOR_SWITCH))
        assertEquals(LedStatus.ACTIVE, status())
    }

    @Test
    fun `turning Light Play on over a profile that is off is another change`() {
        repository.apply(LedState.Off)
        settings.values[LedKey.COLOR_SWITCH.key] = "1"
        assertEquals(LedStatus.REPLACED, status())
        assertFalse(repository.inspect().lightPlayOff)
    }

    @Test
    fun `a profile without extra scenes changes only the color scene`() {
        settings.values[LedKey.COLOR_SWITCH.key] = "0"
        assertEquals(ApplyResult.Success, repository.apply(red))
        assertEquals(SceneValue(redCode, true), scene(LedScene.COLOR))
        assertEquals("1", value(LedKey.COLOR_SWITCH))
        assertEquals(SceneValue("01_02004007", true), scene(LedScene.GAME))
        assertEquals("01_02004007", value(LedKey.GAME_CONFIG))
        assertEquals(setOf(LedScene.COLOR), store.load().keys)
    }

    @Test
    fun `a profile reaches every covered scene and both game keys`() {
        settings.values[LedKey.GAME_SWITCH.key] = "0"
        assertEquals(ApplyResult.Success, repository.apply(red, allScenes))
        for (scene in LedScene.entries) assertEquals(scene.id, SceneValue(redCode, true), scene(scene))
        assertEquals(redCode, value(LedKey.GAME_CONFIG))
        assertEquals("16", value(LedKey.GAME_SWITCH))
    }

    @Test
    fun `off disables the covered scenes and keeps their original colors`() {
        repository.apply(red, allScenes)
        assertEquals(ApplyResult.Success, repository.apply(LedState.Off, setOf(LedScene.GAME)))
        assertEquals(SceneValue("01_02002008", false), scene(LedScene.COLOR))
        assertEquals("0", value(LedKey.COLOR_SWITCH))
        assertEquals(SceneValue("01_02004007", false), scene(LedScene.GAME))
        assertEquals("01_02004007", value(LedKey.GAME_CONFIG))
        assertEquals("0", value(LedKey.GAME_SWITCH))
    }

    @Test
    fun `a scene the next profile does not cover gets its original back`() {
        repository.apply(red, setOf(LedScene.GAME, LedScene.SOUND))
        assertEquals(ApplyResult.Success, repository.apply(blue, setOf(LedScene.SOUND)))
        assertEquals(SceneValue("01_02004007", true), scene(LedScene.GAME))
        assertEquals("01_02004007", value(LedKey.GAME_CONFIG))
        assertEquals(SceneValue("01_02002007", true), scene(LedScene.SOUND))
        assertEquals(setOf(LedScene.COLOR, LedScene.SOUND), store.load().keys)
        assertEquals(LedStatus.ACTIVE, status())
    }

    @Test
    fun `restore after several profiles puts every setting back`() {
        repository.apply(red, allScenes)
        repository.apply(blue, setOf(LedScene.CHARGE))
        repository.apply(LedState.Off, setOf(LedScene.GAME))
        assertEquals(ApplyResult.Success, repository.restore())
        assertEquals(original, settings.content())
        assertNull(store.text)
        assertEquals(LedStatus.NONE, status())
        assertEquals(ApplyResult.NothingToRestore, repository.restore())
    }

    @Test
    fun `restore leaves a switch that was never set unset`() {
        settings.values.remove(LedKey.COLOR_SWITCH.key)
        repository.apply(red)
        assertEquals("1", value(LedKey.COLOR_SWITCH))
        assertEquals(ApplyResult.Success, repository.restore())
        assertNull(value(LedKey.COLOR_SWITCH))
    }

    @Test
    fun `reports whether the profile is still in place`() {
        assertEquals(LedStatus.NONE, status())
        assertFalse(repository.inspect().hasBackup)
        repository.apply(red, setOf(LedScene.SOUND))
        assertEquals(LedStatus.ACTIVE, status())
        changeOutside(LedScene.CHARGE, SceneValue("01_02002006", true))
        assertEquals("a scene the profile does not cover", LedStatus.ACTIVE, status())
        changeOutside(LedScene.SOUND, SceneValue("01_02004007", true))
        assertEquals(LedStatus.REPLACED, status())
        assertTrue(repository.inspect().hasBackup)
    }

    @Test
    fun `notices a changed key as well`() {
        repository.apply(red, setOf(LedScene.GAME))
        settings.values[LedKey.GAME_SWITCH.key] = "0"
        assertEquals(LedStatus.REPLACED, status())
    }

    @Test
    fun `applying again after an outside change keeps the first original`() {
        repository.apply(red)
        changeOutside(LedScene.COLOR, SceneValue("01_02002201", true))
        assertEquals(ApplyResult.Success, repository.apply(red))
        assertEquals(LedStatus.ACTIVE, status())
        repository.restore()
        assertEquals(original, settings.content())
    }

    @Test
    fun `keeping the current lights restores only the scenes nobody else changed`() {
        repository.apply(red, setOf(LedScene.SOUND, LedScene.COOL))
        changeOutside(LedScene.COLOR, SceneValue("01_02002006", true))
        assertEquals(ApplyResult.Success, repository.keepCurrent())
        assertEquals(SceneValue("01_02002006", true), scene(LedScene.COLOR))
        assertEquals("1", value(LedKey.COLOR_SWITCH))
        assertEquals(SceneValue("01_02004007", true), scene(LedScene.SOUND))
        assertEquals(SceneValue("01_02002007", true), scene(LedScene.COOL))
        assertEquals(LedStatus.NONE, status())
    }

    @Test
    fun `keeping a game color does not leave the old code for the next boot`() {
        repository.apply(red, setOf(LedScene.GAME))
        changeOutside(LedScene.GAME, SceneValue("01_02002201", true))
        assertEquals(redCode, value(LedKey.GAME_CONFIG))
        assertEquals(ApplyResult.Success, repository.keepCurrent())
        assertEquals(SceneValue("01_02002201", true), scene(LedScene.GAME))
        assertEquals("01_02002201", value(LedKey.GAME_CONFIG))
    }

    @Test
    fun `keeping the current lights does nothing while the profile is in place`() {
        assertEquals(ApplyResult.NothingToRestore, repository.keepCurrent())
        repository.apply(red)
        assertEquals(ApplyResult.Success, repository.keepCurrent())
        assertEquals(LedStatus.ACTIVE, status())
    }

    @Test
    fun `any failed step puts everything back and drops the new backup`() {
        for (key in listOf(LedRepository.KEY_SCENES) + LedKey.entries.map { it.key }) {
            settings.rejectedKey = key
            assertEquals(key, ApplyResult.WriteFailed, repository.apply(red, allScenes))
            settings.rejectedKey = null
            settings.deniedKey = key
            assertEquals(key, ApplyResult.PermissionMissing, repository.apply(red, allScenes))
            settings.deniedKey = null
            assertEquals(key, original, settings.content())
            assertNull(key, store.text)
        }
    }

    @Test
    fun `a failed switch between profiles keeps the previous one`() {
        repository.apply(red, setOf(LedScene.GAME))
        val active = settings.content()
        val saved = store.load()
        settings.rejectedKey = LedKey.COLOR_SWITCH.key
        assertEquals(ApplyResult.WriteFailed, repository.apply(blue, setOf(LedScene.SOUND)))
        assertEquals(active, settings.content())
        assertEquals(saved, store.load())
        assertEquals(ApplyResult.WriteFailed, repository.restore())
        assertEquals(saved, store.load())
    }

    @Test
    fun `an interrupted change can still be restored`() {
        repository.apply(red, setOf(LedScene.GAME))
        // The app dies between the JSON and the keys: nothing after this point runs.
        settings.onPut = { if (it == LedKey.COLOR_SWITCH.key) error("killed") }
        runCatching { repository.apply(LedState.Off, setOf(LedScene.SOUND)) }
        settings.onPut = {}
        assertEquals(LedStatus.REPLACED, status())
        assertEquals(ApplyResult.Success, repository.restore())
        assertEquals(original, settings.content())
    }

    @Test
    fun `saves the backup before touching the system`() {
        var savedFirst = false
        settings.onPut = { if (it == LedRepository.KEY_SCENES) savedFirst = store.text != null }
        repository.apply(red)
        assertTrue(savedFirst)
    }

    @Test
    fun `changes nothing if the backup cannot be saved`() {
        store.saveAllowed = false
        assertEquals(ApplyResult.WriteFailed, repository.apply(red, allScenes))
        assertEquals(original, settings.content())
    }

    @Test
    fun `leaves games alone when their switch is unknown`() {
        settings.values[LedKey.GAME_SWITCH.key] = "on"
        val before = settings.content()
        assertEquals(
            ApplyResult.Incompatible(ConfigProblem.UNKNOWN_GAME_SWITCH),
            repository.apply(red, setOf(LedScene.GAME)),
        )
        assertEquals(before, settings.content())
        assertEquals(ApplyResult.Success, repository.apply(red))
        assertEquals("on", value(LedKey.GAME_SWITCH))
    }

    @Test
    fun `changes nothing on an unsupported device`() {
        repository.apply(red)
        val before = settings.content()
        val unsupported = LedRepository(settings, store, deviceSupported = false)
        assertEquals(ApplyResult.DeviceUnsupported, unsupported.apply(blue))
        assertEquals(ApplyResult.DeviceUnsupported, unsupported.restore())
        assertEquals(ApplyResult.DeviceUnsupported, unsupported.keepCurrent())
        assertEquals(before, settings.content())
    }

    @Test
    fun `reports denied writes and reads`() {
        settings.writeAllowed = false
        assertEquals(ApplyResult.PermissionMissing, repository.apply(red))
        settings.readAllowed = false
        assertEquals(ApplyResult.Incompatible(ConfigProblem.READ_DENIED), repository.apply(red))
    }

    @Test
    fun `writes nothing when the format or the backup is unknown`() {
        store.text = "{}"
        assertEquals(ApplyResult.Incompatible(ConfigProblem.BACKUP_UNREADABLE), repository.apply(red))
        assertEquals("{}", store.text)
        assertEquals(original, settings.content())

        store.text = null
        val unknown = SAMPLE_JSON.replace("\"version\": 6", "\"version\": 7")
        settings.values[LedRepository.KEY_SCENES] = unknown
        assertEquals(ApplyResult.Incompatible(ConfigProblem.UNSUPPORTED_VERSION), repository.apply(red))
        assertEquals(unknown, settings.values[LedRepository.KEY_SCENES])
        assertNull(store.text)
    }

    /** During a game the system turns on another bit of the same key: 17 instead of 16. */
    @Test
    fun `the other functions of the games are left alone`() {
        settings.values[LedKey.GAME_SWITCH.key] = "17"
        assertEquals(ApplyResult.Success, repository.apply(LedState.Off, setOf(LedScene.GAME)))
        assertEquals("1", value(LedKey.GAME_SWITCH))
        assertEquals(LedStatus.ACTIVE, repository.inspect().status)

        settings.values[LedKey.GAME_SWITCH.key] = "0"
        assertEquals(LedStatus.ACTIVE, repository.inspect().status)
        settings.values[LedKey.GAME_SWITCH.key] = "2"
        assertEquals(ApplyResult.Success, repository.restore())
        assertEquals("18", value(LedKey.GAME_SWITCH))
    }

    @Test
    fun `a game switch that was never set counts as on`() {
        settings.values -= LedKey.GAME_SWITCH.key
        assertEquals(ApplyResult.Success, repository.apply(LedState.Off, setOf(LedScene.GAME)))
        assertEquals("0", value(LedKey.GAME_SWITCH))
        assertEquals(ApplyResult.Success, repository.restore())
        assertEquals("16", value(LedKey.GAME_SWITCH))
    }
}
