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

    /** Null means no active profile. An id that no longer exists counts as null. */
    suspend fun setActive(id: String?) {
        store.updateData { book -> book.copy(activeId = id?.takeIf { wanted -> book.profiles.any { it.id == wanted } }) }
    }
}
