package io.github.motzarello.lumino.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import io.github.motzarello.lumino.data.LightsObserver
import io.github.motzarello.lumino.ui.automation.Automation
import io.github.motzarello.lumino.ui.automation.AutomationActions
import io.github.motzarello.lumino.ui.theme.LuminoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** Light Strip can be next to Lumino in a split screen, and the tile can open above it. */
    private val observer by lazy { LightsObserver(contentResolver) { viewModel.refresh() } }

    /** Whatever the answer, automation works: only its notification depends on it. */
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private val automationActions by lazy {
        object : AutomationActions by viewModel {
            override fun setOn(on: Boolean) {
                viewModel.setOn(on)
                val permission = Manifest.permission.POST_NOTIFICATIONS
                if (on && checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) askNotifications.launch(permission)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminoTheme {
                LuminoRoot(viewModel.state, viewModel, viewModel.messages, automation = Automation(viewModel.automation, automationActions))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        observer.start()
        viewModel.loadApps()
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
