package io.github.motzarello.lumino.led

/** Lit zones. */
enum class LedZone(val code: String) {
    LOGO("01"),
    TRAIL("02"),
    BOTH("01_02"),
}

/**
 * Only colors that lit up on the tablet, or whose effect file the driver loaded there.
 * With any other color the LEDs stay off.
 *
 * Saved profiles contain these names, like those of [LedZone] and [LedEffect]: do not rename them.
 */
enum class LedColor(val code: String) {
    // Missing from Light Strip.
    RED("001"),
    PINK("002"),
    ORANGE("003"),

    // Offered by Light Strip. The firmware calls 004 YELLOW, but here it is azure.
    AZURE("004"),
    GREEN("005"),
    CYAN("006"),
    BLUE("007"),
    PURPLE("008"),

    /** Cycles through the colors from AZURE to PURPLE. */
    RANDOM("201"),

    // Several colors at once, missing from Light Strip.
    MULTI_1("101"),
    MULTI_2("102"),
    MULTI_3("103"),
    MULTI_4("104"),
    MULTI_5("105"),
    MULTI_6("106"),
    MULTI_7("107"),
    MULTI_8("108");

    val isMulti: Boolean get() = this >= MULTI_1
}

enum class LedEffect(val code: String) {
    STEADY("002"),
    BREATHE("003"),
    FLASH("004"),
    FLOW("006"),
    WAVE("007"),
    ECHO("008"),
    JUMP("009"),
    STROBE("00a"),
    MECHA("00c");

    /** Every color, except that the firmware has no flow for the trail from the third multicolor on. */
    val colors: List<LedColor> get() = LedColor.entries.filter { this != FLOW || it <= LedColor.MULTI_2 }
}

/**
 * LED configuration in the system format: zone + effect + color, for example "01_02002001".
 *
 * The system service converts the string to a number without handling errors: malformed text
 * can crash system_server. That is why codes are built only from enums, never from free text.
 */
data class LedCode(val zone: LedZone, val effect: LedEffect, val color: LedColor) {
    init {
        require(color in effect.colors) { "$color does not work with $effect" }
    }

    fun toConfig(): String = zone.code + effect.code + color.code
}

/** State requested by a profile. */
sealed interface LedState {
    data object Off : LedState
    data class On(val code: LedCode) : LedState
}
