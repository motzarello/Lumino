package io.github.motzarello.lumino.data

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import io.github.motzarello.lumino.led.LedKey
import io.github.motzarello.lumino.led.LedRepository

/** Calls [onChange] on the main thread when anything changes the lights. One change writes several keys: they count as one. */
class LightsObserver(private val resolver: ContentResolver, onChange: () -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private val report = Runnable(onChange)
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            handler.removeCallbacks(report)
            handler.postDelayed(report, 300)
        }
    }

    fun start() {
        val keys = LedKey.entries.map { it.key } + LedRepository.KEY_SCENES + LedRepository.KEY_MAIN_SWITCH
        for (key in keys) resolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
    }

    fun stop() {
        resolver.unregisterContentObserver(observer)
        handler.removeCallbacks(report)
    }
}
