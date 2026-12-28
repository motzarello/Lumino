package io.github.motzarello.lumino.profiles

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow

/**
 * Stores the profiles. It does not touch the LEDs: whoever applies a profile records it here.
 *
 * Every call fails with an IOException if the file cannot be read or written.
 */
class ProfileRepository(private val store: DataStore<ProfileBook>) {
    val book: Flow<ProfileBook> = store.data

    /** Adds the profile, or replaces the one with the same id. */
    suspend fun save(profile: Profile) {
        store.updateData { it.with(profile) }
    }

    suspend fun delete(id: String) {
        store.updateData { it.without(id) }
    }

    /** The choice of the user. Null means no active profile. An id that no longer exists counts as null. */
    suspend fun setActive(id: String?) {
        store.updateData { book -> book.existing(id).let { book.copy(activeId = it, mainId = it) } }
    }

    /** What an app shows by itself: the choice of the user stays the same. */
    suspend fun setShown(id: String?) {
        store.updateData { book -> book.copy(activeId = book.existing(id)) }
    }

    /** Null removes the link. */
    suspend fun setLink(packageName: String, id: String?) {
        store.updateData { book ->
            val existing = book.existing(id)
            book.copy(links = if (existing == null) book.links - packageName else book.links + (packageName to existing))
        }
    }

    suspend fun setAutomation(on: Boolean) {
        store.updateData { it.copy(automationOn = on) }
    }

    private fun ProfileBook.existing(id: String?) = id?.takeIf { wanted -> profiles.any { it.id == wanted } }
}
