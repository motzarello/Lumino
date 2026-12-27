package io.github.motzarello.lumino.led

/** Demo profiles for phase 1. User-created profiles will replace them in phase 2. */
enum class Profile(val state: LedState) {
    RED(LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED))),
    BLUE(LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.BLUE))),
    OFF(LedState.Off),
}
