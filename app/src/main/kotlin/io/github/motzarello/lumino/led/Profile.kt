package io.github.motzarello.lumino.led

/** Profili dimostrativi della fase 1. Nella fase 2 li sostituiranno quelli creati dall'utente. */
enum class Profile(val state: LedState) {
    RED(LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.RED))),
    BLUE(LedState.On(LedCode(LedZone.BOTH, LedEffect.STEADY, LedColor.BLUE))),
    OFF(LedState.Off),
}
