package io.github.motzarello.lumino.tile

import io.github.motzarello.lumino.led.LedStatus
import io.github.motzarello.lumino.profiles.Lights
import io.github.motzarello.lumino.profiles.ProfileBook

/** What the tile says, and what a tap on it opens. */
sealed interface TileStatus {
    /** Something only the app can explain or solve, such as the missing permission. */
    data object NeedsApp : TileStatus
    data object NoProfile : TileStatus
    data object Replaced : TileStatus
    data object LightPlayOff : TileStatus
    data class InUse(val name: String) : TileStatus
}

/**
 * @param canWrite the tablet is supported and the permission granted.
 * @param book null if the profiles cannot be read.
 */
fun tileStatus(canWrite: Boolean, book: ProfileBook?, lights: Lights): TileStatus {
    if (!canWrite || book == null) return TileStatus.NeedsApp
    val active = book.active
    return when (lights.status) {
        null -> TileStatus.NeedsApp
        LedStatus.NONE -> TileStatus.NoProfile
        LedStatus.ACTIVE -> if (active == null) TileStatus.NoProfile else TileStatus.InUse(active.name)
        LedStatus.REPLACED -> when {
            active == null -> TileStatus.NoProfile
            lights.lightPlayOff -> TileStatus.LightPlayOff
            else -> TileStatus.Replaced
        }
    }
}
