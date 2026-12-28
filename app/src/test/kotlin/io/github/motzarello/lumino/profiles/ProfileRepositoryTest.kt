package io.github.motzarello.lumino.profiles

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Same serializer as the app, adapted to the storage used in tests. */
private class TestSerializer(private val serializer: ProfileSerializer) : OkioSerializer<ProfileBook> {
    override val defaultValue = serializer.defaultValue
    override suspend fun readFrom(source: BufferedSource) = serializer.readFrom(source.inputStream())
    override suspend fun writeTo(t: ProfileBook, sink: BufferedSink) = serializer.writeTo(t, sink.outputStream())
}

class ProfileRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    private val red = Profile("red", "Red", LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED)))
    private val off = Profile("off", "Off", LedState.Off)
    private val games = Profile(
        id = "games",
        name = "Games \"déjà vu\" 🎮",
        look = LedState.On(LedCode(LedZone.TRAIL, LedEffect.WAVE, LedColor.ORANGE)),
        scenes = setOf(LedScene.GAME, LedScene.SOUND),
    )
    private val first = ProfileBook(listOf(red, off))

    @Before
    fun setUp() {
        file = File(folder.root, "profiles.json")
    }

    /** Opens the file as a new start of the app would, and closes it at the end. */
    private fun <T> session(block: suspend (ProfileRepository) -> T): T = runBlocking {
        val job = Job()
        try {
            val store = DataStoreFactory.create(
                storage = OkioStorage(FileSystem.SYSTEM, TestSerializer(ProfileSerializer(first))) { file.toOkioPath() },
                scope = CoroutineScope(Dispatchers.IO + job),
            )
            block(ProfileRepository(store))
        } finally {
            job.cancelAndJoin()
        }
    }

    private fun saved() = session { it.book.first() }

    @Test
    fun `starts with the first profiles`() {
        assertEquals(first, saved())
    }

    @Test
    fun `keeps profiles and the active one across restarts`() {
        session {
            it.save(games)
            it.setActive("games")
        }
        assertEquals(ProfileBook(listOf(red, off, games), "games"), saved())
        assertEquals(games, saved().active)
    }

    @Test
    fun `editing a profile keeps its place and the active one`() {
        val edited = red.copy(name = "Rosso", scenes = setOf(LedScene.CHARGE))
        session {
            it.setActive("red")
            it.save(edited)
        }
        assertEquals(ProfileBook(listOf(edited, off), "red"), saved())
    }

    @Test
    fun `deleting clears the active profile only if it was that one`() {
        session {
            it.setActive("red")
            it.delete("off")
        }
        assertEquals(ProfileBook(listOf(red), "red"), saved())
        session { it.delete("red") }
        assertEquals(ProfileBook(emptyList()), saved())
    }

    @Test
    fun `deleted first profiles do not come back`() {
        session {
            it.delete("red")
            it.delete("off")
        }
        assertEquals(emptyList<Profile>(), saved().profiles)
    }

    @Test
    fun `an active profile that does not exist counts as none`() {
        session {
            it.setActive("red")
            it.setActive("gone")
        }
        assertNull(saved().activeId)
    }

    @Test
    fun `every look can be saved`() {
        val codes = LedZone.entries.flatMap { zone ->
            LedEffect.entries.flatMap { effect -> effect.colors.map { LedCode(zone, effect, it) } }
        }
        val all = codes.mapIndexed { index, code -> Profile("$index", "$index", LedState.On(code)) }
        session { repository -> all.take(5).forEach { repository.save(it) } }
        assertEquals(first.profiles + all.take(5), saved().profiles)

        val serializer = ProfileSerializer(first)
        val bytes = ByteArrayOutputStream()
        runBlocking { serializer.writeTo(ProfileBook(all), bytes) }
        assertEquals(ProfileBook(all), runBlocking { serializer.readFrom(bytes.toByteArray().inputStream()) })
    }

    /** Written by hand: it fails if a change makes existing files unreadable. */
    @Test
    fun `reads the format of version 1`() {
        file.writeText(VERSION_1)
        assertEquals(ProfileBook(listOf(games, off), "games"), saved())
    }

    @Test
    fun `reads the format of version 2`() {
        file.writeText(VERSION_2)
        val links = mapOf("com.example.game" to "games", "com.example.book" to "off")
        assertEquals(ProfileBook(listOf(games, off), "games", "off", links, automationOn = true), saved())
        assertEquals(listOf("com.example.game", "com.example.book"), saved().links.keys.toList())
    }

    @Test
    fun `keeps links and automation across restarts`() {
        session {
            it.setActive("off")
            it.setShown("red")
            it.setLink("com.example.game", "red")
            it.setLink("com.example.book", "off")
            it.setLink("com.example.game", "off")
            it.setLink("com.example.book", null)
            it.setLink("com.example.music", "gone")
            it.setAutomation(true)
        }
        assertEquals(ProfileBook(listOf(red, off), "red", "off", mapOf("com.example.game" to "off"), true), saved())
    }

    @Test
    fun `deleting a profile removes its links and nothing else`() {
        session {
            it.setActive("off")
            it.setLink("com.example.game", "red")
            it.setLink("com.example.book", "off")
            it.delete("red")
        }
        assertEquals(ProfileBook(listOf(off), "off", "off", mapOf("com.example.book" to "off")), saved())
    }

    @Test
    fun `refuses data it cannot read and leaves the file as it is`() {
        val unreadable = listOf(
            "",
            "{",
            "{}",
            VERSION_1.replace("\"version\": 1", "\"version\": 2"),
            VERSION_2.replace("\"version\": 2", "\"version\": 3"),
            VERSION_2.replace("\"main\": \"off\"", "\"main\": \"gone\""),
            VERSION_2.replace("\"profile\": \"games\"", "\"profile\": \"gone\""),
            VERSION_1.replace("ORANGE", "GOLD"),
            VERSION_1.replace("WAVE", "FLOW").replace("ORANGE", "MULTI_3"),
            VERSION_1.replace("\"SOUND\"", "\"COLOR\""),
            VERSION_1.replace("\"active\": \"games\"", "\"active\": \"gone\""),
            VERSION_1.replace("\"id\": \"off\"", "\"id\": \"games\""),
        )
        for (text in unreadable) {
            file.writeText(text)
            assertThrows(text, CorruptionException::class.java) { saved() }
            assertThrows(text, CorruptionException::class.java) { session { it.save(red) } }
            assertEquals(text, file.readText())
        }
    }

    @Test
    fun `checks names`() {
        for (name in listOf("", " ", " Red", "Red ", "x".repeat(41))) {
            assertFalse(name, Profile.isValidName(name))
            assertThrows(IllegalArgumentException::class.java) { red.copy(name = name) }
        }
        assertTrue(Profile.isValidName("x".repeat(40)))
    }

    private companion object {
        val VERSION_2 = """
            {
              "version": 2,
              "active": "games",
              "main": "off",
              "automation": true,
              "links": [
                { "app": "com.example.game", "profile": "games" },
                { "app": "com.example.book", "profile": "off" }
              ],
              "profiles": [
                {
                  "id": "games",
                  "name": "Games \"déjà vu\" 🎮",
                  "look": { "zone": "TRAIL", "effect": "WAVE", "color": "ORANGE" },
                  "scenes": ["GAME", "SOUND"]
                },
                { "id": "off", "name": "Off", "look": null, "scenes": [] }
              ]
            }
        """.trimIndent()

        val VERSION_1 = """
            {
              "version": 1,
              "active": "games",
              "profiles": [
                {
                  "id": "games",
                  "name": "Games \"déjà vu\" 🎮",
                  "look": { "zone": "TRAIL", "effect": "WAVE", "color": "ORANGE" },
                  "scenes": ["GAME", "SOUND"]
                },
                { "id": "off", "name": "Off", "look": null, "scenes": [] }
              ]
            }
        """.trimIndent()
    }
}
