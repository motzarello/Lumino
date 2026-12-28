package io.github.motzarello.lumino.profiles

import androidx.datastore.core.DataStore
import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.ConfigProblem
import io.github.motzarello.lumino.led.FakeSettings
import io.github.motzarello.lumino.led.FakeStore
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedKey
import io.github.motzarello.lumino.led.LedRepository
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedStatus
import io.github.motzarello.lumino.led.LedZone
import io.github.motzarello.lumino.led.SceneConfig
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

private class MemoryStore(book: ProfileBook) : DataStore<ProfileBook> {
    override val data = MutableStateFlow(book)
    var writable = true

    override suspend fun updateData(transform: suspend (t: ProfileBook) -> ProfileBook): ProfileBook {
        if (!writable) throw IOException()
        return transform(data.value).also { data.value = it }
    }
}

class ProfileManagerTest {
    private val red = Profile("red", "Red", steady(LedColor.RED))
    private val music = Profile("music", "Music", steady(LedColor.PURPLE), setOf(LedScene.SOUND))
    private val off = Profile("off", "Off", LedState.Off)

    private val settings = FakeSettings()
    private val original = settings.content()
    private val store = MemoryStore(ProfileBook(listOf(red, music, off)))
    private val overrides = FakeStore()
    private val trials = FakeStore()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manager = start()

    /** The same files and settings, as after the app was killed. */
    private fun start(trialTime: Duration = 1.hours) = ProfileManager(
        ProfileRepository(store),
        LedRepository(settings, overrides, deviceSupported = true),
        LedRepository(settings, trials, deviceSupported = true),
        scope,
        trialTime,
    )

