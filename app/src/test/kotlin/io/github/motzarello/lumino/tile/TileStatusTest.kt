package io.github.motzarello.lumino.tile

import io.github.motzarello.lumino.led.ConfigProblem
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedStatus
import io.github.motzarello.lumino.profiles.Lights
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.profiles.ProfileBook
import org.junit.Assert.assertEquals
import org.junit.Test

class TileStatusTest {
    private val book = ProfileBook(listOf(Profile("off", "Off", LedState.Off)), activeId = "off")
    private val idle = book.copy(activeId = null)

    @Test
    fun `names the profile only while its lights are there`() {
        assertEquals(TileStatus.InUse("Off"), tileStatus(true, book, Lights(status = LedStatus.ACTIVE)))
        assertEquals(TileStatus.Replaced, tileStatus(true, book, Lights(status = LedStatus.REPLACED)))
        assertEquals(TileStatus.LightPlayOff, tileStatus(true, book, Lights(status = LedStatus.REPLACED, lightPlayOff = true)))
        assertEquals(TileStatus.NoProfile, tileStatus(true, book, Lights(status = LedStatus.NONE)))
        assertEquals(TileStatus.NoProfile, tileStatus(true, idle, Lights(status = LedStatus.ACTIVE)))
    }

    @Test
    fun `leaves to the app what it cannot solve`() {
        val fine = Lights(status = LedStatus.ACTIVE)
        assertEquals(TileStatus.NeedsApp, tileStatus(false, book, fine))
        assertEquals(TileStatus.NeedsApp, tileStatus(true, null, fine))
        assertEquals(TileStatus.NeedsApp, tileStatus(true, book, Lights(problem = ConfigProblem.MALFORMED)))
    }
}
