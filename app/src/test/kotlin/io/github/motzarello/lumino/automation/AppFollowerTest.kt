package io.github.motzarello.lumino.automation

import io.github.motzarello.lumino.profiles.SwitchResult
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFollowerTest {
    private var opened = emptyList<String>()
    private var answer: () -> SwitchResult = { SwitchResult.DONE }
    private val asked = mutableListOf<String>()
    private val follower = AppFollower("lumino", { opened.also { opened = emptyList() } }) {
        asked += it
        answer()
    }

    private fun check(vararg apps: String) = runBlocking {
        opened = apps.toList()
        follower.check()
    }

    @Test
    fun `asks once and only for the last app`() {
        check("home", "game")
        check()
        assertEquals(listOf("game"), asked)
    }

    @Test
    fun `system dialogs do not count as an app`() {
        check("com.google.android.permissioncontroller")
        check("game", "com.android.intentresolver")
        assertEquals(listOf("game"), asked)
    }

    @Test
    fun `asks again until the lights can change`() {
        answer = { SwitchResult.WAITING }
        check("game")
        answer = { throw IOException() }
        check()
        answer = { SwitchResult.DONE }
        check()
        check()
        assertEquals(listOf("game", "game", "game"), asked)
    }

    @Test
    fun `nothing changes while Lumino is in front`() {
        answer = { SwitchResult.WAITING }
        check("game")
        check("lumino")
        check()
        assertEquals(listOf("game"), asked)
    }
}
