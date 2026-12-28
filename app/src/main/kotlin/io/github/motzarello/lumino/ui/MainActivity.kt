package io.github.motzarello.lumino.ui

import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.motzarello.lumino.led.LedKey
import io.github.motzarello.lumino.led.LedRepository
import io.github.motzarello.lumino.ui.theme.LuminoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** Light Strip can be next to Lumino in a split screen. One change writes several keys: they count as one. */
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = Runnable { viewModel.refresh() }
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            handler.removeCallbacks(refresh)
            handler.postDelayed(refresh, 300)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminoTheme { LuminoRoot(viewModel.state, viewModel, viewModel.messages) }
        }
    }

    override fun onStart() {
        super.onStart()
        val keys = LedKey.entries.map { it.key } + LedRepository.KEY_SCENES + LedRepository.KEY_MAIN_SWITCH
        for (key in keys) contentResolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onStop() {
        super.onStop()
        contentResolver.unregisterContentObserver(observer)
        handler.removeCallbacks(refresh)
        if (!isChangingConfigurations) viewModel.leave()
    }
}
