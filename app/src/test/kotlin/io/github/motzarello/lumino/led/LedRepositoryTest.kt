package io.github.motzarello.lumino.led

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedRepositoryTest {
    private val settings = FakeSettings()
    private val backups = FakeBackups()
    private val repository = LedRepository(settings, backups)
    private val original = Backup(ColorScene("01_02002008", true), "1")

    private fun scene() = SceneConfig.readColorScene(settings.values[LedRepository.KEY_SCENES])
    private fun sceneSwitch() = settings.values[LedRepository.KEY_COLOR_SWITCH]

    @Test
    fun `applies a color and turns the scene on`() {
        settings.values[LedRepository.KEY_COLOR_SWITCH] = "0"
        assertEquals(ApplyResult.Success, repository.apply(Profile.RED.state))
        assertEquals(ColorScene("01_02002001", true), scene())
        assertEquals("1", sceneSwitch())
    }

    @Test
    fun `off keeps the color and turns the scene off`() {
        assertEquals(ApplyResult.Success, repository.apply(LedState.Off))
        assertEquals(ColorScene("01_02002008", false), scene())
        assertEquals("0", sceneSwitch())
    }

    @Test
    fun `backs up only the first original value`() {
        repository.apply(Profile.RED.state)
        repository.apply(Profile.BLUE.state)
        assertEquals(original, backups.stored)
    }

    @Test
    fun `restore puts the original back and forgets the backup`() {
        repository.apply(Profile.RED.state)
        repository.apply(LedState.Off)
        assertEquals(ApplyResult.Success, repository.restore())
        assertEquals(original.scene, scene())
        assertEquals("1", sceneSwitch())
        assertNull(backups.stored)
        assertEquals(ApplyResult.NothingToRestore, repository.restore())
    }

    @Test
    fun `a failed switch write rolls the scenes back`() {
        settings.rejectedKey = LedRepository.KEY_COLOR_SWITCH
        assertEquals(ApplyResult.WriteFailed, repository.apply(Profile.RED.state))
        assertEquals(SAMPLE_JSON, settings.values[LedRepository.KEY_SCENES])
    }

    @Test
    fun `reports denied writes and reads`() {
        settings.writeAllowed = false
        assertEquals(ApplyResult.PermissionMissing, repository.apply(Profile.RED.state))
        settings.readAllowed = false
        assertEquals(
            ApplyResult.Incompatible(ConfigProblem.READ_DENIED),
            repository.apply(Profile.RED.state),
        )
    }

    @Test
    fun `writes nothing when the format is unknown`() {
        val unknown = SAMPLE_JSON.replace("\"version\": 6", "\"version\": 7")
        settings.values[LedRepository.KEY_SCENES] = unknown
        assertEquals(
            ApplyResult.Incompatible(ConfigProblem.UNSUPPORTED_VERSION),
            repository.apply(Profile.RED.state),
        )
        assertEquals(unknown, settings.values[LedRepository.KEY_SCENES])
        assertNull(backups.stored)
    }
}
