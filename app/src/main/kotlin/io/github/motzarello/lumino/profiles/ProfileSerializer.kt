package io.github.motzarello.lumino.profiles

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import io.github.motzarello.lumino.led.LedCode
import io.github.motzarello.lumino.led.LedColor
import io.github.motzarello.lumino.led.LedEffect
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedZone
import java.io.InputStream
import java.io.OutputStream
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Saves the profiles as one JSON document.
 *
 * Data it cannot read, including any from a newer version, is an error: replacing it with the
 * default profiles would silently delete those of the user.
 */
class ProfileSerializer(override val defaultValue: ProfileBook) : Serializer<ProfileBook> {

    override suspend fun readFrom(input: InputStream): ProfileBook = try {
        decode(JSONObject(input.readBytes().decodeToString()))
    } catch (error: JSONException) {
        throw CorruptionException("Unreadable profiles", error)
    } catch (error: IllegalArgumentException) {
        throw CorruptionException("Invalid profiles", error)
    }

    override suspend fun writeTo(t: ProfileBook, output: OutputStream) {
        output.write(encode(t).toString().encodeToByteArray())
    }

    private fun encode(book: ProfileBook): JSONObject = JSONObject()
        .put("version", VERSION)
        .put("active", book.activeId ?: JSONObject.NULL)
        .put("main", book.mainId ?: JSONObject.NULL)
        .put("automation", book.automationOn)
        // An array, because the order matters.
        .put("links", JSONArray(book.links.map { (app, profile) -> JSONObject().put("app", app).put("profile", profile) }))
        .put("profiles", JSONArray(book.profiles.map(::encode)))

    private fun encode(profile: Profile): JSONObject = JSONObject()
        .put("id", profile.id)
        .put("name", profile.name)
        .put(
            "look",
            when (val look = profile.look) {
                LedState.Off -> JSONObject.NULL
                is LedState.On -> JSONObject()
                    .put("zone", look.code.zone.name)
                    .put("effect", look.code.effect.name)
                    .put("color", look.code.color.name)
            },
        )
        .put("scenes", JSONArray(profile.scenes.map { it.name }))

    private fun decode(json: JSONObject): ProfileBook {
        val version = json.getInt("version")
        require(version in 1..VERSION) { "Unknown version $version" }
        val profiles = json.getJSONArray("profiles")
        val book = ProfileBook(
            profiles = List(profiles.length()) { decodeProfile(profiles.getJSONObject(it)) },
            activeId = json.id("active"),
        )
        // Version 1 had no automation: the active profile was always the choice of the user.
        if (version == 1) return book
        val links = json.getJSONArray("links")
        return book.copy(
            mainId = json.id("main"),
            links = List(links.length()) { links.getJSONObject(it) }.associate { it.getString("app") to it.getString("profile") },
            automationOn = json.getBoolean("automation"),
        )
    }

    private fun JSONObject.id(key: String): String? = if (get(key) == JSONObject.NULL) null else getString(key)

    private fun decodeProfile(json: JSONObject): Profile {
        val scenes = json.getJSONArray("scenes")
        return Profile(
            id = json.getString("id"),
            name = json.getString("name"),
            look = if (json.get("look") == JSONObject.NULL) LedState.Off else decodeLook(json.getJSONObject("look")),
            scenes = List(scenes.length()) { LedScene.valueOf(scenes.getString(it)) }.toSet(),
        )
    }

    private fun decodeLook(json: JSONObject): LedState = LedState.On(
        LedCode(
            zone = LedZone.valueOf(json.getString("zone")),
            effect = LedEffect.valueOf(json.getString("effect")),
            color = LedColor.valueOf(json.getString("color")),
        ),
    )

    private companion object {
        const val VERSION = 2
    }
}
