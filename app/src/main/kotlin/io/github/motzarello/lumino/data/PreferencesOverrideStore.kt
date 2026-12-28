package io.github.motzarello.lumino.data

import android.annotation.SuppressLint
import android.content.Context
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.Override
import io.github.motzarello.lumino.led.OverrideJson
import io.github.motzarello.lumino.led.OverrideStore

/** @param name of the file. Each store needs its own. */
class PreferencesOverrideStore(context: Context, name: String) : OverrideStore {
    private val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun load(): Map<LedScene, Override> =
        preferences.getString(OVERRIDES, null)?.let(OverrideJson::decode).orEmpty()

    // commit() instead of apply(): it waits for the disk and reports failures.
    @SuppressLint("ApplySharedPref", "UseKtx")
    override fun save(overrides: Map<LedScene, Override>): Boolean {
        val editor = preferences.edit()
        if (overrides.isEmpty()) editor.remove(OVERRIDES) else editor.putString(OVERRIDES, OverrideJson.encode(overrides))
        return editor.commit()
    }

    private companion object {
        const val OVERRIDES = "overrides"
    }
}
