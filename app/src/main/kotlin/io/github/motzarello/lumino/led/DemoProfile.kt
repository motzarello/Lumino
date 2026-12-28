package io.github.motzarello.lumino.led

/** Buttons of the phase 1 screen, until the profile list replaces them. */
enum class DemoProfile(val state: LedState) {
    RED(LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED))),
    BLUE(LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.BLUE))),
    OFF(LedState.Off),
}