    private fun steady(color: LedColor) = LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, color))

    private fun config(scene: LedScene) =
        SceneConfig.read(settings.values[LedRepository.KEY_SCENES], setOf(scene)).getValue(scene).config

    private val activeId get() = store.data.value.activeId
    private val status get() = manager.lights.value.status

    /** What Light Strip does when a color is chosen there. */
    private fun chooseOutside(color: String) {
        val json = JSONObject(settings.values.getValue(LedRepository.KEY_SCENES))
        val scenes = json.getJSONArray("scenes")
        for (index in 0 until scenes.length()) {
            val scene = scenes.getJSONObject(index)
            if (scene.getString("id") == LedScene.COLOR.id) scene.put("config", color)
        }
        settings.values[LedRepository.KEY_SCENES] = json.toString()
    }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `applying a profile makes it the active one`() = runBlocking {
        assertEquals(ApplyResult.Success, manager.apply("red"))
        assertEquals("red", activeId)
        assertEquals("01_02002001", config(LedScene.COLOR))
        assertEquals(LedStatus.ACTIVE, status)
    }

    @Test
    fun `a refused profile does not become active`() = runBlocking {
        settings.writeAllowed = false
        assertEquals(ApplyResult.PermissionMissing, manager.apply("red"))
        assertNull(activeId)
        assertEquals(LedStatus.NONE, status)
    }

    @Test
    fun `calls run in their order`() = runBlocking {
        val new = Profile("new", "New", steady(LedColor.PINK))
        repeat(50) {
            // As the view model does: neither call waits for the other.
            val save = launch(start = CoroutineStart.UNDISPATCHED) { manager.save(new) }
            val apply = launch(start = CoroutineStart.UNDISPATCHED) { manager.apply("new") }
            save.join()
            apply.join()
            assertEquals("new", activeId)
            manager.delete("new")
        }
    }

    @Test
    fun `editing the active profile changes the lights`() = runBlocking {
        manager.apply("red")
        manager.save(red.copy(look = steady(LedColor.GREEN), scenes = setOf(LedScene.SOUND)))
        assertEquals("01_02002005", config(LedScene.COLOR))
        assertEquals("01_02002005", config(LedScene.SOUND))
        assertEquals(LedStatus.ACTIVE, status)
    }

    @Test
    fun `renaming the active profile or editing another one leaves the lights alone`() = runBlocking {
        manager.apply("red")
        settings.onPut = { error("Nothing to write") }
        manager.save(red.copy(name = "Rosso"))
        manager.save(music.copy(look = steady(LedColor.CYAN)))
        assertEquals(listOf("Rosso", "Music", "Off"), store.data.value.profiles.map { it.name })
        assertEquals("01_02002001", config(LedScene.COLOR))
    }

    @Test
    fun `an edit the tablet refuses is not saved`() = runBlocking {
        manager.apply("red")
        settings.values[LedKey.GAME_SWITCH.key] = "7"
        val result = manager.save(red.copy(scenes = setOf(LedScene.GAME)))
        assertEquals(ApplyResult.Incompatible(ConfigProblem.UNKNOWN_GAME_SWITCH), result)
        assertEquals(red, store.data.value.active)
        assertEquals(LedStatus.ACTIVE, status)
    }

    @Test
    fun `editing never covers lights chosen outside`() = runBlocking {
        manager.apply("red")
        chooseOutside("01_02002006")
        val edited = red.copy(look = steady(LedColor.GREEN))
        manager.save(edited)
        assertEquals("01_02002006", config(LedScene.COLOR))
        assertEquals(LedStatus.REPLACED, status)

        manager.apply("red")
        assertEquals("01_02002005", config(LedScene.COLOR))
    }

    @Test
    fun `keeping the lights chosen outside leaves no active profile`() = runBlocking {
        manager.apply("music")
        chooseOutside("01_02002006")
        assertEquals(ApplyResult.Success, manager.keepCurrent())
        assertNull(activeId)
        assertEquals("01_02002006", config(LedScene.COLOR))
        assertEquals("01_02004007", config(LedScene.SOUND))
    }

    @Test
    fun `restoring and deleting the active profile bring the original lights back`() = runBlocking {
        manager.apply("music")
        manager.restore()
        assertEquals(original, settings.content())
        assertNull(activeId)

        manager.apply("music")
        assertEquals(ApplyResult.Success, manager.delete("music"))
        assertEquals(original, settings.content())
        assertEquals(listOf(red, off), store.data.value.profiles)
    }

    @Test
    fun `a profile whose lights cannot be restored is not deleted`() = runBlocking {
        manager.apply("red")
        settings.writeAllowed = false
        assertEquals(ApplyResult.PermissionMissing, manager.delete("red"))
        assertEquals("red", activeId)
    }

    @Test
    fun `a trial ends by itself and puts everything back`() = runBlocking {
        val manager = start(trialTime = 50.milliseconds)
        manager.apply("music")
        val before = settings.content()
        assertEquals(ApplyResult.Success, manager.tryOut(LedState.Off))
        withTimeout(5_000) { while (trials.text != null) delay(10) }
        assertEquals(before, settings.content())
        manager.refresh()
        assertEquals(LedStatus.ACTIVE, manager.lights.value.status)
    }

    @Test
    fun `a trial does not look like a change made outside`() = runBlocking {
        manager.apply("red")
        manager.tryOut(steady(LedColor.CYAN))
        assertEquals("01_02002006", config(LedScene.COLOR))
        assertEquals("01_02002006", config(LedScene.CHARGE))
        manager.refresh()
        assertEquals(LedStatus.ACTIVE, status)
    }

    @Test
    fun `several trials in a row go back to the lights before the first`() = runBlocking {
        manager.tryOut(steady(LedColor.CYAN))
        manager.tryOut(LedState.Off)
        manager.endTrial()
        assertEquals(original, settings.content())
    }

    @Test
    fun `a trial interrupted by the end of the app is undone at the next start`() = runBlocking {
        manager.apply("red")
        val before = settings.content()
        manager.tryOut(steady(LedColor.CYAN))

        val restarted = start()
        restarted.refresh()
        assertEquals(before, settings.content())
        assertEquals(LedStatus.ACTIVE, restarted.lights.value.status)
    }

    @Test
    fun `applying during a trial keeps the true original`() = runBlocking {
        manager.tryOut(steady(LedColor.CYAN))
        manager.apply("red")
        manager.restore()
        assertEquals(original, settings.content())
    }

    @Test
    fun `lights chosen outside during a trial stay`() = runBlocking {
        manager.tryOut(steady(LedColor.CYAN))
        chooseOutside("01_02002005")
        manager.endTrial()
        assertEquals("01_02002005", config(LedScene.COLOR))
        assertEquals("01_02004007", config(LedScene.SOUND))
    }

    @Test
    fun `unreadable lights are reported, not hidden`() = runBlocking {
        settings.readAllowed = false
        manager.refresh()
        assertEquals(ConfigProblem.READ_DENIED, manager.lights.value.problem)
        assertNull(status)
    }

    @Test
    fun `profiles that cannot be written are an error`() {
        store.writable = false
        assertThrows(IOException::class.java) { runBlocking { manager.save(red.copy(name = "Rosso")) } }
        assertEquals(red, runBlocking { manager.book.first() }.profiles.first())
    }
}
