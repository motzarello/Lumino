package io.github.motzarello.lumino.data

import android.annotation.SuppressLint
import android.content.Context
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.Override
import io.github.motzarello.lumino.led.OverrideJson
import io.github.motzarello.lumino.led.OverrideStore

/** Does not read the backup of version 0.1.0: restore the lights before updating from it. */
class PreferencesOverrideStore(context: Context) : OverrideStore {
    private val preferences = context.getSharedPreferences("overrides", Context.MODE_PRIVATE)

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
