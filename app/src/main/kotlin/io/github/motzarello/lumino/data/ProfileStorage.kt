package io.github.motzarello.lumino.data

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import io.github.motzarello.lumino.profiles.ProfileBook
import io.github.motzarello.lumino.profiles.ProfileRepository
import io.github.motzarello.lumino.profiles.ProfileSerializer

/** Call it once per process: two open stores on the same file are an error. */
fun createProfileRepository(context: Context): ProfileRepository {
    return ProfileRepository(
        DataStoreFactory.create(
            serializer = ProfileSerializer(ProfileBook(emptyList())),
            produceFile = { context.dataStoreFile("profiles.json") },
        ),
    )
}
