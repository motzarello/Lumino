package io.github.motzarello.lumino.tile

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.motzarello.lumino.LuminoApplication
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.automation.AutomationService
import io.github.motzarello.lumino.data.DeviceSupport
import io.github.motzarello.lumino.data.LightsObserver
import io.github.motzarello.lumino.profiles.ProfileBook
import io.github.motzarello.lumino.shizuku.PermissionGranter
import io.github.motzarello.lumino.ui.MainActivity
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Shows the profile in use. It works only while the quick settings are open. */
class LuminoTileService : TileService() {
    private val manager by lazy { (application as LuminoApplication).profileManager }
    private val granter by lazy { PermissionGranter(this) }
    private val scope = MainScope()
    private val observer by lazy { LightsObserver(contentResolver) { scope.launch { manager.refresh() } } }
    private var updates: Job? = null

    override fun onStartListening() {
        updates?.cancel()
        observer.start()
        updates = scope.launch {
            // After a reboot the system may have withheld it.
            AutomationService.startIfNeeded(this@LuminoTileService)
            manager.refresh()
            val book: Flow<ProfileBook?> = manager.book
            combine(book.catch { if (it is IOException) emit(null) else throw it }, manager.lights) { profiles, lights ->
                tileStatus(canWrite, profiles, lights)
            }.collect(::show)
        }
    }

    override fun onStopListening() {
        updates?.cancel()
        observer.stop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        // The list shows other problems by itself.
        val screen = if (canWrite) TileActivity::class.java else MainActivity::class.java
        val intent = Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
    }

    private val canWrite get() = DeviceSupport.isSupported && granter.isGranted

    private fun show(status: TileStatus) {
        val tile = qsTile ?: return
        tile.state = if (status is TileStatus.InUse) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when (status) {
            TileStatus.NeedsApp -> getString(if (canWrite) R.string.tile_problem else R.string.tile_setup)
            TileStatus.NoProfile -> getString(R.string.tile_none)
            TileStatus.Replaced -> getString(R.string.tile_replaced)
            TileStatus.LightPlayOff -> getString(R.string.tile_light_play_off)
            is TileStatus.InUse -> status.name
        }
        tile.updateTile()
    }
}
