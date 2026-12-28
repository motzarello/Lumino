package io.github.motzarello.lumino.ui.led

import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedMotionTest {
    private fun Cycle.levels(count: Int, time: Float) = List(count) { level(it, time) }

    @Test
    fun `every LED of every effect lights up during its cycle`() {
        for (effect in LedEffect.entries) {
            for ((cycle, count) in listOf(effect.motion.logo to LOGO_LEDS, effect.motion.trail to TRAIL_LEDS)) {
                val brightest = List(count) { led -> (0..cycle.millis.toInt() step 5).maxOf { cycle.level(led, it.toFloat()) } }
                assertTrue("$effect $brightest", brightest.all { it > 0.85f })
            }
        }
    }

    @Test
    fun `the still image of every effect has light in both zones`() {
        for (effect in LedEffect.entries) {
            val motion = effect.motion
            assertTrue("$effect logo", motion.logo.levels(LOGO_LEDS, motion.still).max() > 0.7f)
            assertTrue("$effect trail", motion.trail.levels(TRAIL_LEDS, motion.still).max() > 0.7f)
        }
    }

    @Test
    fun `jump lights one LED at a time, skipping the next`() {
        val order = List(5) { turn -> LedEffect.JUMP.motion.logo.levels(LOGO_LEDS, turn * 271.5f + 100) }
        assertTrue(order.all { it.sum() == 1f })
        assertEquals(listOf(0, 2, 4, 1, 3), order.map { it.indexOf(1f) })
    }

    @Test
    fun `every color covers all the LEDs`() {
        for (color in LedColor.entries) {
            assertEquals(LOGO_LEDS + TRAIL_LEDS, color.glows(0).size)
            assertTrue(color.palette.isNotEmpty())
        }
    }
}
