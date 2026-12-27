package io.github.motzarello.lumino.led

/** Lit zones. */
enum class LedZone(val code: String) {
    LOGO("01"),
    TRAIL("02"),
    BOTH("01_02"),
}

/**
 * Only effects and colors that lit up on the tablet, or that Light Strip offers.
 * A code with no effect file in the firmware leaves the LEDs off.
 */
enum class LedEffect(val code: String) {
    STEADY("002"),
}

enum class LedColor(val code: String) {
    // Missing from Light Strip, tested on the device.
    RED("001"),
    PINK("002"),
    ORANGE("003"),

    // Offered by Light Strip. The firmware calls 004 YELLOW, but here it is azure.
    AZURE("004"),
    GREEN("005"),
    CYAN("006"),
    BLUE("007"),
    PURPLE("008"),
}

/**
 * LED configuration in the system format: zone + effect + color, for example "01_02002001".
 *
 * The system service converts the string to a number without handling errors: malformed text
 * can crash system_server. That is why codes are built only from enums, never from free text.
 */
data class LedCode(val zone: LedZone, val effect: LedEffect, val color: LedColor) {
    fun toConfig(): String = zone.code + effect.code + color.code
}

/** State requested by a profile. */
sealed interface LedState {
    data object Off : LedState
    data class On(val code: LedCode) : LedState
}
