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

/**
 * All the profiles, in the order shown, and how they are used.
 *
 * @param activeId the profile in use, null for the original lights.
 * @param mainId the profile chosen by hand. It differs from the one in use while an app shows its own.
 * @param links the profile of each app, by package name.
 */
data class ProfileBook(
    val profiles: List<Profile>,
    val activeId: String? = null,
    val mainId: String? = activeId,
    val links: Map<String, String> = emptyMap(),
    val automationOn: Boolean = false,
) {
    init {
        val ids = profiles.map { it.id }.toSet()
        require(ids.size == profiles.size) { "Repeated id" }
        require(activeId == null || activeId in ids) { "The active profile does not exist" }
        require(mainId == null || mainId in ids) { "The main profile does not exist" }
        require(links.values.all { it in ids }) { "The profile of an app does not exist" }
        require(links.keys.none { it.isBlank() }) { "Missing app" }
    }

    val active: Profile? get() = profiles.find { it.id == activeId }

    /** The profile to show in this app: its own, or the main one. Null for the original lights. */
    fun profileFor(packageName: String): Profile? {
        val id = links[packageName] ?: mainId
        return profiles.find { it.id == id }
    }

    /** Replaces the profile with the same id, or adds it at the end. */
    fun with(profile: Profile): ProfileBook {
        val exists = profiles.any { it.id == profile.id }
        return copy(
            profiles = if (exists) profiles.map { if (it.id == profile.id) profile else it } else profiles + profile,
        )
    }

    /** Whatever used this profile is left without. */
    fun without(id: String): ProfileBook = copy(
        profiles = profiles.filterNot { it.id == id },
        activeId = activeId.takeUnless { it == id },
        mainId = mainId.takeUnless { it == id },
        links = links.filterValues { it != id },
    )
}
