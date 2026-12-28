package io.github.motzarello.lumino.data

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.DemoProfile
import io.github.motzarello.lumino.profiles.Profile
import io.github.motzarello.lumino.profiles.ProfileBook
import io.github.motzarello.lumino.profiles.ProfileRepository
import io.github.motzarello.lumino.profiles.ProfileSerializer

/** Call it once per process: two open stores on the same file are an error. */
fun createProfileRepository(context: Context): ProfileRepository {
    val firstProfiles = ProfileBook(
        listOf(
            // Fixed ids: until the first change is saved, this list is built again at every start.
            Profile("red", context.getString(R.string.profile_red), DemoProfile.RED.state),
            Profile("blue", context.getString(R.string.profile_blue), DemoProfile.BLUE.state),
            Profile("off", context.getString(R.string.profile_off), DemoProfile.OFF.state),
        ),
    )
    return ProfileRepository(
        DataStoreFactory.create(
            serializer = ProfileSerializer(firstProfiles),
            produceFile = { context.dataStoreFile("profiles.json") },
        ),
    )
}
