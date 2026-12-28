package io.github.motzarello.lumino.profiles

import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import java.util.UUID

/**
 * Lights chosen by the user.
 *
 * @param name free text, only shown: it never becomes part of a code sent to the system.
 * @param scenes scenes covered in addition to COLOR, which every profile covers.
 */
data class Profile(
    val id: String,
    val name: String,
    val look: LedState,
    val scenes: Set<LedScene> = emptySet(),
) {
    init {
        require(id.isNotBlank()) { "Missing id" }
        require(isValidName(name)) { "Invalid name" }
        require(LedScene.COLOR !in scenes) { "COLOR is always covered" }
    }

    companion object {
        const val MAX_NAME_LENGTH = 40

        /** Names are saved without spaces at the ends. */
        fun isValidName(name: String): Boolean =
            name.isNotEmpty() && name == name.trim() && name.length <= MAX_NAME_LENGTH

        fun newId(): String = UUID.randomUUID().toString()
    }
}

/** All the profiles, in the order shown, and the one applied last. */
data class ProfileBook(val profiles: List<Profile>, val activeId: String? = null) {
    init {
        require(profiles.distinctBy { it.id }.size == profiles.size) { "Repeated id" }
        require(activeId == null || profiles.any { it.id == activeId }) { "The active profile does not exist" }
    }

    val active: Profile? get() = profiles.find { it.id == activeId }

    /** Replaces the profile with the same id, or adds it at the end. */
    fun with(profile: Profile): ProfileBook {
        val exists = profiles.any { it.id == profile.id }
        return copy(
            profiles = if (exists) profiles.map { if (it.id == profile.id) profile else it } else profiles + profile,
        )
    }

    /** Also leaves no active profile, if it was this one. */
    fun without(id: String): ProfileBook =
        ProfileBook(profiles.filterNot { it.id == id }, activeId.takeUnless { it == id })
}
