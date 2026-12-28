package io.github.motzarello.lumino.data

import android.content.ContentResolver
import android.provider.Settings
import io.github.motzarello.lumino.led.GlobalSettings

class AndroidGlobalSettings(private val resolver: ContentResolver) : GlobalSettings {
    override fun get(key: String): String? = Settings.Global.getString(resolver, key)

    override fun put(key: String, value: String?): Boolean = Settings.Global.putString(resolver, key, value)
}
