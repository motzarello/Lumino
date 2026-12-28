package io.github.motzarello.lumino.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.motzarello.lumino.data.LightsObserver
import io.github.motzarello.lumino.ui.theme.LuminoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** Light Strip can be next to Lumino in a split screen, and the tile can open above it. */
    private val observer by lazy { LightsObserver(contentResolver) { viewModel.refresh() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminoTheme { LuminoRoot(viewModel.state, viewModel, viewModel.messages) }
        }
    }

    override fun onStart() {
        super.onStart()
        observer.start()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onStop() {
        super.onStop()
        observer.stop()
        if (!isChangingConfigurations) viewModel.leave()
    }
}
